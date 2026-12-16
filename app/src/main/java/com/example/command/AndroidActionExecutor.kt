package com.example.command

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import com.example.service.AlawniAccessibilityService

class AndroidActionExecutor(
    private val context: Context,
    private val appsProvider: InstalledAppsProvider
) {
    fun execute(command: ParsedCommand): CommandExecutionResult {
        return when (command.action) {
            ActionType.OPEN_APP -> executeOpenApp(command)
            ActionType.CLOSE_APP -> executeCloseNamedApp(command)
            ActionType.CLOSE_CURRENT_APP -> executeCloseCurrentApp(command)
            ActionType.GO_HOME -> executeAccessibilityAction(command, "Returned to Home screen") {
                it.performHome()
            }
            ActionType.GO_BACK -> executeAccessibilityAction(command, "Navigated back") {
                it.performBack()
            }
            ActionType.OPEN_RECENT_APPS -> executeAccessibilityAction(command, "Opened recent apps") {
                it.performRecents()
            }
            ActionType.OPEN_NOTIFICATIONS -> executeAccessibilityAction(command, "Opened notifications") {
                it.performNotifications()
            }
            ActionType.OPEN_QUICK_SETTINGS -> executeAccessibilityAction(command, "Opened quick settings") {
                it.performQuickSettings()
            }
            ActionType.TAKE_SCREENSHOT -> executeTakeScreenshot(command)
            ActionType.FLASHLIGHT_ON -> setFlashlight(command, true)
            ActionType.FLASHLIGHT_OFF -> setFlashlight(command, false)
            ActionType.VOLUME_UP -> adjustVolume(command, AudioManager.ADJUST_RAISE, "Volume increased")
            ActionType.VOLUME_DOWN -> adjustVolume(command, AudioManager.ADJUST_LOWER, "Volume decreased")
            ActionType.VOLUME_MUTE -> adjustVolume(command, AudioManager.ADJUST_MUTE, "Volume muted")
            ActionType.MEDIA_PLAY -> dispatchMediaKey(command, KeyEvent.KEYCODE_MEDIA_PLAY, "Media play sent")
            ActionType.MEDIA_PAUSE -> dispatchMediaKey(command, KeyEvent.KEYCODE_MEDIA_PAUSE, "Media paused")
            ActionType.MEDIA_RESUME -> dispatchMediaKey(command, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Media resumed")
            ActionType.SCROLL_DOWN -> executeAccessibilityAction(command, "Scrolled down") {
                it.performScroll(down = true)
            }
            ActionType.SCROLL_UP -> executeAccessibilityAction(command, "Scrolled up") {
                it.performScroll(down = false)
            }
            ActionType.ACCESSIBILITY_CLICK -> executeAccessibilityClick(command)
            ActionType.ACCESSIBILITY_TYPE -> executeAccessibilityType(command)
            ActionType.ACCESSIBILITY_READ_SCREEN -> executeAccessibilityReadScreen(command)
        }
    }

    private fun executeOpenApp(command: ParsedCommand): CommandExecutionResult {
        val pkg = command.packageName
            ?: appsProvider.findBestMatch(command.target)?.packageName
            ?: return CommandExecutionResult(
                success = false,
                message = "Application not installed.",
                parsedCommand = command
            )

        val launchIntent = appsProvider.buildLaunchIntent(pkg)
            ?: return CommandExecutionResult(
                success = false,
                message = "Application not installed.",
                parsedCommand = command
            )

        return try {
            context.startActivity(launchIntent)
            CommandExecutionResult(
                success = true,
                message = "Opened ${command.target} ($pkg)",
                parsedCommand = command
            )
        } catch (t: Throwable) {
            CommandExecutionResult(
                success = false,
                message = "Unable to launch ${command.target}: ${t.message}",
                parsedCommand = command
            )
        }
    }

    private fun executeCloseCurrentApp(command: ParsedCommand): CommandExecutionResult {
        val service = AlawniAccessibilityService.instance
        if (service != null) {
            val fgPkg = service.currentForegroundPackage()
            if (fgPkg == context.packageName) {
                // Within ALAWNI VOICE itself: exit to Home cleanly
                val homeOk = service.performHome()
                return CommandExecutionResult(
                    success = homeOk,
                    message = if (homeOk) "Exited ALAWNI VOICE to Home screen." else "Unable to exit current screen.",
                    parsedCommand = command
                )
            }
            val wentHome = service.performHome()
            return if (wentHome) {
                CommandExecutionResult(
                    success = true,
                    message = "Left current app to Home screen. Android restricts force-stopping external apps without Root.",
                    parsedCommand = command
                )
            } else {
                CommandExecutionResult(
                    success = false,
                    message = "Could not leave current app via Accessibility.",
                    parsedCommand = command
                )
            }
        }

        // Legal non-accessibility fallback: bring user to Home launcher
        return try {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(homeIntent)
            CommandExecutionResult(
                success = true,
                message = "Returned to Home screen. Enable Accessibility Service for Back/Close button support.",
                parsedCommand = command
            )
        } catch (t: Throwable) {
            CommandExecutionResult(
                success = false,
                message = "Cannot close external apps without Accessibility or Root: ${t.message}",
                parsedCommand = command
            )
        }
    }

    private fun executeCloseNamedApp(command: ParsedCommand): CommandExecutionResult {
        val matchedApp = appsProvider.findBestMatch(command.target)
            ?: return CommandExecutionResult(
                success = false,
                message = "Application not installed.",
                parsedCommand = command
            )

        val service = AlawniAccessibilityService.instance
            ?: return CommandExecutionResult(
                success = false,
                message = "Android does not allow force-stopping ${matchedApp.label}. Enable Accessibility Service to exit the foreground app to Home.",
                parsedCommand = command
            )

        val foregroundPkg = service.currentForegroundPackage()
        return if (foregroundPkg == matchedApp.packageName) {
            val wentHome = service.performHome()
            CommandExecutionResult(
                success = wentHome,
                message = if (wentHome) {
                    "Exited ${matchedApp.label} to Home screen (background process remains managed by Android)."
                } else {
                    "Unable to exit ${matchedApp.label}."
                },
                parsedCommand = command
            )
        } else {
            CommandExecutionResult(
                success = false,
                message = "${matchedApp.label} is not currently in the foreground. Android does not permit stopping background apps without Root.",
                parsedCommand = command
            )
        }
    }

    private fun executeTakeScreenshot(command: ParsedCommand): CommandExecutionResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return CommandExecutionResult(
                success = false,
                message = "Screenshot global action requires Android 9+.",
                parsedCommand = command
            )
        }
        return executeAccessibilityAction(command, "Screenshot captured") {
            it.performScreenshot()
        }
    }

    private fun executeAccessibilityAction(
        command: ParsedCommand,
        successMessage: String,
        block: (AlawniAccessibilityService) -> Boolean
    ): CommandExecutionResult {
        val service = AlawniAccessibilityService.instance
            ?: return CommandExecutionResult(
                success = false,
                message = "Accessibility Service is not enabled. Enable ALAWNI VOICE Control in Permissions.",
                parsedCommand = command
            )
        val ok = block(service)
        return CommandExecutionResult(
            success = ok,
            message = if (ok) successMessage else "Accessibility action could not be completed on current screen.",
            parsedCommand = command
        )
    }

    private fun executeAccessibilityClick(command: ParsedCommand): CommandExecutionResult {
        val service = AlawniAccessibilityService.instance
            ?: return CommandExecutionResult(
                success = false,
                message = "Accessibility Service is required to tap controls.",
                parsedCommand = command
            )
        return service.clickControlByLabel(command.target).fold(
            onSuccess = { CommandExecutionResult(true, it, command) },
            onFailure = { CommandExecutionResult(false, it.message ?: "Tap failed", command) }
        )
    }

    private fun executeAccessibilityType(command: ParsedCommand): CommandExecutionResult {
        val service = AlawniAccessibilityService.instance
            ?: return CommandExecutionResult(
                success = false,
                message = "Accessibility Service is required to enter text.",
                parsedCommand = command
            )
        return service.typeTextIntoFocusedField(command.target).fold(
            onSuccess = { CommandExecutionResult(true, it, command) },
            onFailure = { CommandExecutionResult(false, it.message ?: "Text input failed", command) }
        )
    }

    private fun executeAccessibilityReadScreen(command: ParsedCommand): CommandExecutionResult {
        val service = AlawniAccessibilityService.instance
            ?: return CommandExecutionResult(
                success = false,
                message = "Accessibility Service is required to inspect UI labels.",
                parsedCommand = command
            )
        return service.readVisibleLabels().fold(
            onSuccess = { labels ->
                val summary = if (labels.isEmpty()) "No readable labels on screen."
                else "Visible controls: ${labels.joinToString(", ")}"
                CommandExecutionResult(true, summary, command)
            },
            onFailure = { CommandExecutionResult(false, it.message ?: "Read screen blocked", command) }
        )
    }

    private fun setFlashlight(command: ParsedCommand, enable: Boolean): CommandExecutionResult {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) {
            return CommandExecutionResult(
                success = false,
                message = "Device does not have a camera flashlight.",
                parsedCommand = command
            )
        }
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val torchCameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }

            if (torchCameraId == null) {
                return CommandExecutionResult(
                    success = false,
                    message = "No torch-capable camera found.",
                    parsedCommand = command
                )
            }
            cameraManager.setTorchMode(torchCameraId, enable)
            CommandExecutionResult(
                success = true,
                message = if (enable) "Flashlight turned on" else "Flashlight turned off",
                parsedCommand = command
            )
        } catch (t: Throwable) {
            CommandExecutionResult(
                success = false,
                message = "Flashlight unavailable: ${t.message}",
                parsedCommand = command
            )
        }
    }

    private fun adjustVolume(
        command: ParsedCommand,
        direction: Int,
        successMsg: String
    ): CommandExecutionResult {
        return try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                direction,
                AudioManager.FLAG_SHOW_UI
            )
            CommandExecutionResult(success = true, message = successMsg, parsedCommand = command)
        } catch (t: Throwable) {
            CommandExecutionResult(
                success = false,
                message = "Volume control failed: ${t.message}",
                parsedCommand = command
            )
        }
    }

    private fun dispatchMediaKey(
        command: ParsedCommand,
        keyCode: Int,
        successMsg: String
    ): CommandExecutionResult {
        return try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val now = SystemClock.uptimeMillis()
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
            CommandExecutionResult(success = true, message = successMsg, parsedCommand = command)
        } catch (t: Throwable) {
            CommandExecutionResult(
                success = false,
                message = "Media control failed: ${t.message}",
                parsedCommand = command
            )
        }
    }
}
