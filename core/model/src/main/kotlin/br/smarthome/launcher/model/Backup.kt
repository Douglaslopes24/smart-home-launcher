package br.smarthome.launcher.model

import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable

/** Conteúdo de um backup (arquivo backup.json dentro do .zip, junto com as fotos dos fundos). */
@Serializable
data class BackupManifest(
    val format: String = BackupCodec.FORMAT,
    val version: Int = BackupCodec.VERSION,
    val createdAt: Long,
    val appVersion: String,
    val layout: LayoutDocument,
    val settings: AppSettings,
    /** Fotos de fundo incluídas (na pasta wallpapers/ do .zip). */
    val wallpapers: List<String> = emptyList(),
)

data class BackupSummary(
    val profiles: Int,
    val pages: Int,
    val widgets: Int,
    val wallpapers: Int,
    val homeAssistantUrl: String?,
    val createdAt: Long,
    val appVersion: String,
)

class BackupError(message: String) : Exception(message)

/**
 * Formato do backup. O que é só deste aparelho não viaja: token do Home Assistant e PIN (ficam
 * no cofre, fora das configurações) e, ao restaurar, segurança, nome da central e brilho do
 * aparelho todo continuam os daqui.
 */
object BackupCodec {
    const val FORMAT = "smart-home-launcher-backup"
    const val VERSION = 1
    const val MANIFEST = "backup.json"
    const val WALLPAPER_DIR = "wallpapers/"

    fun encode(manifest: BackupManifest): String = ModelJson.encodeToString(BackupManifest.serializer(), manifest)

    fun decode(text: String): BackupManifest {
        val manifest = try {
            ModelJson.decodeFromString(BackupManifest.serializer(), text)
        } catch (e: SerializationException) {
            throw BackupError("O arquivo não é um backup desta central")
        } catch (e: IllegalArgumentException) {
            throw BackupError("O arquivo não é um backup desta central")
        }
        if (manifest.format != FORMAT) throw BackupError("O arquivo não é um backup desta central")
        if (manifest.version > VERSION) throw BackupError("Backup feito por uma versão mais nova do app: atualize o app antes de restaurar")
        if (manifest.layout.profiles.isEmpty()) throw BackupError("O backup não tem nenhum perfil")
        return manifest
    }

    fun summary(m: BackupManifest) = BackupSummary(
        profiles = m.layout.profiles.size,
        pages = m.layout.profiles.sumOf { it.pages.size },
        widgets = m.layout.profiles.sumOf { p -> p.pages.sumOf { it.widgets.size } },
        wallpapers = m.wallpapers.size,
        homeAssistantUrl = m.settings.homeAssistant.localUrl.ifBlank { m.settings.homeAssistant.remoteUrl }.ifBlank { null },
        createdAt = m.createdAt,
        appVersion = m.appVersion,
    )

    /** Configurações restauradas, mantendo o que é só deste aparelho. */
    fun merge(current: AppSettings, imported: AppSettings): AppSettings = imported.copy(
        security = current.security,
        alerts = imported.alerts.copy(deviceName = current.alerts.deviceName),
        display = imported.display.copy(systemWide = current.display.systemWide),
    )
}

/** Proteção contra retenção de imagem em telas OLED (painéis que ficam ligados o dia todo). */
@Serializable
data class OledProtection(
    /** Desloca a tela inicial uns poucos pixels, em ciclo, a cada [shiftMinutes]. */
    val pixelShift: Boolean = false,
    val shiftMinutes: Int = 2,
    /** Depois de [screensaverAfterMinutes] sem toque, tela preta com um relógio que muda de lugar. */
    val screensaver: Boolean = false,
    val screensaverAfterMinutes: Int = 10,
)

object PixelShift {
    /** Ciclo de 9 posições (centro e vizinhas), para nenhum pixel ficar sempre igual. */
    private val PATTERN = listOf(0 to 0, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1)

    /** Deslocamento em dp no instante [epochMillis]. */
    fun offsetAt(epochMillis: Long, stepMinutes: Int, maxDp: Int = 3): Pair<Int, Int> {
        val step = (epochMillis / (stepMinutes.coerceAtLeast(1) * 60_000L)).mod(PATTERN.size.toLong()).toInt()
        val (x, y) = PATTERN[step]
        return x * maxDp to y * maxDp
    }
}

object Screensaver {
    /** Posição (frações da tela, longe das bordas) do relógio do protetor; muda a cada minuto. */
    fun positionAt(epochMillis: Long): Pair<Float, Float> {
        val minute = epochMillis / 60_000L
        // Hash simples e determinístico (mesmo minuto → mesmo lugar).
        var h = minute * 2654435761L xor (minute ushr 7)
        h = h xor (h shl 13)
        val x = ((h ushr 8) and 0xFFFF).toFloat() / 0xFFFF
        val y = ((h ushr 24) and 0xFFFF).toFloat() / 0xFFFF
        return (0.15f + x * 0.7f) to (0.15f + y * 0.7f)
    }
}
