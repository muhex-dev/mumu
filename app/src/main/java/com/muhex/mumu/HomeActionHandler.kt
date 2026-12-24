package com.muhex.mumu

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.fragment.app.FragmentActivity

class HomeActionHandler(
    private val context: Context,
    private val activity: FragmentActivity,
    private val overlayController: HomeOverlayController,
    private val onOpenDrawer: (type: String, focusSearch: Boolean) -> Unit,
    private val onOpenWallpaper: () -> Unit,
    private val onAddWidget: () -> Unit
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private var torchCameraId: String? = null
    private var isFlashlightOn = false

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId || torchCameraId == null) {
                isFlashlightOn = enabled
            }
        }
    }

    fun registerTorchCallback() {
        torchCameraId = findFlashCameraId()
        try {
            cameraManager.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            // Camera service unavailable on some devices/emulators
        }
    }

    fun unregisterTorchCallback() {
        try {
            cameraManager.unregisterTorchCallback(torchCallback)
        } catch (e: Exception) {
            // Ignore if never registered
        }
    }

    fun handleHomePopupAction(action: HomePopupAction) {
        when (action) {
            HomePopupAction.Wallpaper -> {
                overlayController.dismissComposeOverlays()
                onOpenWallpaper()
            }
            HomePopupAction.Muhex -> overlayController.showMuhexSettings()
            HomePopupAction.AddWidget -> {
                overlayController.dismissComposeOverlays()
                onAddWidget()
            }
            HomePopupAction.Dock -> overlayController.showDockSettings()
            HomePopupAction.Settings -> overlayController.showUnifiedSettings(tab = 0)
            HomePopupAction.Dismiss -> overlayController.dismissComposeOverlays()
        }
    }

    fun handleQuickMenuAction(action: QuickMenuAction) {
        overlayController.dismissComposeOverlays()
        when (action) {
            is QuickMenuAction.Flashlight -> toggleFlashlight()
            is QuickMenuAction.Settings -> activity.startActivity(Intent(Settings.ACTION_SETTINGS))
            is QuickMenuAction.Apps -> onOpenDrawer("quick_menu", false)
            is QuickMenuAction.Wifi -> activity.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
            is QuickMenuAction.Bluetooth -> activity.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            is QuickMenuAction.Calculator -> launchCommonApp("calculator")
            is QuickMenuAction.Calendar -> launchCommonApp("calendar")
            is QuickMenuAction.Search -> onOpenDrawer("search", true)
            is QuickMenuAction.Files -> launchCommonApp("files")
            is QuickMenuAction.Browser -> launchCommonApp("browser")
            else -> {}
        }
    }

    fun toggleFlashlight() {
        val cameraId = torchCameraId ?: findFlashCameraId()?.also { torchCameraId = it }
        if (cameraId == null) {
            Toast.makeText(context, "No flashlight available", Toast.LENGTH_SHORT).show()
            return
        }
        val targetState = !isFlashlightOn
        try {
            cameraManager.setTorchMode(cameraId, targetState)
            isFlashlightOn = targetState
            Toast.makeText(context, if (targetState) "Flashlight ON" else "Flashlight OFF", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Flashlight error", Toast.LENGTH_SHORT).show()
        }
    }

    private fun findFlashCameraId(): String? {
        return try {
            val ids = cameraManager.cameraIdList
            // Prefer back-facing camera with flash, fall back to any flash-capable camera.
            ids.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: ids.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun launchCommonApp(type: String) {
        val intent = when (type) {
            "calculator" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)
            "calendar" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
            "files" -> Intent(Intent.ACTION_GET_CONTENT).setType("*/*")
            "browser" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER)
            else -> null
        }
        intent?.let {
            try {
                activity.startActivity(it.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {
                Toast.makeText(context, "App not found", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
