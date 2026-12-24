package com.appshub.bettbox.keepalive

import android.content.Context
import android.util.Log
import com.appshub.bettbox.BettboxApplication
import java.util.UUID

internal object KeepAliveStateStore {
    private const val PREFERENCES = "bettbox_keep_alive"
    private const val KEY_SHIZUKU_ENABLED = "shizuku_enabled"
    private const val KEY_CORE_ACTIVE = "core_active"
    private const val KEY_SERVICE_CLASS = "service_class"
    private const val KEY_DESIRED_RUNNING = "desired_running"
    private const val KEY_SESSION = "session_id"
    private const val KEY_STARTED_AT = "started_at"
    private const val KEY_STOP_REASON = "stop_reason"
    private const val KEY_WATCHDOG_LOGS_ENABLED = "watchdog_logs_enabled"
    private var persistenceFailed = false

    @Synchronized
    fun snapshot(context: Context = BettboxApplication.getAppContext()): KeepAliveSession {
        val prefs = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        return KeepAliveSession(
            enabled = prefs.getBoolean(KEY_SHIZUKU_ENABLED, false) && !persistenceFailed,
            desiredRunning = prefs.getBoolean(KEY_DESIRED_RUNNING, prefs.getBoolean(KEY_CORE_ACTIVE, false)),
            id = prefs.getString(KEY_SESSION, "").orEmpty(),
            startedAt = prefs.getLong(KEY_STARTED_AT, 0),
            serviceClass = prefs.getString(KEY_SERVICE_CLASS, null),
            stopReason = prefs.getString(KEY_STOP_REASON, "not_started").orEmpty(),
        )
    }

    fun isShizukuEnabled(): Boolean = snapshot().enabled
    fun isCoreActive(): Boolean = snapshot().desiredRunning
    fun activeServiceClass(): String? = snapshot().serviceClass
    fun isWatchdogExpected(): Boolean = snapshot().let { it.enabled && it.desiredRunning }
    fun areWatchdogLogsEnabled(context: Context = BettboxApplication.getAppContext()): Boolean =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getBoolean(KEY_WATCHDOG_LOGS_ENABLED, false)
    fun isSessionExpected(id: String): Boolean = snapshot().expects(id)
    fun isStartExpected(id: String): Boolean = snapshot().let { it.desiredRunning && it.id == id }

    @Synchronized
    fun setShizukuEnabled(enabled: Boolean): Boolean {
        val state = snapshot()
        return persist(if (enabled) state.copy(enabled = true).let {
            if (it.desiredRunning && it.id.isEmpty()) {
                it.requestStart(newId(), System.currentTimeMillis()).copy(serviceClass = it.serviceClass)
            } else it
        } else
            state.copy(enabled = false, id = newId(), stopReason = "shizuku_disabled"))
    }

    @Synchronized
    fun setWatchdogLogsEnabled(enabled: Boolean): Boolean =
        BettboxApplication.getAppContext()
            .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_WATCHDOG_LOGS_ENABLED, enabled)
            .commit()

    @Synchronized
    fun requestStart(recoverySession: String? = null): String? {
        val state = snapshot()
        if (recoverySession != null) return recoverySession.takeIf { state.desiredRunning && state.id == it }
        val next = state.requestStart(newId(), System.currentTimeMillis())
        persist(next)
        return next.id // A diagnostic-store failure disables recovery, not an explicit VPN start.
    }

    @Synchronized
    fun onCoreStarted(serviceClass: String, sessionId: String): Boolean {
        val state = snapshot()
        if (!state.desiredRunning || state.id != sessionId) return false
        persist(state.copy(serviceClass = serviceClass))
        return true
    }

    @Synchronized
    fun stop(reason: String): Boolean = persist(snapshot().stop(reason, newId()))

    @Synchronized
    fun resumeAfterVpnPermission(expectedId: String): String? {
        val state = snapshot().resumeAfterPermission(expectedId, newId(), System.currentTimeMillis()) ?: return null
        persist(state)
        return state.id
    }

    private fun newId(): String = UUID.randomUUID().toString()

    // Small intent records must reach disk before teardown; apply() cannot report a failed write.
    private fun persist(state: KeepAliveSession): Boolean {
        val success = BettboxApplication.getAppContext()
            .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_SHIZUKU_ENABLED, state.enabled)
            .putBoolean(KEY_DESIRED_RUNNING, state.desiredRunning)
            .putBoolean(KEY_CORE_ACTIVE, state.desiredRunning) // Legacy version compatibility.
            .putString(KEY_SESSION, state.id)
            .putLong(KEY_STARTED_AT, state.startedAt)
            .putString(KEY_SERVICE_CLASS, state.serviceClass)
            .putString(KEY_STOP_REASON, state.stopReason)
            .commit()
        persistenceFailed = !success
        if (!success) Log.e("KeepAliveState", "Intent persistence failed; automatic recovery disabled")
        return success
    }
}
