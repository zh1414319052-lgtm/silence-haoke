package me.lucky.silence.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.lucky.silence.R
import me.lucky.silence.ui.theme.PrecisionStatusLed
import me.lucky.silence.ui.theme.SilenceThemeTokens
import me.lucky.silence.ui.theme.rememberReducedMotion

@Composable
fun ToggleableButton(
    isChecked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val colors = SilenceThemeTokens.colors
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.985f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "dockBtnScale",
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            isChecked -> colors.carbonPanel
            colors.isDark -> colors.signalOrange
            else -> colors.surfaceCard
        },
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 180, easing = FastOutSlowInEasing),
        label = "dockBtnBg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isChecked -> colors.carbonPanelBorder
            colors.isDark -> colors.signalOrange
            else -> colors.borderStrong
        },
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 180, easing = FastOutSlowInEasing),
        label = "dockBtnBorder",
    )
    val textColor by animateColorAsState(
        targetValue = when {
            isChecked -> colors.textOnCarbon
            colors.isDark -> Color.White
            else -> colors.textPrimary
        },
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 180, easing = FastOutSlowInEasing),
        label = "dockBtnFg",
    )
    val dotColor by animateColorAsState(
        targetValue = when {
            isChecked -> colors.signalOrange
            colors.isDark -> Color.White
            else -> colors.signalOrange
        },
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 180, easing = FastOutSlowInEasing),
        label = "dockBtnDot",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.chassisBg)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 1.dp, color = colors.borderHairline)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .height(52.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            shape = RoundedCornerShape(10.dp),
            color = containerColor,
            border = BorderStroke(if (isChecked) 1.dp else 1.2.dp, borderColor),
            onClick = { onToggle(!isChecked) },
            interactionSource = interactionSource,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrecisionStatusLed(
                    color = dotColor,
                    coreSize = 8.dp,
                    haloSize = 16.dp,
                    pulsing = false,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isChecked) {
                        stringResource(R.string.deactivate_app)
                    } else {
                        stringResource(R.string.activate_app)
                    },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = textColor,
                )
            }
        }
    }
}
