package com.appshub.bettbox.keepalive

import android.content.Context
import android.net.VpnService
import com.appshub.bettbox.services.BettboxVpnService

internal object KeepAliveRecovery {
    const val EXTRA_WATCHDOG = "bettbox_watchdog_recovery"
    const val EXTRA_SESSION = "bettbox_watchdog_session"

    fun isAllowed(context: Context, sessionId: String): Boolean {
        val state = KeepAliveStateStore.snapshot(context)
        if (!state.expects(sessionId)) return false
        if (KeepAliveExitDiagnostics.hasUserStop(context, state.startedAt)) return false
        return state.serviceClass != BettboxVpnService::class.java.name ||
            runCatching { VpnService.prepare(context) == null }.getOrDefault(false)
    }
}
