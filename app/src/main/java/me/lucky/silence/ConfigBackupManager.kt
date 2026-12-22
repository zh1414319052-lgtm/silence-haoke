package me.lucky.silence

import android.content.Context
import me.lucky.silence.screening.MessagesTtlParser
import me.lucky.silence.screening.NumberRuleMatcher
import me.lucky.silence.screening.RegexMatcher
import me.lucky.silence.screening.RepeatedRuleValidator
import org.json.JSONArray
import org.json.JSONObject

data class BackupImportResult(
    val rulesImported: Int,
)

object ConfigBackupManager {
    private const val SCHEMA_VERSION = 1
    private const val MAX_JSON_BYTES = 1_048_576 // 1 MB safety limit
    private const val MAX_RULES = 2_000

    fun exportToJson(ctx: Context, prefs: Preferences): String {
        val rules = AppDatabase.getInstance(ctx).numberRuleDao().selectAll()
        return buildJson(prefs, rules)
    }

    fun buildJson(prefs: Preferences, rules: List<NumberRule>): String {
        val root = JSONObject()
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("app", "Silence")
        root.put("exportedAtMillis", System.currentTimeMillis())

        val settings = JSONObject().apply {
            put("contacted", prefs.contacted.value)
            put("groups", prefs.groups.value)
            put("extra", prefs.extra.value)
            put("repeatedEnabled", prefs.isRepeatedEnabled)
            put("repeatedCount", prefs.repeatedCount)
            put("repeatedMinutes", prefs.repeatedMinutes)
            put("repeatedBurstTimeout", prefs.repeatedBurstTimeout)
            put("messages", prefs.messages.value)
            put("messagesTtl", prefs.messagesTtl)
            put("responseOptions", prefs.responseOptions.value)
            put("simAllow", prefs.simAllow.value)
            put("simBlock", prefs.simBlock.value)
            put("regexEnabled", prefs.isRegexEnabled)
            put("regexPatternAllow", prefs.regexPatternAllow.orEmpty())
            put("regexPatternBlock", prefs.regexPatternBlock.orEmpty())
            put("numberPresets", prefs.numberPresets.value)
            put("blockAllowStarredContacts", prefs.isBlockAllowStarredContacts)
            put("blockAllowWhitelist", prefs.isBlockAllowWhitelist)
            put("scheduleEnabled", prefs.isScheduleEnabled)
            put("scheduleStartMinutes", prefs.scheduleStartMinutes)
            put("scheduleEndMinutes", prefs.scheduleEndMinutes)
            put("scheduleDaysMask", prefs.scheduleDaysMask)
            put("scheduleMode", prefs.scheduleMode.name)
            put("logAllowedCalls", prefs.isLogAllowedCalls)
        }
        root.put("settings", settings)

        val rulesArr = JSONArray()
        for (rule in rules) {
            rulesArr.put(
                JSONObject().apply {
                    put("pattern", rule.pattern)
                    put("ruleType", rule.ruleType)
                    put("matchMode", rule.matchMode)
                    put("label", rule.label)
                }
            )
        }
        root.put("numberRules", rulesArr)
        return root.toString(2)
    }

    fun parseRulesFromJson(jsonText: String): Pair<JSONObject, List<NumberRule>> {
        if (jsonText.toByteArray(Charsets.UTF_8).size > MAX_JSON_BYTES) {
            throw IllegalArgumentException("Backup file too large")
        }
        val root = JSONObject(jsonText)
        val version = root.optInt("schemaVersion", -1)
        if (version != SCHEMA_VERSION) {
            throw IllegalArgumentException("Unsupported schemaVersion: $version")
        }
        val settings = root.optJSONObject("settings")
            ?: throw IllegalArgumentException("Missing settings object")
        val rulesArr = root.optJSONArray("numberRules") ?: JSONArray()
        val parsedRules = ArrayList<NumberRule>()
        val count = minOf(rulesArr.length(), MAX_RULES)
        val now = System.currentTimeMillis()
        for (i in 0 until count) {
            val obj = rulesArr.optJSONObject(i) ?: continue
            val pattern = NumberRuleMatcher.normalizePattern(obj.optString("pattern", ""))
            if (pattern.isEmpty()) continue
            val ruleType = when (obj.optString("ruleType", "").uppercase()) {
                NumberRuleType.ALLOW -> NumberRuleType.ALLOW
                NumberRuleType.BLOCK -> NumberRuleType.BLOCK
                else -> continue
            }
            val matchMode = when (obj.optString("matchMode", "").uppercase()) {
                NumberMatchMode.PREFIX -> NumberMatchMode.PREFIX
                else -> NumberMatchMode.EXACT
            }
            val label = obj.optString("label", "").trim().take(64)
            parsedRules.add(
                NumberRule(
                    pattern = pattern,
                    ruleType = ruleType,
                    matchMode = matchMode,
                    label = label,
                    createdAt = now - i,
                )
            )
        }
        return settings to parsedRules
    }

    fun importFromJson(ctx: Context, prefs: Preferences, jsonText: String): BackupImportResult {
        val (settings, parsedRules) = parseRulesFromJson(jsonText)

        if (settings.has("contacted")) prefs.contacted = FlagSet.from(settings.optInt("contacted"))
        if (settings.has("groups")) prefs.groups = FlagSet.from(settings.optInt("groups"))
        if (settings.has("extra")) prefs.extra = FlagSet.from(settings.optInt("extra"))
        if (settings.has("repeatedEnabled")) prefs.isRepeatedEnabled = settings.optBoolean("repeatedEnabled")
        if (settings.has("repeatedCount")) {
            val c = settings.optInt("repeatedCount", Preferences.DEFAULT_REPEATED_COUNT)
            if (RepeatedRuleValidator.isValidCount(c)) prefs.repeatedCount = c
        }
        if (settings.has("repeatedMinutes")) {
            val m = settings.optInt("repeatedMinutes", Preferences.DEFAULT_REPEATED_MINUTES)
            if (RepeatedRuleValidator.isValidMinutes(m)) prefs.repeatedMinutes = m
        }
        if (settings.has("repeatedBurstTimeout")) {
            val t = settings.optInt("repeatedBurstTimeout", 0)
            if (RepeatedRuleValidator.isValidTimeoutSeconds(t)) prefs.repeatedBurstTimeout = t
        }
        if (settings.has("messages")) prefs.messages = FlagSet.from(settings.optInt("messages"))
        if (settings.has("messagesTtl")) {
            val ttl = settings.optInt("messagesTtl", Preferences.DEFAULT_MESSAGES_TTL)
            if (ttl in 1..MessagesTtlParser.MAX_TTL_MINUTES) prefs.messagesTtl = ttl
        }
        if (settings.has("responseOptions")) {
            prefs.responseOptions = FlagSet.from(settings.optInt("responseOptions"))
        }
        if (settings.has("simAllow")) prefs.simAllow = FlagSet.from(settings.optInt("simAllow"))
        if (settings.has("simBlock")) prefs.simBlock = FlagSet.from(settings.optInt("simBlock"))
        if (settings.has("regexEnabled")) prefs.isRegexEnabled = settings.optBoolean("regexEnabled")
        if (settings.has("regexPatternAllow")) {
            val allow = settings.optString("regexPatternAllow", "")
            if (RegexMatcher.isValidPatternList(allow)) prefs.regexPatternAllow = allow
        }
        if (settings.has("regexPatternBlock")) {
            val block = settings.optString("regexPatternBlock", "")
            if (RegexMatcher.isValidPatternList(block)) prefs.regexPatternBlock = block
        }
        if (settings.has("numberPresets")) {
            prefs.numberPresets = FlagSet.from(settings.optInt("numberPresets"))
        }
        if (settings.has("blockAllowStarredContacts")) {
            prefs.isBlockAllowStarredContacts = settings.optBoolean("blockAllowStarredContacts")
        }
        if (settings.has("blockAllowWhitelist")) {
            prefs.isBlockAllowWhitelist = settings.optBoolean("blockAllowWhitelist")
        }
        if (settings.has("scheduleEnabled")) {
            prefs.isScheduleEnabled = settings.optBoolean("scheduleEnabled")
        }
        if (settings.has("scheduleStartMinutes")) {
            prefs.scheduleStartMinutes = settings.optInt(
                "scheduleStartMinutes",
                Preferences.DEFAULT_SCHEDULE_START_MINUTES,
            )
        }
        if (settings.has("scheduleEndMinutes")) {
            prefs.scheduleEndMinutes = settings.optInt(
                "scheduleEndMinutes",
                Preferences.DEFAULT_SCHEDULE_END_MINUTES,
            )
        }
        if (settings.has("scheduleDaysMask")) {
            prefs.scheduleDaysMask = settings.optInt(
                "scheduleDaysMask",
                Preferences.ALL_WEEKDAYS_MASK,
            )
        }
        if (settings.has("scheduleMode")) {
            prefs.scheduleMode = ScheduleMode.fromStorage(settings.optString("scheduleMode"))
        }
        if (settings.has("logAllowedCalls")) {
            prefs.isLogAllowedCalls = settings.optBoolean("logAllowedCalls")
        }

        val ruleDao = AppDatabase.getInstance(ctx).numberRuleDao()
        ruleDao.deleteAll()
        for (rule in parsedRules) {
            ruleDao.upsert(rule)
        }
        Utils.updateMessagesEnabled(ctx)
        return BackupImportResult(rulesImported = parsedRules.size)
    }
}
