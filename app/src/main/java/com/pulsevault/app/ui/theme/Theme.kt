package com.pulsevault.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.pulsevault.app.data.settings.AppThemeMode

@Immutable
data class PulseVaultPalette(
    val isDark: Boolean,
    val gradientStops: List<Color>,
    val cardSurface: Color,
    val cardSubtle: Color,
    val hairline: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val onGradientPrimary: Color,
    val onGradientSecondary: Color,
    val onGradientPillBg: Color,
    val accent: Color,
    val accentContainer: Color,
    val positiveText: Color,
    val positiveBg: Color,
    val warningText: Color,
    val warningBg: Color,
    val dangerText: Color,
    val dangerBg: Color,
    val hrActiveBar: Color,
    val hrMidBar: Color,
    val hrTailBar: Color,
    val ringCardio: Color,
    val ringStrength: Color,
    val ringFlexibility: Color,
    val navBarSurface: Color,
    val backgroundBrush: Brush = Brush.verticalGradient(gradientStops)
)

private val LavenderLightPalette = PulseVaultPalette(
    isDark = false,
    gradientStops = listOf(LavenderTop, LavenderUpperMid, LavenderLowerMid, LavenderBottom),
    cardSurface = LavenderCardWhite,
    cardSubtle = LavenderCardSubtle,
    hairline = LavenderHairline,
    inkPrimary = InkPrimary,
    inkSecondary = InkSecondary,
    inkMuted = InkMuted,
    onGradientPrimary = Color.White,
    onGradientSecondary = Color(0xFFF3EDF8),
    onGradientPillBg = Color.White.copy(alpha = 0.22f),
    accent = VioletPrimary,
    accentContainer = VioletSoftContainer,
    positiveText = WellnessGreenText,
    positiveBg = WellnessGreenBg,
    warningText = WellnessAmberText,
    warningBg = WellnessAmberBg,
    dangerText = WellnessRedText,
    dangerBg = WellnessRedBg,
    hrActiveBar = RoseActive,
    hrMidBar = RoseMid,
    hrTailBar = RoseTail,
    ringCardio = RingCardio,
    ringStrength = RingStrength,
    ringFlexibility = RingFlexibility,
    navBarSurface = Color(0xFFFAF7FC)
)

private val DarkMinimalPalette = PulseVaultPalette(
    isDark = true,
    gradientStops = listOf(ObsidianBackground, ObsidianBackground),
    cardSurface = GraphiteSurface,
    cardSubtle = SlateSurfaceVariant,
    hairline = HairlineBorder,
    inkPrimary = TextPrimary,
    inkSecondary = TextSecondary,
    inkMuted = TextMuted,
    onGradientPrimary = TextPrimary,
    onGradientSecondary = TextSecondary,
    onGradientPillBg = SlateSurfaceVariant,
    accent = TealAccent,
    accentContainer = TealAccentContainer,
    positiveText = StatusGreen,
    positiveBg = StatusGreen.copy(alpha = 0.16f),
    warningText = StatusAmber,
    warningBg = StatusAmber.copy(alpha = 0.16f),
    dangerText = StatusRed,
    dangerBg = StatusRed.copy(alpha = 0.16f),
    hrActiveBar = RoseActive,
    hrMidBar = RoseMid.copy(alpha = 0.7f),
    hrTailBar = Color(0xFF2B3444),
    ringCardio = Color(0xFFA78BFA),
    ringStrength = Color(0xFFF472B6),
    ringFlexibility = TealAccent,
    navBarSurface = GraphiteSurface
)

val LocalPulseVaultColors = staticCompositionLocalOf { LavenderLightPalette }

private val LavenderLightColorScheme = lightColorScheme(
    primary = VioletPrimary,
    onPrimary = Color.White,
    primaryContainer = VioletSoftContainer,
    onPrimaryContainer = InkPrimary,
    secondary = InkSecondary,
    onSecondary = Color.White,
    background = LavenderBottom,
    onBackground = InkPrimary,
    surface = LavenderCardWhite,
    onSurface = InkPrimary,
    surfaceVariant = LavenderCardSubtle,
    onSurfaceVariant = InkSecondary,
    outline = LavenderHairline,
    outlineVariant = LavenderHairline,
    error = WellnessRedText,
    onError = Color.White
)

private val PulseVaultDarkColorScheme = darkColorScheme(
    primary = TealAccent,
    onPrimary = ObsidianBackground,
    primaryContainer = TealAccentContainer,
    onPrimaryContainer = TealAccent,
    secondary = TextSecondary,
    onSecondary = ObsidianBackground,
    background = ObsidianBackground,
    onBackground = TextPrimary,
    surface = GraphiteSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder,
    error = StatusRed,
    onError = ObsidianBackground
)

@Composable
fun PulseVaultTheme(
    themeMode: AppThemeMode = AppThemeMode.LAVENDER_LIGHT,
    content: @Composable () -> Unit
) {
    val palette = if (themeMode == AppThemeMode.DARK_MINIMAL) {
        DarkMinimalPalette
    } else {
        LavenderLightPalette
    }
    val colorScheme = if (themeMode == AppThemeMode.DARK_MINIMAL) {
        PulseVaultDarkColorScheme
    } else {
        LavenderLightColorScheme
    }
    CompositionLocalProvider(LocalPulseVaultColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PulseVaultTypography,
            content = content
        )
    }
}
