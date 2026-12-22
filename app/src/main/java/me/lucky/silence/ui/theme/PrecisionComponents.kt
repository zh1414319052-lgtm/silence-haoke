package me.lucky.silence.ui.theme

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import me.lucky.silence.R
import kotlin.math.roundToInt

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        } catch (_: Throwable) {
            false
        }
    }
}

@Composable
fun PrecisionStatusLed(
    color: Color,
    modifier: Modifier = Modifier,
    coreSize: Dp = 8.dp,
    haloSize: Dp = 16.dp,
    pulsing: Boolean = false,
) {
    val reducedMotion = rememberReducedMotion()
    val animatedColor by animateColorAsState(
        targetValue = color,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "ledColor",
    )
    val haloAlpha = if (pulsing && !reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "ledPulse")
        val value by infinite.animateFloat(
            initialValue = 0.16f,
            targetValue = 0.42f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ledHaloAlpha",
        )
        value
    } else {
        0.24f
    }

    Box(
        modifier = modifier.size(haloSize),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(haloSize)
                .graphicsLayer { alpha = haloAlpha }
                .background(animatedColor, CircleShape)
        )
        Box(
            modifier = Modifier
                .size(coreSize)
                .background(animatedColor, CircleShape)
        )
    }
}

/**
 * Tactile Braun hardware pill switch (46x26dp, 20dp pure-white circular thumb, 160ms crisp travel).
 */
@Composable
fun PrecisionHardwareSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = SilenceThemeTokens.colors
    val reducedMotion = rememberReducedMotion()
    val trackWidth = 46.dp
    val trackHeight = 26.dp
    val thumbSize = 20.dp
    val padding = 3.dp
    val maxTravelPx = with(LocalDensity.current) {
        (trackWidth - thumbSize - padding * 2).toPx()
    }

    val fraction by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else 160,
            easing = FastOutSlowInEasing,
        ),
        label = "switchThumbFraction",
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.signalOrange else colors.switchOffTrack,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else 160,
            easing = FastOutSlowInEasing,
        ),
        label = "switchTrackColor",
    )

    Box(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .clip(RoundedCornerShape(13.dp))
            .background(trackColor)
            .alpha(if (enabled) 1f else 0.45f)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(padding),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset((maxTravelPx * fraction).roundToInt(), 0) }
                .size(thumbSize)
                .background(colors.switchThumb, CircleShape)
        )
    }
}

@Composable
fun PrecisionIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    activeContainer: Color? = null,
    activeBorder: Color? = null,
    content: @Composable () -> Unit,
) {
    val colors = SilenceThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "iconBtnScale",
    )
    val container = if (active) (activeContainer ?: colors.dangerTint) else colors.surfaceCard
    val borderColor = if (active) (activeBorder ?: colors.dangerBorder) else colors.borderHairline

    Surface(
        modifier = modifier
            .size(38.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(8.dp),
        color = container,
        border = BorderStroke(1.dp, borderColor),
        onClick = onClick,
        interactionSource = interactionSource,
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
fun PrecisionTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBackPressed: (() -> Unit)? = null,
    showLed: Boolean = false,
    ledColor: Color = SilenceThemeTokens.colors.signalOrange,
    ledPulsing: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = SilenceThemeTokens.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.chassisBg)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBackPressed != null) {
                PrecisionIconButton(onClick = onBackPressed) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_baseline_arrow_back_24),
                        contentDescription = stringResource(R.string.back),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
            }
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = if (onBackPressed == null) {
                        MaterialTheme.typography.headlineSmall
                    } else {
                        MaterialTheme.typography.titleLarge
                    },
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showLed) {
                    PrecisionStatusLed(
                        color = ledColor,
                        coreSize = 7.dp,
                        haloSize = 14.dp,
                        pulsing = ledPulsing,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = actions,
            )
        }
        HorizontalDivider(thickness = 1.dp, color = colors.borderHairline)
    }
}

@Composable
fun PrecisionCard(
    modifier: Modifier = Modifier,
    containerColor: Color = SilenceThemeTokens.colors.surfaceCard,
    borderColor: Color = SilenceThemeTokens.colors.borderHairline,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    if (onClick != null) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            onClick = onClick,
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
        ) {
            Column(content = content)
        }
    }
}

enum class PrecisionBadgeStyle {
    ORANGE_OUTLINED,
    CARBON_SOLID,
    NEUTRAL_OUTLINED,
    DANGER_OUTLINED,
    SUCCESS_OUTLINED,
}

@Composable
fun PrecisionBadge(
    text: String,
    modifier: Modifier = Modifier,
    style: PrecisionBadgeStyle = PrecisionBadgeStyle.NEUTRAL_OUTLINED,
) {
    val colors = SilenceThemeTokens.colors
    val (bg, border, fg) = when (style) {
        PrecisionBadgeStyle.ORANGE_OUTLINED ->
            Triple(colors.signalOrangeTint, colors.signalOrangeBorder, colors.signalOrange)
        PrecisionBadgeStyle.CARBON_SOLID ->
            Triple(colors.carbonPanel, colors.carbonPanel, colors.textOnCarbon)
        PrecisionBadgeStyle.NEUTRAL_OUTLINED ->
            Triple(colors.surfaceRecessed, colors.borderHairline, colors.textPrimary)
        PrecisionBadgeStyle.DANGER_OUTLINED ->
            Triple(colors.dangerTint, colors.dangerBorder, colors.danger)
        PrecisionBadgeStyle.SUCCESS_OUTLINED ->
            Triple(colors.successTint, colors.successBorder, colors.success)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun PrecisionSectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    indexPrefix: String? = null,
) {
    val colors = SilenceThemeTokens.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (indexPrefix != null) {
            Text(
                text = indexPrefix,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                ),
                color = colors.signalOrange,
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 12.5.sp,
                letterSpacing = 0.3.sp,
            ),
            color = colors.textSecondary,
        )
    }
}

@Composable
fun PrecisionTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val colors = SilenceThemeTokens.colors
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (isError) colors.danger else colors.textSecondary,
            modifier = Modifier.padding(bottom = 5.dp),
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            supportingText = if (supportingText != null) {
                {
                    Text(
                        text = supportingText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) colors.danger else colors.textSecondary,
                    )
                }
            } else {
                null
            },
            isError = isError,
            singleLine = singleLine,
            minLines = minLines,
            keyboardOptions = keyboardOptions,
            shape = RoundedCornerShape(8.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceRecessed,
                unfocusedContainerColor = colors.surfaceRecessed,
                errorContainerColor = colors.dangerTint,
                focusedBorderColor = colors.signalOrange,
                unfocusedBorderColor = colors.borderHairline,
                errorBorderColor = colors.danger,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                cursorColor = colors.signalOrange,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun PrecisionSegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SilenceThemeTokens.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        shape = RoundedCornerShape(10.dp),
        color = colors.surfaceRecessed,
        border = BorderStroke(1.dp, colors.borderHairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            tabs.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp),
                    shape = RoundedCornerShape(7.dp),
                    color = if (selected) colors.surfaceCard else Color.Transparent,
                    border = if (selected) BorderStroke(1.dp, colors.borderHairline) else null,
                    onClick = { onSelect(index) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxHeight(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(colors.signalOrange, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (selected) colors.textPrimary else colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

enum class PrecisionButtonStyle {
    CARBON_PRIMARY,
    ORANGE_ACCENT,
    OUTLINED_NEUTRAL,
    OUTLINED_DANGER,
}

@Composable
fun PrecisionActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PrecisionButtonStyle = PrecisionButtonStyle.CARBON_PRIMARY,
    enabled: Boolean = true,
    minHeight: Dp = 44.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    leadingDotColor: Color? = null,
) {
    val colors = SilenceThemeTokens.colors
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.985f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "btnScale",
    )
    val (bg, border, fg) = when (style) {
        PrecisionButtonStyle.CARBON_PRIMARY ->
            Triple(colors.carbonPanel, colors.carbonPanelBorder, colors.textOnCarbon)
        PrecisionButtonStyle.ORANGE_ACCENT ->
            Triple(colors.signalOrange, colors.signalOrange, Color.White)
        PrecisionButtonStyle.OUTLINED_NEUTRAL ->
            Triple(colors.surfaceCard, colors.borderHairline, colors.textPrimary)
        PrecisionButtonStyle.OUTLINED_DANGER ->
            Triple(colors.dangerTint, colors.dangerBorder, colors.danger)
    }

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = minHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (enabled) 1f else 0.45f),
        shape = RoundedCornerShape(9.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        enabled = enabled,
        onClick = onClick,
        interactionSource = interactionSource,
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingDotColor != null) {
                PrecisionStatusLed(
                    color = leadingDotColor,
                    coreSize = 7.dp,
                    haloSize = 14.dp,
                    pulsing = false,
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun PrecisionDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    val colors = SilenceThemeTokens.colors
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = true),
    ) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = colors.surfaceCard,
            border = BorderStroke(1.dp, colors.borderStrong),
            shadowElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(colors.signalOrange, CircleShape)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                        color = colors.textPrimary,
                    )
                }
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                content()
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(thickness = 1.dp, color = colors.borderHairline)
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        }
    }
}

@Composable
fun PrecisionCompactChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    danger: Boolean = false,
) {
    val colors = SilenceThemeTokens.colors
    val (bg, border, fg) = when {
        danger -> Triple(colors.dangerTint, colors.dangerBorder, colors.danger)
        selected -> Triple(colors.carbonPanel, colors.carbonPanel, colors.textOnCarbon)
        else -> Triple(colors.surfaceRecessed, colors.borderHairline, colors.textPrimary)
    }
    Surface(
        modifier = modifier.defaultMinSize(minHeight = 32.dp),
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun PrecisionChevron(modifier: Modifier = Modifier) {
    val colors = SilenceThemeTokens.colors
    Text(
        text = "›",
        style = MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.Medium,
            fontSize = 20.sp,
        ),
        color = colors.textMuted,
        modifier = modifier,
    )
}
