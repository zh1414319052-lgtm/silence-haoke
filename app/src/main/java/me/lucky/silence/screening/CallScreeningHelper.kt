package me.lucky.silence.screening

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.Telephony
import android.telecom.Call
import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.google.i18n.phonenumbers.Phonenumber.PhoneNumber
import me.lucky.silence.AppDatabase
import me.lucky.silence.Contact
import me.lucky.silence.Extra
import me.lucky.silence.Group
import me.lucky.silence.Message
import me.lucky.silence.NumberRuleType
import me.lucky.silence.Preferences
import me.lucky.silence.ScreeningReason
import me.lucky.silence.Utils
import java.util.Locale

data class ScreeningDecision(
    val allowed: Boolean,
    val reasonCode: String,
)

class CallScreeningHelper(private val ctx: Context) {
    private val prefs = Preferences(ctx)
    private val phoneNumberUtil = PhoneNumberUtil.getInstance()
    private val database = AppDatabase.getInstance(ctx)
    private val db = database.allowNumberDao()
    private val ruleDao = database.numberRuleDao()

    fun check(number: PhoneNumber, callDetails: Call.Details): Boolean {
        return evaluateParsedCall(number, callDetails, Utils.resolveCountryIso(ctx)).allowed
    }

    fun evaluateParsedCall(
        number: PhoneNumber,
        callDetails: Call.Details,
        countryIso: String?,
    ): ScreeningDecision {
        val rawNumber = callDetails.getRawNumber()
        if (prefs.extra.has(Extra.CONTACTS) && checkContacts(number, rawNumber)) {
            return ScreeningDecision(allowed = true, reasonCode = ScreeningReason.CONTACTS)
        }
        if (checkContacted(number, rawNumber)) {
            return ScreeningDecision(allowed = true, reasonCode = ScreeningReason.CONTACTED)
        }
        if (checkMessages(number, rawNumber)) {
            return ScreeningDecision(allowed = true, reasonCode = ScreeningReason.MESSAGES)
        }
        if (prefs.isRepeatedEnabled && checkRepeated(number, callDetails)) {
            return ScreeningDecision(allowed = true, reasonCode = ScreeningReason.REPEATED)
        }
        val presetReason = PresetMatcher.matchBlockedReason(
            rawNumber = rawNumber,
            parsedNumber = number,
            presets = prefs.numberPresets,
            countryIso = countryIso,
            phoneNumberUtil = phoneNumberUtil,
        )
        if (presetReason != null) {
            return ScreeningDecision(allowed = false, reasonCode = presetReason)
        }
        if (checkGroups(number, countryIso)) {
            return ScreeningDecision(allowed = true, reasonCode = ScreeningReason.GROUPS)
        }
        return ScreeningDecision(allowed = false, reasonCode = ScreeningReason.UNKNOWN_DEFAULT)
    }

    fun matchesCustomRule(
        ruleType: String,
        rawNumber: String?,
        parsedNumber: PhoneNumber?,
        countryIso: String?,
    ): Boolean {
        val rules = ruleDao.selectByType(ruleType)
        if (rules.isEmpty()) return false
        val e164 = parsedNumber?.let { phoneNumberUtil.format(it, PhoneNumberUtil.PhoneNumberFormat.E164) }
        val national = parsedNumber?.let { phoneNumberUtil.getNationalSignificantNumber(it) }
        val localCallingCode = countryIso?.takeIf { it.isNotBlank() }?.let {
            val code = phoneNumberUtil.getCountryCodeForRegion(it.uppercase(Locale.ROOT))
            if (code > 0) code.toString() else null
        }
        return NumberRuleMatcher.matchesAny(
            rawNumber = rawNumber,
            e164Number = e164,
            nationalNumber = national,
            rules = rules,
            localCountryCallingCode = localCallingCode,
        )
    }

    fun isStarredContact(parsedNumber: PhoneNumber?, rawNumber: String?): Boolean {
        val lookups = LinkedHashSet<String>()
        parsedNumber?.let {
            lookups.add(phoneNumberUtil.format(it, PhoneNumberUtil.PhoneNumberFormat.E164))
        }
        rawNumber?.trim()?.takeIf { it.isNotEmpty() }?.let { lookups.add(it) }
        for (lookup in lookups) {
            if (queryContactStarred(lookup)) return true
        }
        return false
    }

    private fun queryContactStarred(lookupNumber: String): Boolean {
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(lookupNumber),
        )
        val cursor = try {
            ctx.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.STARRED),
                null,
                null,
                null,
            )
        } catch (_: SecurityException) {
            return false
        } catch (_: IllegalArgumentException) {
            return false
        }
        return cursor?.use {
            val idx = it.getColumnIndex(ContactsContract.PhoneLookup.STARRED)
            if (idx < 0) return@use false
            while (it.moveToNext()) {
                if (it.getInt(idx) == 1) return@use true
            }
            false
        } ?: false
    }

    private fun checkContacted(number: PhoneNumber, rawNumber: String?): Boolean {
        var result = false
        for (value in prefs.contacted.active()) {
            result = when (value) {
                Contact.CALL_OUT -> checkContactedCallOut(number)
                Contact.MESSAGE_OUT -> checkContactedMessageOut(number, rawNumber)
                Contact.CALL_IN -> checkContactedCallIn(number)
                Contact.MESSAGE_IN -> checkContactedMessageIn(number, rawNumber)
            }
            if (result) break
        }
        return result
    }

    private fun checkContactedCallOut(number: PhoneNumber): Boolean {
        var cursor: Cursor? = null
        var result = false
        try {
            cursor = ctx.contentResolver.query(
                makeContentUri(CallLog.Calls.CONTENT_FILTER_URI, number),
                arrayOf(CallLog.Calls._ID),
                "${CallLog.Calls.TYPE} = ${CallLog.Calls.OUTGOING_TYPE}",
                null,
                null,
            )
        } catch (_: SecurityException) {}
        cursor?.use {
            if (it.moveToFirst()) result = true
        }
        return result
    }

    private fun checkContactedMessageOut(number: PhoneNumber, rawNumber: String?): Boolean {
        val candidates = PhoneMatchHelper.buildSmsAddressCandidates(phoneNumberUtil, number, rawNumber)
        val (selection, selectionArgs) = PhoneMatchHelper.buildSafeSqlInClause(
            column = Telephony.Sms.ADDRESS,
            values = candidates,
            inlineLiteral = isRequireQueryFix(),
        )
        var cursor: Cursor? = null
        var result = false
        try {
            cursor = ctx.contentResolver.query(
                Telephony.Sms.Sent.CONTENT_URI,
                arrayOf(Telephony.Sms._ID),
                selection,
                selectionArgs,
                null,
            )
        } catch (_: SecurityException) {}
        cursor?.use {
            if (it.moveToFirst()) result = true
        }
        return result
    }

    private fun checkContactedCallIn(number: PhoneNumber): Boolean {
        var cursor: Cursor? = null
        var result = false
        try {
            cursor = ctx.contentResolver.query(
                makeContentUri(CallLog.Calls.CONTENT_FILTER_URI, number),
                arrayOf(CallLog.Calls._ID),
                "${CallLog.Calls.TYPE} IN (${CallLog.Calls.INCOMING_TYPE}, " +
                        "${CallLog.Calls.ANSWERED_EXTERNALLY_TYPE})",
                null,
                null,
            )
        } catch (_: SecurityException) {}
        cursor?.use {
            if (it.moveToFirst()) result = true
        }
        return result
    }

    private fun checkGroups(number: PhoneNumber, countryIso: String?): Boolean {
        var result = false
        val isLocal by lazy {
            phoneNumberUtil.isValidNumberForRegion(
                number,
                countryIso,
            )
        }
        val numberType by lazy { phoneNumberUtil.getNumberType(number) }
        val isMobile by lazy { numberType == PhoneNumberUtil.PhoneNumberType.MOBILE }
        for (group in prefs.groups.active()) {
            result = when (group) {
                Group.TOLL_FREE -> numberType == PhoneNumberUtil.PhoneNumberType.TOLL_FREE
                Group.MOBILE -> isMobile
                Group.LOCAL -> isLocal
                Group.NOT_LOCAL -> !isLocal
                Group.LOCAL_MOBILE -> isLocal && isMobile
            }
            if (result) break
        }
        return result
    }

    private fun checkRepeated(number: PhoneNumber, callDetails: Call.Details): Boolean {
        val cursor: Cursor?
        val type = CallLog.Calls.TYPE
        val dateLimit = RepeatedRuleValidator
            .computeDateLimitMillis(System.currentTimeMillis(), prefs.repeatedMinutes)
            .toString()
        var selection = "($type = ${CallLog.Calls.BLOCKED_TYPE} OR " +
                "$type = ${CallLog.Calls.MISSED_TYPE} OR " +
                "$type = ${CallLog.Calls.REJECTED_TYPE}) AND " +
                "${CallLog.Calls.DATE} > ?"
        var selectionArgs: Array<String>? = arrayOf(dateLimit)
        if (isRequireQueryFix()) {
            selection = selection.replace("?", dateLimit)
            selectionArgs = null
        }
        try {
            cursor = ctx.contentResolver.query(
                makeContentUri(CallLog.Calls.CONTENT_FILTER_URI, number),
                arrayOf(CallLog.Calls._ID, CallLog.Calls.DATE),
                selection,
                selectionArgs,
                CallLog.Calls.DEFAULT_SORT_ORDER,
            )
        } catch (_: SecurityException) { return false }
        var result = false
        cursor?.use {
            val i: Int
            val required = RepeatedRuleValidator.effectiveRequiredPreviousCalls(prefs.repeatedCount)
            val burstTimeout = prefs.repeatedBurstTimeout.coerceAtLeast(0).toLong() * 1000L
            if (burstTimeout == 0L) {
                i = it.count
            } else {
                var j = 0
                var tm = callDetails.creationTimeMillis
                val dateIndex = it.getColumnIndexOrThrow(CallLog.Calls.DATE)
                while (it.moveToNext()) {
                    val date = it.getLong(dateIndex)
                    if (tm - date >= burstTimeout) {
                        j++
                        if (j >= required) break
                    }
                    tm = date
                }
                i = j
            }
            if (i >= required) result = true
        }
        return result
    }

    private fun checkMessages(number: PhoneNumber, rawNumber: String?): Boolean {
        // Also honor active manual temp-allow numbers (e.g. "Allow 2h" from History) even if SMS/Notification toggles are off.
        val activeRows = db.selectActive()
        if (activeRows.isEmpty()) return false
        return checkMessagesDbRows(number, rawNumber, activeRows)
    }

    private fun checkContactedMessageIn(number: PhoneNumber, rawNumber: String?): Boolean {
        if (phoneNumberUtil.getNumberType(number) != PhoneNumberUtil.PhoneNumberType.MOBILE)
            return false
        val candidates = PhoneMatchHelper.buildSmsAddressCandidates(phoneNumberUtil, number, rawNumber)
        val (selection, selectionArgs) = PhoneMatchHelper.buildSafeSqlInClause(
            column = Telephony.Sms.ADDRESS,
            values = candidates,
            inlineLiteral = isRequireQueryFix(),
        )
        var cursor: Cursor? = null
        var result = false
        try {
            cursor = ctx.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                arrayOf(Telephony.Sms._ID),
                selection,
                selectionArgs,
                null,
            )
        } catch (_: SecurityException) {}
        cursor?.use {
            if (it.moveToFirst()) result = true
        }
        return result
    }

    private fun checkMessagesDbRows(
        number: PhoneNumber,
        rawNumber: String?,
        rows: List<me.lucky.silence.AllowNumber>,
    ): Boolean {
        val logNumber = PhoneNumber()
        val countryCode = Utils.resolveCountryIso(ctx)
        val compactRaw = NumberRuleMatcher.normalizePattern(rawNumber.orEmpty())
        for (row in rows) {
            if (compactRaw.isNotEmpty() && NumberRuleMatcher.normalizePattern(row.phoneNumber) == compactRaw) {
                return true
            }
            try {
                logNumber.clear()
                phoneNumberUtil.parseAndKeepRawInput(
                    row.phoneNumber,
                    countryCode,
                    logNumber,
                )
            } catch (_: NumberParseException) {
                continue
            }
            if (phoneNumberUtil.isNumberMatch(number, logNumber) ==
                PhoneNumberUtil.MatchType.EXACT_MATCH
            ) return true
        }
        return false
    }

    private fun checkContacts(number: PhoneNumber, rawNumber: String?): Boolean {
        val e164 = phoneNumberUtil.format(number, PhoneNumberUtil.PhoneNumberFormat.E164)
        if (queryContactExists(e164)) return true
        val trimmedRaw = rawNumber?.trim()
        if (!trimmedRaw.isNullOrEmpty() && trimmedRaw != e164) {
            return queryContactExists(trimmedRaw)
        }
        return false
    }

    private fun queryContactExists(lookupNumber: String): Boolean {
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(lookupNumber),
        )
        val cursor: Cursor? = try {
            ctx.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup._ID),
                null,
                null,
                null,
            )
        } catch (_: SecurityException) {
            return false
        } catch (_: IllegalArgumentException) {
            return false
        }
        var result = false
        cursor?.use {
            if (it.moveToFirst()) result = true
        }
        return result
    }

    private fun makeContentUri(base: Uri, number: PhoneNumber) =
        Uri.withAppendedPath(
            base,
            Uri.encode(
                phoneNumberUtil.format(
                    number,
                    PhoneNumberUtil.PhoneNumberFormat.E164,
                ),
            ),
        )

    private fun isRequireQueryFix() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2 &&
            Build.VERSION.SDK_INT <= Build.VERSION_CODES.TIRAMISU
}
