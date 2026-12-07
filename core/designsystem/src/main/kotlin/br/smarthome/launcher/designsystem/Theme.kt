package br.smarthome.launcher.designsystem

import android.graphics.Typeface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.smarthome.launcher.model.FontChoice
import br.smarthome.launcher.model.ThemeMode
import br.smarthome.launcher.model.ThemeSettings

/** Paleta resolvida do tema ativo. Todos os componentes leem daqui, nunca de cores soltas. */
@Immutable
data class LauncherColors(
    val isDark: Boolean,
    val background: Color,
    val backgroundGlow: Color,
    val card: Color,
    val cardHighlight: Color,
    val cardBorder: Color,
    val text: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val success: Color = Color(0xFF34D399),
    val warning: Color = Color(0xFFFBBF24),
    val danger: Color = Color(0xFFF87171),
    val cardAlpha: Float,
    val cornerRadius: Dp,
    val font: FontChoice,
)

val LocalLauncherColors = staticCompositionLocalOf { resolveColors(ThemeSettings()) }

object LauncherTheme {
    val colors: LauncherColors
        @Composable get() = LocalLauncherColors.current
}

fun resolveColors(theme: ThemeSettings): LauncherColors {
    val accent = Color(theme.accent)
    val onAccent = if (accent.luminance() > 0.45f) Color(0xFF0B0C0F) else Color.White
    val base = when (theme.mode) {
        ThemeMode.DARK -> LauncherColors(
            isDark = true,
            background = Color(0xFF0A0B0E),
            backgroundGlow = Color(0xFF1A1E26),
            card = Color(0xFF1A1D23),
            cardHighlight = Color.White.copy(alpha = 0.07f),
            cardBorder = Color.White.copy(alpha = 0.10f),
            text = Color(0xFFF2F4F7),
            textMuted = Color(0xFF9AA3AF),
            accent = accent, onAccent = onAccent,
            cardAlpha = theme.cardAlpha, cornerRadius = theme.cornerRadiusDp.dp, font = theme.font,
        )
        ThemeMode.AMOLED -> LauncherColors(
            isDark = true,
            background = Color.Black,
            backgroundGlow = Color.Black,
            card = Color(0xFF101114),
            cardHighlight = Color.White.copy(alpha = 0.05f),
            cardBorder = Color.White.copy(alpha = 0.08f),
            text = Color(0xFFEDEFF2),
            textMuted = Color(0xFF8B929C),
            accent = accent, onAccent = onAccent,
            cardAlpha = theme.cardAlpha, cornerRadius = theme.cornerRadiusDp.dp, font = theme.font,
        )
        ThemeMode.LIGHT -> LauncherColors(
            isDark = false,
            background = Color(0xFFE9ECF1),
            backgroundGlow = Color(0xFFFFFFFF),
            card = Color(0xFFFFFFFF),
            cardHighlight = Color.White.copy(alpha = 0.5f),
            cardBorder = Color.Black.copy(alpha = 0.07f),
            text = Color(0xFF14171C),
            textMuted = Color(0xFF5B6472),
            accent = accent, onAccent = onAccent,
            cardAlpha = theme.cardAlpha, cornerRadius = theme.cornerRadiusDp.dp, font = theme.font,
        )
        ThemeMode.CUSTOM -> {
            val bg = Color(theme.customBackground)
            val dark = bg.luminance() < 0.4f
            val text = Color(theme.customText)
            LauncherColors(
                isDark = dark,
                background = bg,
                backgroundGlow = if (dark) Color.White.copy(alpha = 0.06f).compositeOver(bg) else Color.White,
                card = Color(theme.customCard),
                cardHighlight = Color.White.copy(alpha = if (dark) 0.07f else 0.4f),
                cardBorder = (if (dark) Color.White else Color.Black).copy(alpha = 0.09f),
                text = text,
                textMuted = text.copy(alpha = 0.62f),
                accent = accent, onAccent = onAccent,
                cardAlpha = theme.cardAlpha, cornerRadius = theme.cornerRadiusDp.dp, font = theme.font,
            )
        }
    }
    return base
}

private fun Color.compositeOver(background: Color): Color {
    val a = alpha
    return Color(
        red = red * a + background.red * (1 - a),
        green = green * a + background.green * (1 - a),
        blue = blue * a + background.blue * (1 - a),
        alpha = 1f,
    )
}

private val typefaceCache = HashMap<FontChoice, FontFamily>()

/** Fontes do próprio sistema: nenhum arquivo de fonte embarcado, nenhum download. */
fun FontChoice.toFontFamily(): FontFamily = synchronized(typefaceCache) {
    typefaceCache.getOrPut(this) {
        when (this) {
            FontChoice.SANS -> FontFamily.SansSerif
            FontChoice.SANS_THIN -> FontFamily(Typeface.create("sans-serif-thin", Typeface.NORMAL))
            FontChoice.SANS_LIGHT -> FontFamily(Typeface.create("sans-serif-light", Typeface.NORMAL))
            FontChoice.SANS_MEDIUM -> FontFamily(Typeface.create("sans-serif-medium", Typeface.NORMAL))
            FontChoice.SANS_BLACK -> FontFamily(Typeface.create("sans-serif-black", Typeface.NORMAL))
            FontChoice.CONDENSED -> FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL))
            FontChoice.SERIF -> FontFamily.Serif
            FontChoice.MONO -> FontFamily.Monospace
        }
    }
}

private fun typography(family: FontFamily): Typography {
    val base = Typography()
    fun TextStyle.f() = copy(fontFamily = family)
    return Typography(
        displayLarge = base.displayLarge.f().copy(fontWeight = FontWeight.Light),
        displayMedium = base.displayMedium.f().copy(fontWeight = FontWeight.Light),
        displaySmall = base.displaySmall.f(),
        headlineLarge = base.headlineLarge.f().copy(fontWeight = FontWeight.Medium),
        headlineMedium = base.headlineMedium.f().copy(fontWeight = FontWeight.Medium),
        headlineSmall = base.headlineSmall.f().copy(fontWeight = FontWeight.Medium),
        titleLarge = base.titleLarge.f().copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
        titleMedium = base.titleMedium.f().copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.f().copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.f(),
        bodyMedium = base.bodyMedium.f(),
        bodySmall = base.bodySmall.f(),
        labelLarge = base.labelLarge.f().copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp),
        labelMedium = base.labelMedium.f().copy(letterSpacing = 0.6.sp),
        labelSmall = base.labelSmall.f().copy(letterSpacing = 0.8.sp),
    )
}

@Composable
fun LauncherTheme(theme: ThemeSettings, content: @Composable () -> Unit) {
    val colors = remember(theme) { resolveColors(theme) }
    val scheme = remember(colors) {
        if (colors.isDark) {
            darkColorScheme(
                primary = colors.accent, onPrimary = colors.onAccent,
                secondary = colors.accent, onSecondary = colors.onAccent,
                background = colors.background, onBackground = colors.text,
                surface = colors.card, onSurface = colors.text,
                surfaceVariant = colors.card, onSurfaceVariant = colors.textMuted,
                surfaceContainerHigh = colors.card, surfaceContainer = colors.card,
                surfaceContainerHighest = Color.White.copy(alpha = 0.08f).compositeOver(colors.card),
                outline = colors.cardBorder, outlineVariant = colors.cardBorder,
                error = colors.danger,
            )
        } else {
            lightColorScheme(
                primary = colors.accent, onPrimary = colors.onAccent,
                secondary = colors.accent, onSecondary = colors.onAccent,
                background = colors.background, onBackground = colors.text,
                surface = colors.card, onSurface = colors.text,
                surfaceVariant = colors.card, onSurfaceVariant = colors.textMuted,
                surfaceContainerHigh = colors.card, surfaceContainer = colors.card,
                outline = colors.cardBorder, outlineVariant = colors.cardBorder,
                error = colors.danger,
            )
        }
    }
    val typography = remember(colors.font) { typography(colors.font.toFontFamily()) }
    CompositionLocalProvider(LocalLauncherColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
