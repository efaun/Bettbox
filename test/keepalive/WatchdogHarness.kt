package com.appshub.bettbox.keepalive

import com.appshub.bettbox.keepalive.shizuku.WatchdogScript

fun main(args: Array<String>) {
    if (args.firstOrNull() == "compatibility") {
        check(ShizukuCompatibility(true, 13, true).ready)
        check(ShizukuCompatibility(true, 12, true).ready)
        check(!ShizukuCompatibility(true, 11, true).supported)
        check(!ShizukuCompatibility(false, 13, true).ready)
        check(!ShizukuCompatibility(true, 13, false).ready)
        check(ShizukuCompatibility(true, 13, false).supported)
        check(!ShizukuCompatibility(true, 0, true).ready)
        println("API version and authorization gates passed without a fixed UID dependency")
        return
    }
    if (args.firstOrNull() == "script") {
        val packageName = args.getOrNull(2) ?: "com.bernie.bettbox"
        val logsEnabled = args.getOrNull(3)?.toBooleanStrictOrNull() ?: true
        print(WatchdogScript.build(
            packageName, "com.appshub.bettbox.services.BettboxVpnService",
            "$packageName.keepalive", "test-session-1", 1700000000000L, 0,
            logsEnabled = logsEnabled, logDirectory = args[1],
        ))
        return
    }
    val start = KeepAliveSession(enabled = true).requestStart("session-1", 10)
    check(start.expects("session-1"))
    check(!start.expects("session-2"))
    check(start.copy(enabled = false).expects("session-1").not())
    val stopped = start.stop("explicit_stop", "invalidated")
    check(!stopped.desiredRunning && !stopped.expects("session-1"))
    check(stopped.stopReason == "explicit_stop")
    val next = stopped.requestStart("session-2", 20)
    check(next.expects("session-2") && !next.expects("session-1"))
    check(next.stopReason.isEmpty() && next.startedAt == 20L)
    val restarted = start.copy(serviceClass = "old-service").requestStart("session-3", 30)
    check(!restarted.expects("session-1") && restarted.serviceClass == null)
    val revoked = start.stop("vpn_permission_revoked", "permission-session")
    check(revoked.resumeAfterPermission("permission-session", "resumed", 40)?.expects("resumed") == true)
    check(revoked.resumeAfterPermission("older-request", "resumed", 40) == null)
    check(revoked.stop("explicit_stop", "manual-stop").resumeAfterPermission("permission-session", "resumed", 40) == null)
    check(WatchdogScript.marker("com.bernie.bettbox", "session-1") !=
        WatchdogScript.marker("com.bernie.bettbox", "session-2"))
    check(WatchdogScript.quote("a'b") == "'a'\\''b'")
    println("Session invalidation, explicit-start renewal, disable and script markers passed")
}
