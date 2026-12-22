# Quality Guidelines

> Code quality standards for backend development.

---

## Overview

<!--
Document your project's quality standards here.

Questions to answer:
- What patterns are forbidden?
- What linting rules do you enforce?
- What are your testing requirements?
- What code review standards apply?
-->

(To be filled by the team)

---

## Forbidden Patterns

<!-- Patterns that should never be used and why -->

(To be filled by the team)

---

## Required Patterns

<!-- Patterns that must always be used -->

(To be filled by the team)

---

## Testing Requirements

<!-- What level of testing is expected -->

(To be filled by the team)

---

## Code Review Checklist

<!-- What reviewers should check -->

(To be filled by the team)

## Scenario: Shizuku Watchdog Recovery

### 1. Scope / Trigger

Applies to native keep-alive state, Shizuku UserService, TempActivity recovery and
ColdStart/VpnPlugin lifecycle edits. Use the existing authorized Shizuku or
Shizuku+ UserService channel; do not add privilege escalation or change the
manager's startup mode. A fixed UID is not a Shizuku API compatibility contract.

### 2. Signatures

- `IKeepAliveUserService.startWatchdog(packageName, serviceClassName, authority, sessionId, sessionStartedAt: long, userId: int)`.
- `KeepAliveStateProvider.call("isCoreActive", ...)` returns a Bundle with
  `active: boolean`, `session: string`, `stop_reason: string`.
- Watcher START uses `${package}.action.START`, flags `0x18000000`, component
  `${package}/com.appshub.bettbox.TempActivity`, boolean extra
  `bettbox_watchdog_recovery`, and string extra `bettbox_watchdog_session`.

### 3. Contracts

- `ShizukuCompatibility.supported` means only API version >= 12; `ready` additionally
  requires an available Binder and granted permission. Never fold UID checks into
  the version-support flag or reject an authorized UserService by a fixed UID.
  This prevents a compatible Shizuku+ manager from being mislabeled "API too old".

- Persisted `desired_running` is intent, not process/service liveness. Explicit
  start renews `session_id`; stop persists false and invalidates the session
  before teardown. Service loss must not clear intent. A persistence failure
  disables automatic recovery, not an explicit VPN start.
- Provider reads state using its own Context; it must not require Application
  singleton initialization. Native recovery rechecks enabled intent, session,
  correlated user-stop history and VPN permission before startup.
- Before contacting the provider or launching an activity, the script checks
  the target user's package stopped state and Shizuku permission. Activity
  launch must not override a user force stop.
- Accept both full and shortened service components, matched to the target
  user. A ServiceRecord without its actual ProcessRecord is not a running service.
- Increment attempts on every START dispatch, including unknown confirmation;
  limit consecutive attempts to three and reset only on confirmed running service.
- Match watcher PIDs using shell argv marker tokens, not arbitrary command-line
  substrings. UserService version and `WatchdogScript.VERSION` change together.

### 4. Validation & Error Matrix

| Evidence | Required behavior |
| --- | --- |
| API 13 / permission missing | Supported=true, ready=false; not an old-version error |
| Known API below 12 | Unsupported; no UserService startup |
| Successful active=true + matching session | Monitoring/recovery permitted |
| Successful active=false or stale session | Log terminal reason, no recovery |
| Error / empty / malformed / timeout | Unknown; heartbeat/retry, no recovery |
| Target-user force-stop or permission revoke | Stop before provider/START |
| Correlated USER_REQUESTED / USER_STOPPED exit | No automatic recovery |
| Failed/unknown post-START check | Still charges one dispatch attempt |
| File logging fails | Logcat fallback; monitoring continues |

### 5. Good / Base / Bad Cases

- Good: system kills the process, desired intent survives, positive state allows
  guarded START and an actual service process confirms recovery.
- Base: service runs; HTTP 401 and TUN counters remain diagnostic only.
- Bad: plain signal 9 is called a user stop, unknown is called false, another
  Android user's permission authorizes recovery, or am acceptance means success.

### 6. Tests Required

Run `mise exec -- python3 -m unittest discover -s test/keepalive -p 'test_*.py' -v`.
The harness compiles the actual Kotlin generator and executes its generated
script with isolated Android command fakes. Assert tri-state behavior, session
invalidation, permission callback staleness, force-stop before provider access,
target-user permissions, full/short components, real-process detection, attempt
limits, Shizuku+/stock API compatibility without fixed UID gates, and log
rotation/fallback. Build ARM64 Standard Debug/Release and verify
R8 retains UserService/AIDL/manifest entry points. Live kill/recovery tests and
APK installation require separate approval; mocks do not prove OEM survival.

Accessibility diagnostics must account for the inspector itself. The bundled
mobilecli 1.0.29 persistent UiAutomation connection was reproduced unbinding FV
and Shizuku+ AICore while their enable flags remained true; releasing the verified
DeviceServer PID restored both without changing Bettbox/VPN. Do not use a default
suppressing UI inspector as a neutral observer. Use ordinary ADB dumpsys before
and after the intervention, scan the whole multi-line Bound-services block, and
require FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES for future non-interfering UI
connections. Do not use global daemon shutdown as a permission-neutral cleanup:
that version also resets the shell MOCK_LOCATION AppOp. Only stop a verified
debug-helper PID when authorized, never broad-match user app processes.

Droidbridge `ui_tree` also produced about two seconds of unbinding in a controlled
test, then recovered before the tool returned. Post-call checks alone can miss
this: use bounded concurrent ADB samples when comparing inspectors. Droidbridge
Home-key samples stayed bound; do not generalize that result to untested actions
or infer its internal connection flags without source evidence.

## Development Pitfalls: Watchdog Recovery and Device Inspection

These are evidence-backed lessons from the 2026-12 work. Apply workflow Phase 3.3
on every Finish work invocation; keep new transient evidence in the task record.

Native fixes passed 13 regressions and Standard ARM64 builds; live process-death
acceptance and full Lint remain deferred/blocked. Inspector defects were diagnosed
and mitigated, not patched in mobilecli/droidbridge. Prevention rules below must
not be read as claims that every outstanding tool or device issue is resolved.

| Pitfall / evidence | Cause or limit | Correction / prevention |
| --- | --- | --- |
| Process signal 9 followed by watcher `core_inactive` exit | Old query collapsed false/errors/empty output; signal 9 does not identify the killer | Separate true/false/unknown and intent/liveness, retain query exit/timeout evidence; do not claim a native-core crash without proof |
| Explicit stop races with pending START | An old request could restore START after session invalidation | Persist stop before teardown, renew tokens and recheck inside run lock/native recovery; honor package/user stop vetoes |
| Shizuku+ API 13 incorrectly reported as too old | We translated a no-extra-privilege constraint into UID=2000 and mixed identity into version support | Version support is independent of UID; readiness checks Binder and authorization; preserve the manager's existing startup mode |
| Cancelled ColdStart retained a builder; replacement dropped itself | Cancellable finally skipped cleanup; tryLock rejected replacement after session renewal | Serialize replacements; NonCancellable+Main only for builder destruction; test stale/cancelled launches |
| VPN grant reused an invalid session | Revocation had cancelled the original start | Rearm only the current revoked session; a later stop/start invalidates the callback |
| ServiceRecord looked alive or short component was missed | Records can outlive processes; Android shortens component names | Match target user and full/short component; require a live ProcessRecord and service-confirmed recovery |
| Unknown confirmation bypassed launch cap | Only confirmed missing-service failures counted | Charge each START dispatch, cap at three and reset only on confirmed running service |
| Updated APK reused stale watcher behavior | Cached UserService/script crossed version or session boundary | Version together and replace only verified package-owned argv-marker matches |
| FV enabled but unbound during mobilecli inspection | Persistent UiAutomation suppressed other services; controlled release restored FV/AICore with Bettbox still running | Inspectors are interventions; require non-suppressing flags or use ordinary ADB diagnostics; do not blame the VPN based on timing alone |
| Droidbridge looked harmless after return | A one-shot UI dump briefly unbound services, then recovered before return | Use finite concurrent sampling; do not generalize Home-key results to UI reads |
| Bound-list matcher falsely reported FV absent | It checked only the first line of a multi-line block | Scan the full Bound block and live Binder/hasBound; old DEAD history is not current state |
| Official debug shutdown unexpectedly touched settings | mobilecli also resets the shell MOCK_LOCATION AppOp | Inspect cleanup semantics before promising no changes; prefer an authorized, verified helper PID and disclose unexpected actions |
| APK acceptance did not prove correct variant/user | Standard flag, ABI, applicationId, signing and Android user are independent | Build Standard ARM64, verify signature/installed hash, replace user 0 without data clearing and inspect R8 entry points |
| Full Lint blocked despite builds/tests passing | Existing plugin test dependencies lacked cache entries | Record exact blockers; do not change unrelated dependencies, erase caches or claim an unrun check passed; separate mocks/builds from live kill acceptance |
| Written docs were missing from Git | Repository-wide `*.md` ignore rule hid specs and plans | Explicitly approve/stage intended documentation only, never force-add the workspace |
| Incident evidence parser or logcat filter passed only the happy path | `dumpsys` fields may end at EOL, broad system tags include unrelated lines, and streaming context selection is order-sensitive | Test EOL-terminated fields, empty/LOW_MEMORY histories, unrelated lines and truncation; collect bounded source output before deterministic target/PID and ±2-line selection |
| Kotlin redaction used a replacement template with a capture-group token | String interpolation can make `$1` ambiguous or literal in a replacement expression | Use `Regex.replace { match -> match.groupValues[1] + "<redacted>" }`, then compile the Android source |
| Sensitive history cleanup rewrote only the checked-out branch | Other advertised refs and operation metadata can retain old objects | Enumerate all refs before rewrite, verify each remote ref and path after push, and rotate exposed credentials regardless of object reachability |

### 7. Wrong vs Correct

- Wrong: check the session only before queuing a start coroutine, then mutate
  run state later; `tryLock()` drops a replacement after it invalidates the old
  session; cancellable finally skips builder cleanup.
- Correct: recheck captured session inside the run lock before START mutation;
  cancel/serialize replacement launches; destroy only the builder using
  `withContext(NonCancellable + Dispatchers.Main)` in finally.
- Wrong: interpret "no extra privilege operations" as "reject every UID except
  2000", then reuse that result as API-version support. Correct: let Shizuku manage
  the authorized execution channel; gate on API version, Binder and permission separately.
