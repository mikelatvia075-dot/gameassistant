package com.mike.gameassistant

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Hides WhatsApp call alerts while you are playing (WhatsApp calls can't be rejected by other apps). */
class WhatsAppCallHider : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!Prefs.blockCalls(this)) return
        if (sbn.packageName != "com.whatsapp" && sbn.packageName != "com.whatsapp.w4b") return
        if (sbn.notification.category != Notification.CATEGORY_CALL) return
        if (Tools.isPlaying(this)) cancelNotification(sbn.key)
    }
}
