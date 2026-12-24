# Android Watchdog Logging Contract

## Scope / Trigger

This contract applies when changing Android Shizuku keepalive watchdog diagnostics, their Flutter setting, the native provider, or UserService IPC. It does not cover Bettbox application logs or Clash core logs.

## Signatures

- SharedPreferences: `bettbox_keep_alive`, key `watchdog_logs_enabled`, missing value defaults to `false`.
- MethodChannel: `setWatchdogLogsEnabled({enabled: boolean})` returns `{enabled: boolean, status: object}`.
- Provider call: `isCoreActive` includes `logs_enabled: boolean` in its Bundle.
- AIDL start includes `logsEnabled: boolean`; stop includes `writeLog: boolean`.
- `WatchdogScript.build(..., logsEnabled: Boolean = false, logDirectory: String = ...)` sets the initial gate; script `VERSION` must change with an incompatible script/UserService contract.

## Contracts

- The setting is independent of Shizuku watchdog enablement and defaults off for new and upgraded installations with no key.
- When disabled, only watchdog-owned logcat and file logging are suppressed. Monitoring, provider reads, process checks, and recovery decisions continue.
- The watcher refreshes the preference from each successful provider Bundle before any event output. A missing/unknown field fails closed for watchdog logging.
- Disabling the watchdog must not append a stop/destruction record. Neither disabling logs nor disabling the watchdog deletes, truncates, or rotates existing `keepalive.log` / `.1` files.
- When enabled, retain the existing `/sdcard/Download/Bettbox/keepalive.log` dual-sink behavior, 1 MiB `.1` rotation, redaction, bounded diagnostics, and file-error fallback.
- No proxy configuration, nodes, credentials, tokens, or URLs may be added to watchdog logs.

## Validation & Error Matrix

| Condition | Required behavior |
|---|---|
| Preference missing | Report false; no watchdog logs |
| Setter commit fails | Return failure; UI refreshes actual persisted state |
| Provider field missing/malformed | Keep fail-closed logging gate; do not change recovery authorization |
| Logcat/file sink fails while enabled | Preserve existing fallback and continue watchdog monitoring |
| Logging disabled | Do not call either logcat or file/rotation sink; monitoring remains active |
| Watchdog is stopped | Stop process without a new stop log; preserve existing files |

## Good / Base / Bad Cases

- **Good**: state Bundle says `logs_enabled=false`; watcher continues checks but `log_event` returns before both sinks.
- **Base**: preference is enabled before start; script starts with logging enabled and retains current sink behavior.
- **Bad**: gating only file writes while still calling `log` when disabled, or using the switch to stop recovery checks.

## Tests Required

- Execute the generated script and assert disabled mode produces no stdout logcat shim output, does not create/rotate or modify existing files, and still reads provider/checks services/recovery.
- Assert an initially disabled script enables logging after a provider response opts in.
- Retain assertions for enabled redaction, 1 MiB rotation, sink failure, session-stop handling, and recovery limits.
- Assert missing preference defaults false and UI/channel status surfaces the persisted value.

## Wrong vs Correct

### Wrong

```sh
log_event() {
  log -t BettboxKeepAliveWatchdog "$1"
  [ "$logs_enabled" = true ] || return 0
  printf ... >> "$log_file"
}
```

### Correct

```sh
log_event() {
  [ "$logs_enabled" = true ] || return 0
  log -t BettboxKeepAliveWatchdog "$1"
  # Existing file and rotation sink follows.
}
```

The early return is required to honor the user's explicit opt-out across both watchdog-owned sinks.
