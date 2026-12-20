package com.appshub.bettbox

import android.app.Activity
import android.os.Bundle
import com.appshub.bettbox.extensions.wrapAction
import com.appshub.bettbox.widget.HomeWidgetRenderer
import com.appshub.bettbox.widget.HomeWidgets
import com.appshub.bettbox.keepalive.KeepAliveRecovery

class TempActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent.action) {
            wrapAction("START") -> {
                if (intent.getBooleanExtra(KeepAliveRecovery.EXTRA_WATCHDOG, false)) {
                    val session = intent.getStringExtra(KeepAliveRecovery.EXTRA_SESSION).orEmpty()
                    if (KeepAliveRecovery.isAllowed(this, session)) ColdStart.start(session)
                    else android.util.Log.i("KeepAliveRecovery", "Recovery rejected: stopped or stale session")
                } else GlobalState.handleStart()
            }
            wrapAction("STOP") -> GlobalState.handleStop()
            wrapAction("CHANGE") -> GlobalState.handleToggle()
            wrapAction(HomeWidgetRenderer.REFRESH_ACTION) -> HomeWidgets.refresh(this)
        }
        finishAndRemoveTask()
    }
}
