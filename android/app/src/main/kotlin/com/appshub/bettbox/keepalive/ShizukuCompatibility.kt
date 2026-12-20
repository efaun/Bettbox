package com.appshub.bettbox.keepalive

/** Standard Shizuku API compatibility is independent of the manager's execution identity. */
internal data class ShizukuCompatibility(
    val available: Boolean,
    val apiVersion: Int,
    val permissionGranted: Boolean,
) {
    val supported: Boolean get() = apiVersion >= MIN_API_VERSION
    val ready: Boolean get() = available && supported && permissionGranted

    companion object {
        const val MIN_API_VERSION = 12
    }
}
