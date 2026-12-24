"""Compile the real Kotlin generator and execute its shell with isolated Android command fakes."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[2]
KOTLIN = ROOT / "android/app/src/main/kotlin/com/appshub/bettbox/keepalive"


class WatchdogTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.workspace = tempfile.TemporaryDirectory(prefix="bettbox-watchdog-", dir="/tmp/kilo")
        cls.jar = Path(cls.workspace.name) / "tests.jar"
        subprocess.run([
            "kotlinc", str(KOTLIN / "KeepAliveSession.kt"),
            str(KOTLIN / "ShizukuCompatibility.kt"),
            str(KOTLIN / "shizuku/WatchdogScript.kt"),
            str(Path(__file__).with_name("WatchdogHarness.kt")),
            "-include-runtime", "-d", str(cls.jar),
        ], check=True, capture_output=True, text=True)

    @classmethod
    def tearDownClass(cls):
        cls.workspace.cleanup()

    def run_watcher(self, state="true", stopped=False, service="running", permission="true",
                    history="normal", rotate=False, log_failure=False, sleep_limit=2,
                    package="com.bernie.bettbox", short_component=False,
                    logcat_text="", logcat_exit="0", logs_enabled=True,
                    existing_log=None, provider_logs_enabled=None):
        with tempfile.TemporaryDirectory(dir=self.workspace.name) as folder:
            base = Path(folder)
            bin_dir = base / "bin"
            bin_dir.mkdir()
            logs = base / "logs"
            if log_failure:
                logs.write_text("not a directory")
            else:
                logs.mkdir()
            if rotate:
                (logs / "keepalive.log").write_text("x" * 1048576)
            elif existing_log is not None:
                (logs / "keepalive.log").write_text(existing_log)
            script = subprocess.run(["java", "-jar", str(self.jar), "script", str(logs), package,
                                     str(logs_enabled).lower()],
                                    check=True, capture_output=True, text=True).stdout
            subprocess.run(["sh", "-n"], input=script, check=True, text=True)
            commands = {
                "timeout": '''#!/bin/sh
shift 3
exec "$@"
''',
                "log": '''#!/bin/sh
printf '%s\n' "$*"
''',
                "dumpsys": '''#!/bin/sh
case "$1:$2" in
  package:*)
    printf 'User 0: installed=true stopped=%s\n' "$STOPPED"
    printf '  moe.shizuku.manager.permission.API_V23: granted=%s\n' "$PERMISSION"
    printf 'User 150: installed=true stopped=false\n'
    printf '  moe.shizuku.manager.permission.API_V23: granted=true\n' ;;
  activity:exit-info)
    printf 'ACTIVITY MANAGER PROCESS EXIT INFO\n'
    if [ "$HISTORY" = user ]; then
      printf 'timestamp=2099-01-01 00:00:00.000 pid=42 user=0\n'
      printf 'process=com.bernie.bettbox reason=10 (USER REQUESTED)\n'
    elif [ "$HISTORY" = old_user ]; then
      printf 'timestamp=2000-01-01 00:00:00.000 pid=42 user=0\n'
      printf 'process=com.bernie.bettbox reason=10 (USER REQUESTED)\n'
    elif [ "$HISTORY" = old_low_memory ]; then
      printf 'timestamp=2000-01-01 00:00:00.000 pid=43 user=0\n'
      printf 'process=com.bernie.bettbox reason=3 (LOW_MEMORY) status=0\n'
    elif [ "$HISTORY" = low_memory ]; then
      printf 'timestamp=2099-01-01 00:00:00.000 pid=43 user=0\n'
      printf 'process=com.bernie.bettbox reason=3 (LOW_MEMORY) status=0\n'
    elif [ "$HISTORY" = empty ]; then
      :
    else
      printf 'timestamp=2099-01-01 00:00:00.000 pid=42 user=0\n'
      printf 'process=com.bernie.bettbox reason=2 (SIGNALED) status=9\n'
    fi ;;
  activity:services)
    printf 'ACTIVITY MANAGER SERVICES\n'
    if [ "$SERVICE" != missing ]; then
      printf 'ServiceRecord{abc u0 %s/%s}\n' "$PACKAGE" "$COMPONENT"
      if [ "$SERVICE" = running ] || [ -f "$BASE/recovered" ]; then
        printf 'app=ProcessRecord{abc 42:%s/u0a123}\n' "$PACKAGE"
      else printf 'app=null\n'; fi
    fi ;;
esac
''',
                "content": '''#!/bin/sh
printf 'content\n' >> "$BASE/content.calls"
case "$STATE" in
  true) printf 'Result: Bundle[{active=true, session=test-session-1, logs_enabled=%s}]\n' "$PROVIDER_LOGS_ENABLED" ;;
  false) printf 'Result: Bundle[{active=false, stop_reason=explicit_stop, logs_enabled=%s}]\n' "$PROVIDER_LOGS_ENABLED" ;;
  empty) ;;
  error) printf 'provider unavailable\n' >&2; exit 1 ;;
  misleading) printf 'Result: Bundle[{active=true, session=test-session-1, logs_enabled=%s}]\n' "$PROVIDER_LOGS_ENABLED"; exit 1 ;;
  malformed) printf 'not a bundle active=true\n' ;;
  timeout) exit 124 ;;
  stale) printf 'Result: Bundle[{active=true, session=another-session, logs_enabled=%s}]\n' "$PROVIDER_LOGS_ENABLED" ;;
  post_unknown)
    n=$(wc -l < "$BASE/content.calls")
    if [ "$((n % 3))" -ne 0 ]; then printf 'Result: Bundle[{active=true, session=test-session-1, logs_enabled=%s}]\n' "$PROVIDER_LOGS_ENABLED"; fi ;;
  stop_race)
    n=$(wc -l < "$BASE/content.calls")
    if [ "$n" -gt 1 ]; then printf 'Result: Bundle[{active=false, logs_enabled=%s}]\n' "$PROVIDER_LOGS_ENABLED"
    else printf 'Result: Bundle[{active=true, session=test-session-1, logs_enabled=%s}]\n' "$PROVIDER_LOGS_ENABLED"; fi ;;
esac
''',
                "am": '''#!/bin/sh
printf '%s\n' "$*" >> "$BASE/am.calls"
touch "$BASE/recovered"
printf 'Starting: Intent\n'
''',
                "curl": '''#!/bin/sh
printf '401 0'
''',
                "logcat": '''#!/bin/sh
if [ "$LOGCAT_EXIT" != 0 ]; then
  printf 'logcat unavailable\n' >&2
  exit "$LOGCAT_EXIT"
fi
printf '%s\n' "$LOGCAT_TEXT"
''',
                "pidof": '''#!/bin/sh
printf '%s\n' '14074'
''',
                "sleep": '''#!/bin/sh
n=0
if [ -f "$BASE/sleeps" ]; then n=$(cat "$BASE/sleeps"); fi
n=$((n + 1))
printf '%s' "$n" > "$BASE/sleeps"
if [ "$n" -ge "$SLEEP_LIMIT" ]; then kill -TERM "$PPID"; fi
''',
            }
            for name, body in commands.items():
                path = bin_dir / name
                path.write_text(body)
                path.chmod(0o755)
            env = dict(os.environ, PATH=str(bin_dir) + ":" + os.environ["PATH"], BASE=str(base),
                       STATE=state, STOPPED=str(stopped).lower(), SERVICE=service,
                         PERMISSION=permission, HISTORY=history, SLEEP_LIMIT=str(sleep_limit), PACKAGE=package,
                        LOGS_ENABLED=str(logs_enabled).lower(),
                        PROVIDER_LOGS_ENABLED=str(
                            logs_enabled if provider_logs_enabled is None else provider_logs_enabled
                        ).lower(),
                        LOGCAT_TEXT=logcat_text, LOGCAT_EXIT=str(logcat_exit),
                        COMPONENT=".services.BettboxVpnService" if short_component else
                       "com.appshub.bettbox.services.BettboxVpnService")
            result = subprocess.run(["sh", "-c", script], env=env, capture_output=True,
                                    text=True, timeout=10)
            self.assertEqual(result.returncode, 0, result.stderr)
            text = result.stdout
            calls = (base / "am.calls").read_text() if (base / "am.calls").exists() else ""
            content_calls = (base / "content.calls").exists()
            rotated = (logs / "keepalive.log.1").exists()
            log_file = logs / "keepalive.log"
            log_content = log_file.read_text() if log_file.exists() else ""
            rotated_content = (logs / "keepalive.log.1").read_text() if rotated else ""
            return text, calls, content_calls, rotated, log_content, rotated_content

    def test_session_model(self):
        subprocess.run(["java", "-jar", str(self.jar)], check=True, capture_output=True, text=True)

    def test_shizuku_plus_compatibility_not_uid_gated(self):
        subprocess.run(["java", "-jar", str(self.jar), "compatibility"],
                       check=True, capture_output=True, text=True)
        controller = (KOTLIN / "KeepAliveController.kt").read_text()
        service = (KOTLIN / "shizuku/KeepAliveUserService.kt").read_text()
        self.assertNotIn("Shizuku.getUid()", controller)
        self.assertNotIn("Process.myUid()", service)

    def test_running_service_and_http_401(self):
        text, calls, _, _, _, _ = self.run_watcher()
        self.assertIn("service_running", text)
        self.assertIn("result=http_response status=401", text)
        self.assertFalse(calls)

    def test_exit_incident_collects_correlated_system_evidence_once(self):
        logcat = "\n".join((
            "12-22 17:08:45.000 1000 1000 I ActivityManager: unrelated process started",
            "12-22 17:08:46.300  995  995 I lmkd: Reclaim 'com.bernie.bettbox' reason: low watermark",
            "12-22 17:08:46.315 1000 1000 I ActivityManager: Process com.bernie.bettbox (pid 42) has died https://private.example/path token=abc123",
            "12-22 17:08:47.000 1000 1000 I ActivityManager: system transition context",
            "12-22 17:08:48.000 1000 1000 I ActivityManager: unrelated process started",
            "12-22 17:08:49.000 1000 1000 I ActivityManager: unrelated later line",
        ))
        text, calls, _, _, _, _ = self.run_watcher(logcat_text=logcat)
        self.assertIn("trigger=process_exit", text)
        self.assertIn("reason=2 (SIGNALED) status=9", text)
        self.assertIn("system_evidence_result", text)
        self.assertIn("system_log incident=test-session-1-process_exit-20990101000000000-42", text)
        self.assertIn("lmkd: Reclaim", text)
        self.assertIn("ActivityManager: Process com.bernie.bettbox", text)
        self.assertIn("system transition context", text)
        self.assertNotIn("unrelated later line", text)
        self.assertIn("<url-redacted> token=<redacted>", text)
        self.assertEqual(text.count("incident_detected id=test-session-1-process_exit-"), 1)
        self.assertIn("watchdog_requested=false", text)
        self.assertFalse(calls)

    def test_low_memory_and_missing_exit_history_remain_explicit(self):
        text, calls, _, _, _, _ = self.run_watcher(history="low_memory")
        self.assertIn("reason=3 (LOW_MEMORY)", text)
        self.assertIn("trigger=process_exit", text)
        self.assertNotIn("reason=SIGNALED", text)
        self.assertFalse(calls)
        text, calls, _, _, _, _ = self.run_watcher(history="empty")
        self.assertIn("process_exit state=not_found", text)
        self.assertNotIn("incident_detected", text)
        self.assertFalse(calls)

    def test_logcat_failure_is_recorded_without_changing_monitoring(self):
        text, calls, _, _, _, _ = self.run_watcher(logcat_exit="1")
        self.assertIn("system_evidence_result", text)
        self.assertIn("state=failed exit=1", text)
        self.assertIn("service_running", text)
        self.assertFalse(calls)

    def test_empty_and_truncated_system_evidence_are_explicit(self):
        text, _, _, _, _, _ = self.run_watcher(logcat_text="ordinary unrelated output")
        self.assertIn("system_evidence_empty", text)
        self.assertIn("no_matching_lines_in_retained_buffers", text)
        evidence = "\n".join(
            f"12-22 17:08:{index % 60:02d}.000  995 995 I lmkd: reclaim candidate {index}"
            for index in range(125)
        )
        text, _, _, _, _, _ = self.run_watcher(logcat_text=evidence)
        self.assertIn("policy=retain_latest_120", text)
        self.assertIn("selected=125", text)

    def test_unknown_queries_keep_heartbeat_without_recovery(self):
        for state in ("empty", "error", "misleading", "malformed", "timeout"):
            with self.subTest(state=state):
                text, calls, _, _, _, _ = self.run_watcher(state=state, service="missing")
                self.assertIn("state=unknown", text)
                self.assertGreaterEqual(text.count("heartbeat session="), 2)
                self.assertNotIn("reason=desired_stopped", text)
                self.assertFalse(calls)

    def test_explicit_stop_and_stale_session_do_not_recover(self):
        for state, reason in (("false", "desired_stopped"), ("stale", "session_replaced")):
            text, calls, _, _, _, _ = self.run_watcher(state=state, service="missing")
            self.assertIn("reason=" + reason, text)
            self.assertFalse(calls)

    def test_force_stop_does_not_even_contact_provider(self):
        text, calls, content_called, _, _, _ = self.run_watcher(stopped=True)
        self.assertIn("reason=package_force_stopped", text)
        self.assertFalse(calls or content_called)

    def test_target_user_permission_is_not_other_users_grant(self):
        text, calls, content_called, _, _, _ = self.run_watcher(permission="false")
        self.assertIn("reason=permission_revoked", text)
        self.assertFalse(calls or content_called)

    def test_user_requested_exit_veto_and_old_exit_ignored(self):
        text, calls, content_called, _, _, _ = self.run_watcher(history="user")
        self.assertIn("reason=user_requested_process_stop", text)
        self.assertFalse(calls or content_called)
        text, _, content_called, _, _, _ = self.run_watcher(history="old_user")
        self.assertIn("service_running", text)
        self.assertTrue(content_called)

    def test_old_low_memory_exit_with_running_service_is_attributed_unknown_once(self):
        text, calls, content_called, _, _, _ = self.run_watcher(history="old_low_memory", sleep_limit=4)
        self.assertIn("historical_exit_attribution", text)
        self.assertIn("attribution=unknown reason=exit_predates_observer", text)
        self.assertIn("exit_pid=43 exit_reason_code=3", text)
        self.assertIn("watcher_session=test-session-1", text)
        self.assertIn("service_state=running", text)
        self.assertIn("watchdog_requested=false", text)
        self.assertNotIn("actor=watchdog", text)
        self.assertEqual(text.count("historical_exit_attribution"), 1)
        self.assertFalse(calls)

    def test_old_exit_with_missing_service_uses_existing_watchdog_recovery_path(self):
        text, calls, _, _, _, _ = self.run_watcher(history="old_low_memory", service="record_only")
        self.assertNotIn("historical_exit_attribution", text)
        self.assertIn("trigger=service_missing", text)
        self.assertIn("actor=watchdog state=service_running", text)
        self.assertIn("watchdog_requested=true", text)
        self.assertIn("start --user 0 -a com.bernie.bettbox.action.START", calls)

    def test_record_without_live_process_requires_recovery(self):
        text, calls, _, _, _, _ = self.run_watcher(service="record_only")
        self.assertIn("recovery_result", text)
        self.assertIn("actor=watchdog state=service_running", text)
        self.assertIn("watchdog_requested=true", text)
        self.assertIn("start --user 0 -a com.bernie.bettbox.action.START", calls)
        self.assertIn("--ez bettbox_watchdog_recovery true", calls)
        self.assertIn("--es bettbox_watchdog_session test-session-1", calls)
        self.assertNotIn("broadcast", calls)

    def test_stop_while_recovery_pending(self):
        text, calls, _, _, _, _ = self.run_watcher(state="stop_race", service="missing")
        self.assertIn("reason=desired_stopped", text)
        self.assertFalse(calls)

    def test_rotation_and_file_failure_do_not_stop_monitoring(self):
        _, calls, _, rotated, _, _ = self.run_watcher(rotate=True)
        self.assertTrue(rotated)
        self.assertFalse(calls)
        text, _, _, _, _, _ = self.run_watcher(log_failure=True)
        self.assertGreaterEqual(text.count("heartbeat session="), 2)

    def test_unknown_post_checks_still_limit_actual_start_attempts(self):
        text, calls, _, _, _, _ = self.run_watcher(state="post_unknown", service="missing", sleep_limit=12)
        self.assertIn("reason=recovery_limit_reached", text)
        self.assertEqual(len(calls.splitlines()), 3)

    def test_default_package_accepts_short_and_full_service_components(self):
        for short in (True, False):
            text, calls, _, _, _, _ = self.run_watcher(package="com.appshub.bettbox", short_component=short)
            self.assertIn("service_running", text)
            self.assertFalse(calls)

    def test_disabled_watchdog_logs_suppress_both_sinks_without_affecting_monitoring(self):
        text, calls, _, rotated, log_content, _ = self.run_watcher(
            logs_enabled=False, service="record_only", existing_log="keep this file\n")
        self.assertEqual(text, "")
        self.assertTrue(calls)
        self.assertFalse(rotated)
        self.assertEqual(log_content, "keep this file\n")

    def test_logs_can_be_enabled_by_provider_after_watcher_start(self):
        text, _, _, _, log_content, _ = self.run_watcher(
            logs_enabled=False, service="running", provider_logs_enabled=True)
        self.assertIn("service_running", text)
        self.assertIn("heartbeat session=", log_content)

    def test_logging_preference_defaults_off_and_is_independent(self):
        store = (KOTLIN / "KeepAliveStateStore.kt").read_text()
        provider = (KOTLIN / "KeepAliveStateProvider.kt").read_text()
        controller = (KOTLIN / "KeepAliveController.kt").read_text()
        service = (KOTLIN / "shizuku/KeepAliveUserService.kt").read_text()
        self.assertIn('getBoolean(KEY_WATCHDOG_LOGS_ENABLED, false)', store)
        self.assertIn('putBoolean("logs_enabled", KeepAliveStateStore.areWatchdogLogsEnabled(appContext))', provider)
        self.assertIn('"watchdogLogsEnabled" to KeepAliveStateStore.areWatchdogLogsEnabled(context)', controller)
        self.assertIn('writeLog && !appendLocalLog', service)

    def test_merge_preserved_custom_keepalive_tree(self):
        for path in (
            "android/app/src/main/kotlin/com/appshub/bettbox/keepalive/KeepAliveController.kt",
            "android/app/src/main/kotlin/com/appshub/bettbox/keepalive/shizuku/WatchdogScript.kt",
            "android/app/src/main/aidl/com/appshub/bettbox/keepalive/shizuku/IKeepAliveUserService.aidl",
            "test/keepalive/WatchdogHarness.kt",
        ):
            self.assertTrue((ROOT / path).is_file(), path)


if __name__ == "__main__":
    unittest.main()
