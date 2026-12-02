package com.mike.gameassistant

import android.telecom.Call
import android.telecom.CallScreeningService

/** Rejects incoming normal calls, but ONLY while one of your games is open. */
class CallBlockerService : CallScreeningService() {
    override fun onScreenCall(details: Call.Details) {
        val block = Prefs.blockCalls(this) &&
            details.callDirection == Call.Details.DIRECTION_INCOMING &&
            Tools.isPlaying(this)
        val r = CallResponse.Builder()
        if (block) {
            r.setDisallowCall(true)
                .setRejectCall(true)
                .setSkipNotification(true)
                .setSkipCallLog(false) // missed calls still show in your call log
        }
        respondToCall(details, r.build())
    }
}
