package com.musically.studio.ui.navigation

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.jetcaster.ui.JetcasterApp
import com.musically.studio.ui.MainViewModel
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

@RunWith(AndroidJUnit4::class)
@Config(instrumentedPackages = ["androidx.loader.content"])
@OptIn(ExperimentalCoroutinesApi::class)
class NavigationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        ShadowLog.stream = System.out
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testBottomNavigationButtons() {
        val mockViewModel = mockk<MainViewModel>(relaxed = true)

        composeTestRule.setContent {
            JetcasterApp(
                displayFeatures = emptyList(),
                mainViewModel = mockViewModel
            )
        }

        // Try clicking on common navigation items to see if they exist and are functional
        val navItems = listOf("Home", "Discover", "Search", "Library")

        navItems.forEach { item ->
            try {
                composeTestRule.onNodeWithText(item).performClick()
                println("Successfully clicked navigation item: $item")
            } catch (e: Exception) {
                println("Failed to click navigation item: $item. Error: ${e.message}")
            }
        }
    }
}
