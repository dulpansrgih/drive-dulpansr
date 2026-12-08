package co.dulpansr.minicloud

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!AppConfig.serverEnabled(context)) return
        if (!AppConfig.notificationsAllowed(context)) return
        if (!AppConfig.storageAvailable(context)) return
        try {
            val serviceIntent = Intent(context, CloudService::class.java)
                .setAction(CloudService.ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        } catch (error: Exception) {
            Log.e("PersonalMiniCloud", "Automatic startup after boot was blocked.", error)
        }
    }
}
