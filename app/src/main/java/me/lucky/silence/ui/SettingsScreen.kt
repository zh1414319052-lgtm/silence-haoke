package me.lucky.silence.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.lucky.silence.BuildConfig
import me.lucky.silence.ConfigBackupManager
import me.lucky.silence.ControlReceiver
import me.lucky.silence.Preferences
import me.lucky.silence.R
import me.lucky.silence.ResponseOption
import me.lucky.silence.Utils
import me.lucky.silence.ui.common.Preference
import me.lucky.silence.ui.common.PreferenceList
import me.lucky.silence.ui.common.Screen
import me.lucky.silence.ui.theme.PrecisionBadge
import me.lucky.silence.ui.theme.PrecisionBadgeStyle
import me.lucky.silence.ui.theme.PrecisionCard
import me.lucky.silence.ui.theme.PrecisionChevron
import me.lucky.silence.ui.theme.PrecisionSectionHeader
import me.lucky.silence.ui.theme.SilenceTheme
import me.lucky.silence.ui.theme.SilenceThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val UPSTREAM_REPO_URL = "https://github.com/x13a/Silence"
private const val HAOKE_TOOLS_URL = "https://haoke.org/software/2c954b64cc07c82c"

@Composable
fun SettingsScreen(
    ctx: Context,
    prefs: Preferences,
    isCheckingUpdates: Boolean = false,
    manualUpdateStatus: String? = null,
    onCheckUpdatesManual: () -> Unit = {},
    onBackPressed: () -> Boolean,
) {
    val colors = SilenceThemeTokens.colors
    val scope = rememberCoroutineScope()

    val disallowState = remember {
        mutableStateOf(prefs.responseOptions.has(ResponseOption.DISALLOW_CALL))
    }
    val rejectState = remember {
        mutableStateOf(prefs.responseOptions.has(ResponseOption.REJECT_CALL))
    }
    val silenceState = remember {
        mutableStateOf(prefs.responseOptions.has(ResponseOption.SILENCE_CALL))
    }
    val skipCallLogState = remember {
        mutableStateOf(prefs.responseOptions.has(ResponseOption.SKIP_CALL_LOG))
    }
    val skipNotificationState = remember {
        mutableStateOf(prefs.responseOptions.has(ResponseOption.SKIP_NOTIFICATION))
    }
    val controllerState = remember {
        mutableStateOf(Utils.isComponentEnabled(ctx, ControlReceiver::class.java))
    }
    val browserOpenFailed = stringResource(R.string.browser_open_failed)
    val exportSuccessMsg = stringResource(R.string.backup_export_success)
    val exportFailedMsg = stringResource(R.string.backup_export_failed)
    val importFailedMsg = stringResource(R.string.backup_import_failed)

    val registerForNotificationPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val json = ConfigBackupManager.exportToJson(ctx, prefs)
                    ctx.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: return@withContext false
                    true
                } catch (_: Throwable) {
                    false
                }
            }
            Toast.makeText(
                ctx,
                if (ok) exportSuccessMsg else exportFailedMsg,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val text = ctx.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: return@withContext null
                    ConfigBackupManager.importFromJson(ctx, prefs, text)
                } catch (_: Throwable) {
                    null
                }
            }
            if (result != null) {
                disallowState.value = prefs.responseOptions.has(ResponseOption.DISALLOW_CALL)
                rejectState.value = prefs.responseOptions.has(ResponseOption.REJECT_CALL)
                silenceState.value = prefs.responseOptions.has(ResponseOption.SILENCE_CALL)
                skipCallLogState.value = prefs.responseOptions.has(ResponseOption.SKIP_CALL_LOG)
                skipNotificationState.value = prefs.responseOptions.has(ResponseOption.SKIP_NOTIFICATION)
                Toast.makeText(
                    ctx,
                    ctx.getString(R.string.backup_import_success, result.rulesImported),
                    Toast.LENGTH_LONG,
                ).show()
            } else {
                Toast.makeText(ctx, importFailedMsg, Toast.LENGTH_LONG).show()
            }
        }
    }

    fun openExternalUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try {
            ctx.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(ctx, browserOpenFailed, Toast.LENGTH_SHORT).show()
        }
    }

    val responsePreferences = listOf(
        Preference(
            getValue = { disallowState.value },
            setValue = { isChecked ->
                disallowState.value = isChecked
                prefs.setResponseOption(ResponseOption.DISALLOW_CALL, isChecked)
            },
            name = R.string.settings_disallow_call,
            description = R.string.settings_disallow_call_description,
            state = disallowState,
        ),
        Preference(
            getValue = { rejectState.value },
            setValue = { isChecked ->
                rejectState.value = isChecked
                prefs.setResponseOption(ResponseOption.REJECT_CALL, isChecked)
            },
            name = R.string.settings_reject_call,
            description = R.string.settings_reject_call_description,
            state = rejectState,
            enabled = disallowState.value,
        ),
        Preference(
            getValue = { silenceState.value },
            setValue = { isChecked ->
                silenceState.value = isChecked
                prefs.setResponseOption(ResponseOption.SILENCE_CALL, isChecked)
            },
            name = R.string.settings_silence_call,
            description = R.string.settings_silence_call_description,
            state = silenceState,
        ),
        Preference(
            getValue = { skipCallLogState.value },
            setValue = { isChecked ->
                skipCallLogState.value = isChecked
                prefs.setResponseOption(ResponseOption.SKIP_CALL_LOG, isChecked)
            },
            name = R.string.settings_skip_call_log,
            description = R.string.settings_skip_call_log_description,
            state = skipCallLogState,
            enabled = disallowState.value,
        ),
        Preference(
            getValue = { skipNotificationState.value },
            setValue = { isChecked ->
                skipNotificationState.value = isChecked
                prefs.setResponseOption(ResponseOption.SKIP_NOTIFICATION, isChecked)
                if (
                    !isChecked &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    registerForNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            name = R.string.settings_skip_notification,
            description = R.string.settings_skip_notification_description,
            state = skipNotificationState,
            enabled = disallowState.value,
        ),
    )

    val automationPreferences = listOf(
        Preference(
            getValue = { controllerState.value },
            setValue = { isChecked ->
                controllerState.value = isChecked
                Utils.setComponentEnabled(ctx, ControlReceiver::class.java, isChecked)
            },
            name = R.string.settings_controller,
            description = R.string.settings_controller_description,
            state = controllerState,
        ),
    )

    Screen(title = R.string.settings, onBackPressed = onBackPressed) {
        PrecisionSectionHeader(
            text = stringResource(R.string.settings_section_response),
            indexPrefix = "01",
        )
        PreferenceList(responsePreferences)

        PrecisionSectionHeader(
            text = stringResource(R.string.settings_section_automation),
            indexPrefix = "02",
        )
        PreferenceList(automationPreferences)

        PrecisionSectionHeader(
            text = stringResource(R.string.settings_section_backup),
            indexPrefix = "03",
        )
        PrecisionCard(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
            SettingsActionRow(
                title = stringResource(R.string.settings_export_config),
                subtitle = stringResource(R.string.settings_export_config_description),
                onClick = {
                    val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                    try {
                        exportLauncher.launch("silence-rules-$dateStamp.json")
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(ctx, exportFailedMsg, Toast.LENGTH_SHORT).show()
                    }
                },
            )
            HorizontalDivider(
                thickness = 1.dp,
                color = colors.borderHairline,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
            SettingsActionRow(
                title = stringResource(R.string.settings_import_config),
                subtitle = stringResource(R.string.settings_import_config_description),
                onClick = {
                    try {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(ctx, importFailedMsg, Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }

        PrecisionSectionHeader(
            text = stringResource(R.string.settings_section_about),
            indexPrefix = "04",
        )
        PrecisionCard(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_brand_mark),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                        PrecisionBadge(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = PrecisionBadgeStyle.ORANGE_OUTLINED,
                        )
                    }
                    Text(
                        text = stringResource(R.string.about_edition_summary, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
            HorizontalDivider(
                thickness = 1.dp,
                color = colors.borderHairline,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
            SettingsActionRow(
                title = stringResource(R.string.settings_check_updates),
                subtitle = manualUpdateStatus ?: stringResource(R.string.settings_check_updates_description),
                badgeText = if (isCheckingUpdates) stringResource(R.string.update_status_checking_short) else null,
                onClick = if (isCheckingUpdates) null else onCheckUpdatesManual,
            )
            HorizontalDivider(
                thickness = 1.dp,
                color = colors.borderHairline,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
            SettingsActionRow(
                title = stringResource(R.string.about_privacy_title),
                subtitle = stringResource(R.string.about_privacy_summary),
                onClick = null,
            )
            HorizontalDivider(
                thickness = 1.dp,
                color = colors.borderHairline,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
            SettingsActionRow(
                title = stringResource(R.string.about_license_title),
                subtitle = stringResource(R.string.about_license_summary),
                onClick = null,
            )
            HorizontalDivider(
                thickness = 1.dp,
                color = colors.borderHairline,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
            SettingsActionRow(
                title = stringResource(R.string.about_upstream_title),
                subtitle = stringResource(R.string.about_upstream_summary),
                onClick = { openExternalUrl(UPSTREAM_REPO_URL) },
            )
            HorizontalDivider(
                thickness = 1.dp,
                color = colors.borderHairline,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
            SettingsActionRow(
                title = stringResource(R.string.about_haoke_title),
                subtitle = stringResource(R.string.about_haoke_summary),
                onClick = { openExternalUrl(HAOKE_TOOLS_URL) },
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    badgeText: String? = null,
) {
    val colors = SilenceThemeTokens.colors
    val rowModifier = if (onClick != null) {
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    }

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (badgeText != null) {
            Spacer(modifier = Modifier.width(8.dp))
            PrecisionBadge(text = badgeText, style = PrecisionBadgeStyle.ORANGE_OUTLINED)
        } else if (onClick != null) {
            Spacer(modifier = Modifier.width(8.dp))
            PrecisionChevron()
        }
    }
}

@Preview
@Composable
fun SettingsScreenPreview() {
    SilenceTheme {
        SettingsScreen(
            ctx = LocalContext.current,
            prefs = Preferences(LocalContext.current),
            onBackPressed = { true },
        )
    }
}
