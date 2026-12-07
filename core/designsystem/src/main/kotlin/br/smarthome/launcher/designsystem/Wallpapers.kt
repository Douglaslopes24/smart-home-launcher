package br.smarthome.launcher.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import br.smarthome.launcher.model.CropRect
import br.smarthome.launcher.model.Wallpaper
import br.smarthome.launcher.model.WallpaperKind
import br.smarthome.launcher.model.WallpaperMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Fundo desenhado pelo próprio app (sem arquivo: escala para qualquer tela). */
class BuiltinWallpaper(val id: String, val label: String, val draw: DrawScope.() -> Unit)

private fun DrawScope.base(from: Color, to: Color) =
    drawRect(Brush.linearGradient(listOf(from, to), start = Offset.Zero, end = Offset(size.width, size.height)))

/** Brilho difuso: [cx], [cy] e [radius] em frações da tela. */
private fun DrawScope.glow(color: Color, cx: Float, cy: Float, radius: Float, alpha: Float) {
    val r = size.maxDimension * radius
    val center = Offset(size.width * cx, size.height * cy)
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center = center, radius = r), radius = r, center = center)
}

object BuiltinWallpapers {
    val all: List<BuiltinWallpaper> = listOf(
        BuiltinWallpaper("aurora", "Aurora") {
            base(Color(0xFF060A18), Color(0xFF0A1430))
            glow(Color(0xFF14B8A6), 0.15f, 0.22f, 0.7f, 0.55f)
            glow(Color(0xFF7C3AED), 0.95f, 0.45f, 0.65f, 0.5f)
            glow(Color(0xFF0EA5E9), 0.35f, 1.0f, 0.75f, 0.35f)
        },
        BuiltinWallpaper("oceano", "Oceano") {
            base(Color(0xFF031526), Color(0xFF06304F))
            glow(Color(0xFF22D3EE), 0.8f, 0.15f, 0.6f, 0.45f)
            glow(Color(0xFF1D4ED8), 0.1f, 0.85f, 0.8f, 0.55f)
        },
        BuiltinWallpaper("por_do_sol", "Pôr do sol") {
            base(Color(0xFF1E1036), Color(0xFF3B1530))
            glow(Color(0xFFF97316), 0.5f, 1.05f, 0.8f, 0.7f)
            glow(Color(0xFFDB2777), 0.05f, 0.45f, 0.6f, 0.45f)
            glow(Color(0xFFFBBF24), 0.85f, 0.9f, 0.45f, 0.35f)
        },
        BuiltinWallpaper("floresta", "Floresta") {
            base(Color(0xFF04140D), Color(0xFF0B2418))
            glow(Color(0xFF22C55E), 0.2f, 0.3f, 0.6f, 0.35f)
            glow(Color(0xFF84CC16), 0.9f, 0.85f, 0.6f, 0.3f)
        },
        BuiltinWallpaper("ametista", "Ametista") {
            base(Color(0xFF120A24), Color(0xFF221040))
            glow(Color(0xFFA855F7), 0.75f, 0.2f, 0.65f, 0.5f)
            glow(Color(0xFFEC4899), 0.2f, 0.9f, 0.6f, 0.4f)
        },
        BuiltinWallpaper("brasa", "Brasa") {
            base(Color(0xFF0A0505), Color(0xFF1A0806))
            glow(Color(0xFFEF4444), 0.15f, 0.85f, 0.6f, 0.45f)
            glow(Color(0xFFF59E0B), 0.85f, 0.25f, 0.5f, 0.35f)
        },
        BuiltinWallpaper("grafite", "Grafite") {
            base(Color(0xFF0B0C0F), Color(0xFF1A1D23))
            glow(Color(0xFF94A3B8), 0.8f, 0.1f, 0.6f, 0.18f)
            glow(Color(0xFF64748B), 0.1f, 0.95f, 0.6f, 0.15f)
        },
        BuiltinWallpaper("nevoa", "Névoa") {
            base(Color(0xFFDCE3EC), Color(0xFFB8C4D3))
            glow(Color(0xFFFFFFFF), 0.25f, 0.2f, 0.6f, 0.7f)
            glow(Color(0xFF93C5FD), 0.9f, 0.85f, 0.6f, 0.45f)
        },
    )

    fun find(id: String): BuiltinWallpaper = all.firstOrNull { it.id == id } ?: all.first()

    /** Desenha o fundo numa imagem (usada para enquadrar, ajustar e desfocar como uma foto). */
    fun render(id: String, width: Int, height: Int): ImageBitmap {
        val image = ImageBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1))
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(image.width.toFloat(), image.height.toFloat())) {
            find(id).draw(this)
        }
        return image
    }
}

/** Desfoque do vidro dos cartões (independe do desfoque do fundo). */
private val GLASS_BLUR = 28.dp

/** Desfoque máximo do fundo (ajuste em 100%). */
private val MAX_BLUR = 40.dp

/**
 * Papel de parede com enquadramento, brilho, contraste, desfoque e sobreposição escura, que
 * também publica o "vidro" ([LocalBackdrop]) para os cartões do [content].
 *
 * [image] é a foto já carregada (tipo [WallpaperKind.IMAGE]); enquanto não chega, vale o fundo do tema.
 * O desfoque é calculado em segundo plano numa cópia reduzida (1/4 da tela para o fundo, 1/8 para
 * o vidro) — funciona do Android 8 em diante e não custa nada por quadro.
 */
@Composable
fun WallpaperBackground(
    wallpaper: Wallpaper,
    image: ImageBitmap?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LauncherTheme.colors
    BoxWithConstraints(modifier) {
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val source: ImageBitmap? = when (wallpaper.kind) {
            WallpaperKind.THEME -> null
            WallpaperKind.BUILTIN -> remember(wallpaper.builtinId, w, h) {
                if (w > 0 && h > 0) BuiltinWallpapers.render(wallpaper.builtinId, w / 2, h / 2) else null
            }
            WallpaperKind.IMAGE -> image
        }
        if (source == null || w <= 0 || h <= 0) {
            Box(Modifier.fillMaxSize().launcherBackground(colors), content = content)
            return@BoxWithConstraints
        }

        val density = LocalDensity.current
        val crop = WallpaperMath.crop(source.width.toFloat(), source.height.toFloat(), w.toFloat(), h.toFloat(), wallpaper.zoom, wallpaper.focusX, wallpaper.focusY)
        val filter = remember(wallpaper.brightness, wallpaper.contrast) {
            WallpaperMath.adjustmentMatrix(wallpaper.brightness, wallpaper.contrast)?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }
        }
        val blurPx = wallpaper.blur.coerceIn(0f, 1f) * with(density) { MAX_BLUR.toPx() }
        val glassPx = maxOf(blurPx, with(density) { GLASS_BLUR.toPx() })

        val makeBlurred = {
            if (blurPx < 1f) null else composite(source, crop, filter, w / 4, h / 4, dim = 0f, blurRadius = (blurPx / 4).roundToInt())
        }
        val makeGlass = { composite(source, crop, filter, w / 8, h / 8, dim = wallpaper.dim, blurRadius = (glassPx / 8).roundToInt()) }
        val blurred: ImageBitmap?
        val glass: ImageBitmap?
        if (LocalInspectionMode.current) {
            // Capturas de tela e pré-visualizações: calcula na hora, para o resultado aparecer.
            blurred = remember(source, crop, filter, blurPx, w, h) { makeBlurred() }
            glass = remember(source, crop, filter, glassPx, wallpaper.dim, w, h) { makeGlass() }
        } else {
            // Em segundo plano, mantendo o último resultado enquanto calcula o próximo (sem piscar).
            var asyncBlurred by remember { mutableStateOf<ImageBitmap?>(null) }
            var asyncGlass by remember { mutableStateOf<ImageBitmap?>(null) }
            LaunchedEffect(source, crop, filter, blurPx, w, h) { asyncBlurred = withContext(Dispatchers.Default) { makeBlurred() } }
            LaunchedEffect(source, crop, filter, glassPx, wallpaper.dim, w, h) { asyncGlass = withContext(Dispatchers.Default) { makeGlass() } }
            blurred = asyncBlurred
            glass = asyncGlass
        }

        // Posição do fundo na janela; lida na hora de desenhar cada cartão.
        val origin = remember { mutableStateOf(Offset.Zero) }
        val backdrop = remember(glass, w, h) {
            glass?.let { g ->
                object : Backdrop {
                    override fun DrawScope.drawBehindCard(origin: Offset) {
                        val offset = originState(origin)
                        drawImage(g, dstOffset = IntOffset(offset.x.roundToInt(), offset.y.roundToInt()), dstSize = IntSize(w, h), filterQuality = FilterQuality.Low)
                    }

                    private fun originState(card: Offset) = origin.value - card
                }
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { origin.value = it.positionInRoot() }
                .drawBehind {
                    if (blurred != null) {
                        drawImage(blurred, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low)
                    } else {
                        drawImage(
                            source,
                            srcOffset = IntOffset(crop.left.roundToInt(), crop.top.roundToInt()),
                            srcSize = IntSize(crop.width.roundToInt().coerceAtLeast(1), crop.height.roundToInt().coerceAtLeast(1)),
                            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                            colorFilter = filter,
                            filterQuality = FilterQuality.Medium,
                        )
                    }
                    if (wallpaper.dim > 0f) drawRect(Color.Black.copy(alpha = wallpaper.dim.coerceIn(0f, Wallpaper.MAX_DIM)))
                },
        ) {
            CompositionLocalProvider(LocalBackdrop provides backdrop) { content() }
        }
    }
}

/** Recorte + cor + escurecimento numa imagem [outW]×[outH], desfocada com [blurRadius] px. */
private fun composite(source: ImageBitmap, crop: CropRect, filter: ColorFilter?, outW: Int, outH: Int, dim: Float, blurRadius: Int): ImageBitmap {
    val out = ImageBitmap(outW.coerceAtLeast(1), outH.coerceAtLeast(1))
    val canvas = Canvas(out)
    canvas.drawImageRect(
        source,
        srcOffset = IntOffset(crop.left.roundToInt(), crop.top.roundToInt()),
        srcSize = IntSize(crop.width.roundToInt().coerceAtLeast(1), crop.height.roundToInt().coerceAtLeast(1)),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(out.width, out.height),
        paint = Paint().apply {
            colorFilter = filter
            filterQuality = FilterQuality.Medium
        },
    )
    if (dim > 0f) {
        canvas.drawRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), Paint().apply { color = Color.Black.copy(alpha = dim.coerceIn(0f, Wallpaper.MAX_DIM)) })
    }
    if (blurRadius >= 1) {
        val pixels = IntArray(out.width * out.height)
        out.readPixels(pixels)
        WallpaperMath.boxBlur(pixels, out.width, out.height, blurRadius)
        out.asAndroidBitmap().setPixels(pixels, 0, out.width, 0, 0, out.width, out.height)
    }
    return out
}
