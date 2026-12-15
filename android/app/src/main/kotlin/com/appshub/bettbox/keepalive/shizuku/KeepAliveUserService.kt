package com.appshub.bettbox.keepalive.shizuku

import android.os.Process
import android.util.Log
import android.content.Context
import java.io.File

/** Runs with Shizuku's shell/root identity. Only this isolated class may execute shell commands. */
class KeepAliveUserService(private val serviceContext: Context? = null) : IKeepAliveUserService.Stub() {
    @Volatile
    private var activePackageName: String? = null

    override fun startWatchdog(
        packageName: String,
        serviceClassName: String,
        stateProviderAuthority: String,
        recoveryAction: String,
    ): Boolean {
        return runCatching {
            if (!isSafePackageName(packageName) || !isSafeComponentName(serviceClassName)) return false
            if (!isSafeAuthority(stateProviderAuthority) || !isSafeAction(recoveryAction)) return false
            Log.i(TAG, "Watchdog start requested for $packageName ($serviceClassName)")
            activePackageName = packageName
            if (isWatchdogRunning(packageName)) return true

            val marker = marker(packageName)

            val script = buildWatchdogScript(
                packageName = packageName,
                serviceClassName = serviceClassName,
                stateProviderAuthority = stateProviderAuthority,
                recoveryAction = recoveryAction,
                marker = marker,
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

    override fun stopWatchdog(packageName: String): Boolean {
        return runCatching {
            if (!isSafePackageName(packageName)) return false
            val pids = watchdogPids(packageName)
            Log.i(TAG, "Stopping watchdog for $packageName; pids=$pids")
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
            activePackageName?.let(::watchdogPids)?.forEach { Process.killProcess(it) }
        }
        System.exit(0)
    }

    private fun buildWatchdogScript(
        packageName: String,
        serviceClassName: String,
        stateProviderAuthority: String,
        recoveryAction: String,
        marker: String,
    ): String = listOf(
        "marker=${quote(marker)}",
        "failures=0",
        "log -t BettboxKeepAliveWatchdog ${quote("started for $packageName")}",
        "while true; do",
        "  permission=\$(dumpsys package ${quote(packageName)} 2>/dev/null | " +
            "grep -F 'moe.shizuku.manager.permission.API_V23: granted=true' || true)",
        "  case \"\$permission\" in *'granted=true'*) ;; *) " +
            "log -t BettboxKeepAliveWatchdog 'permission revoked'; exit 0 ;; esac",
        "  state=\$(content call --uri ${quote("content://$stateProviderAuthority")} " +
            "--method isCoreActive 2>/dev/null || true)",
        "  case \"\$state\" in *\"active=true\"*) ;; *) " +
            "log -t BettboxKeepAliveWatchdog 'core inactive'; exit 0 ;; esac",
        "  services=\$(dumpsys activity services ${quote(packageName)} 2>/dev/null || true)",
        "  case \"\$services\" in",
        "    *$serviceClassName*) failures=0 ;;",
        "    *)",
        "      am broadcast -n ${quote("$packageName/com.appshub.bettbox.keepalive.KeepAliveRecoveryReceiver")} " +
            "-a ${quote(recoveryAction)} >/dev/null 2>&1 || true",
        "      sleep 20",
        "      services=\$(dumpsys activity services ${quote(packageName)} 2>/dev/null || true)",
        "      case \"\$services\" in *$serviceClassName*) failures=0 ;; *) failures=\$((failures + 1)) ;; esac",
        "      if [ \"\$failures\" -ge 3 ]; then " +
            "log -t BettboxKeepAliveWatchdog 'recovery limit reached'; exit 0; fi",
        "      ;;",
        "  esac",
        "  sleep 30",
        "done",
    ).joinToString("\n")

    private fun watchdogPids(packageName: String): List<Int> {
        val marker = marker(packageName)
        return runCatching {
            File("/proc").listFiles()
                .orEmpty()
                .mapNotNull { it.name.toIntOrNull() }
                .filter { it != Process.myPid() && processMatches(it, marker) }
        }.getOrDefault(emptyList())
    }

    private fun processMatches(pid: Int, marker: String): Boolean {
        return runCatching {
            if (!File("/proc/$pid").exists()) return false
            File("/proc/$pid/cmdline").readBytes().toString(Charsets.UTF_8).contains(marker)
        }.getOrDefault(false)
    }

    private fun marker(packageName: String) =
        "bettbox_keepalive_watchdog_${packageName.replace('.', '_')}"

    private fun isSafePackageName(value: String) =
        value.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))

    private fun isSafeComponentName(value: String) =
        value.matches(Regex("[A-Za-z0-9_$.]+"))

    private fun isSafeAuthority(value: String) =
        value.matches(Regex("[A-Za-z0-9_.]+"))

    private fun isSafeAction(value: String) =
        value.matches(Regex("[A-Za-z0-9_.]+"))

    private fun quote(value: String) = "'${value.replace("'", "'\\''")}'"

    private companion object {
        const val TAG = "KeepAliveUserService"
    }
}
