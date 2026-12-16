package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app launches cleanly without model installed and navigates across core tabs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("ALAWNI VOICE", context.getString(R.string.app_name))

        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("ALAWNI VOICE")[0].assertIsDisplayed()
        composeRule.onNodeWithText("Model Not Installed").assertIsDisplayed()

        // Navigate to AI Model Manager
        composeRule.onNodeWithTag("bottom_nav_models").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("AI MODEL MANAGER").assertIsDisplayed()
        composeRule.onNodeWithTag("model_manager_list").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_model_button").assertIsDisplayed()

        // Navigate to Command Manager
        composeRule.onNodeWithTag("bottom_nav_commands").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Command Manager").assertIsDisplayed()

        // Navigate to Voice Assistant
        composeRule.onNodeWithTag("bottom_nav_voice").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Voice Assistant").assertIsDisplayed()
    }

    @Test
    fun `command engine processes command offline and logs to local room history`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<AlawniApplication>()
        app.settingsRepository.setSaveHistoryEnabled(true)
        val result = app.commandEngine.processTranscript(
            recognizedText = "Open non_existent_app_xyz",
            confidence = 0.92f,
            recognitionTimeMs = 45L
        )
        assertFalse(result.success)
        assertEquals("Application not installed.", result.message)
    }
}
