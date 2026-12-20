package com.appshub.bettbox.keepalive.shizuku

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Pure generator: regression tests execute exactly the script shipped to Shizuku. */
internal object WatchdogScript {
    const val VERSION = 7
    const val MAX_LOG_BYTES = 262_144

    fun markerPrefix(packageName: String) = "bettbox_keepalive_watchdog_${packageName.replace('.', '_')}"
    fun marker(packageName: String, sessionId: String) = "${markerPrefix(packageName)}_v${VERSION}_$sessionId"
    fun quote(value: String) = "'${value.replace("'", "'\\''")}'"

    fun build(
        packageName: String,
        serviceClassName: String,
        authority: String,
        sessionId: String,
        startedAt: Long,
        userId: Int,
        logDirectory: String = "/sdcard/Download/Bettbox",
    ): String = TEMPLATE.trimIndent()
        .replace("@PACKAGE@", quote(packageName))
        .replace("@SERVICE@", quote(serviceClassName))
        .replace("@SHORT_SERVICE@", quote(if (serviceClassName.startsWith("$packageName."))
            serviceClassName.removePrefix(packageName) else serviceClassName))
        .replace("@URI@", quote("content://$authority"))
        .replace("@SESSION@", quote(sessionId))
        .replace("@STARTED@", quote(SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(startedAt))))
        .replace("@USER@", userId.toString())
        .replace("@COMPONENT@", quote("$packageName/com.appshub.bettbox.TempActivity"))
        .replace("@ACTION@", quote("$packageName.action.START"))
        .replace("@LOG_DIR@", quote(logDirectory))
        .replace("@MARKER@", quote(marker(packageName, sessionId)))
        .replace("@MAX_LOG_BYTES@", MAX_LOG_BYTES.toString())
        .replace("@VERSION@", VERSION.toString())

    private val TEMPLATE = """
        package=@PACKAGE@
        service=@SERVICE@
        short_service=@SHORT_SERVICE@
        session=@SESSION@
        started=@STARTED@
        user_id=@USER@
        marker=@MARKER@
        log_dir=@LOG_DIR@
        log_file="${'$'}log_dir/keepalive.log"
        failures=0
        attempts=0
        log_event() {
          log -t BettboxKeepAliveWatchdog "${'$'}1"
          if ! mkdir -p "${'$'}log_dir" 2>/dev/null; then log -t BettboxKeepAliveWatchdog 'file logging failed: mkdir'; return 0; fi
          if [ -f "${'$'}log_file" ] && [ "${'$'}(wc -c < "${'$'}log_file" 2>/dev/null || printf 0)" -ge @MAX_LOG_BYTES@ ]; then
            mv -f "${'$'}log_file" "${'$'}log_file.1" 2>/dev/null || log -t BettboxKeepAliveWatchdog 'file logging failed: rotate'
          fi
          printf '%s %s\n' "${'$'}(date '+%Y-%m-%dT%H:%M:%S%z')" "${'$'}1" >> "${'$'}log_file" 2>/dev/null || log -t BettboxKeepAliveWatchdog 'file logging failed: append'
          return 0
        }
        summary() { printf '%s' "${'$'}1" | tr '\r\n' '  ' | cut -c 1-180; }
        trap 'log_event "watchdog_exit status=${'$'}?"' EXIT
        trap 'log_event "exit reason=signal_received"; exit 0' TERM INT HUP
        log_event "watchdog_started version=@VERSION@ session=${'$'}session user=${'$'}user_id package=${'$'}package"
        if ! command -v timeout >/dev/null 2>&1; then
          log_event 'exit reason=timeout_tool_unavailable'
          exit 0
        fi
        check_package() {
          log_event 'query_started phase=package'
          package_output=${'$'}(timeout -k 2 8 dumpsys package "${'$'}package" 2>&1)
          package_rc=${'$'}?
          if [ "${'$'}package_rc" -ne 0 ]; then
            log_event "query_result phase=package state=unknown exit=${'$'}package_rc detail=${'$'}(summary "${'$'}package_output")"
            return 1
          fi
          user_state=${'$'}(printf '%s\n' "${'$'}package_output" | awk -v u="${'$'}user_id" '${'$'}0 ~ "^[[:space:]]*User " u ":" { print; exit }')
          case "${'$'}user_state" in
            *stopped=true*) log_event 'exit reason=package_force_stopped'; exit 0 ;;
            *installed=true*stopped=false*) ;;
            *) log_event 'query_result phase=package state=unknown reason=user_state_unavailable'; return 1 ;;
          esac
          permission=${'$'}(printf '%s\n' "${'$'}package_output" | awk -v u="${'$'}user_id" '
            /^[[:space:]]*User [0-9]+:/ { current=(${ '$' }0 ~ "^[[:space:]]*User " u ":") }
            current && /moe.shizuku.manager.permission.API_V23:/ { print; exit }')
          case "${'$'}permission" in
            *granted=true*) return 0 ;;
            *granted=false*) log_event 'exit reason=permission_revoked'; exit 0 ;;
            *) log_event 'query_result phase=permission state=unknown'; return 1 ;;
          esac
        }
        check_exit_history() {
          log_event 'query_started phase=exit_history'
          exit_output=${'$'}(timeout -k 2 8 dumpsys activity exit-info "${'$'}package" 2>&1)
          exit_rc=${'$'}?
          if [ "${'$'}exit_rc" -ne 0 ]; then
            log_event "query_result phase=exit_history state=unknown exit=${'$'}exit_rc"
            return 1
          fi
          case "${'$'}exit_output" in
            *'ACTIVITY MANAGER PROCESS EXIT INFO'*) ;;
            *) log_event 'query_result phase=exit_history state=unknown'; return 1 ;;
          esac
          user_stop=${'$'}(printf '%s\n' "${'$'}exit_output" | awk -v since="${'$'}started" -v p="${'$'}package" -v u="${'$'}user_id" '
            /timestamp=/ { stamp=substr(${ '$' }0, index(${ '$' }0,"timestamp=")+10,23); target=(${ '$' }0 ~ " user=" u "([[:space:]]|${ '$' })") }
            target && stamp >= since && index(${ '$' }0,"process=" p " ") && /reason=(10|11) / { print "yes"; exit }')
          if [ "${'$'}user_stop" = yes ]; then log_event 'exit reason=user_requested_process_stop'; exit 0; fi
          exit_summary=${'$'}(printf '%s\n' "${'$'}exit_output" | awk '/timestamp=/ { ts=${ '$' }0 } /process=/ { print ts " " ${ '$' }0; exit }')
          log_event "diagnostic process_exit=${'$'}(summary "${'$'}exit_summary")"
          return 0
        }
        read_state() {
          log_event 'query_started phase=desired_state'
          state_output=${'$'}(timeout -k 2 8 content call --user "${'$'}user_id" --uri @URI@ --method isCoreActive 2>&1)
          state_rc=${'$'}?
          state=unknown
          if [ "${'$'}state_rc" -eq 0 ]; then
            case "${'$'}state_output" in
              'Result: Bundle['*)
                if printf '%s' "${'$'}state_output" | grep -Eq '(^|[,{[:space:]])active=false([,}[:space:]]|${'$'})'; then
                  state=inactive
                elif printf '%s' "${'$'}state_output" | grep -Eq '(^|[,{[:space:]])active=true([,}[:space:]]|${'$'})'; then
                  reported_session=${'$'}(printf '%s' "${'$'}state_output" | sed -n 's/.*[,{ ]session=\([^,} ]*\).*/\1/p')
                  if [ "${'$'}reported_session" = "${'$'}session" ]; then state=active; else state=stale; fi
                fi
                ;;
            esac
          fi
          log_event "query_result phase=desired_state state=${'$'}state exit=${'$'}state_rc"
          case "${'$'}state" in
            inactive) log_event "exit reason=desired_stopped detail=${'$'}(summary "${'$'}state_output")"; exit 0 ;;
            stale) log_event 'exit reason=session_replaced'; exit 0 ;;
            active) return 0 ;;
            *) log_event "diagnostic desired_state_unknown detail=${'$'}(summary "${'$'}state_output")"; return 1 ;;
          esac
        }
        read_service() {
          log_event 'query_started phase=service'
          services=${'$'}(timeout -k 2 8 dumpsys activity services "${'$'}package" 2>&1)
          services_rc=${'$'}?
          if [ "${'$'}services_rc" -ne 0 ]; then
            log_event "query_result phase=service state=unknown exit=${'$'}services_rc"
            service_state=unknown
            return
          fi
          case "${'$'}services" in
            *'ACTIVITY MANAGER SERVICES'*) ;;
            *) service_state=unknown; log_event 'query_result phase=service state=unknown'; return ;;
          esac
          present=${'$'}(printf '%s\n' "${'$'}services" | awk -v s="${'$'}service" -v short="${'$'}short_service" -v p="${'$'}package" -v u="${'$'}user_id" '
            /ServiceRecord\{/ {
              line=${'$'}0; gsub(/[{}]/," ",line); n=split(line,fields,/[[:space:]]+/); correct_user=0; component=0
              for (i=1;i<=n;i++) { if (fields[i]=="u" u) correct_user=1; if (fields[i]==p "/" s || fields[i]==p "/" short) component=1 }
              target=(correct_user && component)
            }
            target && /app=ProcessRecord\{/ && index(${ '$' }0,p "/u" u "a") { print "yes"; exit }')
          if [ "${'$'}present" = yes ]; then service_state=running; else service_state=missing; fi
          log_event "check result=service_${'$'}service_state"
          log_event "diagnostic service=${'$'}service_state"
        }
        while true; do
          log_event "heartbeat session=${'$'}session failures=${'$'}failures attempts=${'$'}attempts"
          if ! check_package || ! check_exit_history || ! read_state; then sleep 30; continue; fi
          read_service
          if [ "${'$'}service_state" = running ]; then failures=0; attempts=0; fi
          if [ "${'$'}service_state" = missing ]; then
            # Refresh all stop guards before an activity launch can wake the application.
            if check_package && check_exit_history && read_state; then
              if [ "${'$'}attempts" -ge 3 ]; then log_event 'exit reason=recovery_limit_reached'; exit 0; fi
              attempts=${'$'}((attempts + 1))
              log_event 'recovery requested method=activity_start'
              recovery_output=${'$'}(timeout -k 2 8 am start --user "${'$'}user_id" -a @ACTION@ -f 0x18000000 -n @COMPONENT@ --ez bettbox_watchdog_recovery true --es bettbox_watchdog_session "${'$'}session" 2>&1)
              recovery_rc=${'$'}?
              log_event "recovery dispatch_exit=${'$'}recovery_rc detail=${'$'}(summary "${'$'}recovery_output")"
              sleep 20
              if ! check_package || ! check_exit_history || ! read_state; then sleep 30; continue; fi
              read_service
              case "${'$'}service_state" in
                running) failures=0; attempts=0; log_event 'recovery result=service_running' ;;
                missing) failures=${'$'}((failures + 1)); log_event "recovery result=service_missing failures=${'$'}failures" ;;
                *) log_event 'recovery result=unknown' ;;
              esac
              if [ "${'$'}failures" -ge 3 ]; then log_event 'exit reason=recovery_limit_reached'; exit 0; fi
            fi
          fi
          if command -v curl >/dev/null 2>&1; then
            probe=${'$'}(curl --noproxy '*' -sS -o /dev/null -w '%{http_code} %{exitcode}' --connect-timeout 2 --max-time 3 http://127.0.0.1:9090/ 2>/dev/null || true)
            http_status=${'$'}{probe%% *}
            http_exit=${'$'}{probe#* }
            case "${'$'}http_status" in
              [1-5][0-9][0-9]) log_event "diagnostic endpoint=127.0.0.1:9090 result=http_response status=${'$'}http_status curl_exit=${'$'}http_exit" ;;
              *) case "${'$'}http_exit" in
                28) log_event 'diagnostic endpoint=127.0.0.1:9090 result=timeout curl_exit=28' ;;
                *) log_event "diagnostic endpoint=127.0.0.1:9090 result=no_http_response status=${'$'}{http_status:-unknown} curl_exit=${'$'}{http_exit:-unknown}" ;;
              esac ;;
            esac
          else log_event 'diagnostic endpoint=127.0.0.1:9090 result=tool_unavailable tool=curl'; fi
          tun=${'$'}(awk -F: '${'$'}1 ~ /^[[:space:]]*tun[0-9][[:alnum:]_.-]*[[:space:]]*${'$'}/ { iface=${'$'}1; gsub(/[[:space:]]/, "", iface); split(${ '$' }2,s,/[[:space:]]+/); printf "%s:rx_bytes=%s,rx_packets=%s,tx_bytes=%s,tx_packets=%s ",iface,s[2],s[3],s[10],s[11] }' /proc/net/dev 2>/dev/null)
          if [ -n "${'$'}tun" ]; then log_event "diagnostic tun=result=available counters=${'$'}tun";
          else log_event 'diagnostic tun=result=unavailable reason=no_readable_tun_interface'; fi
          sleep 30
        done
    """
}
