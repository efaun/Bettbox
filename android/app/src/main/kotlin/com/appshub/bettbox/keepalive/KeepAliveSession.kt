package com.appshub.bettbox.keepalive

/** Persisted intent, not a claim that the process or VPN is currently alive. */
internal data class KeepAliveSession(
    val enabled: Boolean = false,
    val desiredRunning: Boolean = false,
    val id: String = "",
    val startedAt: Long = 0,
    val serviceClass: String? = null,
    val stopReason: String = "not_started",
) {
    fun expects(sessionId: String): Boolean =
        enabled && desiredRunning && id.isNotEmpty() && id == sessionId

    fun requestStart(newId: String, now: Long): KeepAliveSession =
        copy(desiredRunning = true, id = newId, startedAt = now, serviceClass = null, stopReason = "")

    fun stop(reason: String, newId: String): KeepAliveSession =
        copy(desiredRunning = false, id = newId, serviceClass = null, stopReason = reason)

    fun resumeAfterPermission(expectedId: String, newId: String, now: Long): KeepAliveSession? =
        if (id == expectedId && !desiredRunning && stopReason == "vpn_permission_revoked") requestStart(newId, now)
        else null
}
