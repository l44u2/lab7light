package com.example.flashlight_plugin

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.embedding.engine.plugins.activity.ActivityAware
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugin.common.MethodChannel.MethodCallHandler
import io.flutter.plugin.common.MethodChannel.Result
import io.flutter.plugin.common.PluginRegistry

class FlashlightPlugin : FlutterPlugin, MethodCallHandler, ActivityAware,
    PluginRegistry.RequestPermissionsResultListener {
    private lateinit var channel: MethodChannel
    private lateinit var context: Context
    private var activity: Activity? = null
    private var pendingResult: Result? = null
    private var pendingEnabled: Boolean? = null
    private var isLightOn = false

    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        context = binding.applicationContext
        channel = MethodChannel(binding.binaryMessenger, "flashlight_plugin")
        channel.setMethodCallHandler(this)
    }

    override fun onMethodCall(call: MethodCall, result: Result) {
        when (call.method) {
            "setLight" -> {
                val enabled = call.argument<Boolean>("enabled")
                if (enabled == null) {
                    result.error("bad_args", "Missing enabled argument.", null)
                    return
                }
                setTorch(enabled, result)
            }
            "toggleLight" -> setTorch(!isLightOn, result)
            "isLightOn" -> result.success(isLightOn)
            else -> result.notImplemented()
        }
    }

    private fun setTorch(enabled: Boolean, result: Result) {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) {
            result.error("no_flash", "This Android device has no flashlight.", null)
            return
        }

        if (context.checkSelfPermission(Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) {
            val currentActivity = activity
            if (currentActivity == null) {
                result.error(
                    "no_activity",
                    "Camera permission is required before controlling the flashlight.",
                    null,
                )
                return
            }
            pendingResult = result
            pendingEnabled = enabled
            currentActivity.requestPermissions(
                arrayOf(Manifest.permission.CAMERA),
                CAMERA_PERMISSION_REQUEST_CODE,
            )
            return
        }

        applyTorch(enabled, result)
    }

    private fun applyTorch(enabled: Boolean, result: Result) {
        try {
            val cameraManager =
                context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = findFlashCameraId(cameraManager)
            if (cameraId == null) {
                result.error("no_flash_camera", "No camera with a flash was found.", null)
                return
            }

            cameraManager.setTorchMode(cameraId, enabled)
            isLightOn = enabled
            result.success(isLightOn)
        } catch (error: CameraAccessException) {
            result.error("camera_access", error.message, null)
        } catch (error: SecurityException) {
            result.error("camera_permission", error.message, null)
        }
    }

    private fun findFlashCameraId(cameraManager: CameraManager): String? {
        return cameraManager.cameraIdList.firstOrNull { cameraId ->
            val characteristics = cameraManager.getCameraCharacteristics(cameraId)
            characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ): Boolean {
        if (requestCode != CAMERA_PERMISSION_REQUEST_CODE) return false

        val result = pendingResult ?: return true
        val enabled = pendingEnabled ?: false
        pendingResult = null
        pendingEnabled = null

        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            applyTorch(enabled, result)
        } else {
            result.error(
                "camera_permission_denied",
                "Camera permission was denied.",
                null,
            )
        }
        return true
    }

    override fun onAttachedToActivity(binding: ActivityPluginBinding) {
        activity = binding.activity
        binding.addRequestPermissionsResultListener(this)
    }

    override fun onDetachedFromActivityForConfigChanges() {
        activity = null
    }

    override fun onReattachedToActivityForConfigChanges(binding: ActivityPluginBinding) {
        onAttachedToActivity(binding)
    }

    override fun onDetachedFromActivity() {
        activity = null
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        channel.setMethodCallHandler(null)
    }

    private companion object {
        const val CAMERA_PERMISSION_REQUEST_CODE = 6107
    }
}
