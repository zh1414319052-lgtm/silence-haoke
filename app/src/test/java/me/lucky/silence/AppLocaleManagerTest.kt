package me.lucky.silence

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AppLocaleManagerTest {
    @Test
    fun resolveTargetTag_chineseVariantsAlwaysMapToSimplifiedChinese() {
        val chineseTags = listOf(
            "zh",
            "zh-CN",
            "zh_CN",
            "zh-SG",
            "zh-Hans",
            "zh-Hans-CN",
            "zh-Hant",
            "zh-Hant-TW",
            "zh-TW",
            "zh-HK",
            "zh-MO",
            "ZH-tw",
        )
        for (tag in chineseTags) {
            assertEquals("Expected zh-CN for $tag", AppLocaleManager.TAG_ZH_CN, AppLocaleManager.resolveTargetTag(tag))
        }
    }

    @Test
    fun resolveTargetTag_englishAndOtherLanguagesFallbackToEnglish() {
        val nonChineseTags = listOf(
            "en",
            "en-US",
            "en-GB",
            "ja-JP",
            "ko-KR",
            "fr-FR",
            "de-DE",
            "",
            "   ",
            null,
        )
        for (tag in nonChineseTags) {
            assertEquals("Expected en for $tag", AppLocaleManager.TAG_EN, AppLocaleManager.resolveTargetTag(tag))
        }
    }

    @Test
    fun resolveLocaleFromTags_onlyInspectsPrimaryLanguageAndIgnoresSecondaryChinese() {
        assertEquals(
            Locale.ENGLISH,
            AppLocaleManager.resolveLocaleFromTags(listOf("en-US", "zh-CN")),
        )
        assertEquals(
            Locale.ENGLISH,
            AppLocaleManager.resolveLocaleFromTags(listOf("ja-JP", "zh-TW")),
        )
        assertEquals(
            Locale.SIMPLIFIED_CHINESE,
            AppLocaleManager.resolveLocaleFromTags(listOf("zh-TW", "en-US")),
        )
        assertEquals(
            Locale.ENGLISH,
            AppLocaleManager.resolveLocaleFromTags(emptyList()),
        )
    }
}
