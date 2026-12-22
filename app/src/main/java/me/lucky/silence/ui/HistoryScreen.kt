package me.lucky.silence.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.lucky.silence.AllowNumber
import me.lucky.silence.AppDatabase
import me.lucky.silence.NumberMatchMode
import me.lucky.silence.NumberRule
import me.lucky.silence.NumberRuleType
import me.lucky.silence.Preferences
import me.lucky.silence.R
import me.lucky.silence.ScreeningAction
import me.lucky.silence.ScreeningLog
import me.lucky.silence.ScreeningReason
import me.lucky.silence.screening.NumberRuleMatcher
import me.lucky.silence.text.CleanupWorker
import me.lucky.silence.ui.common.Screen
import me.lucky.silence.ui.theme.PrecisionActionButton
import me.lucky.silence.ui.theme.PrecisionBadge
import me.lucky.silence.ui.theme.PrecisionBadgeStyle
import me.lucky.silence.ui.theme.PrecisionButtonStyle
import me.lucky.silence.ui.theme.PrecisionCard
import me.lucky.silence.ui.theme.PrecisionCompactChip
import me.lucky.silence.ui.theme.PrecisionDialog
import me.lucky.silence.ui.theme.PrecisionHardwareSwitch
import me.lucky.silence.ui.theme.SilenceThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(ctx: Context, prefs: Preferences, onBackPressed: () -> Boolean) {
    val colors = SilenceThemeTokens.colors
    val scope = rememberCoroutineScope()
    val database = remember(ctx) { AppDatabase.getInstance(ctx) }
    val logDao = remember(database) { database.screeningLogDao() }
    val ruleDao = remember(database) { database.numberRuleDao() }
    val allowDao = remember(database) { database.allowNumberDao() }

    var logs by remember { mutableStateOf<List<ScreeningLog>>(emptyList()) }
    var logAllowed by remember { mutableStateOf(prefs.isLogAllowedCalls) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val clearedToast = stringResource(R.string.history_cleared)
    val tempAllowedToast = stringResource(R.string.history_temp_allowed_toast)
    val whitelistedToast = stringResource(R.string.history_whitelisted_toast)
    val blacklistedToast = stringResource(R.string.history_blacklisted_toast)
    val dialFailedToast = stringResource(R.string.history_dial_failed)

    fun reloadLogs() {
        scope.launch {
            logs = withContext(Dispatchers.IO) { logDao.selectRecent() }
        }
    }

    LaunchedEffect(Unit) {
        reloadLogs()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reloadLogs()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val dateFormatter = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    Screen(
        title = R.string.history_main,
        onBackPressed = onBackPressed,
        scrollable = false,
        actions = {
            if (logs.isNotEmpty()) {
                PrecisionCompactChip(
                    text = stringResource(R.string.history_clear),
                    onClick = { showClearConfirm = true },
                    danger = true,
                )
            }
        },
    ) {
        PrecisionCard(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            onClick = {
                val next = !logAllowed
                logAllowed = next
                prefs.isLogAllowedCalls = next
            },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(R.string.history_log_allowed),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = stringResource(R.string.history_log_allowed_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                PrecisionHardwareSwitch(
                    checked = logAllowed,
                    onCheckedChange = {
                        logAllowed = it
                        prefs.isLogAllowedCalls = it
                    },
                )
            }
        }

        if (logs.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            ) {
                PrecisionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.history_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items = logs, key = { it.uid }) { entry ->
                    HistoryLogCard(
                        entry = entry,
                        formattedTime = dateFormatter.format(Date(entry.timestamp)),
                        onDial = {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${entry.phoneNumber}"))
                            try {
                                ctx.startActivity(intent)
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(ctx, dialFailedToast, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onTempAllow2h = {
                            val normalized = NumberRuleMatcher.normalizePattern(entry.phoneNumber)
                            if (normalized.isNotEmpty()) {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        allowDao.upsert(AllowNumber.fromRaw(normalized, 120))
                                        CleanupWorker.schedule(ctx.applicationContext, 120)
                                    }
                                    Toast.makeText(ctx, tempAllowedToast, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onAddWhitelist = {
                            val normalized = NumberRuleMatcher.normalizePattern(entry.phoneNumber)
                            if (normalized.isNotEmpty()) {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        ruleDao.deleteByPatternAndType(normalized, NumberRuleType.BLOCK)
                                        ruleDao.upsert(
                                            NumberRule(
                                                pattern = normalized,
                                                ruleType = NumberRuleType.ALLOW,
                                                matchMode = NumberMatchMode.EXACT,
                                                label = entry.contactName.orEmpty(),
                                                createdAt = System.currentTimeMillis(),
                                            )
                                        )
                                    }
                                    Toast.makeText(ctx, whitelistedToast, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onAddBlacklist = {
                            val normalized = NumberRuleMatcher.normalizePattern(entry.phoneNumber)
                            if (normalized.isNotEmpty()) {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        ruleDao.deleteByPatternAndType(normalized, NumberRuleType.ALLOW)
                                        ruleDao.upsert(
                                            NumberRule(
                                                pattern = normalized,
                                                ruleType = NumberRuleType.BLOCK,
                                                matchMode = NumberMatchMode.EXACT,
                                                label = entry.contactName.orEmpty(),
                                                createdAt = System.currentTimeMillis(),
                                            )
                                        )
                                    }
                                    Toast.makeText(ctx, blacklistedToast, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        PrecisionDialog(
            title = stringResource(R.string.history_clear_confirm_title),
            onDismissRequest = { showClearConfirm = false },
            content = {
                Text(
                    text = stringResource(R.string.history_clear_confirm_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            },
            actions = {
                PrecisionActionButton(
                    text = stringResource(R.string.cancel),
                    onClick = { showClearConfirm = false },
                    style = PrecisionButtonStyle.OUTLINED_NEUTRAL,
                    minHeight = 38.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                PrecisionActionButton(
                    text = stringResource(R.string.confirm),
                    onClick = {
                        showClearConfirm = false
                        scope.launch {
                            withContext(Dispatchers.IO) { logDao.deleteAll() }
                            logs = emptyList()
                            Toast.makeText(ctx, clearedToast, Toast.LENGTH_SHORT).show()
                        }
                    },
                    style = PrecisionButtonStyle.OUTLINED_DANGER,
                    minHeight = 38.dp,
                )
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryLogCard(
    entry: ScreeningLog,
    formattedTime: String,
    onDial: () -> Unit,
    onTempAllow2h: () -> Unit,
    onAddWhitelist: () -> Unit,
    onAddBlacklist: () -> Unit,
) {
    val colors = SilenceThemeTokens.colors
    val (actionRes, badgeStyle) = when (entry.action) {
        ScreeningAction.ALLOWED -> R.string.history_action_allowed to PrecisionBadgeStyle.SUCCESS_OUTLINED
        ScreeningAction.SILENCED -> R.string.history_action_silenced to PrecisionBadgeStyle.ORANGE_OUTLINED
        else -> R.string.history_action_blocked to PrecisionBadgeStyle.DANGER_OUTLINED
    }

    val displayTitle = when {
        !entry.contactName.isNullOrBlank() -> entry.contactName
        entry.phoneNumber.isNotBlank() -> entry.phoneNumber
        else -> stringResource(R.string.history_unknown_caller)
    }

    PrecisionCard {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = if (entry.contactName.isNullOrBlank()) FontFamily.Monospace else FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = colors.textPrimary,
                    )
                    if (!entry.contactName.isNullOrBlank() && entry.phoneNumber.isNotBlank()) {
                        Text(
                            text = entry.phoneNumber,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = colors.textSecondary,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (entry.simSlot == 1 || entry.simSlot == 2) {
                        PrecisionBadge(
                            text = stringResource(if (entry.simSlot == 1) R.string.sim_1 else R.string.sim_2),
                            style = PrecisionBadgeStyle.NEUTRAL_OUTLINED,
                        )
                    }
                    PrecisionBadge(
                        text = stringResource(actionRes),
                        style = badgeStyle,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "$formattedTime · ${stringResource(reasonStringRes(entry.reasonCode))}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )

            if (entry.phoneNumber.isNotBlank()) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = colors.borderHairline,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PrecisionCompactChip(text = stringResource(R.string.history_btn_dial), onClick = onDial)
                    PrecisionCompactChip(text = stringResource(R.string.history_btn_temp_allow), onClick = onTempAllow2h)
                    PrecisionCompactChip(text = stringResource(R.string.history_btn_whitelist), onClick = onAddWhitelist)
                    PrecisionCompactChip(text = stringResource(R.string.history_btn_blacklist), onClick = onAddBlacklist, danger = true)
                }
            }
        }
    }
}

private fun reasonStringRes(reasonCode: String): Int = when (reasonCode) {
    ScreeningReason.BLOCK_MODE -> R.string.reason_block_mode
    ScreeningReason.SCHEDULE_BLOCK_ALL -> R.string.reason_schedule_block_all
    ScreeningReason.BLOCK_MODE_STARRED -> R.string.reason_block_mode_starred
    ScreeningReason.BLOCK_MODE_WHITELIST -> R.string.reason_block_mode_whitelist
    ScreeningReason.SIM_BLOCK -> R.string.reason_sim_block
    ScreeningReason.SIM_ALLOW -> R.string.reason_sim_allow
    ScreeningReason.ALLOWLIST -> R.string.reason_allowlist
    ScreeningReason.BLACKLIST -> R.string.reason_blacklist
    ScreeningReason.REGEX_ALLOW -> R.string.reason_regex_allow
    ScreeningReason.REGEX_BLOCK -> R.string.reason_regex_block
    ScreeningReason.PRESET_95_LONG -> R.string.reason_preset_95_long
    ScreeningReason.PRESET_400_800 -> R.string.reason_preset_400_800
    ScreeningReason.PRESET_VIRTUAL_CARRIER -> R.string.reason_preset_virtual_carrier
    ScreeningReason.PRESET_OVERSEAS -> R.string.reason_preset_overseas
    ScreeningReason.EXTRA -> R.string.reason_extra
    ScreeningReason.CONTACTS -> R.string.reason_contacts
    ScreeningReason.CONTACTED -> R.string.reason_contacted
    ScreeningReason.GROUPS -> R.string.reason_groups
    ScreeningReason.REPEATED -> R.string.reason_repeated
    ScreeningReason.MESSAGES -> R.string.reason_messages
    else -> R.string.reason_unknown_default
}
