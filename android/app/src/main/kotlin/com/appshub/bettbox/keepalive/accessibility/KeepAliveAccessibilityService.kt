package com.appshub.bettbox.keepalive.accessibility

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * A system-bound, opt-in process-priority aid. It deliberately does not inspect
 * accessibility events, window content, or perform actions.
 */
class KeepAliveAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit
}
