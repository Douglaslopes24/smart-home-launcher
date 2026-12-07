package br.smarthome.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    /** Emite quando o usuário toca em Início com a central já aberta. */
    private val homePressed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as LauncherApplication).container
        setContent { LauncherRoot(container, homePressed) }
        syncLockTask(container)
    }

    /**
     * Fixa a central enquanto o modo bloqueado e a fixação estiverem ligados; solta ao liberar.
     * Com Device Owner, refixa sempre que volta à tela. Sem ele, o Android pede confirmação:
     * pedimos uma vez por bloqueio — se a pessoa recusar ou soltar, não insistimos.
     */
    private fun syncLockTask(container: AppContainer) {
        var asked = false
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                container.security.settings.collect { s ->
                    val wanted = s.locked && s.lockTask
                    val kiosk = container.kiosk
                    when {
                        !wanted -> {
                            asked = false
                            if (kiosk.isPinned) kiosk.exit(this@MainActivity)
                        }
                        kiosk.isPinned -> Unit
                        kiosk.isDeviceOwner -> kiosk.enter(this@MainActivity)
                        !asked -> {
                            asked = true
                            kiosk.enter(this@MainActivity)
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as LauncherApplication).container.visible.value = true
    }

    override fun onStop() {
        super.onStop()
        (application as LauncherApplication).container.visible.value = false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            homePressed.tryEmit(Unit)
        }
    }
}
