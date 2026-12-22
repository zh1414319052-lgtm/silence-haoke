package me.lucky.silence.screening

import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.google.i18n.phonenumbers.Phonenumber
import me.lucky.silence.FlagSet
import me.lucky.silence.NumberMatchMode
import me.lucky.silence.NumberPreset
import me.lucky.silence.NumberRule
import me.lucky.silence.Preferences
import me.lucky.silence.ScheduleMode
import me.lucky.silence.ScreeningReason
import java.util.Calendar
import java.util.Locale
import java.util.regex.PatternSyntaxException

enum class RegexTestOutcome {
    EMPTY_INPUT,
    INVALID_ALLOW,
    INVALID_BLOCK,
    ALLOW,
    BLOCK,
    NO_MATCH,
}

object RegexMatcher {
    fun parsePatterns(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(Preferences.REGEX_SEP)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    fun isValidPatternList(raw: String?): Boolean {
        for (pattern in parsePatterns(raw)) {
            try {
                pattern.toRegex(RegexOption.MULTILINE)
            } catch (_: PatternSyntaxException) {
                return false
            }
        }
        return true
    }

    fun matchesAny(phoneNumber: String?, rawPatterns: String?): Boolean {
        if (phoneNumber == null) return false
        for (pattern in parsePatterns(rawPatterns)) {
            try {
                if (pattern.toRegex(RegexOption.MULTILINE).matches(phoneNumber)) {
                    return true
                }
            } catch (_: PatternSyntaxException) {
                // Ignore invalid pattern entries and keep checking remaining valid ones.
            }
        }
        return false
    }

    fun evaluateTestNumber(
        phoneNumber: String,
        allowPatterns: String?,
        blockPatterns: String?,
    ): RegexTestOutcome {
        val trimmed = phoneNumber.trim()
        if (trimmed.isEmpty()) return RegexTestOutcome.EMPTY_INPUT
        if (!isValidPatternList(allowPatterns)) return RegexTestOutcome.INVALID_ALLOW
        if (!isValidPatternList(blockPatterns)) return RegexTestOutcome.INVALID_BLOCK
        if (matchesAny(trimmed, allowPatterns)) return RegexTestOutcome.ALLOW
        if (matchesAny(trimmed, blockPatterns)) return RegexTestOutcome.BLOCK
        return RegexTestOutcome.NO_MATCH
    }
}

object NumberRuleMatcher {
    fun normalizePattern(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder(trimmed.length)
        for ((index, ch) in trimmed.withIndex()) {
            if (ch.isDigit() || (ch == '+' && index == 0)) {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun buildComparableForms(raw: String, countryCodePrefix: String? = null): Set<String> {
        val normalized = normalizePattern(raw)
        if (normalized.isEmpty()) return emptySet()
        val forms = LinkedHashSet<String>()
        forms.add(normalized)
        if (normalized.startsWith("+")) {
            forms.add(normalized.drop(1))
        }
        if (normalized.startsWith("00") && normalized.length > 2) {
            val rest = normalized.drop(2)
            forms.add("+$rest")
            forms.add(rest)
        }
        if (!countryCodePrefix.isNullOrEmpty()) {
            val plusPrefix = "+$countryCodePrefix"
            if (normalized.startsWith(plusPrefix) && normalized.length > plusPrefix.length) {
                forms.add(normalized.removePrefix(plusPrefix))
            } else if (normalized.startsWith(countryCodePrefix) && normalized.length > countryCodePrefix.length + 5) {
                forms.add(normalized.removePrefix(countryCodePrefix))
            }
        }
        return forms
    }

    fun matchesRule(
        rawNumber: String?,
        e164Number: String?,
        nationalNumber: String?,
        rule: NumberRule,
        localCountryCallingCode: String? = null,
    ): Boolean {
        val rulePattern = normalizePattern(rule.pattern)
        if (rulePattern.isEmpty()) return false

        val incomingForms = LinkedHashSet<String>()
        rawNumber?.let { incomingForms.addAll(buildComparableForms(it, localCountryCallingCode)) }
        e164Number?.let { incomingForms.addAll(buildComparableForms(it, localCountryCallingCode)) }
        nationalNumber?.let { incomingForms.addAll(buildComparableForms(it, localCountryCallingCode)) }
        if (incomingForms.isEmpty()) return false

        val ruleForms = buildComparableForms(rulePattern, localCountryCallingCode)
        return when (rule.matchMode) {
            NumberMatchMode.PREFIX -> {
                incomingForms.any { incoming ->
                    ruleForms.any { prefix -> incoming.startsWith(prefix) }
                }
            }
            else -> {
                incomingForms.any { incoming -> ruleForms.contains(incoming) }
            }
        }
    }

    fun matchesAny(
        rawNumber: String?,
        e164Number: String?,
        nationalNumber: String?,
        rules: List<NumberRule>,
        localCountryCallingCode: String? = null,
    ): Boolean {
        return rules.any {
            matchesRule(rawNumber, e164Number, nationalNumber, it, localCountryCallingCode)
        }
    }
}

object PresetMatcher {
    private val cn95LongRegex = Regex("^(?:\\+?86)?95\\d{4,}$")
    private val cn400800Regex = Regex("^(?:\\+?86)?[48]00\\d{7}$")
    private val cnVirtualCarrierRegex = Regex("^(?:\\+?86)?(?:170|171|165|167|162)\\d{8}$")

    /**
     * Checks enabled offline domestic/international spam presets.
     * Returns the matching [ScreeningReason] constant if blocked, or null if not matched.
     */
    fun matchBlockedReason(
        rawNumber: String?,
        parsedNumber: Phonenumber.PhoneNumber?,
        presets: FlagSet<NumberPreset>,
        countryIso: String?,
        phoneNumberUtil: PhoneNumberUtil,
    ): String? {
        if (presets.value == 0) return null
        val compact = NumberRuleMatcher.normalizePattern(rawNumber.orEmpty())
        val national = parsedNumber?.let { phoneNumberUtil.getNationalSignificantNumber(it) }
        val candidates = listOfNotNull(
            compact.takeIf { it.isNotEmpty() },
            national?.takeIf { it.isNotEmpty() },
        )

        if (presets.has(NumberPreset.BLOCK_95_LONG)) {
            if (candidates.any { cn95LongRegex.matches(it) }) {
                return ScreeningReason.PRESET_95_LONG
            }
        }
        if (presets.has(NumberPreset.BLOCK_400_800)) {
            if (candidates.any { cn400800Regex.matches(it) }) {
                return ScreeningReason.PRESET_400_800
            }
        }
        if (presets.has(NumberPreset.BLOCK_VIRTUAL_CARRIER)) {
            if (candidates.any { cnVirtualCarrierRegex.matches(it) }) {
                return ScreeningReason.PRESET_VIRTUAL_CARRIER
            }
        }
        if (presets.has(NumberPreset.BLOCK_OVERSEAS) && parsedNumber != null && !countryIso.isNullOrBlank()) {
            val localCallingCode = phoneNumberUtil.getCountryCodeForRegion(countryIso.uppercase(Locale.ROOT))
            if (localCallingCode > 0 && parsedNumber.countryCode != localCallingCode) {
                return ScreeningReason.PRESET_OVERSEAS
            }
        }
        return null
    }
}

data class EffectiveScreeningMode(
    val shouldScreen: Boolean,
    val isBlockAllActive: Boolean,
    val fromSchedule: Boolean,
    val fromTemporaryPause: Boolean,
)

object ScheduleEvaluator {
    // Bit 0 = Monday .. Bit 6 = Sunday
    fun dayBitForCalendarDay(calendarDayOfWeek: Int): Int {
        return when (calendarDayOfWeek) {
            Calendar.MONDAY -> 1 shl 0
            Calendar.TUESDAY -> 1 shl 1
            Calendar.WEDNESDAY -> 1 shl 2
            Calendar.THURSDAY -> 1 shl 3
            Calendar.FRIDAY -> 1 shl 4
            Calendar.SATURDAY -> 1 shl 5
            Calendar.SUNDAY -> 1 shl 6
            else -> 0
        }
    }

    fun previousCalendarDay(calendarDayOfWeek: Int): Int {
        return when (calendarDayOfWeek) {
            Calendar.MONDAY -> Calendar.SUNDAY
            Calendar.TUESDAY -> Calendar.MONDAY
            Calendar.WEDNESDAY -> Calendar.TUESDAY
            Calendar.THURSDAY -> Calendar.WEDNESDAY
            Calendar.FRIDAY -> Calendar.THURSDAY
            Calendar.SATURDAY -> Calendar.FRIDAY
            Calendar.SUNDAY -> Calendar.SATURDAY
            else -> Calendar.MONDAY
        }
    }

    /**
     * Checks whether the given (dayOfWeek, minuteOfDay) falls inside [startMinutes, endMinutes).
     * Properly handles overnight windows (e.g. 22:30 -> 07:30) by checking yesterday's day mask
     * for the post-midnight portion.
     */
    fun isWithinWindow(
        calendarDayOfWeek: Int,
        minuteOfDay: Int,
        startMinutes: Int,
        endMinutes: Int,
        daysMask: Int,
    ): Boolean {
        if (daysMask == 0) return false
        val todayBit = dayBitForCalendarDay(calendarDayOfWeek)
        if (startMinutes == endMinutes) {
            // 24-hour window on selected days
            return (daysMask and todayBit) != 0
        }
        return if (startMinutes < endMinutes) {
            (daysMask and todayBit) != 0 && minuteOfDay in startMinutes until endMinutes
        } else {
            val yesterdayBit = dayBitForCalendarDay(previousCalendarDay(calendarDayOfWeek))
            ((daysMask and todayBit) != 0 && minuteOfDay >= startMinutes) ||
                ((daysMask and yesterdayBit) != 0 && minuteOfDay < endMinutes)
        }
    }

    fun evaluateEffectiveMode(
        isEnabled: Boolean,
        isBlockEnabled: Boolean,
        isPauseActive: Boolean,
        scheduleEnabled: Boolean,
        scheduleMode: ScheduleMode,
        startMinutes: Int,
        endMinutes: Int,
        daysMask: Int,
        calendarDayOfWeek: Int,
        minuteOfDay: Int,
    ): EffectiveScreeningMode {
        if (!isEnabled) {
            return EffectiveScreeningMode(
                shouldScreen = false,
                isBlockAllActive = false,
                fromSchedule = false,
                fromTemporaryPause = false,
            )
        }
        if (isPauseActive) {
            return EffectiveScreeningMode(
                shouldScreen = false,
                isBlockAllActive = false,
                fromSchedule = false,
                fromTemporaryPause = true,
            )
        }
        if (!scheduleEnabled) {
            return EffectiveScreeningMode(
                shouldScreen = true,
                isBlockAllActive = isBlockEnabled,
                fromSchedule = false,
                fromTemporaryPause = false,
            )
        }
        val inWindow = isWithinWindow(
            calendarDayOfWeek = calendarDayOfWeek,
            minuteOfDay = minuteOfDay,
            startMinutes = startMinutes,
            endMinutes = endMinutes,
            daysMask = daysMask,
        )
        return when (scheduleMode) {
            ScheduleMode.BLOCK_ALL -> EffectiveScreeningMode(
                shouldScreen = true,
                isBlockAllActive = isBlockEnabled || inWindow,
                fromSchedule = inWindow && !isBlockEnabled,
                fromTemporaryPause = false,
            )
            ScheduleMode.SCREEN_ONLY -> EffectiveScreeningMode(
                shouldScreen = inWindow,
                isBlockAllActive = inWindow && isBlockEnabled,
                fromSchedule = true,
                fromTemporaryPause = false,
            )
            ScheduleMode.PAUSE -> EffectiveScreeningMode(
                shouldScreen = !inWindow,
                isBlockAllActive = !inWindow && isBlockEnabled,
                fromSchedule = inWindow,
                fromTemporaryPause = false,
            )
        }
    }

    fun evaluateNow(prefs: Preferences, nowMillis: Long = System.currentTimeMillis()): EffectiveScreeningMode {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val day = cal.get(Calendar.DAY_OF_WEEK)
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return evaluateEffectiveMode(
            isEnabled = prefs.isEnabled,
            isBlockEnabled = prefs.isBlockEnabled,
            isPauseActive = prefs.isPauseActive(nowMillis),
            scheduleEnabled = prefs.isScheduleEnabled,
            scheduleMode = prefs.scheduleMode,
            startMinutes = prefs.scheduleStartMinutes,
            endMinutes = prefs.scheduleEndMinutes,
            daysMask = prefs.scheduleDaysMask,
            calendarDayOfWeek = day,
            minuteOfDay = minuteOfDay,
        )
    }

    fun formatMinutesOfDay(minutes: Int): String {
        val safe = minutes.coerceIn(0, 23 * 60 + 59)
        return String.format(Locale.US, "%02d:%02d", safe / 60, safe % 60)
    }

    fun computeNextMorning8AmMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMillis + 60_000L) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }
}

object PhoneMatchHelper {
    fun resolveCountryIso(
        networkIso: String?,
        simIso: String?,
        localeCountry: String?,
    ): String? {
        return listOf(networkIso, simIso, localeCountry)
            .firstOrNull { !it.isNullOrBlank() }
            ?.trim()
            ?.uppercase(Locale.ROOT)
    }

    fun buildSmsAddressCandidates(
        phoneNumberUtil: PhoneNumberUtil,
        number: Phonenumber.PhoneNumber,
        rawNumber: String?,
    ): List<String> {
        val candidates = LinkedHashSet<String>()
        val e164 = phoneNumberUtil.format(number, PhoneNumberUtil.PhoneNumberFormat.E164)
        if (e164.isNotBlank()) candidates.add(e164)

        val nsn = phoneNumberUtil.getNationalSignificantNumber(number)
        if (nsn.isNotBlank()) candidates.add(nsn)

        val national = phoneNumberUtil.format(number, PhoneNumberUtil.PhoneNumberFormat.NATIONAL)
        val nationalDigits = national.filter { it.isDigit() }
        if (nationalDigits.isNotBlank()) candidates.add(nationalDigits)

        val trimmedRaw = rawNumber?.trim().orEmpty()
        if (trimmedRaw.isNotEmpty()) {
            candidates.add(trimmedRaw)
            val compactRaw = trimmedRaw.filter { it.isDigit() || it == '+' }
            if (compactRaw.isNotEmpty()) candidates.add(compactRaw)
        }
        return candidates.toList()
    }

    fun buildSafeSqlInClause(
        column: String,
        values: List<String>,
        inlineLiteral: Boolean,
    ): Pair<String, Array<String>?> {
        if (values.isEmpty()) return "1 = 0" to null
        if (inlineLiteral) {
            val escaped = values.joinToString(", ") { value ->
                "'${value.replace("'", "''")}'"
            }
            return "$column IN ($escaped)" to null
        }
        val placeholders = values.joinToString(", ") { "?" }
        return "$column IN ($placeholders)" to values.toTypedArray()
    }
}

object RepeatedRuleValidator {
    const val MIN_COUNT = 2
    const val MAX_COUNT = 99
    const val MIN_MINUTES = 1
    const val MAX_MINUTES = 43_200 // 30 days
    const val MIN_TIMEOUT_SECONDS = 0
    const val MAX_TIMEOUT_SECONDS = 86_400 // 24 hours

    fun isValidCount(value: Int?): Boolean = value != null && value in MIN_COUNT..MAX_COUNT

    fun isValidMinutes(value: Int?): Boolean = value != null && value in MIN_MINUTES..MAX_MINUTES

    fun isValidTimeoutSeconds(value: Int?): Boolean =
        value != null && value in MIN_TIMEOUT_SECONDS..MAX_TIMEOUT_SECONDS

    fun effectiveRequiredPreviousCalls(configuredCount: Int): Int =
        configuredCount.coerceAtLeast(MIN_COUNT) - 1

    fun computeDateLimitMillis(nowMillis: Long, minutes: Int): Long {
        val safeMinutes = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES).toLong()
        return nowMillis - safeMinutes * 60_000L
    }
}

object MessagesTtlParser {
    const val MODIFIER_DAYS = 'd'
    const val MODIFIER_HOURS = 'h'
    const val MODIFIER_MINUTES = 'm'
    const val MAX_TTL_MINUTES = 365 * 24 * 60 // 525,600 minutes (1 year)

    private val pattern = Regex("^[1-9]\\d*[$MODIFIER_DAYS$MODIFIER_HOURS$MODIFIER_MINUTES]$")

    fun parseToMinutes(raw: String): Int? {
        if (!pattern.matches(raw)) return null
        val unit = raw.last()
        val amount = raw.dropLast(1).toLongOrNull() ?: return null
        val multiplier = when (unit) {
            MODIFIER_DAYS -> 24L * 60L
            MODIFIER_HOURS -> 60L
            MODIFIER_MINUTES -> 1L
            else -> return null
        }
        if (amount > MAX_TTL_MINUTES / multiplier) return null
        val total = amount * multiplier
        return if (total in 1L..MAX_TTL_MINUTES.toLong()) total.toInt() else null
    }

    fun formatMinutes(ttlMinutes: Int): String {
        val safe = ttlMinutes.coerceAtLeast(1)
        return when {
            safe % (24 * 60) == 0 -> "${safe / (24 * 60)}$MODIFIER_DAYS"
            safe % 60 == 0 -> "${safe / 60}$MODIFIER_HOURS"
            else -> "$safe$MODIFIER_MINUTES"
        }
    }
}
