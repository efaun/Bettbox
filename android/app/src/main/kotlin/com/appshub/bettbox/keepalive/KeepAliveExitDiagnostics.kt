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
                    val description = it.description.orEmpty()
                        .replace(Regex("[\\r\\n]+"), " ")
                        .replace(Regex("https?://\\S+", RegexOption.IGNORE_CASE), "<url-redacted>")
                        .replace(Regex("(?i)((token|password|secret|authorization)=)[^ ,;]*")) {
                            "${it.groupValues[1]}<redacted>"
                        }
                        .take(240)
                    val stateBytes = runCatching { it.processStateSummary?.size }.getOrNull()
                    val traceAvailable = runCatching {
                        it.traceInputStream?.use { true } ?: false
                    }.getOrDefault(false)
                    Log.i("KeepAliveExit", "process_exit timestamp=${it.timestamp} pid=${it.pid} " +
                        "process=${it.processName} reason=${it.reason} reason_name=${reasonName(it.reason)} status=${it.status} " +
                        "importance=${it.importance} pss_kb=${it.pss} rss_kb=${it.rss} " +
                        "state_bytes=${stateBytes ?: "unknown"} trace_available=$traceAvailable " +
                        "description=${description.ifBlank { "unknown" }}")
                }
        }.onFailure { Log.w("KeepAliveExit", "Exit history unavailable") }
    }

    private fun reasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_EXIT_SELF -> "exit_self"
        ApplicationExitInfo.REASON_SIGNALED -> "signaled"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "low_memory"
        ApplicationExitInfo.REASON_CRASH -> "crash"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "crash_native"
        ApplicationExitInfo.REASON_ANR -> "anr"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "initialization_failure"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "permission_change"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "excessive_resource_usage"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "user_requested"
        ApplicationExitInfo.REASON_USER_STOPPED -> "user_stopped"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "dependency_died"
        ApplicationExitInfo.REASON_OTHER -> "other"
        ApplicationExitInfo.REASON_FREEZER -> "freezer"
        ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE -> "package_state_change"
        ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "package_updated"
        else -> "unknown"
    }
}
