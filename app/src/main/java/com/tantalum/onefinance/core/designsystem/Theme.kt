package com.tantalum.onefinance.core.designsystem

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tantalum.onefinance.data.prefs.ThemeMode

/* Dealt palette "white-link-blue" (design-taste skill), dark variant derived. */
private val Ink = Color(0xFF111111)
private val Blue = Color(0xFF1A4BE0)

private val LightColors = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3E9FC),
    onPrimaryContainer = Color(0xFF0B2475),
    secondary = Color(0xFF4A5466),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9ECF2),
    onSecondaryContainer = Color(0xFF1B2230),
    tertiary = Color(0xFF0E7C66),
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF4F4F4),
    onSurfaceVariant = Color(0xFF5D6168),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8F8F8),
    surfaceContainer = Color(0xFFF4F4F4),
    surfaceContainerHigh = Color(0xFFEEEEEF),
    surfaceContainerHighest = Color(0xFFE7E7E9),
    outline = Color(0xFFC9CBD0),
    outlineVariant = Color(0xFFE3E4E7),
    error = Color(0xFFC62E24),
    inverseSurface = Color(0xFF1C1D21),
    inverseOnSurface = Color(0xFFF2F2F3),
    inversePrimary = Color(0xFF9CB2FF),
    scrim = Color(0xFF000000),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FA8FF),
    onPrimary = Color(0xFF07215F),
    primaryContainer = Color(0xFF1F3A8F),
    onPrimaryContainer = Color(0xFFDCE4FF),
    secondary = Color(0xFFB7C0D1),
    onSecondary = Color(0xFF212938),
    secondaryContainer = Color(0xFF2A303B),
    onSecondaryContainer = Color(0xFFDDE2EC),
    tertiary = Color(0xFF5BD3B5),
    background = Color(0xFF0E0F12),
    onBackground = Color(0xFFECEDEF),
    surface = Color(0xFF0E0F12),
    onSurface = Color(0xFFECEDEF),
    surfaceVariant = Color(0xFF20232A),
    onSurfaceVariant = Color(0xFFA6AAB3),
    surfaceContainerLowest = Color(0xFF0A0B0D),
    surfaceContainerLow = Color(0xFF131418),
    surfaceContainer = Color(0xFF17191E),
    surfaceContainerHigh = Color(0xFF1D2026),
    surfaceContainerHighest = Color(0xFF25282F),
    outline = Color(0xFF454A54),
    outlineVariant = Color(0xFF2B2F37),
    error = Color(0xFFFF8A80),
    inverseSurface = Color(0xFFECEDEF),
    inverseOnSurface = Color(0xFF1C1D21),
    inversePrimary = Blue,
    scrim = Color(0xFF000000),
)

/** Colours Material does not model: money direction and chart series. */
@Immutable
data class FinanceColors(
    val income: Color,
    val expense: Color,
    val transfer: Color,
    val incomeContainer: Color,
    val expenseContainer: Color,
    val chartPalette: List<Color>,
)

private val LightFinance = FinanceColors(
    income = Color(0xFF1E8E5A), expense = Color(0xFFD1453B), transfer = Color(0xFF5D6168),
    incomeContainer = Color(0xFFE2F4EA), expenseContainer = Color(0xFFFBE6E4),
    chartPalette = listOf(Blue, Color(0xFF1E8E5A), Color(0xFFE0A030), Color(0xFFD1453B), Color(0xFF0E9CB8), Color(0xFF8A8F98)),
)

private val DarkFinance = FinanceColors(
    income = Color(0xFF4CC38A), expense = Color(0xFFFF7A6E), transfer = Color(0xFFA6AAB3),
    incomeContainer = Color(0xFF15311F), expenseContainer = Color(0xFF3A1B18),
    chartPalette = listOf(Color(0xFF8FA8FF), Color(0xFF4CC38A), Color(0xFFF2C063), Color(0xFFFF7A6E), Color(0xFF55C8E0), Color(0xFFA6AAB3)),
)

val LocalFinanceColors = staticCompositionLocalOf { LightFinance }

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun OneFinanceTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    // Remembered because dynamic schemes are new, unequal instances on every call, which would restart
    // the cross-fade each frame. The configuration changes when the wallpaper palette does.
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val scheme: ColorScheme = androidx.compose.runtime.remember(dynamicColor, dark, context, configuration) {
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            dark -> DarkColors
            else -> LightColors
        }
    }
    // Status/navigation bar icons follow the app theme, not the system theme.
    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) androidx.compose.runtime.SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    val (shownScheme, shownFinance) = animatedColors(scheme, if (dark) DarkFinance else LightFinance)
    CompositionLocalProvider(LocalFinanceColors provides shownFinance) {
        MaterialTheme(colorScheme = shownScheme, typography = AppTypography, shapes = AppShapes, content = content)
    }
}

object FinanceTheme {
    val colors: FinanceColors @Composable get() = LocalFinanceColors.current
}

/**
 * User-picked (or imported 1.x random) colours can be too pale on white or too dark on black.
 * Returns a variant with enough contrast for text/icons on the current background.
 */
@Composable
fun Color.readable(): Color {
    val bg = MaterialTheme.colorScheme.background
    val dark = bg.luminance() < 0.5f
    val l = luminance()
    return when {
        !dark && l > 0.45f -> lerp(this, Color.Black, ((l - 0.45f) / 0.55f).coerceIn(0.25f, 0.6f))
        dark && l < 0.12f -> lerp(this, Color.White, 0.45f)
        else -> this
    }
}

/**
 * Cross-fades between colour schemes when the theme changes (a 400 ms blend on the standard curve),
 * so switching light/dark, in onboarding or settings, never snaps.
 */
@Composable
private fun animatedColors(target: ColorScheme, targetFinance: FinanceColors): Pair<ColorScheme, FinanceColors> {
    var from by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(target to targetFinance) }
    var to by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(target to targetFinance) }
    val t = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(1f) }
    val shown = if (t.value >= 1f) to else lerpScheme(from.first, to.first, t.value) to lerpFinance(from.second, to.second, t.value)
    if (to.first != target) {
        from = shown
        to = target to targetFinance
    }
    androidx.compose.runtime.LaunchedEffect(to) {
        if (from.first != to.first) {
            t.snapTo(0f)
            t.animateTo(1f, androidx.compose.animation.core.tween(400, easing = Motion.Standard))
        }
    }
    return shown
}

private fun lerpFinance(a: FinanceColors, b: FinanceColors, f: Float) = FinanceColors(
    income = lerp(a.income, b.income, f), expense = lerp(a.expense, b.expense, f), transfer = lerp(a.transfer, b.transfer, f),
    incomeContainer = lerp(a.incomeContainer, b.incomeContainer, f), expenseContainer = lerp(a.expenseContainer, b.expenseContainer, f),
    chartPalette = a.chartPalette.zip(b.chartPalette) { x, y -> lerp(x, y, f) },
)

private fun lerpScheme(a: ColorScheme, b: ColorScheme, f: Float): ColorScheme = b.copy(
    primary = lerp(a.primary, b.primary, f), onPrimary = lerp(a.onPrimary, b.onPrimary, f),
    primaryContainer = lerp(a.primaryContainer, b.primaryContainer, f), onPrimaryContainer = lerp(a.onPrimaryContainer, b.onPrimaryContainer, f),
    inversePrimary = lerp(a.inversePrimary, b.inversePrimary, f),
    secondary = lerp(a.secondary, b.secondary, f), onSecondary = lerp(a.onSecondary, b.onSecondary, f),
    secondaryContainer = lerp(a.secondaryContainer, b.secondaryContainer, f), onSecondaryContainer = lerp(a.onSecondaryContainer, b.onSecondaryContainer, f),
    tertiary = lerp(a.tertiary, b.tertiary, f), onTertiary = lerp(a.onTertiary, b.onTertiary, f),
    tertiaryContainer = lerp(a.tertiaryContainer, b.tertiaryContainer, f), onTertiaryContainer = lerp(a.onTertiaryContainer, b.onTertiaryContainer, f),
    background = lerp(a.background, b.background, f), onBackground = lerp(a.onBackground, b.onBackground, f),
    surface = lerp(a.surface, b.surface, f), onSurface = lerp(a.onSurface, b.onSurface, f),
    surfaceVariant = lerp(a.surfaceVariant, b.surfaceVariant, f), onSurfaceVariant = lerp(a.onSurfaceVariant, b.onSurfaceVariant, f),
    surfaceTint = lerp(a.surfaceTint, b.surfaceTint, f),
    inverseSurface = lerp(a.inverseSurface, b.inverseSurface, f), inverseOnSurface = lerp(a.inverseOnSurface, b.inverseOnSurface, f),
    error = lerp(a.error, b.error, f), onError = lerp(a.onError, b.onError, f),
    errorContainer = lerp(a.errorContainer, b.errorContainer, f), onErrorContainer = lerp(a.onErrorContainer, b.onErrorContainer, f),
    outline = lerp(a.outline, b.outline, f), outlineVariant = lerp(a.outlineVariant, b.outlineVariant, f),
    surfaceBright = lerp(a.surfaceBright, b.surfaceBright, f), surfaceDim = lerp(a.surfaceDim, b.surfaceDim, f),
    surfaceContainer = lerp(a.surfaceContainer, b.surfaceContainer, f),
    surfaceContainerHigh = lerp(a.surfaceContainerHigh, b.surfaceContainerHigh, f),
    surfaceContainerHighest = lerp(a.surfaceContainerHighest, b.surfaceContainerHighest, f),
    surfaceContainerLow = lerp(a.surfaceContainerLow, b.surfaceContainerLow, f),
    surfaceContainerLowest = lerp(a.surfaceContainerLowest, b.surfaceContainerLowest, f),
)
