package me.lucky.silence.ui

import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.lucky.silence.Preferences
import me.lucky.silence.R
import me.lucky.silence.ScheduleMode
import me.lucky.silence.screening.ScheduleEvaluator
import me.lucky.silence.ui.common.Screen
import me.lucky.silence.ui.theme.PrecisionCard
import me.lucky.silence.ui.theme.PrecisionHardwareSwitch
import me.lucky.silence.ui.theme.PrecisionSectionHeader
import me.lucky.silence.ui.theme.SilenceThemeTokens

@Composable
fun ScheduleScreen(ctx: Context, prefs: Preferences, onBackPressed: () -> Boolean) {
    val colors = SilenceThemeTokens.colors
    var enabled by remember { mutableStateOf(prefs.isScheduleEnabled) }
    var mode by remember { mutableStateOf(prefs.scheduleMode) }
    var startMinutes by remember { mutableIntStateOf(prefs.scheduleStartMinutes) }
    var endMinutes by remember { mutableIntStateOf(prefs.scheduleEndMinutes) }
    var daysMask by remember { mutableIntStateOf(prefs.scheduleDaysMask) }

    fun pickTime(initialMinutes: Int, onPicked: (Int) -> Unit) {
        val hour = (initialMinutes / 60).coerceIn(0, 23)
        val minute = (initialMinutes % 60).coerceIn(0, 59)
        TimePickerDialog(
            ctx,
            { _, pickedHour, pickedMinute ->
                onPicked(pickedHour * 60 + pickedMinute)
            },
            hour,
            minute,
            true,
        ).show()
    }

    val weekdaySpecs = listOf(
        (1 shl 0) to R.string.day_mon,
        (1 shl 1) to R.string.day_tue,
        (1 shl 2) to R.string.day_wed,
        (1 shl 3) to R.string.day_thu,
        (1 shl 4) to R.string.day_fri,
        (1 shl 5) to R.string.day_sat,
        (1 shl 6) to R.string.day_sun,
    )

    Screen(title = R.string.schedule_main, onBackPressed = onBackPressed) {
        PrecisionCard(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            onClick = {
                enabled = !enabled
                prefs.isScheduleEnabled = enabled
            },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(R.string.schedule_enable),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = stringResource(R.string.schedule_enable_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
                PrecisionHardwareSwitch(
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        prefs.isScheduleEnabled = it
                    },
                )
            }
        }

        PrecisionSectionHeader(
            text = stringResource(R.string.schedule_time_title),
            indexPrefix = "01",
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TimeReadoutKey(
                label = stringResource(R.string.schedule_start_time),
                value = ScheduleEvaluator.formatMinutesOfDay(startMinutes),
                onClick = {
                    pickTime(startMinutes) { picked ->
                        startMinutes = picked
                        prefs.scheduleStartMinutes = picked
                    }
                },
                modifier = Modifier.weight(1f),
            )
            TimeReadoutKey(
                label = stringResource(R.string.schedule_end_time),
                value = ScheduleEvaluator.formatMinutesOfDay(endMinutes),
                onClick = {
                    pickTime(endMinutes) { picked ->
                        endMinutes = picked
                        prefs.scheduleEndMinutes = picked
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }

        PrecisionSectionHeader(
            text = stringResource(R.string.schedule_days_title),
            indexPrefix = "02",
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for ((bit, labelRes) in weekdaySpecs) {
                val selected = (daysMask and bit) != 0
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) colors.carbonPanel else colors.surfaceCard,
                    border = BorderStroke(1.dp, if (selected) colors.carbonPanelBorder else colors.borderHairline),
                    onClick = {
                        val updated = if (selected) daysMask and bit.inv() else daysMask or bit
                        daysMask = updated
                        prefs.scheduleDaysMask = updated
                    },
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .background(
                                    if (selected) colors.signalOrange else colors.borderHairline,
                                    CircleShape,
                                )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (selected) colors.textOnCarbon else colors.textPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (enabled && daysMask == 0) {
            Text(
                text = stringResource(R.string.schedule_no_days_warning),
                style = MaterialTheme.typography.bodySmall,
                color = colors.danger,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }

        PrecisionSectionHeader(
            text = stringResource(R.string.schedule_mode_title),
            indexPrefix = "03",
        )
        Column(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ScheduleModeOptionCard(
                selected = mode == ScheduleMode.BLOCK_ALL,
                title = stringResource(R.string.schedule_mode_block_all),
                description = stringResource(R.string.schedule_mode_block_all_desc),
                onSelect = {
                    mode = ScheduleMode.BLOCK_ALL
                    prefs.scheduleMode = ScheduleMode.BLOCK_ALL
                },
            )
            ScheduleModeOptionCard(
                selected = mode == ScheduleMode.SCREEN_ONLY,
                title = stringResource(R.string.schedule_mode_screen_only),
                description = stringResource(R.string.schedule_mode_screen_only_desc),
                onSelect = {
                    mode = ScheduleMode.SCREEN_ONLY
                    prefs.scheduleMode = ScheduleMode.SCREEN_ONLY
                },
            )
            ScheduleModeOptionCard(
                selected = mode == ScheduleMode.PAUSE,
                title = stringResource(R.string.schedule_mode_pause),
                description = stringResource(R.string.schedule_mode_pause_desc),
                onSelect = {
                    mode = ScheduleMode.PAUSE
                    prefs.scheduleMode = ScheduleMode.PAUSE
                },
            )
        }
    }
}

@Composable
private fun TimeReadoutKey(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SilenceThemeTokens.colors
    PrecisionCard(
        modifier = modifier,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = colors.textPrimary,
            )
        }
    }
}

@Composable
private fun ScheduleModeOptionCard(
    selected: Boolean,
    title: String,
    description: String,
    onSelect: () -> Unit,
) {
    val colors = SilenceThemeTokens.colors
    PrecisionCard(
        containerColor = if (selected) colors.signalOrangeTint else colors.surfaceCard,
        borderColor = if (selected) colors.signalOrangeBorder else colors.borderHairline,
        onClick = onSelect,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 60.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .border(
                        width = if (selected) 5.dp else 1.5.dp,
                        color = if (selected) colors.signalOrange else colors.borderStrong,
                        shape = CircleShape,
                    )
            )
            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}
