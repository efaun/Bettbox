package com.appshub.bettbox.keepalive

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log

internal object KeepAliveExitDiagnostics {
    fun hasUserStop(context: Context, startedAt: Long): Boolean {
        if (Build.VERSION.SDK_INT < 30) return false
        if (startedAt <= 0) return true
        return runCatching {
            context.getSystemService(ActivityManager::class.java)
                .getHistoricalProcessExitReasons(context.packageName, 0, 8)
                .any { it.timestamp >= startedAt &&
                    (it.reason == ApplicationExitInfo.REASON_USER_REQUESTED ||
                        it.reason == ApplicationExitInfo.REASON_USER_STOPPED) }
        }.getOrElse {
            Log.w("KeepAliveExit", "Exit history unavailable; recovery deferred")
            true
        }
    }

    fun record(context: Context) {
        if (Build.VERSION.SDK_INT < 30) return
        runCatching {
            context.getSystemService(ActivityManager::class.java)
                .getHistoricalProcessExitReasons(context.packageName, 0, 4)
                .forEach {
                    Log.i("KeepAliveExit", "process_exit timestamp=${it.timestamp} pid=${it.pid} " +
                        "reason=${it.reason} status=${it.status} importance=${it.importance}")
                }
        }.onFailure { Log.w("KeepAliveExit", "Exit history unavailable") }
    }
}
