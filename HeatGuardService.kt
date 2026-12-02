package com.mike.gameassistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder

/**
 * Watches battery temperature (event-based, very light). When the phone gets hot it only lowers brightness.
 * It does NOT stop apps or change the refresh rate, because doing that while a game is open can make the game close or lag.
 */
class HeatGuardService : Service() {
    private var receiver: BroadcastReceiver? = null
    private var cooled = false

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onCreate() {
        super.onCreate()
        try {
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel("heat", "Heat Guard", NotificationManager.IMPORTANCE_LOW))
            val n = buildNote("Watching phone temperature")
            if (Build.VERSION.SDK_INT >= 34) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(7, n)
        } catch (e: Exception) {
            stopSelf()
            return
        }
        receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                try {
                    val t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
                    if (t >= 42f && !cooled) {
                        cooled = true
                        val ok = Tools.applyAutoCool(c, 2)
                        update(
                            "Phone is hot (${t.toInt()}°C). " +
                                (if (ok) "Brightness lowered. Also lower in-game graphics." else "Lower in-game graphics and remove the case.")
                        )
                    } else if (t <= 38f && cooled) {
                        cooled = false
                        Tools.restoreAutoCool(c, 2)
                        update("Temperature is back to normal")
                    }
                } catch (e: Exception) { }
            }
        }
        registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    private fun buildNote(text: String): Notification =
        Notification.Builder(this, "heat")
            .setContentTitle("Game Assistant Heat Guard")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()

    private fun update(text: String) {
        try { getSystemService(NotificationManager::class.java).notify(7, buildNote(text)) } catch (e: Exception) { }
    }

    override fun onDestroy() {
        try { receiver?.let { unregisterReceiver(it) } } catch (e: Exception) { }
        try { if (cooled) Tools.restoreAutoCool(this, 2) } catch (e: Exception) { }
        super.onDestroy()
    }
}
