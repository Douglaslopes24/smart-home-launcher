package br.smarthome.launcher.model

import java.util.UUID

/** Layout inicial do primeiro uso: só elementos que funcionam sem configuração nenhuma. */
object DefaultLayouts {

    fun newId(): String = UUID.randomUUID().toString()

    fun document(): LayoutDocument {
        val profile = profile("Principal")
        return LayoutDocument(activeProfileId = profile.id, profiles = listOf(profile))
    }

    fun profile(name: String): Profile =
        Profile(id = newId(), name = name, pages = listOf(homePage()))

    fun emptyPage(name: String): Page = Page(id = newId(), name = name)

    private fun homePage(): Page = Page(
        id = newId(),
        name = "Início",
        widgets = listOf(
            Widget(
                id = newId(),
                portrait = Frame(0.06f, 0.07f, 0.88f, 0.20f),
                landscape = Frame(0.04f, 0.08f, 0.50f, 0.42f),
                spec = ClockSpec(style = ClockStyle.DIGITAL_THIN),
                style = WidgetStyle(showBackground = false),
            ),
            Widget(
                id = newId(),
                portrait = Frame(0.06f, 0.27f, 0.88f, 0.07f),
                landscape = Frame(0.04f, 0.50f, 0.50f, 0.12f),
                spec = DateSpec(),
                style = WidgetStyle(showBackground = false),
            ),
            Widget(
                id = newId(),
                portrait = Frame(0.06f, 0.37f, 0.88f, 0.12f),
                landscape = Frame(0.58f, 0.08f, 0.38f, 0.22f),
                spec = ConnectivitySpec(),
            ),
        ),
    )
}
