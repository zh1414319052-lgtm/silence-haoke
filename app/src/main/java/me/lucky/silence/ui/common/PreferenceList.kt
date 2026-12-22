package me.lucky.silence.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.lucky.silence.ui.theme.PrecisionCard
import me.lucky.silence.ui.theme.PrecisionHardwareSwitch
import me.lucky.silence.ui.theme.SilenceThemeTokens

data class Preference(
    val getValue: () -> Boolean,
    val setValue: (Boolean) -> Unit,
    val name: Int,
    val description: Int,
    val dividerBefore: Boolean = false,
    val state: MutableState<Boolean>? = null,
    val enabled: Boolean = true,
)

@Composable
fun PreferenceList(
    preferenceList: List<Preference>,
    modifier: Modifier = Modifier,
) {
    val colors = SilenceThemeTokens.colors
    // Split into clean industrial grouped cards whenever dividerBefore is true
    val groups = remember(preferenceList) {
        val result = mutableListOf<MutableList<Preference>>()
        for (pref in preferenceList) {
            if (result.isEmpty() || pref.dividerBefore) {
                result.add(mutableListOf(pref))
            } else {
                result.last().add(pref)
            }
        }
        result
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        groups.forEachIndexed { groupIdx, group ->
            if (groupIdx > 0) {
                Spacer(modifier = Modifier.padding(top = 10.dp))
            }
            PrecisionCard {
                group.forEachIndexed { idx, preference ->
                    if (idx > 0) {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = colors.borderHairline,
                            modifier = Modifier.padding(horizontal = 14.dp),
                        )
                    }
                    PreferenceItem(preference)
                }
            }
        }
    }
}

@Composable
fun PreferenceItem(
    preference: Preference,
) {
    val colors = SilenceThemeTokens.colors
    val currentVal = preference.getValue()
    val state = preference.state ?: remember(currentVal) { mutableStateOf(currentVal) }
    var checkedState by state

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .clickable(enabled = preference.enabled) {
                val next = !checkedState
                checkedState = next
                preference.setValue(next)
            }
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .alpha(if (preference.enabled) 1f else 0.45f),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(preference.name),
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            Text(
                text = stringResource(preference.description),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        PrecisionHardwareSwitch(
            checked = checkedState,
            enabled = preference.enabled,
            onCheckedChange = { isChecked ->
                checkedState = isChecked
                preference.setValue(isChecked)
            },
        )
    }
}
