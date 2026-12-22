package me.lucky.silence

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import java.util.Locale

object AppLocaleManager {
    const val TAG_ZH_CN = "zh-CN"
    const val TAG_EN = "en"

    /**
     * Resolves app UI language strictly from the FIRST language tag in the system locale priority list.
     * Any Chinese variant (`zh`, `zh-CN`, `zh-SG`, `zh-TW`, `zh-HK`, `zh-Hans`, `zh-Hant`, etc.) -> Simplified Chinese.
     * English (`en*`) or any non-Chinese / missing primary language -> English.
     * Secondary languages in the priority list NEVER influence the result.
     */
    fun resolveTargetTag(primaryLanguageTag: String?): String {
        val raw = primaryLanguageTag?.trim().orEmpty()
        if (raw.isEmpty()) return TAG_EN
        val normalized = raw.replace('_', '-').lowercase(Locale.ROOT)
        val primarySubtag = normalized.substringBefore('-')
        return if (primarySubtag == "zh") TAG_ZH_CN else TAG_EN
    }

    fun resolveLocaleFromTags(priorityTags: List<String>): Locale {
        val targetTag = resolveTargetTag(priorityTags.firstOrNull())
        return if (targetTag == TAG_ZH_CN) Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH
    }

    fun resolveLocaleFromList(locales: List<Locale>): Locale {
        val first = locales.firstOrNull() ?: return Locale.ENGLISH
        return if (resolveTargetTag(first.toLanguageTag()) == TAG_ZH_CN) {
            Locale.SIMPLIFIED_CHINESE
        } else {
            Locale.ENGLISH
        }
    }

    fun resolveSystemLocale(fallbackContext: Context? = null): Locale {
        val systemLocales = try {
            Resources.getSystem().configuration.locales
        } catch (_: Throwable) {
            null
        }
        if (systemLocales != null && !systemLocales.isEmpty) {
            return resolveLocaleFromList(listOf(systemLocales[0]))
        }
        val fallbackLocales = fallbackContext?.resources?.configuration?.locales
        if (fallbackLocales != null && !fallbackLocales.isEmpty) {
            return resolveLocaleFromList(listOf(fallbackLocales[0]))
        }
        return Locale.ENGLISH
    }

    fun currentSystemTargetTag(fallbackContext: Context? = null): String {
        val locale = resolveSystemLocale(fallbackContext)
        return if (locale.language.equals("zh", ignoreCase = true)) TAG_ZH_CN else TAG_EN
    }

    fun isChineseActive(context: Context? = null): Boolean =
        currentSystemTargetTag(context) == TAG_ZH_CN

    /**
     * Applies ONLY locale & layout direction override onto a fresh Configuration so uiMode (Day/Night),
     * fontScale, and display density inherit dynamically from the host context.
     */
    fun wrapContext(base: Context): Context {
        val targetLocale = resolveSystemLocale(base)
        val overrideConfig = Configuration()
        overrideConfig.setLocales(LocaleList(targetLocale))
        overrideConfig.setLayoutDirection(targetLocale)
        return base.createConfigurationContext(overrideConfig)
    }
}
