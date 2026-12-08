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
    val editor: EditorPrefs = EditorPrefs(),
    val display: DisplaySettings = DisplaySettings(),
    val sideHandle: SideHandleSettings = SideHandleSettings(),
    val alerts: AlertSettings = AlertSettings(),
    val security: SecuritySettings = SecuritySettings(),
    val brightness: SmartBrightnessSettings = SmartBrightnessSettings(),
    val cameras: CameraSettings = CameraSettings(),
    val oled: OledProtection = OledProtection(),
)

/** Preferências do editor da tela inicial. */
@Serializable
data class EditorPrefs(
    /** Encaixa posições e tamanhos numa grade (e a desenha durante a edição). */
    val gridEnabled: Boolean = false,
    /** Colunas da grade; as linhas são calculadas para formar células quadradas. */
    val gridColumns: Int = 12,
    /** Alinha às bordas e centros dos outros widgets e ao centro da tela. */
    val snapToGuides: Boolean = true,
) {
    companion object {
        val GRID_OPTIONS = listOf(6, 8, 12, 16, 24)
    }
}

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
    /**
     * Gaveta com todos os apps do aparelho. Desligada por padrão: a central mostra só os apps
     * que o usuário escolheu (widget Apps e atalhos da seta).
     */
    val appDrawerEnabled: Boolean = false,
    /** Exibe o "puxador" inferior que abre a gaveta de apps (com a gaveta ligada). */
    val showAppDrawerHandle: Boolean = true,
    /** Deslizar para baixo na tela inicial abre o painel rápido. */
    val swipeDownQuickPanel: Boolean = true,
)

enum class OrientationLock(val label: String) {
    AUTO("Automática"),
    PORTRAIT("Retrato"),
    LANDSCAPE("Paisagem"),
}
