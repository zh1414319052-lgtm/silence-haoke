package me.lucky.silence

import com.google.i18n.phonenumbers.PhoneNumberUtil
import me.lucky.silence.screening.MessagesTtlParser
import me.lucky.silence.screening.NumberRuleMatcher
import me.lucky.silence.screening.PhoneMatchHelper
import me.lucky.silence.screening.PresetMatcher
import me.lucky.silence.screening.RegexMatcher
import me.lucky.silence.screening.RegexTestOutcome
import me.lucky.silence.screening.RepeatedRuleValidator
import me.lucky.silence.screening.ScheduleEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ScreeningLogicTest {
    @Test
    fun regexMatcher_emptyPatternsNeverMatchEmptyAnonymousNumber() {
        assertFalse(RegexMatcher.matchesAny("", ""))
        assertFalse(RegexMatcher.matchesAny("", "  ;  ; "))
        assertFalse(RegexMatcher.matchesAny("", "^138.*;"))
        assertTrue(RegexMatcher.matchesAny("+8613800138000", "^\\+86138.*;"))
        assertEquals(RegexTestOutcome.ALLOW, RegexMatcher.evaluateTestNumber("+8613800138000", "^\\+86138.*", ".*"))
        assertEquals(RegexTestOutcome.BLOCK, RegexMatcher.evaluateTestNumber("4001234567", "^138.*", "^400.*"))
        assertEquals(RegexTestOutcome.NO_MATCH, RegexMatcher.evaluateTestNumber("13900001111", "^138.*", "^400.*"))
        assertEquals(RegexTestOutcome.INVALID_ALLOW, RegexMatcher.evaluateTestNumber("138", "[unclosed", ""))
    }

    @Test
    fun numberRuleMatcher_matchesExactAndPrefixAcrossE164AndLocalFormats() {
        val exactRule = NumberRule(
            pattern = "13800138000",
            ruleType = NumberRuleType.ALLOW,
            matchMode = NumberMatchMode.EXACT,
        )
        assertTrue(
            NumberRuleMatcher.matchesRule(
                rawNumber = "+8613800138000",
                e164Number = "+8613800138000",
                nationalNumber = "13800138000",
                rule = exactRule,
                localCountryCallingCode = "86",
            )
        )
        val prefixRule = NumberRule(
            pattern = "952",
            ruleType = NumberRuleType.BLOCK,
            matchMode = NumberMatchMode.PREFIX,
        )
        assertTrue(
            NumberRuleMatcher.matchesRule(
                rawNumber = "+8695212345",
                e164Number = null,
                nationalNumber = null,
                rule = prefixRule,
                localCountryCallingCode = "86",
            )
        )
        assertFalse(
            NumberRuleMatcher.matchesRule(
                rawNumber = "95588",
                e164Number = null,
                nationalNumber = null,
                rule = prefixRule,
                localCountryCallingCode = "86",
            )
        )
    }

    @Test
    fun presetMatcher_blocksDomesticSpamPresetsWhilePreserving5Digit95Hotlines() {
        val util = PhoneNumberUtil.getInstance()
        val allPresets = FlagSet.from<NumberPreset>(
            NumberPreset.BLOCK_95_LONG.value or
                NumberPreset.BLOCK_400_800.value or
                NumberPreset.BLOCK_VIRTUAL_CARRIER.value or
                NumberPreset.BLOCK_OVERSEAS.value
        )
        assertEquals(
            ScreeningReason.PRESET_95_LONG,
            PresetMatcher.matchBlockedReason("95212345", null, allPresets, "CN", util),
        )
        assertNull(
            PresetMatcher.matchBlockedReason("95588", null, allPresets, "CN", util),
        )
        assertEquals(
            ScreeningReason.PRESET_400_800,
            PresetMatcher.matchBlockedReason("4001234567", null, allPresets, "CN", util),
        )
        assertEquals(
            ScreeningReason.PRESET_VIRTUAL_CARRIER,
            PresetMatcher.matchBlockedReason("+8617012345678", util.parse("+8617012345678", "CN"), allPresets, "CN", util),
        )
        assertEquals(
            ScreeningReason.PRESET_OVERSEAS,
            PresetMatcher.matchBlockedReason("+14155550199", util.parse("+14155550199", "CN"), allPresets, "CN", util),
        )
        assertNull(
            PresetMatcher.matchBlockedReason("+8613800138000", util.parse("+8613800138000", "CN"), allPresets, "CN", util),
        )
    }

    @Test
    fun scheduleEvaluator_handlesOvernightWindowsModesAndTemporaryPause() {
        val mondayMask = ScheduleEvaluator.dayBitForCalendarDay(Calendar.MONDAY)
        // Overnight 22:30 -> 07:30 on Monday should match Monday 23:00 AND Tuesday 06:00, not Tuesday 23:00
        assertTrue(ScheduleEvaluator.isWithinWindow(Calendar.MONDAY, 23 * 60, 22 * 60 + 30, 7 * 60 + 30, mondayMask))
        assertTrue(ScheduleEvaluator.isWithinWindow(Calendar.TUESDAY, 6 * 60, 22 * 60 + 30, 7 * 60 + 30, mondayMask))
        assertFalse(ScheduleEvaluator.isWithinWindow(Calendar.TUESDAY, 23 * 60, 22 * 60 + 30, 7 * 60 + 30, mondayMask))

        val blockAll = ScheduleEvaluator.evaluateEffectiveMode(
            isEnabled = true,
            isBlockEnabled = false,
            isPauseActive = false,
            scheduleEnabled = true,
            scheduleMode = ScheduleMode.BLOCK_ALL,
            startMinutes = 22 * 60 + 30,
            endMinutes = 7 * 60 + 30,
            daysMask = mondayMask,
            calendarDayOfWeek = Calendar.MONDAY,
            minuteOfDay = 23 * 60,
        )
        assertTrue(blockAll.shouldScreen)
        assertTrue(blockAll.isBlockAllActive)
        assertTrue(blockAll.fromSchedule)

        val tempPaused = ScheduleEvaluator.evaluateEffectiveMode(
            isEnabled = true,
            isBlockEnabled = true,
            isPauseActive = true,
            scheduleEnabled = true,
            scheduleMode = ScheduleMode.BLOCK_ALL,
            startMinutes = 22 * 60 + 30,
            endMinutes = 7 * 60 + 30,
            daysMask = Preferences.ALL_WEEKDAYS_MASK,
            calendarDayOfWeek = Calendar.MONDAY,
            minuteOfDay = 23 * 60,
        )
        assertFalse(tempPaused.shouldScreen)
        assertTrue(tempPaused.fromTemporaryPause)
    }

    @Test
    fun repeatedRuleValidator_preventsIntOverflowAndInvalidCount() {
        val now = 1_700_000_000_000L
        val limit30Days = RepeatedRuleValidator.computeDateLimitMillis(now, 43_200)
        assertEquals(now - 43_200L * 60_000L, limit30Days)
        assertTrue(limit30Days < now)
        assertFalse(RepeatedRuleValidator.isValidCount(0))
        assertFalse(RepeatedRuleValidator.isValidCount(1))
        assertTrue(RepeatedRuleValidator.isValidCount(2))
        assertEquals(1, RepeatedRuleValidator.effectiveRequiredPreviousCalls(0))
        assertEquals(1, RepeatedRuleValidator.effectiveRequiredPreviousCalls(1))
        assertEquals(2, RepeatedRuleValidator.effectiveRequiredPreviousCalls(3))
    }

    @Test
    fun messagesTtlParser_handlesLargeNumbersWithoutCrashOrOverflow() {
        assertEquals(7 * 24 * 60, MessagesTtlParser.parseToMinutes("7d"))
        assertEquals(48 * 60, MessagesTtlParser.parseToMinutes("48h"))
        assertEquals(120, MessagesTtlParser.parseToMinutes("120m"))
        assertNull(MessagesTtlParser.parseToMinutes("999999999999d"))
        assertNull(MessagesTtlParser.parseToMinutes("366d"))
        assertNull(MessagesTtlParser.parseToMinutes("0m"))
        assertEquals("2d", MessagesTtlParser.formatMinutes(2 * 24 * 60))
    }

    @Test
    fun phoneMatchHelper_resolvesCountryFallbackAndSmsCandidates() {
        assertEquals("CN", PhoneMatchHelper.resolveCountryIso("", "cn", "US"))
        assertEquals("US", PhoneMatchHelper.resolveCountryIso(null, "  ", "us"))
        val util = PhoneNumberUtil.getInstance()
        val parsed = util.parse("+8613800138000", "CN")
        val candidates = PhoneMatchHelper.buildSmsAddressCandidates(util, parsed, "13800138000")
        assertTrue(candidates.contains("+8613800138000"))
        assertTrue(candidates.contains("13800138000"))

        val (inlineSql, inlineArgs) = PhoneMatchHelper.buildSafeSqlInClause("address", listOf("+8613800138000", "13800138000"), true)
        assertEquals("address IN ('+8613800138000', '13800138000')", inlineSql)
        assertNull(inlineArgs)

        val (paramSql, paramArgs) = PhoneMatchHelper.buildSafeSqlInClause("address", listOf("+8613800138000", "13800138000"), false)
        assertEquals("address IN (?, ?)", paramSql)
        assertEquals(2, paramArgs?.size)
    }
}
