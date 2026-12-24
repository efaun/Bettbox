package com.appshub.bettbox.keepalive

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle

/** A minimal shell-readable signal so a detached watchdog respects an in-app stop. */
class KeepAliveStateProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val appContext = context ?: return null
        if (appContext.checkCallingPermission(ACCESS_PERMISSION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            throw SecurityException("Caller is not allowed to read keep-alive state")
        }
        if (method != METHOD_IS_CORE_ACTIVE) return null

        val state = KeepAliveStateStore.snapshot(appContext)
        return Bundle().apply {
            putBoolean("active", state.enabled && state.desiredRunning)
            putBoolean("logs_enabled", KeepAliveStateStore.areWatchdogLogsEnabled(appContext))
            putString("session", state.id)
            putString("stop_reason", state.stopReason)
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    private companion object {
        const val ACCESS_PERMISSION = "android.permission.INTERACT_ACROSS_USERS_FULL"
        const val METHOD_IS_CORE_ACTIVE = "isCoreActive"
    }
}
