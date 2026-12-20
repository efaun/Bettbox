package com.appshub.bettbox.keepalive

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.appshub.bettbox.ColdStart

/** Restarts the last active core session through Bettbox's existing cold-start path. */
class KeepAliveRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "${context.packageName}.action.KEEPALIVE_RECOVER") return
        if (!KeepAliveStateStore.isWatchdogExpected()) return

        val pendingResult = goAsync()
        runCatching {
            val session = KeepAliveStateStore.snapshot(context).id
            if (!KeepAliveRecovery.isAllowed(context, session)) {
                pendingResult.finish()
                return
            }
            ColdStart.start(session)
            ColdStart.awaitLaunch { pendingResult.finish() }
        }.onFailure {
            Log.w(TAG, "Keep-alive recovery failed: ${it.message}")
            pendingResult.finish()
        }
    }

    private companion object {
        const val TAG = "KeepAliveRecovery"
    }
}
