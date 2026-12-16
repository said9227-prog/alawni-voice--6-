package com.example

import com.example.command.ActionType
import com.example.command.AppResolver
import com.example.command.CommandParser
import com.example.command.DefaultAliases
import com.example.command.InstalledAppInfo
import com.example.command.TextNormalizer
import com.example.data.local.CommandAliasEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandParserAndNormalizerTest {

    private val fakeAppResolver = object : AppResolver {
        private val apps = listOf(
            InstalledAppInfo("Camera", "camera", "com.android.camera2"),
            InstalledAppInfo("WhatsApp", "whatsapp", "com.whatsapp"),
            InstalledAppInfo("YouTube", "youtube", "com.google.android.youtube"),
            InstalledAppInfo("Settings", "settings", "com.android.settings"),
            InstalledAppInfo("Chrome", "chrome", "com.android.chrome")
        )

        override fun findBestMatch(query: String): InstalledAppInfo? {
            val q = TextNormalizer.normalize(query)
            return apps.firstOrNull { it.normalizedLabel == q }
        }

        override fun getAllInstalledApps(): List<InstalledAppInfo> = apps
    }

    private val parser = CommandParser(fakeAppResolver)
    private val defaultAliases = DefaultAliases.createSeedList()

    @Test
    fun `normalizer strips polite fillers and fixes compound words`() {
        assertEquals("open whatsapp", TextNormalizer.normalize("Please, could you open Whats App?!"))
        assertEquals("turn on flashlight", TextNormalizer.normalize("Hey Alawni turn on flash light."))
        assertEquals("take screenshot", TextNormalizer.normalize("Kindly take screen shot!"))
    }

    @Test
    fun `open camera variants all resolve to OPEN_APP camera`() {
        val variants = listOf("Open camera.", "Launch camera", "Start camera", "Camera", "Cam", "Show camera")
        for (phrase in variants) {
            val parsed = parser.parse(phrase, defaultAliases)
            assertNotNull("Expected match for $phrase", parsed)
            assertEquals(ActionType.OPEN_APP, parsed?.action)
            assertEquals("com.android.camera2", parsed?.packageName)
        }
    }

    @Test
    fun `open whatsapp with polite prefix produces structured json`() {
        val parsed = parser.parse("Please open WhatsApp.", defaultAliases)
        assertNotNull(parsed)
        assertEquals(ActionType.OPEN_APP, parsed?.action)
        assertEquals("com.whatsapp", parsed?.packageName)
        assertTrue(parsed?.jsonPayload?.contains("\"package\":\"com.whatsapp\"") == true)
    }

    @Test
    fun `uninstalled app still parses target with null package so executor reports missing app`() {
        val parsed = parser.parse("Open Telegram", defaultAliases)
        assertNotNull(parsed)
        assertEquals(ActionType.OPEN_APP, parsed?.action)
        assertEquals("telegram", parsed?.target)
        assertNull(parsed?.packageName)
    }

    @Test
    fun `flashlight commands map to ON and OFF states`() {
        val on = parser.parse("Turn on flashlight", defaultAliases)
        val off = parser.parse("Turn off flashlight", defaultAliases)
        assertEquals(ActionType.FLASHLIGHT_ON, on?.action)
        assertTrue(on?.jsonPayload?.contains("\"state\":\"ON\"") == true)
        assertEquals(ActionType.FLASHLIGHT_OFF, off?.action)
        assertTrue(off?.jsonPayload?.contains("\"state\":\"OFF\"") == true)
    }

    @Test
    fun `close current app and named app parse safely`() {
        val closeCurrent = parser.parse("Leave this application", defaultAliases)
        assertEquals(ActionType.CLOSE_CURRENT_APP, closeCurrent?.action)

        val closeWhatsapp = parser.parse("Close WhatsApp", defaultAliases)
        assertEquals(ActionType.CLOSE_APP, closeWhatsapp?.action)
        assertEquals("com.whatsapp", closeWhatsapp?.packageName)
    }

    @Test
    fun `custom user alias overrides and extends commands`() {
        val custom = defaultAliases + CommandAliasEntity(
            id = 999,
            phrase = "Snap a photo",
            normalizedPhrase = TextNormalizer.normalize("Snap a photo"),
            actionType = ActionType.OPEN_APP.name,
            actionTarget = "camera"
        )
        val parsed = parser.parse("Snap a photo", custom)
        assertNotNull(parsed)
        assertEquals(ActionType.OPEN_APP, parsed?.action)
        assertEquals("com.android.camera2", parsed?.packageName)
    }

    @Test
    fun `unknown speech returns null and never triggers random action`() {
        assertNull(parser.parse("What is the weather in Tokyo tomorrow", defaultAliases))
        assertNull(parser.parse("rm -rf /", defaultAliases))
    }
}
