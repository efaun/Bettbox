package com.appshub.bettbox.keepalive.shizuku

import android.os.Process
import android.util.Log
import android.content.Context
import java.io.File

/** Shizuku-owned command boundary; no separate privilege escalation is used. */
class KeepAliveUserService(private val serviceContext: Context? = null) : IKeepAliveUserService.Stub() {
    @Volatile
    private var activePackageName: String? = null

    @Synchronized
    override fun startWatchdog(
        packageName: String,
        serviceClassName: String,
        stateProviderAuthority: String,
        sessionId: String,
        sessionStartedAt: Long,
        userId: Int,
    ): Boolean {
        return runCatching {
            if (!isSafePackageName(packageName) || !isSafeComponentName(serviceClassName)) return false
            if (!isSafeAuthority(stateProviderAuthority)) return false
            if (!sessionId.matches(Regex("[A-Za-z0-9_-]{1,80}")) || sessionStartedAt <= 0 || userId !in 0..9999) return false
            Log.i(TAG, "Watchdog start requested for $packageName ($serviceClassName)")
            activePackageName = packageName
            val marker = WatchdogScript.marker(packageName, sessionId)
            if (watchdogPids(packageName).any { processMatches(it, marker, exact = true) }) return true
            if (watchdogPids(packageName).isNotEmpty() && !stopWatchdog(packageName, "script_or_session_replaced")) return false
            activePackageName = packageName
            val script = WatchdogScript.build(
                packageName = packageName,
                serviceClassName = serviceClassName,
                authority = stateProviderAuthority,
                sessionId = sessionId,
                startedAt = sessionStartedAt,
                userId = userId,
            )
            val command = "nohup setsid sh -c ${quote(script)} ${quote(marker)} " +
                ">/dev/null 2>&1 </dev/null & echo \$!"
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val childPid = process.inputStream.bufferedReader().use { it.readText().trim() }
            process.waitFor()
            Log.i(TAG, "Watchdog launcher pid=$childPid exit=${process.exitValue()}")
            if (childPid.toIntOrNull() == null) return false

            // The detached child writes its own PID after exec; give it a short startup window.
            repeat(10) {
                val pids = watchdogPids(packageName)
                if (pids.isNotEmpty()) {
                    Log.i(TAG, "Watchdog process detected: $pids")
                    return true
                }
                Thread.sleep(50)
            }
            Log.e(TAG, "No detached watchdog process found after launch")
            false
        }.onFailure {
            Log.w(TAG, "Unable to start watchdog: ${it.message}")
        }.getOrDefault(false)
    }

    @Synchronized
    override fun stopWatchdog(packageName: String, reason: String): Boolean {
        return runCatching {
            if (!isSafePackageName(packageName) || !isSafeLogToken(reason)) return false
            val pids = watchdogPids(packageName)
            Log.i(TAG, "Stopping watchdog for $packageName; reason=$reason; pids=$pids")
            if (!appendLocalLog(packageName, "stop_requested reason=$reason")) {
                Log.w(TAG, "Failed to persist watchdog stop reason=$reason")
            }
            if (pids.isEmpty()) {
                if (activePackageName == packageName) activePackageName = null
                return true
            }
            val marker = marker(packageName)
            pids.forEach { pid ->
                if (processMatches(pid, marker)) runCatching { Process.killProcess(pid) }
            }
            repeat(10) {
                if (watchdogPids(packageName).isEmpty()) {
                    if (activePackageName == packageName) activePackageName = null
                    return true
                }
                Thread.sleep(50)
            }
            false
        }.onFailure {
            Log.w(TAG, "Unable to stop watchdog: ${it.message}")
        }.getOrDefault(false)
    }

    override fun isWatchdogRunning(packageName: String): Boolean {
        if (!isSafePackageName(packageName)) return false
        return watchdogPids(packageName).isNotEmpty()
    }

    override fun destroy() {
        Log.i(TAG, "Destroying UserService; activePackageName=$activePackageName")
        runCatching {
            activePackageName?.let { packageName ->
                if (!appendLocalLog(packageName, "stop_requested reason=user_service_destroyed")) {
                    Log.w(TAG, "Failed to persist watchdog destruction reason")
                }
                watchdogPids(packageName).forEach { Process.killProcess(it) }
            }
        }
        System.exit(0)
    }

    private fun appendLocalLog(packageName: String, event: String): Boolean {
        val logDir = "/sdcard/Download/Bettbox"
        val logFile = "$logDir/keepalive.log"
        val script = listOf(
            "mkdir -p ${quote(logDir)} 2>/dev/null || exit 1",
            "if [ -f ${quote(logFile)} ] && [ \"\$(wc -c < ${quote(logFile)} 2>/dev/null || echo 0)\" -ge $MAX_LOG_BYTES ]; then " +
                "mv -f ${quote(logFile)} ${quote("$logFile.1")} 2>/dev/null || exit 1; fi",
            "printf '%s %s package=%s\\n' \"\$(date '+%Y-%m-%dT%H:%M:%S%z')\" ${quote(event)} ${quote(packageName)} >> ${quote(logFile)}",
        ).joinToString(" && ")
        return runCatching {
            Runtime.getRuntime().exec(arrayOf("sh", "-c", script)).waitFor() == 0
        }.onFailure {
            Log.w(TAG, "Unable to append local watchdog log: ${it.message}")
        }.getOrDefault(false)
    }

    private fun watchdogPids(packageName: String): List<Int> {
        val marker = marker(packageName)
        return runCatching {
            File("/proc").listFiles()
                .orEmpty()
                .mapNotNull { it.name.toIntOrNull() }
                .filter { it != Process.myPid() && processMatches(it, marker) }
        }.getOrDefault(emptyList())
    }

    private fun processMatches(pid: Int, marker: String, exact: Boolean = false): Boolean {
        return runCatching {
            if (!File("/proc/$pid").exists()) return false
            val args = File("/proc/$pid/cmdline").readBytes().toString(Charsets.UTF_8).split('\u0000')
            if (args.size < 4 || args[0].substringAfterLast('/') != "sh" || args[1] != "-c") return false
            if (exact) args[3] == marker else args[3] == marker || args[3].startsWith("${marker}_v")
        }.getOrDefault(false)
    }

    private fun marker(packageName: String) =
        WatchdogScript.markerPrefix(packageName)

    private fun isSafePackageName(value: String) =
        value.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))

    private fun isSafeComponentName(value: String) =
        value.matches(Regex("[A-Za-z0-9_$.]+"))

    private fun isSafeAuthority(value: String) =
        value.matches(Regex("[A-Za-z0-9_.]+"))

    private fun isSafeLogToken(value: String) =
        value.matches(Regex("[A-Za-z0-9_]+"))

    private fun quote(value: String) = "'${value.replace("'", "'\\''")}'"

    private companion object {
        const val MAX_LOG_BYTES = WatchdogScript.MAX_LOG_BYTES
        const val TAG = "KeepAliveUserService"
    }
}
