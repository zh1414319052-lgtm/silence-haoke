package me.lucky.silence.panic

import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import info.guardianproject.panic.PanicResponder
import me.lucky.silence.MainActivity
import me.lucky.silence.R
import me.lucky.silence.ui.theme.PrecisionActionButton
import me.lucky.silence.ui.theme.PrecisionButtonStyle
import me.lucky.silence.ui.theme.PrecisionDialog
import me.lucky.silence.ui.theme.SilenceTheme
import me.lucky.silence.ui.theme.SilenceThemeTokens

class PanicConnectionActivity : MainActivity() {
    override val enableHaokeAutoUpdates: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (PanicResponder.checkForDisconnectIntent(this)) {
            finish()
            return
        }
        val sender = PanicResponder.getConnectIntentSender(this)
        val packageName = PanicResponder.getTriggerPackageName(this)
        if (sender != "" && sender != packageName) {
            setContent {
                SilenceTheme {
                    ShowOptInDialog(this)
                }
            }
        } else {
            finish()
        }
    }
}

@Composable
fun ShowOptInDialog(ctx: PanicConnectionActivity) {
    val colors = SilenceThemeTokens.colors
    var app: CharSequence = ctx.getString(R.string.panic_app_unknown_app)
    val packageName = ctx.callingActivity?.packageName
    if (packageName != null) {
        try {
            app = ctx.packageManager
                .getApplicationLabel(ctx.packageManager.getApplicationInfo(packageName, 0))
        } catch (_: PackageManager.NameNotFoundException) {}
    }
    PrecisionDialog(
        title = stringResource(id = R.string.panic_app_dialog_title),
        onDismissRequest = {
            ctx.setResult(Activity.RESULT_CANCELED)
            ctx.finish()
        },
        content = {
            Text(
                text = stringResource(id = R.string.panic_app_dialog_message, app),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        },
        actions = {
            PrecisionActionButton(
                text = stringResource(id = R.string.cancel),
                onClick = {
                    ctx.setResult(Activity.RESULT_CANCELED)
                    ctx.finish()
                },
                style = PrecisionButtonStyle.OUTLINED_NEUTRAL,
                minHeight = 38.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
            PrecisionActionButton(
                text = stringResource(id = R.string.allow),
                onClick = {
                    PanicResponder.setTriggerPackageName(ctx)
                    ctx.setResult(Activity.RESULT_OK)
                    ctx.finish()
                },
                style = PrecisionButtonStyle.ORANGE_ACCENT,
                minHeight = 38.dp,
            )
        },
    )
}
