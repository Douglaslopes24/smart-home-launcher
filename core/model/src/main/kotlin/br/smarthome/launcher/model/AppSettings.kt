package br.smarthome.launcher.model

import kotlinx.serialization.Serializable

/**
 * Configurações globais do aparelho (não dependem do perfil ativo).
 * Segredos — como o token do Home Assistant — NUNCA ficam aqui: vão para o SecretStore.
 */
@Serializable
data class AppSettings(
    val launcher: LauncherBehavior = LauncherBehavior(),
)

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
