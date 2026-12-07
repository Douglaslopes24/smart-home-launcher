package br.smarthome.launcher.model

/** Tipos que o usuário pode adicionar pelo editor. Só entram aqui widgets que funcionam. */
enum class WidgetKind(val label: String, val description: String) {
    CLOCK("Relógio", "Digital ou analógico, 12/24 h, segundos e data"),
    DATE("Data", "Dia da semana, dia e mês"),
    CONNECTIVITY("Conexão", "Rede do aparelho e conexão com o Home Assistant"),
    TEXT("Texto", "Rótulo livre para organizar a tela"),
}

object WidgetCatalog {

    fun kindOf(spec: WidgetSpec): WidgetKind = when (spec) {
        is ClockSpec -> WidgetKind.CLOCK
        is DateSpec -> WidgetKind.DATE
        is ConnectivitySpec -> WidgetKind.CONNECTIVITY
        is TextSpec -> WidgetKind.TEXT
    }

    fun defaultSpec(kind: WidgetKind): WidgetSpec = when (kind) {
        WidgetKind.CLOCK -> ClockSpec()
        WidgetKind.DATE -> DateSpec()
        WidgetKind.CONNECTIVITY -> ConnectivitySpec()
        WidgetKind.TEXT -> TextSpec()
    }

    /** Relógio, data e texto ficam melhores soltos sobre o fundo; cartões de estado, em vidro. */
    fun defaultStyle(kind: WidgetKind): WidgetStyle = when (kind) {
        WidgetKind.CLOCK, WidgetKind.DATE, WidgetKind.TEXT -> WidgetStyle(showBackground = false)
        WidgetKind.CONNECTIVITY -> WidgetStyle()
    }

    /** Tamanho inicial (largura, altura) em frações da tela. */
    fun defaultSize(kind: WidgetKind, orientation: ScreenOrientation): Pair<Float, Float> {
        val portrait = orientation == ScreenOrientation.PORTRAIT
        return when (kind) {
            WidgetKind.CLOCK -> if (portrait) 0.80f to 0.18f else 0.45f to 0.36f
            WidgetKind.DATE -> if (portrait) 0.80f to 0.07f else 0.45f to 0.12f
            WidgetKind.CONNECTIVITY -> if (portrait) 0.88f to 0.12f else 0.38f to 0.22f
            WidgetKind.TEXT -> if (portrait) 0.60f to 0.06f else 0.32f to 0.10f
        }
    }

    /**
     * Novo widget centralizado na página. Se já houver um exatamente no mesmo lugar (dois
     * "adicionar" seguidos), desloca em escada para o novo não ficar escondido sob o anterior.
     */
    fun create(kind: WidgetKind, id: String, page: Page): Widget {
        fun place(orientation: ScreenOrientation): Frame {
            val (w, h) = defaultSize(kind, orientation)
            var frame = Frame((1f - w) / 2f, (1f - h) / 2f, w, h)
            val taken = page.widgets.map { it.frame(orientation) }
            var step = 0
            while (step < 10 && taken.any { it.x.near(frame.x) && it.y.near(frame.y) }) {
                frame = frame.copy(x = frame.x + 0.03f, y = frame.y + 0.03f).clamped()
                step++
            }
            return frame
        }
        return Widget(
            id = id,
            portrait = place(ScreenOrientation.PORTRAIT),
            landscape = place(ScreenOrientation.LANDSCAPE),
            spec = defaultSpec(kind),
            style = defaultStyle(kind),
        )
    }

    private fun Float.near(other: Float) = kotlin.math.abs(this - other) < 0.005f
}
