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

    private fun buildWatchdogScript(
        packageName: String,
        serviceClassName: String,
        stateProviderAuthority: String,
        recoveryAction: String,
        marker: String,
    ): String = listOf(
        "marker=${quote(marker)}",
        "log_dir='/sdcard/Download/Bettbox'",
        "log_file=\"\$log_dir/keepalive.log\"",
        "max_log_bytes=$MAX_LOG_BYTES",
        "failures=0",
        "log_event() {",
        "  message=\"\$1\"",
        "  log -t BettboxKeepAliveWatchdog \"\$message\"",
        "  if ! mkdir -p \"\$log_dir\" 2>/dev/null; then log -t BettboxKeepAliveWatchdog 'file logging failed: mkdir'; return 0; fi",
        "  if [ -f \"\$log_file\" ] && [ \"\$(wc -c < \"\$log_file\" 2>/dev/null || echo 0)\" -ge \"\$max_log_bytes\" ]; then",
        "    mv -f \"\$log_file\" \"\$log_file.1\" 2>/dev/null || log -t BettboxKeepAliveWatchdog 'file logging failed: rotate'",
        "  fi",
        "  if ! printf '%s %s\\n' \"\$(date '+%Y-%m-%dT%H:%M:%S%z')\" \"\$message\" >> \"\$log_file\" 2>/dev/null; then log -t BettboxKeepAliveWatchdog 'file logging failed: append'; fi",
        "}",
        "log_event ${quote("watchdog_started package=$packageName service=$serviceClassName")}",
        "while true; do",
        "  permission=\$(dumpsys package ${quote(packageName)} 2>/dev/null | " +
            "grep -F 'moe.shizuku.manager.permission.API_V23: granted=true' || true)",
        "  case \"\$permission\" in *'granted=true'*) ;; *) " +
            "log_event 'exit reason=permission_revoked'; exit 0 ;; esac",
        "  state=\$(content call --uri ${quote("content://$stateProviderAuthority")} " +
            "--method isCoreActive 2>/dev/null || true)",
        "  case \"\$state\" in *\"active=true\"*) ;; *) " +
            "log_event 'exit reason=core_inactive'; exit 0 ;; esac",
        "  services=\$(dumpsys activity services ${quote(packageName)} 2>/dev/null || true)",
        "  case \"\$services\" in",
        "    *$serviceClassName*) failures=0; log_event 'check result=service_running'; log_event 'diagnostic service=running' ;;",
        "    *)",
        "      log_event 'check result=service_missing'",
        "      log_event 'diagnostic service=missing'",
        "      log_event 'recovery requested'",
        "      am broadcast -n ${quote("$packageName/com.appshub.bettbox.keepalive.KeepAliveRecoveryReceiver")} " +
            "-a ${quote(recoveryAction)} >/dev/null 2>&1 || true",
        "      sleep 20",
        "      services=\$(dumpsys activity services ${quote(packageName)} 2>/dev/null || true)",
        "      case \"\$services\" in",
        "        *$serviceClassName*) failures=0; log_event 'recovery result=service_running' ;;",
        "        *) failures=\$((failures + 1)); log_event \"recovery result=service_missing failures=\$failures\" ;;",
        "      esac",
        "      if [ \"\$failures\" -ge 3 ]; then " +
            "log_event 'exit reason=recovery_limit_reached'; exit 0; fi",
        "      ;;",
        "  esac",
        "  if command -v curl >/dev/null 2>&1; then",
        "    http_probe=\$(curl --noproxy '*' -sS -o /dev/null -w '%{http_code} %{exitcode}' --connect-timeout 2 --max-time 3 ${quote("http://127.0.0.1:9090/")} 2>/dev/null || true)",
        "    http_status=\${http_probe%% *}",
        "    http_exit=\${http_probe#* }",
        "    case \"\$http_status\" in",
        "      [1-5][0-9][0-9]) log_event \"diagnostic endpoint=127.0.0.1:9090 result=http_response status=\$http_status curl_exit=\$http_exit\" ;;",
        "      *)",
        "        case \"\$http_exit\" in",
        "          28) log_event 'diagnostic endpoint=127.0.0.1:9090 result=timeout curl_exit=28' ;;",
        "          *) log_event \"diagnostic endpoint=127.0.0.1:9090 result=no_http_response status=\${http_status:-unknown} curl_exit=\${http_exit:-unknown}\" ;;",
        "        esac",
        "        ;;",
        "    esac",
        "  else",
        "    log_event 'diagnostic endpoint=127.0.0.1:9090 result=tool_unavailable tool=curl'",
        "  fi",
        "  tun_stats=\$(awk -F: '\$1 ~ /^[[:space:]]*tun[0-9][[:alnum:]_.-]*[[:space:]]*$/ { iface=\$1; gsub(/[[:space:]]/, \"\", iface); split(\$2, s, /[[:space:]]+/); printf \"%s:rx_bytes=%s,rx_packets=%s,tx_bytes=%s,tx_packets=%s \", iface, s[2], s[3], s[10], s[11] }' /proc/net/dev 2>/dev/null || true)",
        "  if [ -n \"\$tun_stats\" ]; then",
        "    log_event \"diagnostic tun=result=available counters=\$tun_stats\"",
        "  else",
        "    log_event 'diagnostic tun=result=unavailable reason=no_readable_tun_interface'",
        "  fi",
        "  sleep 30",
        "done",
    ).joinToString("\n")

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

    private fun isSafeLogToken(value: String) =
        value.matches(Regex("[A-Za-z0-9_]+"))

    private fun quote(value: String) = "'${value.replace("'", "'\\''")}'"

    private companion object {
        const val MAX_LOG_BYTES = 262_144
        const val TAG = "KeepAliveUserService"
    }
}
