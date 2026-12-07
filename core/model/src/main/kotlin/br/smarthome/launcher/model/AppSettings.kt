package br.smarthome.launcher.model

import kotlinx.serialization.Serializable

/**
 * Configurações globais do aparelho (não dependem do perfil ativo).
 * Segredos — como o token do Home Assistant — NUNCA ficam aqui: vão para o SecretStore.
 */
@Serializable
data class AppSettings(
    val launcher: LauncherBehavior = LauncherBehavior(),
    val homeAssistant: HomeAssistantSettings = HomeAssistantSettings(),
)

/** Servidor Home Assistant. O token fica no cofre (Android Keystore), não aqui. */
@Serializable
data class HomeAssistantSettings(
    /** Ex.: http://192.168.0.10:8123 — usado na rede de casa. */
    val localUrl: String = "",
    /** Ex.: https://minhacasa.duckdns.org ou o endereço do Nabu Casa — usado fora de casa. */
    val remoteUrl: String = "",
    /** No Wi-Fi/Ethernet tenta o endereço local primeiro. */
    val preferLocalOnWifi: Boolean = true,
    /** Entidades escolhidas na tela de descoberta; aparecem primeiro ao montar widgets. */
    val selectedEntities: Set<String> = emptySet(),
) {
    val isConfigured: Boolean get() = localUrl.isNotBlank() || remoteUrl.isNotBlank()
}

@Serializable
data class LauncherBehavior(
    /** Oculta barras de status e navegação (deslize da borda para revelar). */
    val immersive: Boolean = false,
    /** Impede a tela de apagar enquanto o launcher está visível. */
    val keepScreenOn: Boolean = false,
    val orientation: OrientationLock = OrientationLock.AUTO,
    val showPageIndicator: Boolean = true,
    /** Exibe o "puxador" inferior que abre a gaveta de apps. */
    val showAppDrawerHandle: Boolean = true,
)

enum class OrientationLock(val label: String) {
    AUTO("Automática"),
    PORTRAIT("Retrato"),
    LANDSCAPE("Paisagem"),
}
