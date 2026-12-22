package me.lucky.silence.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.lucky.silence.AllowNumber
import me.lucky.silence.AppDatabase
import me.lucky.silence.Message
import me.lucky.silence.NumberMatchMode
import me.lucky.silence.NumberRule
import me.lucky.silence.NumberRuleType
import me.lucky.silence.Preferences
import me.lucky.silence.R
import me.lucky.silence.Utils
import me.lucky.silence.screening.MessagesTtlParser
import me.lucky.silence.screening.NumberRuleMatcher
import me.lucky.silence.ui.common.Preference
import me.lucky.silence.ui.common.PreferenceList
import me.lucky.silence.ui.common.Screen
import me.lucky.silence.ui.theme.PrecisionActionButton
import me.lucky.silence.ui.theme.PrecisionButtonStyle
import me.lucky.silence.ui.theme.PrecisionCard
import me.lucky.silence.ui.theme.PrecisionCompactChip
import me.lucky.silence.ui.theme.PrecisionStatusLed
import me.lucky.silence.ui.theme.PrecisionTextField
import me.lucky.silence.ui.theme.SilenceTheme
import me.lucky.silence.ui.theme.SilenceThemeTokens

@Composable
fun MessagesScreen(ctx: Context, prefs: Preferences, onBackPressed: () -> Boolean) {
    val colors = SilenceThemeTokens.colors
    val scope = rememberCoroutineScope()
    val database = remember(ctx) { AppDatabase.getInstance(ctx) }
    val allowDao = remember(database) { database.allowNumberDao() }
    val ruleDao = remember(database) { database.numberRuleDao() }

    val errorHint = stringResource(R.string.messages_ttl_error)
    val description = stringResource(R.string.messages_ttl_helper_text)
    val settingsOpenFailed = stringResource(R.string.settings_open_failed)
    val movedToast = stringResource(R.string.messages_active_moved_toast)
    val removedToast = stringResource(R.string.messages_active_removed_toast)
    val clearedToast = stringResource(R.string.messages_active_cleared_toast)

    var timeText by rememberSaveable {
        mutableStateOf(MessagesTtlParser.formatMinutes(prefs.messagesTtl))
    }
    var error by remember(timeText) {
        mutableStateOf(MessagesTtlParser.parseToMinutes(timeText) == null)
    }
    var hasNotificationAccess by remember {
        mutableStateOf(Utils.hasNotificationListenerAccess(ctx))
    }
    var activeNumbers by remember { mutableStateOf<List<AllowNumber>>(emptyList()) }

    fun reloadActiveNumbers() {
        scope.launch {
            activeNumbers = withContext(Dispatchers.IO) {
                allowDao.deleteExpired()
                allowDao.selectActive()
            }
        }
    }

    LaunchedEffect(Unit) {
        reloadActiveNumbers()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationAccess = Utils.hasNotificationListenerAccess(ctx)
                reloadActiveNumbers()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val registerForSmsPermissions =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun requestSmsPermissions() =
        registerForSmsPermissions.launch(Manifest.permission.RECEIVE_SMS)

    val preferenceList = listOf(
        Preference(
            getValue = { prefs.messages.has(Message.SMS) },
            setValue = { isChecked ->
                prefs.setMessages(Message.SMS, isChecked)
                if (isChecked) requestSmsPermissions()
                Utils.updateMessagesEnabled(ctx)
            },
            name = R.string.messages_sms,
            description = R.string.messages_sms_description,
        ),
        Preference(
            getValue = { prefs.messages.has(Message.NOTIFICATION) },
            setValue = { isChecked ->
                prefs.setMessages(Message.NOTIFICATION, isChecked)
                Utils.updateMessagesEnabled(ctx)
            },
            name = R.string.messages_notification,
            description = R.string.messages_notification_description,
        ),
    )

    Screen(title = R.string.messages_main, onBackPressed = onBackPressed) {
        Spacer(modifier = Modifier.height(4.dp))
        PreferenceList(preferenceList)

        PrecisionCard(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PrecisionTextField(
                    label = stringResource(R.string.messages_ttl_hint),
                    supportingText = if (error) errorHint else description,
                    singleLine = true,
                    value = timeText,
                    isError = error,
                    onValueChange = { newValue ->
                        val cleaned = newValue.trim()
                        timeText = cleaned
                        val parsedMinutes = MessagesTtlParser.parseToMinutes(cleaned)
                        error = parsedMinutes == null
                        if (parsedMinutes != null) {
                            prefs.messagesTtl = parsedMinutes
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        autoCorrectEnabled = false,
                        capitalization = KeyboardCapitalization.None,
                    ),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrecisionStatusLed(
                        color = if (hasNotificationAccess) colors.success else colors.textMuted,
                        coreSize = 7.dp,
                        haloSize = 14.dp,
                    )
                    Text(
                        text = stringResource(
                            if (hasNotificationAccess) R.string.messages_notification_status_granted
                            else R.string.messages_notification_status_missing
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasNotificationAccess) colors.success else colors.textSecondary,
                    )
                }

                PrecisionActionButton(
                    text = stringResource(R.string.goto_button),
                    onClick = {
                        try {
                            ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(ctx, settingsOpenFailed, Toast.LENGTH_SHORT).show()
                        }
                    },
                    style = PrecisionButtonStyle.CARBON_PRIMARY,
                    minHeight = 46.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.messages_active_title, activeNumbers.size),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
            )
            if (activeNumbers.isNotEmpty()) {
                PrecisionCompactChip(
                    text = stringResource(R.string.messages_active_clear_all),
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) { allowDao.deleteAll() }
                            activeNumbers = emptyList()
                            Toast.makeText(ctx, clearedToast, Toast.LENGTH_SHORT).show()
                        }
                    },
                    danger = true,
                )
            }
        }

        if (activeNumbers.isEmpty()) {
            PrecisionCard(
                modifier = Modifier.padding(horizontal = 14.dp),
            ) {
                Text(
                    text = stringResource(R.string.messages_active_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            val nowSec = Utils.currentTimeSeconds()
            Column(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (item in activeNumbers) {
                    val remainingMinutes = ((item.ttl - nowSec).coerceAtLeast(60L) / 60L).toInt()
                    val remainingText = formatRemainingTime(remainingMinutes)
                    PrecisionCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = item.phoneNumber,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = remainingText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PrecisionCompactChip(
                                    text = stringResource(R.string.messages_active_move_allowlist),
                                    onClick = {
                                        val normalized = NumberRuleMatcher.normalizePattern(item.phoneNumber)
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                if (normalized.isNotEmpty()) {
                                                    ruleDao.upsert(
                                                        NumberRule(
                                                            pattern = normalized,
                                                            ruleType = NumberRuleType.ALLOW,
                                                            matchMode = NumberMatchMode.EXACT,
                                                            label = "",
                                                            createdAt = System.currentTimeMillis(),
                                                        )
                                                    )
                                                }
                                                allowDao.deleteById(item.uid)
                                            }
                                            reloadActiveNumbers()
                                            Toast.makeText(ctx, movedToast, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                )
                                PrecisionCompactChip(
                                    text = stringResource(R.string.delete),
                                    onClick = {
                                        scope.launch {
                                            withContext(Dispatchers.IO) { allowDao.deleteById(item.uid) }
                                            reloadActiveNumbers()
                                            Toast.makeText(ctx, removedToast, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    danger = true,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun formatRemainingTime(totalMinutes: Int): String {
    val safe = totalMinutes.coerceAtLeast(1)
    return when {
        safe >= 24 * 60 -> {
            val days = safe / (24 * 60)
            val hours = (safe % (24 * 60)) / 60
            stringResource(R.string.messages_active_remaining_days, days, hours)
        }
        safe >= 60 -> {
            val hours = safe / 60
            val mins = safe % 60
            stringResource(R.string.messages_active_remaining_hours, hours, mins)
        }
        else -> stringResource(R.string.messages_active_remaining_minutes, safe)
    }
}

@Preview
@Composable
fun MessagesScreenPreview() {
    SilenceTheme {
        MessagesScreen(LocalContext.current, Preferences(LocalContext.current)) { true }
    }
}
