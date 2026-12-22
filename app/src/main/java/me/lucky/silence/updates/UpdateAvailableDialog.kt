package me.lucky.silence.updates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.lucky.silence.AppLocaleManager
import me.lucky.silence.R
import me.lucky.silence.ui.theme.PrecisionActionButton
import me.lucky.silence.ui.theme.PrecisionBadge
import me.lucky.silence.ui.theme.PrecisionBadgeStyle
import me.lucky.silence.ui.theme.PrecisionButtonStyle
import me.lucky.silence.ui.theme.PrecisionDialog
import me.lucky.silence.ui.theme.SilenceThemeTokens

@Composable
fun UpdateAvailableDialog(
    release: HaokeUpdateModels.Release,
    onOpenVersionPage: () -> Unit,
    onLater: () -> Unit,
    onIgnore: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val colors = SilenceThemeTokens.colors
    val notes = if (AppLocaleManager.isChineseActive(context)) {
        release.notesZh.ifBlank { release.notesEn }
    } else {
        release.notesEn.ifBlank { release.notesZh }
    }

    PrecisionDialog(
        title = stringResource(R.string.update_available_title),
        onDismissRequest = onDismiss,
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrecisionBadge(
                    text = stringResource(R.string.update_available_version, release.versionName),
                    style = PrecisionBadgeStyle.ORANGE_OUTLINED,
                )
                if (notes.isNotBlank()) {
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }
        },
        actions = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                PrecisionActionButton(
                    text = stringResource(R.string.update_ignore),
                    onClick = onIgnore,
                    style = PrecisionButtonStyle.OUTLINED_NEUTRAL,
                    minHeight = 38.dp,
                )
                Row {
                    PrecisionActionButton(
                        text = stringResource(R.string.update_later),
                        onClick = onLater,
                        style = PrecisionButtonStyle.OUTLINED_NEUTRAL,
                        minHeight = 38.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    PrecisionActionButton(
                        text = stringResource(R.string.update_open_page),
                        onClick = onOpenVersionPage,
                        style = PrecisionButtonStyle.ORANGE_ACCENT,
                        minHeight = 38.dp,
                    )
                }
            }
        },
    )
}
