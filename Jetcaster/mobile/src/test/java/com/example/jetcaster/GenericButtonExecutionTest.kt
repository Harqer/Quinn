package com.example.jetcaster

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.window.layout.DisplayFeature
import com.example.jetcaster.ui.JetcasterApp
import com.example.jetcaster.ui.JetcasterAppState
import com.musically.studio.ui.MainViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.navigation.testing.TestNavHostController
import androidx.test.core.app.ApplicationProvider
import android.content.Context

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class GenericButtonExecutionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun verifyAllButtonsClickableWithoutCrashing() {
        // We initialize the minimum required state for the app to launch
        val context = ApplicationProvider.getApplicationContext<Context>()
        val navController = TestNavHostController(context)
        val appState = JetcasterAppState(navController = navController, context = context)
        val viewModel = MainViewModel()
        
        composeTestRule.setContent {
            JetcasterApp(
                displayFeatures = emptyList(),
                appState = appState,
                mainViewModel = viewModel
            )
        }

        // Wait for the UI tree to settle
        composeTestRule.waitForIdle()

        // Find all nodes that have a click action
        val clickableNodes = composeTestRule.onAllNodes(hasClickAction())
        
        // We will just fetch the semantics and click them sequentially.
        // We restrict this to the first few buttons to avoid navigating too deep
        // and causing an infinite loop in standard execution.
        val nodes = clickableNodes.fetchSemanticsNodes()
        println("Found ${nodes.size} clickable nodes on the home screen.")
        
        // Let's test execution on up to 5 buttons to verify they don't crash the JVM
        for (i in 0 until minOf(5, nodes.size)) {
            try {
                clickableNodes[i].performClick()
                composeTestRule.waitForIdle()

                // Assert that no fallback, error, or mock states appear on the screen as a result of the click
                val fallbackNodes = composeTestRule.onAllNodesWithText("fallback", ignoreCase = true).fetchSemanticsNodes()
                if (fallbackNodes.isNotEmpty()) throw AssertionError("Fallback UI detected after button click at index $i")
                
                val mockNodes = composeTestRule.onAllNodesWithText("mock", ignoreCase = true).fetchSemanticsNodes()
                if (mockNodes.isNotEmpty()) throw AssertionError("Mock UI detected after button click at index $i")

                val placeholderNodes = composeTestRule.onAllNodesWithText("placeholder", ignoreCase = true).fetchSemanticsNodes()
                if (placeholderNodes.isNotEmpty()) throw AssertionError("Placeholder UI detected after button click at index $i")

            } catch (e: Exception) {
                throw AssertionError("Button execution crashed at node index $i: ${e.message}", e)
            }
        }
    }
}
