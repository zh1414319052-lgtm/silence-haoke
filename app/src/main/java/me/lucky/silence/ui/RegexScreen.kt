package me.lucky.silence.ui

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import me.lucky.silence.Preferences
import me.lucky.silence.R
import me.lucky.silence.screening.RegexMatcher
import me.lucky.silence.screening.RegexTestOutcome
import me.lucky.silence.ui.common.Screen
import me.lucky.silence.ui.theme.PrecisionBadge
import me.lucky.silence.ui.theme.PrecisionBadgeStyle
import me.lucky.silence.ui.theme.PrecisionCard
import me.lucky.silence.ui.theme.PrecisionSectionHeader
import me.lucky.silence.ui.theme.PrecisionTextField
import me.lucky.silence.ui.theme.SilenceTheme
import me.lucky.silence.ui.theme.SilenceThemeTokens

@Composable
fun RegexScreen(prefs: Preferences, onBackPressed: () -> Boolean) {
    val colors = SilenceThemeTokens.colors
    val regexErrorHint = stringResource(R.string.regex_pattern_error)
    val regexAllowedDescription = stringResource(R.string.regex_pattern_allow_helper_text)
    val regexBlockedDescription = stringResource(R.string.regex_pattern_block_helper_text)

    var regexAllowText by rememberSaveable { mutableStateOf(prefs.regexPatternAllow ?: "") }
    var regexBlockText by rememberSaveable { mutableStateOf(prefs.regexPatternBlock ?: "") }
    var regexAllowError by remember(regexAllowText) {
        mutableStateOf(!RegexMatcher.isValidPatternList(regexAllowText))
    }
    var regexBlockError by remember(regexBlockText) {
        mutableStateOf(!RegexMatcher.isValidPatternList(regexBlockText))
    }
    var testNumber by rememberSaveable { mutableStateOf("") }

    val testOutcome = remember(testNumber, regexAllowText, regexBlockText) {
        RegexMatcher.evaluateTestNumber(testNumber, regexAllowText, regexBlockText)
    }

    Screen(title = R.string.regex_main, onBackPressed = onBackPressed) {
        PrecisionCard(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PrecisionTextField(
                    label = stringResource(R.string.regex_pattern_allow_hint),
                    supportingText = if (regexAllowError) regexErrorHint else regexAllowedDescription,
                    singleLine = false,
                    minLines = 2,
                    value = regexAllowText,
                    isError = regexAllowError,
                    onValueChange = { newValue ->
                        regexAllowText = newValue
                        val valid = RegexMatcher.isValidPatternList(newValue)
                        regexAllowError = !valid
                        if (valid) {
                            prefs.regexPatternAllow = newValue
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        autoCorrectEnabled = false,
                        capitalization = KeyboardCapitalization.None,
                    ),
                )
                PrecisionTextField(
                    label = stringResource(R.string.regex_pattern_block_hint),
                    supportingText = if (regexBlockError) regexErrorHint else regexBlockedDescription,
                    singleLine = false,
                    minLines = 2,
                    value = regexBlockText,
                    isError = regexBlockError,
                    onValueChange = { newValue ->
                        regexBlockText = newValue
                        val valid = RegexMatcher.isValidPatternList(newValue)
                        regexBlockError = !valid
                        if (valid) {
                            prefs.regexPatternBlock = newValue
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        autoCorrectEnabled = false,
                        capitalization = KeyboardCapitalization.None,
                    ),
                )
            }
        }

        PrecisionSectionHeader(
            text = stringResource(R.string.regex_tester_title),
            indexPrefix = "TEST",
        )
        PrecisionCard(
            modifier = Modifier.padding(horizontal = 14.dp),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                PrecisionTextField(
                    label = stringResource(R.string.regex_tester_hint),
                    supportingText = stringResource(R.string.regex_tester_helper),
                    singleLine = true,
                    value = testNumber,
                    onValueChange = { testNumber = it },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        autoCorrectEnabled = false,
                    ),
                )
                if (testOutcome != RegexTestOutcome.EMPTY_INPUT) {
                    val (resultText, badgeStyle) = when (testOutcome) {
                        RegexTestOutcome.ALLOW ->
                            stringResource(R.string.regex_tester_match_allow) to PrecisionBadgeStyle.SUCCESS_OUTLINED
                        RegexTestOutcome.BLOCK ->
                            stringResource(R.string.regex_tester_match_block) to PrecisionBadgeStyle.DANGER_OUTLINED
                        RegexTestOutcome.NO_MATCH ->
                            stringResource(R.string.regex_tester_no_match) to PrecisionBadgeStyle.NEUTRAL_OUTLINED
                        RegexTestOutcome.INVALID_ALLOW, RegexTestOutcome.INVALID_BLOCK ->
                            stringResource(R.string.regex_pattern_error) to PrecisionBadgeStyle.DANGER_OUTLINED
                        RegexTestOutcome.EMPTY_INPUT -> "" to PrecisionBadgeStyle.NEUTRAL_OUTLINED
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PrecisionBadge(text = resultText, style = badgeStyle)
                    }
                }
                if (!prefs.isRegexEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.regex_tester_disabled_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

@Preview
@Composable
fun RegexScreenPreview() {
    SilenceTheme {
        RegexScreen(Preferences(LocalContext.current)) { true }
    }
}
