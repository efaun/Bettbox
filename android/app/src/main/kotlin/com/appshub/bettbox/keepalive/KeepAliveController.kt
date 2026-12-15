package com.appshub.bettbox.keepalive

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityManager
import com.appshub.bettbox.BettboxApplication
import com.appshub.bettbox.keepalive.accessibility.KeepAliveAccessibilityService
import com.appshub.bettbox.keepalive.shizuku.IKeepAliveUserService
import com.appshub.bettbox.keepalive.shizuku.KeepAliveUserService
import rikka.shizuku.Shizuku
import java.util.concurrent.CopyOnWriteArrayList

internal object KeepAliveController {
    private const val USER_SERVICE_VERSION = 5
    private const val SHIZUKU_API_PERMISSION_REQUEST = 6137

    private val context: Context
        get() = BettboxApplication.getAppContext()

    @Volatile
    private var userService: IKeepAliveUserService? = null
    @Volatile
    private var isBindingUserService = false
    @Volatile
    private var userServiceBound = false
    private val startCallbacks = CopyOnWriteArrayList<(Boolean) -> Unit>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val bindTimeout: Runnable = Runnable {
        if (isBindingUserService) {
            Log.e(TAG, "Timed out binding Shizuku UserService")
            isBindingUserService = false
            if (userServiceBound) {
                runCatching {
                    Shizuku.unbindUserService(userServiceArgs, userServiceConnection, true)
                }
                userServiceBound = false
            }
            finishStartCallbacks(false)
        }
    }

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(context.packageName, KeepAliveUserService::class.java.name)
        )
            .daemon(true)
            .tag("bettbox-keepalive-v1")
            .processNameSuffix("bettbox-keepalive")
            .debuggable(false)
            .version(USER_SERVICE_VERSION)
    }

    private val userServiceConnection: ServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            mainHandler.removeCallbacks(bindTimeout)
            userService = IKeepAliveUserService.Stub.asInterface(binder)
            isBindingUserService = false
            userServiceBound = true
            val started = startWatchdogForCurrentSession()
            Log.i(TAG, "Shizuku UserService connected; watchdog start=$started")
            finishStartCallbacks(started)
        }

        override fun onServiceDisconnected(name: ComponentName) {
            Log.w(TAG, "Shizuku UserService disconnected")
            mainHandler.removeCallbacks(bindTimeout)
            userService = null
            isBindingUserService = false
            userServiceBound = false
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        if (KeepAliveStateStore.isShizukuEnabled() && KeepAliveStateStore.isCoreActive()) {
            startWatchdog()
        }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        userService = null
        isBindingUserService = false
        userServiceBound = false
        finishStartCallbacks(false)
    }

    @Volatile
    private var initialized = false

    @Synchronized
    fun initialize() {
        if (initialized) return
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        initialized = true
    }

    fun status(): Map<String, Any> {
        val accessibilityEnabled = runCatching {
            val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
            manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { info ->
                    info.resolveInfo.serviceInfo.packageName == context.packageName &&
                        info.resolveInfo.serviceInfo.name == KeepAliveAccessibilityService::class.java.name
                }
        }.getOrDefault(false)

        val shizukuAvailable = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val shizukuVersion = if (shizukuAvailable) {
            runCatching { Shizuku.getVersion() }.getOrDefault(0)
        } else {
            0
        }
        val permissionGranted = shizukuAvailable && runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        val watchdogRunning = runCatching {
            userService?.isWatchdogRunning(context.packageName) == true
        }.getOrDefault(false)

        return mapOf(
            "accessibilityEnabled" to accessibilityEnabled,
            "shizukuAvailable" to shizukuAvailable,
            "shizukuVersion" to shizukuVersion,
            "shizukuSupported" to (shizukuVersion >= MIN_SHIZUKU_API_VERSION),
            "shizukuPermissionGranted" to permissionGranted,
            "shizukuEnabled" to KeepAliveStateStore.isShizukuEnabled(),
            "watchdogRunning" to watchdogRunning,
            "coreActive" to KeepAliveStateStore.isCoreActive(),
        )
    }

    fun setShizukuEnabled(enabled: Boolean, callback: (Boolean) -> Unit) {
        if (enabled && !isShizukuReady()) {
            callback(false)
            return
        }
        KeepAliveStateStore.setShizukuEnabled(enabled)
        if (!enabled) {
            stopWatchdog("shizuku_disabled")
            callback(true)
            return
        }

        if (!KeepAliveStateStore.isCoreActive()) {
            callback(true)
            return
        }
        startWatchdog(callback)
    }

    fun onCoreStarted(serviceClassName: String) {
        Log.i(TAG, "Core started: $serviceClassName")
        KeepAliveStateStore.setCoreActive(true, serviceClassName)
        if (KeepAliveStateStore.isShizukuEnabled()) startWatchdog()
    }

    fun onCoreStopped() {
        Log.i(TAG, "Core stopped; stopping watchdog")
        KeepAliveStateStore.setCoreActive(false)
        stopWatchdog("core_stopped")
    }

    private fun startWatchdog(callback: ((Boolean) -> Unit)? = null) {
        if (!KeepAliveStateStore.isShizukuEnabled() || !KeepAliveStateStore.isCoreActive()) {
            callback?.invoke(true)
            return
        }
        if (!isShizukuReady()) {
            callback?.invoke(false)
            return
        }

        userService?.let {
            callback?.invoke(startWatchdogForCurrentSession())
            return
        }

        callback?.let(startCallbacks::add)
        if (isBindingUserService) return

        isBindingUserService = true
        mainHandler.postDelayed(bindTimeout, USER_SERVICE_BIND_TIMEOUT_MS)
        runCatching {
            Shizuku.bindUserService(userServiceArgs, userServiceConnection)
            userServiceBound = true
        }.onFailure {
            Log.e(TAG, "Shizuku bindUserService failed", it)
            mainHandler.removeCallbacks(bindTimeout)
            isBindingUserService = false
            finishStartCallbacks(false)
        }
    }

    private fun isShizukuReady(): Boolean = runCatching {
        Shizuku.pingBinder() &&
            Shizuku.getVersion() >= MIN_SHIZUKU_API_VERSION &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    private fun startWatchdogForCurrentSession(): Boolean {
        return runCatching {
            if (!KeepAliveStateStore.isShizukuEnabled() || !KeepAliveStateStore.isCoreActive()) {
                stopWatchdog("state_inactive")
                return true
            }
            val serviceClassName = KeepAliveStateStore.activeServiceClass() ?: run {
                Log.e(TAG, "Cannot start watchdog: active service class is missing")
                return false
            }
            val service = userService ?: run {
                Log.e(TAG, "Cannot start watchdog: Shizuku UserService is not connected")
                return false
            }
            val started = service.startWatchdog(
                context.packageName,
                serviceClassName,
                "${context.packageName}.keepalive",
                "${context.packageName}.action.KEEPALIVE_RECOVER",
            )
            if (!started) Log.e(TAG, "Shizuku UserService rejected watchdog start")
            started
        }.getOrDefault(false)
    }

    private fun stopWatchdog(reason: String) {
        mainHandler.removeCallbacks(bindTimeout)
        runCatching { userService?.stopWatchdog(context.packageName, reason) }
        if (userServiceBound) {
            runCatching {
                Shizuku.unbindUserService(userServiceArgs, userServiceConnection, true)
            }
        }
        userService = null
        isBindingUserService = false
        userServiceBound = false
        finishStartCallbacks(false)
    }

    private fun finishStartCallbacks(success: Boolean) {
        val callbacks = startCallbacks.toList()
        startCallbacks.clear()
        callbacks.forEach { callback -> runCatching { callback(success) } }
    }

    private const val MIN_SHIZUKU_API_VERSION = 12
    private const val USER_SERVICE_BIND_TIMEOUT_MS = 15_000L
    private const val TAG = "KeepAliveController"
}
