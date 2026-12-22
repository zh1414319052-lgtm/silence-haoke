package me.lucky.silence.screening

import android.content.Context
import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.Connection
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.text.isDigitsOnly
import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.google.i18n.phonenumbers.Phonenumber
import me.lucky.silence.AppDatabase
import me.lucky.silence.AppLocaleManager
import me.lucky.silence.Extra
import me.lucky.silence.FlagSet
import me.lucky.silence.NotificationManager
import me.lucky.silence.NumberRuleType
import me.lucky.silence.Preferences
import me.lucky.silence.ResponseOption
import me.lucky.silence.ScreeningAction
import me.lucky.silence.ScreeningLog
import me.lucky.silence.ScreeningReason
import me.lucky.silence.Sim
import me.lucky.silence.Utils
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.properties.Delegates

fun Call.Details.getRawNumber(): String? {
    return handle?.schemeSpecificPart
}

class CallScreeningService : CallScreeningService() {
    private lateinit var prefs: Preferences
    private lateinit var callScreeningHelper: CallScreeningHelper
    private lateinit var phoneNumberUtil: PhoneNumberUtil
    private val notificationManager by lazy { NotificationManager(this) }
    private var isMultiSim by Delegates.notNull<Boolean>()
    private var telephonyManager: TelephonyManager? = null
    private var subscriptionManager: SubscriptionManager? = null
    private val postProcessExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onCreate() {
        super.onCreate()
        init()
    }

    override fun onDestroy() {
        postProcessExecutor.shutdown()
        super.onDestroy()
    }

    private fun init() {
        prefs = Preferences(this)
        callScreeningHelper = CallScreeningHelper(this)
        phoneNumberUtil = PhoneNumberUtil.getInstance()
        isMultiSim = Utils.isSimFeatureEnabled(this)
        telephonyManager = getSystemService(TelephonyManager::class.java)
        subscriptionManager = getSystemService(SubscriptionManager::class.java)
    }

    override fun onScreenCall(callDetails: Call.Details) {
        if (isEmergency(callDetails)) {
            if (prefs.isEnabled) {
                prefs.isEnabled = false
                prefs.pauseUntilMillis = 0L
                Utils.updateMessagesEnabled(this)
            }
            respondAllow(callDetails, reasonCode = null)
            return
        }
        val mode = ScheduleEvaluator.evaluateNow(prefs)
        if (!mode.shouldScreen) {
            respondAllow(callDetails, reasonCode = null)
            return
        }
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondAllow(callDetails, reasonCode = null)
            return
        }

        val rawNumber = callDetails.getRawNumber()
        val countryIso = Utils.resolveCountryIso(this)
        val parsedNumber: Phonenumber.PhoneNumber? = try {
            if (rawNumber.isNullOrBlank()) null
            else phoneNumberUtil.parse(rawNumber, countryIso)
        } catch (_: NumberParseException) {
            null
        }

        // Global or scheduled Block-All mode (with optional Starred Contacts / Allowlist bypass)
        if (mode.isBlockAllActive) {
            if (
                prefs.isBlockAllowWhitelist &&
                callScreeningHelper.matchesCustomRule(NumberRuleType.ALLOW, rawNumber, parsedNumber, countryIso)
            ) {
                respondAllow(callDetails, ScreeningReason.BLOCK_MODE_WHITELIST)
                return
            }
            if (
                prefs.isBlockAllowStarredContacts &&
                callScreeningHelper.isStarredContact(parsedNumber, rawNumber)
            ) {
                respondAllow(callDetails, ScreeningReason.BLOCK_MODE_STARRED)
                return
            }
            val blockReason = if (mode.fromSchedule) {
                ScreeningReason.SCHEDULE_BLOCK_ALL
            } else {
                ScreeningReason.BLOCK_MODE
            }
            respondNotAllow(callDetails, blockReason)
            return
        }

        if (checkSim(prefs.simBlock)) {
            respondNotAllow(callDetails, ScreeningReason.SIM_BLOCK)
            return
        }
        if (checkSim(prefs.simAllow)) {
            respondAllow(callDetails, ScreeningReason.SIM_ALLOW)
            return
        }

        // Custom Allowlist / Blacklist rules (exact or prefix match)
        if (callScreeningHelper.matchesCustomRule(NumberRuleType.ALLOW, rawNumber, parsedNumber, countryIso)) {
            respondAllow(callDetails, ScreeningReason.ALLOWLIST)
            return
        }
        if (callScreeningHelper.matchesCustomRule(NumberRuleType.BLOCK, rawNumber, parsedNumber, countryIso)) {
            respondNotAllow(callDetails, ScreeningReason.BLACKLIST)
            return
        }

        // Regex rules
        if (prefs.isRegexEnabled && checkRegex(callDetails, prefs.regexPatternAllow)) {
            respondAllow(callDetails, ScreeningReason.REGEX_ALLOW)
            return
        }
        if (prefs.isRegexEnabled && checkRegex(callDetails, prefs.regexPatternBlock)) {
            respondNotAllow(callDetails, ScreeningReason.REGEX_BLOCK)
            return
        }

        // Extra quick allow checks
        if (
            (prefs.extra.has(Extra.STIR) && isStirVerified(callDetails)) ||
            (prefs.extra.has(Extra.UNKNOWN_NUMBERS) && isUnknownNumber(callDetails)) ||
            (prefs.extra.has(Extra.SHORT_NUMBERS) && isShortNumber(callDetails)) ||
            (prefs.extra.has(Extra.NOT_PLUS_NUMBERS) && isNotPlusNumber(callDetails))
        ) {
            respondAllow(callDetails, ScreeningReason.EXTRA)
            return
        }

        if (parsedNumber == null) {
            val presetReason = PresetMatcher.matchBlockedReason(
                rawNumber = rawNumber,
                parsedNumber = null,
                presets = prefs.numberPresets,
                countryIso = countryIso,
                phoneNumberUtil = phoneNumberUtil,
            )
            respondNotAllow(callDetails, presetReason ?: ScreeningReason.UNKNOWN_DEFAULT)
            return
        }

        val decision = callScreeningHelper.evaluateParsedCall(parsedNumber, callDetails, countryIso)
        if (decision.allowed) {
            respondAllow(callDetails, decision.reasonCode)
        } else {
            respondNotAllow(callDetails, decision.reasonCode)
        }
    }

    private fun detectActiveSim(): Sim? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !Utils.hasActiveMultiSim(this)) return null
        return when {
            checkSimSlot(0) -> Sim.SIM_1
            checkSimSlot(1) -> Sim.SIM_2
            else -> null
        }
    }

    private fun respondAllow(callDetails: Call.Details, reasonCode: String?) {
        respondToCall(callDetails, CallResponse.Builder().build())
        if (reasonCode != null && prefs.isLogAllowedCalls) {
            val tel = callDetails.getRawNumber().orEmpty()
            val sim = detectActiveSim()
            val simSlot = when (sim) {
                Sim.SIM_1 -> 1
                Sim.SIM_2 -> 2
                null -> 0
            }
            val now = System.currentTimeMillis()
            val appCtx = applicationContext
            postProcessExecutor.execute {
                val contactName = notificationManager.resolveContactName(tel)
                AppDatabase.getInstance(appCtx).screeningLogDao().insertAndTrim(
                    ScreeningLog(
                        phoneNumber = tel,
                        contactName = contactName,
                        timestamp = now,
                        simSlot = simSlot,
                        action = ScreeningAction.ALLOWED,
                        reasonCode = reasonCode,
                    )
                )
            }
        }
    }

    private fun respondNotAllow(callDetails: Call.Details, reasonCode: String) {
        val responseOptions = prefs.responseOptions
        val disallowCall = responseOptions.has(ResponseOption.DISALLOW_CALL)
        val silenceCall = responseOptions.has(ResponseOption.SILENCE_CALL)
        val tel = callDetails.handle?.schemeSpecificPart
        val isNotify = !responseOptions.has(ResponseOption.SKIP_NOTIFICATION) && tel != null
        val response = CallResponse.Builder()
            .setDisallowCall(disallowCall)
            .setRejectCall(responseOptions.has(ResponseOption.REJECT_CALL) && disallowCall)
            .setSilenceCall(silenceCall)
            .setSkipCallLog(responseOptions.has(ResponseOption.SKIP_CALL_LOG) && disallowCall)
            .setSkipNotification(!isNotify && disallowCall)
            .build()
        val sim = detectActiveSim()
        respondToCall(callDetails, response)

        val shouldNotify = isNotify && disallowCall
        val action = when {
            disallowCall -> ScreeningAction.BLOCKED
            silenceCall -> ScreeningAction.SILENCED
            else -> ScreeningAction.BLOCKED
        }
        val simSlot = when (sim) {
            Sim.SIM_1 -> 1
            Sim.SIM_2 -> 2
            null -> 0
        }
        val now = System.currentTimeMillis()
        val safeTel = tel.orEmpty()
        val appCtx = applicationContext
        postProcessExecutor.execute {
            val contactName = notificationManager.resolveContactName(safeTel)
            if (shouldNotify) {
                notificationManager.notifyBlockedCall(safeTel, sim, contactName)
            }
            AppDatabase.getInstance(appCtx).screeningLogDao().insertAndTrim(
                ScreeningLog(
                    phoneNumber = safeTel,
                    contactName = contactName,
                    timestamp = now,
                    simSlot = simSlot,
                    action = action,
                    reasonCode = reasonCode,
                )
            )
        }
    }

    private fun isStirVerified(callDetails: Call.Details) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
            callDetails.callerNumberVerificationStatus == Connection.VERIFICATION_STATUS_PASSED
        else false

    private fun isEmergency(callDetails: Call.Details): Boolean {
        val rv = callDetails.hasProperty(Call.Details.PROPERTY_EMERGENCY_CALLBACK_MODE) ||
            callDetails.hasProperty(Call.Details.PROPERTY_NETWORK_IDENTIFIED_EMERGENCY_CALL) ||
            telephonyManager
                ?.isEmergencyNumber(callDetails.getRawNumber() ?: return false) == true
        return rv
    }

    private fun checkSim(sim: FlagSet<Sim>): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !isMultiSim) return false
        return (sim.has(Sim.SIM_1) && checkSimSlot(0)) ||
                (sim.has(Sim.SIM_2) && checkSimSlot(1))
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun checkSimSlot(slotIndex: Int): Boolean {
        return try {
            telephonyManager
                ?.createForSubscriptionId(subscriptionManager
                    ?.getActiveSubscriptionInfoForSimSlotIndex(slotIndex)
                    ?.subscriptionId ?: return false)
                ?.callStateForSubscription == TelephonyManager.CALL_STATE_RINGING
        } catch (_: SecurityException) { false }
    }

    private fun isUnknownNumber(callDetails: Call.Details) =
        callDetails.getRawNumber().isNullOrBlank()

    private fun isShortNumber(callDetails: Call.Details): Boolean {
        var v = callDetails.getRawNumber() ?: return false
        if (v.startsWith('+')) v = v.drop(1)
        return v.length in 3..5 && v.isDigitsOnly()
    }

    private fun isNotPlusNumber(callDetails: Call.Details) =
        callDetails.getRawNumber()?.startsWith('+') == false

    private fun checkRegex(callDetails: Call.Details, regexPatterns: String?): Boolean {
        return RegexMatcher.matchesAny(callDetails.getRawNumber(), regexPatterns)
    }
}
