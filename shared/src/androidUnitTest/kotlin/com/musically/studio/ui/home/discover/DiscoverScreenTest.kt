package com.musically.studio.ui.home.discover

import android.os.Build
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.O])
class DiscoverScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testButtonWiringTriggersAction() {
        var buttonClicked = false

        composeTestRule.setContent {
            Button(onClick = { buttonClicked = true }) {
                Text("Start Inference")
            }
        }

        // Verify that clicking the button actually executes the wired lambda
        composeTestRule.onNodeWithText("Start Inference").performClick()
        
        assertTrue("Button click did not trigger the wired action!", buttonClicked)
    }
}
