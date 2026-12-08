package br.smarthome.launcher.model

/**
 * Tipos que o usuário pode adicionar pelo editor. Só entram aqui widgets que funcionam.
 * [domains] não vazio = widget do Home Assistant, criado a partir de uma entidade desses domínios.
 */
enum class WidgetKind(val label: String, val description: String, val domains: Set<String> = emptySet()) {
    CLOCK("Relógio", "Digital ou analógico, com data, tempo e saudação"),
    STACK("Cartão combinado", "Relógio, data, tempo, saudação, sensores e texto num cartão só"),
    DATE("Data", "Dia da semana, dia e mês"),
    APPS("Apps", "Atalhos para os apps que você escolher"),
    CONNECTIVITY("Conexão", "Rede do aparelho e conexão com o Home Assistant"),
    TEXT("Texto", "Rótulo livre para organizar a tela"),
    SENSOR("Sensor", "Temperatura, umidade, energia, portas, movimento…", setOf("sensor", "binary_sensor")),
    WEATHER("Tempo", "Condição atual e previsão", setOf("weather")),
    LIGHT("Luz", "Liga, desliga, brilho e cor", setOf("light")),
    CLIMATE("Climatização", "Ar-condicionado e aquecedores", setOf("climate")),
    TOGGLE("Interruptor", "Tomadas, ventiladores, automações e afins", setOf("switch", "input_boolean", "fan", "automation", "humidifier", "siren")),
    ACTION("Cena ou script", "Um toque para executar", setOf("scene", "script", "button", "input_button")),
    COVER("Cortina ou portão", "Abrir, fechar, parar e posição", setOf("cover")),
    MEDIA("Mídia", "TV, som e streaming", setOf("media_player")),
    ALARM("Alarme", "Armar e desarmar, com código", setOf("alarm_control_panel")),
    CAMERA("Câmera", "Imagem ao vivo; toque para tela cheia", setOf("camera")),
    ;

    val needsEntity: Boolean get() = domains.isNotEmpty()
}

object WidgetCatalog {

    fun kindOf(spec: WidgetSpec): WidgetKind = when (spec) {
        is ClockSpec -> WidgetKind.CLOCK
        is StackSpec -> WidgetKind.STACK
        is AppsSpec -> WidgetKind.APPS
        is DateSpec -> WidgetKind.DATE
        is ConnectivitySpec -> WidgetKind.CONNECTIVITY
        is TextSpec -> WidgetKind.TEXT
        is SensorSpec -> WidgetKind.SENSOR
        is WeatherSpec -> WidgetKind.WEATHER
        is LightSpec -> WidgetKind.LIGHT
        is ClimateSpec -> WidgetKind.CLIMATE
        is ToggleSpec -> WidgetKind.TOGGLE
        is ActionSpec -> WidgetKind.ACTION
        is CoverSpec -> WidgetKind.COVER
        is MediaSpec -> WidgetKind.MEDIA
        is AlarmSpec -> WidgetKind.ALARM
        is CameraSpec -> WidgetKind.CAMERA
    }

    /** Tipo de widget mais adequado para uma entidade, pelo domínio. */
    fun kindForDomain(domain: String): WidgetKind? = WidgetKind.entries.firstOrNull { domain in it.domains }

    /** [entityId] é obrigatório para os tipos do Home Assistant. */
    fun defaultSpec(kind: WidgetKind, entityId: String = ""): WidgetSpec = when (kind) {
        WidgetKind.CLOCK -> ClockSpec()
        WidgetKind.STACK -> StackSpec()
        WidgetKind.APPS -> AppsSpec()
        WidgetKind.DATE -> DateSpec()
        WidgetKind.CONNECTIVITY -> ConnectivitySpec()
        WidgetKind.TEXT -> TextSpec()
        WidgetKind.SENSOR -> SensorSpec(entityId)
        WidgetKind.WEATHER -> WeatherSpec(entityId)
        WidgetKind.LIGHT -> LightSpec(entityId)
        WidgetKind.CLIMATE -> ClimateSpec(entityId)
        WidgetKind.TOGGLE -> ToggleSpec(entityId)
        WidgetKind.ACTION -> ActionSpec(entityId)
        WidgetKind.COVER -> CoverSpec(entityId)
        WidgetKind.MEDIA -> MediaSpec(entityId)
        WidgetKind.ALARM -> AlarmSpec(entityId)
        WidgetKind.CAMERA -> CameraSpec(entityId)
    }

    /** Relógio, data e texto ficam melhores soltos sobre o fundo; cartões de estado, em vidro. */
    fun defaultStyle(kind: WidgetKind): WidgetStyle = when (kind) {
        WidgetKind.CLOCK, WidgetKind.DATE, WidgetKind.TEXT -> WidgetStyle(showBackground = false)
        // A imagem vai até a borda do cartão.
        WidgetKind.CAMERA -> WidgetStyle(paddingDp = 0f)
        else -> WidgetStyle()
    }

    /** Tamanho inicial (largura, altura) em frações da tela. */
    fun defaultSize(kind: WidgetKind, orientation: ScreenOrientation): Pair<Float, Float> {
        val portrait = orientation == ScreenOrientation.PORTRAIT
        return when (kind) {
            WidgetKind.CLOCK -> if (portrait) 0.80f to 0.18f else 0.45f to 0.36f
            WidgetKind.STACK -> if (portrait) 0.88f to 0.24f else 0.42f to 0.42f
            WidgetKind.APPS -> if (portrait) 0.88f to 0.14f else 0.42f to 0.22f
            WidgetKind.DATE -> if (portrait) 0.80f to 0.07f else 0.45f to 0.12f
            WidgetKind.CONNECTIVITY -> if (portrait) 0.88f to 0.12f else 0.38f to 0.22f
            WidgetKind.TEXT -> if (portrait) 0.60f to 0.06f else 0.32f to 0.10f
            WidgetKind.SENSOR, WidgetKind.LIGHT, WidgetKind.TOGGLE, WidgetKind.ACTION, WidgetKind.ALARM ->
                if (portrait) 0.42f to 0.12f else 0.22f to 0.22f
            WidgetKind.COVER -> if (portrait) 0.42f to 0.14f else 0.22f to 0.26f
            WidgetKind.CLIMATE -> if (portrait) 0.88f to 0.16f else 0.36f to 0.30f
            WidgetKind.MEDIA -> if (portrait) 0.88f to 0.14f else 0.40f to 0.26f
            WidgetKind.WEATHER -> if (portrait) 0.88f to 0.20f else 0.40f to 0.36f
            WidgetKind.CAMERA -> if (portrait) 0.88f to 0.22f else 0.40f to 0.40f
        }
    }

    /**
     * Novo widget centralizado na página. Se já houver um exatamente no mesmo lugar (dois
     * "adicionar" seguidos), desloca em escada para o novo não ficar escondido sob o anterior.
     */
    fun create(kind: WidgetKind, id: String, page: Page, entityId: String? = null): Widget {
        require(!kind.needsEntity || !entityId.isNullOrBlank()) { "$kind precisa de uma entidade" }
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
            spec = defaultSpec(kind, entityId.orEmpty()),
            style = defaultStyle(kind),
        )
    }

    /**
     * Partes que fazem sentido em cada tipo (as opções "Mostrar" do editor). Relógio, data,
     * texto, conexão, câmera e cartão combinado têm opções próprias.
     */
    fun parts(kind: WidgetKind): List<WidgetPart> = when (kind) {
        WidgetKind.SENSOR, WidgetKind.ACTION, WidgetKind.ALARM ->
            listOf(WidgetPart.ICON, WidgetPart.NAME, WidgetPart.STATE, WidgetPart.INFO)
        WidgetKind.LIGHT -> WidgetPart.entries
        WidgetKind.TOGGLE, WidgetKind.COVER -> listOf(WidgetPart.ICON, WidgetPart.NAME, WidgetPart.STATE, WidgetPart.CONTROLS, WidgetPart.INFO)
        WidgetKind.CLIMATE -> listOf(WidgetPart.ICON, WidgetPart.NAME, WidgetPart.STATE, WidgetPart.CONTROLS, WidgetPart.INFO)
        WidgetKind.MEDIA -> listOf(WidgetPart.ICON, WidgetPart.NAME, WidgetPart.STATE, WidgetPart.CONTROLS)
        WidgetKind.WEATHER -> listOf(WidgetPart.ICON, WidgetPart.NAME, WidgetPart.STATE, WidgetPart.BAR, WidgetPart.INFO)
        WidgetKind.CLOCK, WidgetKind.STACK, WidgetKind.APPS, WidgetKind.DATE, WidgetKind.CONNECTIVITY, WidgetKind.TEXT, WidgetKind.CAMERA -> emptyList()
    }

    /** O ícone pode ser trocado (tipos com ícone de entidade). */
    fun iconCustomizable(kind: WidgetKind): Boolean = WidgetPart.ICON in parts(kind)

    private fun Float.near(other: Float) = kotlin.math.abs(this - other) < 0.005f
}
