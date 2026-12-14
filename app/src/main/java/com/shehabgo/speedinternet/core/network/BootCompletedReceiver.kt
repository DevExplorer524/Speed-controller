package com.shehabgo.speedinternet.core.network

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.util.Log
import androidx.core.content.ContextCompat
import com.shehabgo.speedinternet.SpeedInternetApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Restarts [SpeedControlVpnService] after device reboot if "Start automatically" is enabled
 * and the VPN was running before the reboot.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? SpeedInternetApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = app.preferencesRepository.preferencesFlow.first()
                if (prefs.autoStartOnBoot && prefs.wasVpnRunning && VpnService.prepare(context) == null) {
                    runCatching {
                        ContextCompat.startForegroundService(
                            context,
                            Intent(context, SpeedControlVpnService::class.java),
                        )
                    }.onFailure { err ->
                        Log.w("BootCompletedReceiver", "OS blocked foreground service start on boot", err)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
