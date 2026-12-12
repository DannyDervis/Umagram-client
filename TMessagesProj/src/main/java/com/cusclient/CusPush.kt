package com.cusclient

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.FileLog
import org.telegram.messenger.LocaleController
import org.telegram.messenger.UserConfig
import org.telegram.ui.ActionBar.AlertDialog

/**
 * Одноразовый запрос исключения из энергосбережения Android,
 * чтобы фоновые уведомления Umagram приходили без задержек.
 */
object CusPush {

    private var shownThisSession = false

    @JvmStatic
    fun maybeAskBattery(activity: Activity?) {
        if (activity == null || activity.isFinishing || shownThisSession) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        if (!UserConfig.getInstance(UserConfig.selectedAccount).isClientActivated) return

        val pm = activity.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        if (pm.isIgnoringBatteryOptimizations(activity.packageName)) return

        val prefs = activity.getSharedPreferences("cus_push", Context.MODE_PRIVATE)
        if (prefs.getBoolean("battery_asked", false)) return

        shownThisSession = true
        val ru = LocaleController.getInstance().currentLocaleInfo?.shortName == "ru"
        AndroidUtilities.runOnUIThread({
            if (activity.isFinishing) return@runOnUIThread
            try {
                AlertDialog.Builder(activity)
                    .setTitle(if (ru) "Уведомления в фоне" else "Background notifications")
                    .setMessage(
                        if (ru) "Чтобы сообщения от Umagram приходили вовремя даже в режиме энергосбережения, разрешите работу в фоне без ограничений."
                        else "To receive Umagram messages on time even in battery saver mode, allow unrestricted background activity."
                    )
                    .setPositiveButton(if (ru) "Разрешить" else "Allow") { _, _ ->
                        prefs.edit().putBoolean("battery_asked", true).apply()
                        openBatteryDialog(activity)
                    }
                    .setNegativeButton(if (ru) "Позже" else "Later") { _, _ ->
                        prefs.edit().putBoolean("battery_asked", true).apply()
                    }
                    .setOnCancelListener {
                        prefs.edit().putBoolean("battery_asked", true).apply()
                    }
                    .show()
            } catch (t: Throwable) {
                FileLog.e(t)
            }
        }, 1200)
    }

    private fun openBatteryDialog(activity: Activity) {
        try {
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + activity.packageName)
            )
            activity.startActivity(intent)
        } catch (t: Throwable) {
            FileLog.e(t)
            try {
                activity.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (ignored: Throwable) {
            }
        }
    }
}
