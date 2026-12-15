package com.appshub.bettbox.keepalive.shizuku;

interface IKeepAliveUserService {
    void destroy();

    boolean startWatchdog(
        String packageName,
        String serviceClassName,
        String stateProviderAuthority,
        String recoveryAction
    );

    boolean stopWatchdog(String packageName, String reason);

    boolean isWatchdogRunning(String packageName);
}
