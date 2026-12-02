package com.mike.gameassistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telecom.TelecomManager
import android.telephony.TelephonyManager

/** Backup blocker: hangs up a ringing call (Safaricom, Airtel...) ONLY while you are playing a game. */
class CallEnder : BroadcastReceiver() {
    @Suppress("DEPRECATION", "MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        if (!Prefs.blockCalls(context)) return
        if (intent.getStringExtra(TelephonyManager.EXTRA_STATE) != TelephonyManager.EXTRA_STATE_RINGING) return
        if (!Tools.isPlaying(context)) return
        try {
            context.getSystemService(TelecomManager::class.java).endCall()
        } catch (e: Exception) {
            // permission not granted yet
        }
    }
}
