package com.example.command

import kotlinx.serialization.Serializable

enum class ActionType(val displayName: String, val requiresTarget: Boolean = false) {
    OPEN_APP("Open Application", requiresTarget = true),
    CLOSE_APP("Close Named App", requiresTarget = true),
    CLOSE_CURRENT_APP("Close Current App"),
    GO_HOME("Go Home"),
    GO_BACK("Go Back"),
    OPEN_RECENT_APPS("Open Recent Apps"),
    OPEN_NOTIFICATIONS("Open Notifications"),
    OPEN_QUICK_SETTINGS("Open Quick Settings"),
    TAKE_SCREENSHOT("Take Screenshot"),
    FLASHLIGHT_ON("Turn On Flashlight"),
    FLASHLIGHT_OFF("Turn Off Flashlight"),
    VOLUME_UP("Increase Volume"),
    VOLUME_DOWN("Decrease Volume"),
    VOLUME_MUTE("Mute Volume"),
    MEDIA_PLAY("Play Music"),
    MEDIA_PAUSE("Pause Music"),
    MEDIA_RESUME("Resume Music"),
    SCROLL_DOWN("Scroll Down"),
    SCROLL_UP("Scroll Up"),
    ACCESSIBILITY_CLICK("Tap UI Control", requiresTarget = true),
    ACCESSIBILITY_TYPE("Type Text", requiresTarget = true),
    ACCESSIBILITY_READ_SCREEN("Read Screen Controls");

    companion object {
        val WHITELIST: Set<String> = entries.map { it.name }.toSet()

        fun fromStringOrNull(name: String): ActionType? =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

@Serializable
data class InternalCommandDto(
    val action: String,
    val target: String? = null,
    val `package`: String? = null,
    val state: String? = null
)

data class ParsedCommand(
    val action: ActionType,
    val target: String = "",
    val packageName: String? = null,
    val rawText: String,
    val normalizedText: String,
    val confidence: Float,
    val matchedAlias: String,
    val jsonPayload: String
)

data class CommandExecutionResult(
    val success: Boolean,
    val message: String,
    val parsedCommand: ParsedCommand? = null
)
