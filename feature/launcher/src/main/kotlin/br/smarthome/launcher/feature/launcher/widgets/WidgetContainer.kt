package br.smarthome.launcher.feature.launcher.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import br.smarthome.launcher.designsystem.GlassSurface
import br.smarthome.launcher.designsystem.IconCatalog
import br.smarthome.launcher.designsystem.LauncherTheme
import br.smarthome.launcher.designsystem.toFontFamily
import br.smarthome.launcher.model.FontChoice
import br.smarthome.launcher.model.WidgetDetail
import br.smarthome.launcher.model.WidgetPart
import br.smarthome.launcher.model.WidgetStyle

/** Estilo efetivo de um widget: o que ele definiu, com o resto herdado do tema. */
@Immutable
data class ResolvedWidgetStyle(
    val text: Color,
    val muted: Color,
    val accent: Color,
    val font: FontChoice,
    val fontFamily: FontFamily,
    val fontExplicit: Boolean,
    val textScale: Float,
    /** Partes que o usuário quer ver (ícone, nome, estado, botões, barra, detalhes). */
    val parts: Set<WidgetPart> = WidgetDetail.STANDARD.defaultParts,
    /** Ícone escolhido pelo usuário no lugar do padrão do tipo. */
    val iconOverride: ImageVector? = null,
) {
    fun shows(part: WidgetPart): Boolean = part in parts
}

val LocalWidgetStyle = staticCompositionLocalOf<ResolvedWidgetStyle> { error("Fora de um WidgetContainer") }

@Composable
fun WidgetContainer(style: WidgetStyle, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val theme = LauncherTheme.colors
    val text = style.textColor?.let(::Color) ?: theme.text
    val font = style.font ?: theme.font
    val resolved = ResolvedWidgetStyle(
        text = text,
        muted = if (style.textColor != null) text.copy(alpha = 0.65f) else theme.textMuted,
        accent = style.accentColor?.let(::Color) ?: theme.accent,
        font = font,
        fontFamily = font.toFontFamily(),
        fontExplicit = style.font != null,
        textScale = style.textScale,
        parts = style.visibleParts,
        iconOverride = IconCatalog.icon(style.icon),
    )
    val radius = (style.cornerRadiusDp ?: theme.cornerRadius.value).dp
    val padding = (style.paddingDp ?: if (style.showBackground) 16f else 4f).dp
    CompositionLocalProvider(LocalWidgetStyle provides resolved) {
        GlassSurface(
            modifier = modifier.graphicsLayer { alpha = style.opacity.coerceIn(0.1f, 1f) },
            shape = RoundedCornerShape(radius),
            backgroundAlpha = style.backgroundAlpha,
            showBackground = style.showBackground,
            contentPadding = PaddingValues(padding),
        ) {
            Box(Modifier.fillMaxSize(), content = content)
        }
    }
}
