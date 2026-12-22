package me.lucky.silence.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import me.lucky.silence.Preferences
import me.lucky.silence.R
import me.lucky.silence.screening.RepeatedRuleValidator
import me.lucky.silence.ui.common.Screen
import me.lucky.silence.ui.theme.PrecisionCard
import me.lucky.silence.ui.theme.PrecisionStatusLed
import me.lucky.silence.ui.theme.PrecisionTextField
import me.lucky.silence.ui.theme.SilenceTheme
import me.lucky.silence.ui.theme.SilenceThemeTokens

@Composable
fun RepeatedScreen(prefs: Preferences, onBackPressed: () -> Boolean) {
    val colors = SilenceThemeTokens.colors
    var countText by rememberSaveable { mutableStateOf(prefs.repeatedCount.toString()) }
    var minutesText by rememberSaveable { mutableStateOf(prefs.repeatedMinutes.toString()) }
    var timeoutText by rememberSaveable { mutableStateOf(prefs.repeatedBurstTimeout.toString()) }

    val parsedCount = countText.toIntOrNull()
    val parsedMinutes = minutesText.toIntOrNull()
    val parsedTimeout = timeoutText.toIntOrNull()

    val countError = !RepeatedRuleValidator.isValidCount(parsedCount)
    val minutesError = !RepeatedRuleValidator.isValidMinutes(parsedMinutes)
    val timeoutError = !RepeatedRuleValidator.isValidTimeoutSeconds(parsedTimeout)

    val effectiveCount = if (!countError && parsedCount != null) parsedCount else prefs.repeatedCount.coerceAtLeast(RepeatedRuleValidator.MIN_COUNT)
    val effectiveMinutes = if (!minutesError && parsedMinutes != null) parsedMinutes else prefs.repeatedMinutes.coerceAtLeast(RepeatedRuleValidator.MIN_MINUTES)
    val effectiveTimeout = if (!timeoutError && parsedTimeout != null) parsedTimeout else prefs.repeatedBurstTimeout.coerceAtLeast(0)

    Screen(title = R.string.repeated_main, onBackPressed = onBackPressed) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            shape = RoundedCornerShape(10.dp),
            color = colors.carbonPanel,
            border = BorderStroke(1.dp, colors.carbonPanelBorder),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrecisionStatusLed(
                    color = if (effectiveCount >= effectiveMinutes) colors.warning else colors.signalOrange,
                    coreSize = 8.dp,
                    haloSize = 16.dp,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            R.string.repeated_preview_summary,
                            effectiveCount,
                            effectiveMinutes,
                            effectiveTimeout,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textOnCarbon,
                    )
                    if (effectiveCount >= effectiveMinutes) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.repeated_count_minutes_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.warning,
                        )
                    }
                }
            }
        }

        PrecisionCard(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PrecisionTextField(
                        label = stringResource(R.string.repeated_count),
                        value = countText,
                        singleLine = true,
                        isError = countError,
                        supportingText = if (countError) stringResource(R.string.repeated_count_error) else null,
                        onValueChange = { newValue ->
                            val filtered = newValue.filter { it.isDigit() }.take(3)
                            countText = filtered
                            val parsed = filtered.toIntOrNull()
                            if (RepeatedRuleValidator.isValidCount(parsed) && parsed != null) {
                                prefs.repeatedCount = parsed
                            }
                        },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    PrecisionTextField(
                        label = stringResource(R.string.repeated_minutes),
                        value = minutesText,
                        singleLine = true,
                        isError = minutesError,
                        supportingText = if (minutesError) stringResource(R.string.repeated_minutes_error) else null,
                        onValueChange = { newValue ->
                            val filtered = newValue.filter { it.isDigit() }.take(6)
                            minutesText = filtered
                            val parsed = filtered.toIntOrNull()
                            if (RepeatedRuleValidator.isValidMinutes(parsed) && parsed != null) {
                                prefs.repeatedMinutes = parsed
                            }
                        },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                Text(
                    text = stringResource(R.string.repeated_settings_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                PrecisionTextField(
                    label = stringResource(R.string.repeated_burst_timeout_hint),
                    value = timeoutText,
                    singleLine = true,
                    isError = timeoutError,
                    supportingText = if (timeoutError) stringResource(R.string.repeated_timeout_error) else null,
                    onValueChange = { newValue ->
                        val filtered = newValue.filter { it.isDigit() }.take(6)
                        timeoutText = filtered
                        val parsed = filtered.toIntOrNull()
                        if (RepeatedRuleValidator.isValidTimeoutSeconds(parsed) && parsed != null) {
                            prefs.repeatedBurstTimeout = parsed
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Text(
                    text = stringResource(R.string.repeated_burst_timeout_helper_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Preview
@Composable
fun RepeatedScreenPreview() {
    SilenceTheme {
        RepeatedScreen(Preferences(LocalContext.current)) { true }
    }
}
