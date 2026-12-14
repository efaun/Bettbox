package com.appshub.bettbox.keepalive

import android.app.Activity
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.appshub.bettbox.BettboxApplication
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.embedding.engine.plugins.activity.ActivityAware
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import rikka.shizuku.Shizuku

class KeepAlivePlugin : FlutterPlugin, ActivityAware, MethodChannel.MethodCallHandler {
    private var channel: MethodChannel? = null
    private var activity: Activity? = null
    private var pendingPermissionResult: MethodChannel.Result? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var permissionTimeout: Runnable? = null

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode != SHIZUKU_PERMISSION_REQUEST || pendingPermissionResult == null) return@OnRequestPermissionResultListener

        val result = pendingPermissionResult
        pendingPermissionResult = null
        permissionTimeout?.let(mainHandler::removeCallbacks)
        permissionTimeout = null
        if (grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            KeepAliveController.setShizukuEnabled(true) { success ->
                result?.success(mapOf("enabled" to success, "status" to KeepAliveController.status()))
            }
        } else {
            result?.success(mapOf("enabled" to false, "status" to KeepAliveController.status()))
        }
    }

    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        KeepAliveController.initialize()
        Shizuku.addRequestPermissionResultListener(permissionListener)
        channel = MethodChannel(binding.binaryMessenger, CHANNEL_NAME).also {
            it.setMethodCallHandler(this)
        }
    }

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "getStatus" -> result.success(KeepAliveController.status())
            "openAccessibilitySettings" -> openAccessibilitySettings(result)
            "setShizukuEnabled" -> {
                val enabled = call.argument<Boolean>("enabled")
                if (enabled == null) {
                    result.error("invalid_argument", "enabled is required", null)
                } else if (!enabled) {
                    KeepAliveController.setShizukuEnabled(false) { success ->
                        result.success(mapOf("enabled" to success, "status" to KeepAliveController.status()))
                    }
                } else {
                    enableShizuku(result)
                }
            }
            "openShizuku" -> openShizuku(result)
            else -> result.notImplemented()
        }
    }

    private fun enableShizuku(result: MethodChannel.Result) {
        if (!runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
            result.success(mapOf("enabled" to false, "status" to KeepAliveController.status()))
            return
        }
        val permissionGranted = runCatching {
            Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (permissionGranted) {
            KeepAliveController.setShizukuEnabled(true) { success ->
                result.success(mapOf("enabled" to success, "status" to KeepAliveController.status()))
            }
            return
        }
        if (pendingPermissionResult != null) {
            result.error("permission_pending", "A Shizuku permission request is already pending", null)
            return
        }
        pendingPermissionResult = result
        val timeout = Runnable {
            if (pendingPermissionResult === result) {
                pendingPermissionResult = null
                permissionTimeout = null
                result.success(mapOf("enabled" to false, "status" to KeepAliveController.status()))
            }
        }
        permissionTimeout = timeout
        mainHandler.postDelayed(timeout, SHIZUKU_PERMISSION_TIMEOUT_MS)
        runCatching { Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST) }
            .onFailure {
                pendingPermissionResult = null
                mainHandler.removeCallbacks(timeout)
                permissionTimeout = null
                result.error("shizuku_request_failed", it.message, null)
            }
    }

    private fun openAccessibilitySettings(result: MethodChannel.Result) {
        val currentActivity = activity
        if (currentActivity == null) {
            result.success(false)
            return
        }
        runCatching {
            currentActivity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            true
        }.onSuccess(result::success).onFailure {
            result.error("accessibility_settings_failed", it.message, null)
        }
    }

    private fun openShizuku(result: MethodChannel.Result) {
        val context = activity ?: BettboxApplication.getAppContext()
        val managerIntent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (managerIntent == null) {
            result.success(false)
            return
        }
        runCatching {
            if (activity == null) managerIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(managerIntent)
            true
        }.onSuccess(result::success).onFailure {
            result.error("shizuku_open_failed", it.message, null)
        }
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        permissionTimeout?.let(mainHandler::removeCallbacks)
        permissionTimeout = null
        pendingPermissionResult?.error("plugin_detached", "Keep-alive settings closed", null)
        pendingPermissionResult = null
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        channel?.setMethodCallHandler(null)
        channel = null
        activity = null
    }

    override fun onAttachedToActivity(binding: ActivityPluginBinding) {
        activity = binding.activity
    }

    override fun onDetachedFromActivityForConfigChanges() {
        activity = null
    }

    override fun onReattachedToActivityForConfigChanges(binding: ActivityPluginBinding) {
        activity = binding.activity
    }

    override fun onDetachedFromActivity() {
        activity = null
    }

    private companion object {
        const val CHANNEL_NAME = "bettbox/keep_alive"
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val SHIZUKU_PERMISSION_REQUEST = 6137
        const val SHIZUKU_PERMISSION_TIMEOUT_MS = 120_000L
    }
}
