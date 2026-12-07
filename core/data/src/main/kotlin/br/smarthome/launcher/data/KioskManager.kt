package br.smarthome.launcher.data

import android.app.Activity
import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import br.smarthome.launcher.model.SecuritySettings

/**
 * Fixação de tela (Lock Task Mode) e políticas de Device Owner.
 *
 * - Sem Device Owner: `startLockTask()` vira a "fixação de app" do Android, que pede confirmação
 *   e pode ser desfeita pela pessoa (gesto/botões). Útil contra saída acidental, não é bloqueio total.
 * - Com Device Owner (provisionado pelo `adb`): a central entra na lista de Lock Task e a fixação é
 *   integral; também vira a tela inicial permanente do aparelho.
 */
class KioskManager(
    private val context: Context,
    /** O DeviceAdminReceiver do app. */
    val admin: ComponentName,
    /** A atividade da tela inicial. */
    private val home: ComponentName,
) {
    private val dpm = context.getSystemService(DevicePolicyManager::class.java)
    private val activityManager = context.getSystemService(ActivityManager::class.java)

    val isDeviceOwner: Boolean get() = dpm.isDeviceOwnerApp(context.packageName)

    /** A central está fixada agora (por Lock Task integral ou pela fixação do Android). */
    val isPinned: Boolean get() = activityManager.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE

    /** Comando para tornar a central Device Owner (aparelho sem contas, via computador). */
    val provisioningCommand: String get() = "adb shell dpm set-device-owner ${context.packageName}/${admin.className}"

    /** Aplica as políticas de quiosque, se a central for Device Owner. */
    fun applyOwnerPolicies(s: SecuritySettings) {
        if (!isDeviceOwner) return
        runCatching {
            dpm.setLockTaskPackages(admin, arrayOf(context.packageName))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                var features = DevicePolicyManager.LOCK_TASK_FEATURE_HOME or DevicePolicyManager.LOCK_TASK_FEATURE_KEYGUARD
                if (s.lockTaskStatusBar) features = features or DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO
                if (s.lockTaskPowerMenu) features = features or DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS
                if (s.lockTaskNotifications) features = features or DevicePolicyManager.LOCK_TASK_FEATURE_NOTIFICATIONS
                dpm.setLockTaskFeatures(admin, features)
            }
            val filter = IntentFilter(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addCategory(Intent.CATEGORY_DEFAULT)
            }
            dpm.addPersistentPreferredActivity(admin, filter, home)
        }.onFailure { Log.w(TAG, "Políticas de quiosque não aplicadas", it) }
    }

    /** Devolve o aparelho ao normal: tira a central da lista de Lock Task e deixa de ser Device Owner. */
    fun releaseOwner(): Boolean {
        if (!isDeviceOwner) return false
        return runCatching {
            dpm.clearPackagePersistentPreferredActivities(admin, context.packageName)
            dpm.setLockTaskPackages(admin, emptyArray())
            @Suppress("DEPRECATION")
            dpm.clearDeviceOwnerApp(context.packageName)
        }.onFailure { Log.w(TAG, "Não foi possível remover o Device Owner", it) }.isSuccess
    }

    fun enter(activity: Activity): Boolean = runCatching { activity.startLockTask() }
        .onFailure { Log.w(TAG, "Fixação de tela recusada", it) }.isSuccess

    fun exit(activity: Activity) {
        runCatching { activity.stopLockTask() }.onFailure { Log.w(TAG, "Não foi possível soltar a fixação", it) }
    }

    private companion object {
        const val TAG = "Quiosque"
    }
}
