package com.example.command

import com.example.data.local.CommandAliasEntity

object TextNormalizer {

    private val fillerPrefixes = listOf(
        "hey alawni ",
        "ok alawni ",
        "alawni ",
        "please ",
        "could you please ",
        "can you please ",
        "could you ",
        "can you ",
        "would you ",
        "kindly "
    )

    private val replacements = listOf(
        "whats app" to "whatsapp",
        "what's app" to "whatsapp",
        "you tube" to "youtube",
        "flash light" to "flashlight",
        "torch light" to "flashlight",
        "quick setting" to "quick settings",
        "screen shot" to "screenshot",
        "recent app" to "recent apps",
        "recents" to "recent apps"
    )

    fun normalize(input: String): String {
        var text = input.lowercase()
            .replace(Regex("[^a-z0-9\\s']"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        var changed = true
        while (changed) {
            changed = false
            for (prefix in fillerPrefixes) {
                if (text.startsWith(prefix)) {
                    text = text.removePrefix(prefix).trim()
                    changed = true
                }
            }
        }

        for ((from, to) in replacements) {
            if (text.contains(from)) {
                text = text.replace(from, to)
            }
        }
        // Fix plural normalization double-s if "quick settingss"
        text = text.replace("quick settingss", "quick settings")
            .replace("recent appss", "recent apps")
            .replace(Regex("\\s+"), " ")
            .trim()

        return text
    }
}

object DefaultAliases {
    fun createSeedList(): List<CommandAliasEntity> {
        val raw = listOf(
            // Open Camera
            Triple("Open camera", ActionType.OPEN_APP, "camera"),
            Triple("Launch camera", ActionType.OPEN_APP, "camera"),
            Triple("Start camera", ActionType.OPEN_APP, "camera"),
            Triple("Camera", ActionType.OPEN_APP, "camera"),
            Triple("Cam", ActionType.OPEN_APP, "camera"),
            Triple("Show camera", ActionType.OPEN_APP, "camera"),

            // Open WhatsApp
            Triple("Open WhatsApp", ActionType.OPEN_APP, "whatsapp"),
            Triple("Launch WhatsApp", ActionType.OPEN_APP, "whatsapp"),
            Triple("Start WhatsApp", ActionType.OPEN_APP, "whatsapp"),
            Triple("WhatsApp", ActionType.OPEN_APP, "whatsapp"),

            // Other popular apps
            Triple("Launch YouTube", ActionType.OPEN_APP, "youtube"),
            Triple("Open YouTube", ActionType.OPEN_APP, "youtube"),
            Triple("Open settings", ActionType.OPEN_APP, "settings"),
            Triple("Open gallery", ActionType.OPEN_APP, "gallery"),
            Triple("Open Chrome", ActionType.OPEN_APP, "chrome"),
            Triple("Start calculator", ActionType.OPEN_APP, "calculator"),
            Triple("Launch phone", ActionType.OPEN_APP, "phone"),
            Triple("Open messages", ActionType.OPEN_APP, "messages"),
            Triple("Open browser", ActionType.OPEN_APP, "browser"),

            // Close current app / named apps
            Triple("Close current app", ActionType.CLOSE_CURRENT_APP, ""),
            Triple("Exit application", ActionType.CLOSE_CURRENT_APP, ""),
            Triple("Exit this app", ActionType.CLOSE_CURRENT_APP, ""),
            Triple("Leave this application", ActionType.CLOSE_CURRENT_APP, ""),
            Triple("Close camera", ActionType.CLOSE_APP, "camera"),
            Triple("Close WhatsApp", ActionType.CLOSE_APP, "whatsapp"),
            Triple("Close YouTube", ActionType.CLOSE_APP, "youtube"),

            // System navigation
            Triple("Go home", ActionType.GO_HOME, ""),
            Triple("Home screen", ActionType.GO_HOME, ""),
            Triple("Go back", ActionType.GO_BACK, ""),
            Triple("Navigate back", ActionType.GO_BACK, ""),
            Triple("Open recent apps", ActionType.OPEN_RECENT_APPS, ""),
            Triple("Show recent apps", ActionType.OPEN_RECENT_APPS, ""),
            Triple("Open notifications", ActionType.OPEN_NOTIFICATIONS, ""),
            Triple("Show notifications", ActionType.OPEN_NOTIFICATIONS, ""),
            Triple("Open quick settings", ActionType.OPEN_QUICK_SETTINGS, ""),
            Triple("Take screenshot", ActionType.TAKE_SCREENSHOT, ""),
            Triple("Take a screenshot", ActionType.TAKE_SCREENSHOT, ""),

            // Hardware & Volume & Media
            Triple("Turn on flashlight", ActionType.FLASHLIGHT_ON, ""),
            Triple("Flashlight on", ActionType.FLASHLIGHT_ON, ""),
            Triple("Turn off flashlight", ActionType.FLASHLIGHT_OFF, ""),
            Triple("Flashlight off", ActionType.FLASHLIGHT_OFF, ""),
            Triple("Increase volume", ActionType.VOLUME_UP, ""),
            Triple("Volume up", ActionType.VOLUME_UP, ""),
            Triple("Decrease volume", ActionType.VOLUME_DOWN, ""),
            Triple("Volume down", ActionType.VOLUME_DOWN, ""),
            Triple("Mute volume", ActionType.VOLUME_MUTE, ""),
            Triple("Mute", ActionType.VOLUME_MUTE, ""),
            Triple("Play music", ActionType.MEDIA_PLAY, ""),
            Triple("Pause music", ActionType.MEDIA_PAUSE, ""),
            Triple("Resume music", ActionType.MEDIA_RESUME, ""),

            // Scrolling & Accessibility
            Triple("Scroll down", ActionType.SCROLL_DOWN, ""),
            Triple("Move down", ActionType.SCROLL_DOWN, ""),
            Triple("Scroll up", ActionType.SCROLL_UP, ""),
            Triple("Move up", ActionType.SCROLL_UP, ""),
            Triple("Read screen", ActionType.ACCESSIBILITY_READ_SCREEN, "")
        )

        return raw.map { (phrase, action, target) ->
            CommandAliasEntity(
                phrase = phrase,
                normalizedPhrase = TextNormalizer.normalize(phrase),
                actionType = action.name,
                actionTarget = target,
                isBuiltIn = true
            )
        }
    }
}
