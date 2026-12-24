package com.appshub.bettbox.keepalive.shizuku;

interface IKeepAliveUserService {
    void destroy();

    boolean startWatchdog(
        String packageName,
        String serviceClassName,
        String stateProviderAuthority,
        String sessionId,
        long sessionStartedAt,
        int userId,
        boolean logsEnabled
    );

    boolean stopWatchdog(String packageName, String reason, boolean writeLog);

    boolean isWatchdogRunning(String packageName);
}
