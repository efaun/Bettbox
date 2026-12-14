package com.appshub.bettbox.keepalive

import android.content.Context
import android.os.Looper
import com.appshub.bettbox.BettboxApplication

internal object KeepAliveStateStore {
    private const val PREFERENCES = "bettbox_keep_alive"
    private const val KEY_SHIZUKU_ENABLED = "shizuku_enabled"
    private const val KEY_CORE_ACTIVE = "core_active"
    private const val KEY_SERVICE_CLASS = "service_class"

    private val preferences
        get() = BettboxApplication.getAppContext()
            .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun isShizukuEnabled(): Boolean = preferences.getBoolean(KEY_SHIZUKU_ENABLED, false)

    fun setShizukuEnabled(enabled: Boolean) {
        persist(preferences.edit().putBoolean(KEY_SHIZUKU_ENABLED, enabled))
    }

    fun isCoreActive(): Boolean = preferences.getBoolean(KEY_CORE_ACTIVE, false)

    fun activeServiceClass(): String? = preferences.getString(KEY_SERVICE_CLASS, null)

    fun setCoreActive(active: Boolean, serviceClass: String? = null) {
        val editor = preferences.edit().apply {
            putBoolean(KEY_CORE_ACTIVE, active)
            if (active && serviceClass != null) {
                putString(KEY_SERVICE_CLASS, serviceClass)
            } else if (!active) {
                remove(KEY_SERVICE_CLASS)
            }
        }
        persist(editor)
    }

    fun isWatchdogExpected(): Boolean = isShizukuEnabled() && isCoreActive()

    private fun persist(editor: android.content.SharedPreferences.Editor) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            editor.apply()
        } else {
            editor.commit()
        }
    }
}
