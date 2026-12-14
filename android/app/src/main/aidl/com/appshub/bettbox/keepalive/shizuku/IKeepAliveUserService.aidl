package com.appshub.bettbox.keepalive.shizuku;

interface IKeepAliveUserService {
    void destroy() = 16777114;

    boolean startWatchdog(
        String packageName,
        String serviceClassName,
        String stateProviderAuthority,
        String recoveryAction
    );

    boolean stopWatchdog(String packageName);

    boolean isWatchdogRunning(String packageName);
}
