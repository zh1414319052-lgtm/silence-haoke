package me.lucky.silence.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Braun Precision Grid (Style E) design tokens generated from design/design.haoke-ui.json.
 * Strictly avoids Material You dynamic colors so matte aluminum, carbon-black panels,
 * steel hairlines, and Signal Orange LEDs retain crisp industrial contrast.
 */
@Immutable
data class SilenceColors(
    val isDark: Boolean,
    val chassisBg: Color,
    val surfaceCard: Color,
    val surfaceRecessed: Color,
    val borderHairline: Color,
    val borderStrong: Color,
    val carbonPanel: Color,
    val carbonPanelElevated: Color,
    val carbonPanelBorder: Color,
    val carbonGridLine: Color,
    val signalOrange: Color,
    val signalOrangeTint: Color,
    val signalOrangeBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textOnCarbon: Color,
    val textOnCarbonMuted: Color,
    val danger: Color,
    val dangerTint: Color,
    val dangerBorder: Color,
    val success: Color,
    val successTint: Color,
    val successBorder: Color,
    val warning: Color,
    val switchOffTrack: Color,
    val switchThumb: Color,
)

private val LightSilenceColors = SilenceColors(
    isDark = false,
    chassisBg = Color(0xFFEAECEF),
    surfaceCard = Color(0xFFFFFFFF),
    surfaceRecessed = Color(0xFFF4F5F7),
    borderHairline = Color(0xFFCFD5DA),
    borderStrong = Color(0xFFB6BFC8),
    carbonPanel = Color(0xFF16191D),
    carbonPanelElevated = Color(0xFF24292F),
    carbonPanelBorder = Color(0xFF3C434D),
    carbonGridLine = Color(0xFF252A30),
    signalOrange = Color(0xFFE84E1B),
    signalOrangeTint = Color(0xFFFCEEE9),
    signalOrangeBorder = Color(0xFFF2B5A0),
    textPrimary = Color(0xFF16191D),
    textSecondary = Color(0xFF525B65),
    textMuted = Color(0xFF6B7280),
    textOnCarbon = Color(0xFFFFFFFF),
    textOnCarbonMuted = Color(0xFF9CA3AF),
    danger = Color(0xFFC92A2A),
    dangerTint = Color(0xFFFDECEC),
    dangerBorder = Color(0xFFF5B7B7),
    success = Color(0xFF15803D),
    successTint = Color(0xFFECFDF3),
    successBorder = Color(0xFFA7E3BE),
    warning = Color(0xFFD97706),
    switchOffTrack = Color(0xFFCFD5DA),
    switchThumb = Color(0xFFFFFFFF),
)

private val DarkSilenceColors = SilenceColors(
    isDark = true,
    chassisBg = Color(0xFF0E1013),
    surfaceCard = Color(0xFF181C21),
    surfaceRecessed = Color(0xFF12151A),
    borderHairline = Color(0xFF2B313A),
    borderStrong = Color(0xFF3C4450),
    carbonPanel = Color(0xFF1F242C),
    carbonPanelElevated = Color(0xFF2B313C),
    carbonPanelBorder = Color(0xFF434C5A),
    carbonGridLine = Color(0xFF2B323D),
    signalOrange = Color(0xFFFF5A26),
    signalOrangeTint = Color(0xFF2E1A14),
    signalOrangeBorder = Color(0xFF7A3520),
    textPrimary = Color(0xFFF3F4F6),
    textSecondary = Color(0xFF9CA3AF),
    textMuted = Color(0xFF6B7280),
    textOnCarbon = Color(0xFFFFFFFF),
    textOnCarbonMuted = Color(0xFFA7B0BC),
    danger = Color(0xFFEF4444),
    dangerTint = Color(0xFF2E1517),
    dangerBorder = Color(0xFF7F1D1D),
    success = Color(0xFF22C55E),
    successTint = Color(0xFF12281B),
    successBorder = Color(0xFF1E5A35),
    warning = Color(0xFFF59E0B),
    switchOffTrack = Color(0xFF333B46),
    switchThumb = Color(0xFFFFFFFF),
)

val LocalSilenceColors = staticCompositionLocalOf { LightSilenceColors }

object SilenceThemeTokens {
    val colors: SilenceColors
        @Composable
        get() = LocalSilenceColors.current
}

private val PrecisionTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.5.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

private val PrecisionShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(14.dp),
)

@Composable
fun SilenceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkSilenceColors else LightSilenceColors
    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.signalOrange,
            onPrimary = Color.White,
            primaryContainer = palette.signalOrangeTint,
            onPrimaryContainer = palette.signalOrange,
            secondary = palette.carbonPanelElevated,
            onSecondary = palette.textOnCarbon,
            secondaryContainer = palette.surfaceRecessed,
            onSecondaryContainer = palette.textPrimary,
            background = palette.chassisBg,
            onBackground = palette.textPrimary,
            surface = palette.surfaceCard,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceRecessed,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.borderHairline,
            outlineVariant = palette.borderHairline,
            error = palette.danger,
            onError = Color.White,
            errorContainer = palette.dangerTint,
            onErrorContainer = palette.danger,
        )
    } else {
        lightColorScheme(
            primary = palette.signalOrange,
            onPrimary = Color.White,
            primaryContainer = palette.signalOrangeTint,
            onPrimaryContainer = palette.signalOrange,
            secondary = palette.carbonPanel,
            onSecondary = palette.textOnCarbon,
            secondaryContainer = palette.surfaceRecessed,
            onSecondaryContainer = palette.textPrimary,
            background = palette.chassisBg,
            onBackground = palette.textPrimary,
            surface = palette.surfaceCard,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceRecessed,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.borderHairline,
            outlineVariant = palette.borderHairline,
            error = palette.danger,
            onError = Color.White,
            errorContainer = palette.dangerTint,
            onErrorContainer = palette.danger,
        )
    }

    CompositionLocalProvider(LocalSilenceColors provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = PrecisionTypography,
            shapes = PrecisionShapes,
            content = content,
        )
    }
}
