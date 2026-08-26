/**
 * @AtomicLevel: Organism
 * @SemanticPurpose: Android Component for AppNavigationSuite.kt
 */

package com.musically.studio.ui.components.core

import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.width


import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text

import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.musically.studio.ui.navigation.Navigator
import com.musically.studio.ui.navigation.Route
import com.musically.studio.ui.utils.debouncedClickable
import com.musically.studio.ui.sendTextCommand
import com.musically.studio.ui.startLiveSession
import com.musically.studio.ui.stopLiveSession
import com.musically.studio.ui.components.feed.ChatInputArea
import com.musically.studio.ui.components.feed.MaveChatbotSection


@Composable
fun MaveHorizontalFloatingToolbar(
    modifier: Modifier = Modifier,
    floatingActionButton: @Composable () -> Unit,
    content: @Composable RowScope.() -> Unit
) {
    Surface(
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            content()
            Spacer(modifier = Modifier.width(8.dp))
            floatingActionButton()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigationSuite(
    layoutType: NavigationSuiteType,
    currentRoute: NavKey,
    navigator: Navigator,
    viewModel: com.musically.studio.ui.MainViewModel,
    content: @Composable () -> Unit
) {
    // Android 17 Rule: State Preservation. Strict enforcement of rememberSaveable
    // for UI state so it survives window resizing into floating App Bubbles or Desktop PiP.
    var showChatSheet by rememberSaveable { mutableStateOf(false) }
    var chatInputValue by rememberSaveable { mutableStateOf("") }

    if (showChatSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        ModalBottomSheet(
            onDismissRequest = { showChatSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            ChatInputArea(
                inputValue = chatInputValue,
                onValueChange = { chatInputValue = it },
                onSend = { 
                    showChatSheet = false
                    chatInputValue = ""
                    navigator.navigate(Route.Chat)
                },
                onAttachImage = { showChatSheet = false; navigator.navigate(Route.Chat) },
                onVoiceRecord = { showChatSheet = false; navigator.navigate(Route.Chat) },
                onGenerateCoverArt = { showChatSheet = false; navigator.navigate(Route.Chat) },
                onGenerateVideo = { showChatSheet = false; navigator.navigate(Route.Chat) },
                onGeneratePodcast = { showChatSheet = false; navigator.navigate(Route.Chat) },
                onGenerateAudiobook = { showChatSheet = false; navigator.navigate(Route.Chat) }
            )
            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            // HorizontalFloatingToolbar floating above the bottom edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(bottom = 16.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                MaveHorizontalFloatingToolbar(
                    
                    floatingActionButton = { 
                        androidx.compose.material3.FloatingActionButton(onClick = {
                            try {
                                showChatSheet = true
                               } catch (e: Exception) {
                                timber.log.Timber.e(e, "Error capturing image")
                            }
                        }) { 
                            Icon(Icons.Default.Add, contentDescription = "Add") 
                        } 
                    },
                ) {
                    androidx.compose.material3.IconButton(
                        onClick = { com.musically.studio.ui.utils.executeDebounced { navigator.navigate(Route.Home) } }
                    ) {
                        Icon(
                            if (currentRoute == Route.Home) Icons.Filled.Home else Icons.Outlined.Home,
                            contentDescription = "Home",
                            tint = if (currentRoute == Route.Home) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    androidx.compose.material3.IconButton(
                        onClick = { com.musically.studio.ui.utils.executeDebounced { navigator.navigate(Route.Search) } }
                    ) {
                        Icon(
                            if (currentRoute == Route.Search) Icons.Filled.Search else Icons.Outlined.Search,
                            contentDescription = "Search",
                            tint = if (currentRoute == Route.Search) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    androidx.compose.material3.IconButton(
                        onClick = { com.musically.studio.ui.utils.executeDebounced { navigator.navigate(Route.Camera) } }
                    ) {
                        Icon(
                            Icons.Default.PhotoCamera,
                            contentDescription = "Camera",
                            tint = if (currentRoute == Route.Camera) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    androidx.compose.material3.IconButton(
                        onClick = { com.musically.studio.ui.utils.executeDebounced { navigator.navigate(Route.Library) } }
                    ) {
                        Icon(
                            if (currentRoute == Route.Library) Icons.Filled.LibraryMusic else Icons.Outlined.LibraryMusic,
                            contentDescription = "Library",
                            tint = if (currentRoute == Route.Library) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    androidx.compose.material3.IconButton(
                        onClick = { com.musically.studio.ui.utils.executeDebounced { navigator.navigate(Route.Settings) } }
                    ) {
                        Icon(
                            if (currentRoute == Route.Settings) Icons.Filled.Settings else Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            tint = if (currentRoute == Route.Settings) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)) {
            content()

            // The chatbot overlays the content, anchored at the bottom of the visible content area.
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                MaveChatbotSection(
                    viewModel = viewModel,
                    chatInputValue = chatInputValue,
                    onChatInputValueChange = { chatInputValue = it },
                    onSend = { 
                        if (chatInputValue.isNotBlank()) {
                            viewModel.sendTextCommand(chatInputValue)
                            chatInputValue = ""
                        }
                    },
                    onAttachImage = {
                        navigator.navigate(com.musically.studio.ui.navigation.Route.Camera)
                    },
                    onVoiceRecord = { 
                        if (!viewModel.isLiveSessionActive.value) {
                            viewModel.startLiveSession()
                        } else {
                            viewModel.stopLiveSession()
                        }
                    },
                    onGenerateCoverArt = { 
                        if (chatInputValue.isNotBlank()) {
                            viewModel.sendTextCommand("Generate cover art using this description: $chatInputValue")
                            chatInputValue = ""
                        } else {
                            viewModel.sendTextCommand("Generate cover art for the current track.")
                        }
                    },
                    onGenerateVideo = { 
                        if (chatInputValue.isNotBlank()) {
                            viewModel.sendTextCommand("Generate a music video for the current track using this description: $chatInputValue")
                            chatInputValue = ""
                        } else {
                            viewModel.sendTextCommand("Generate a music video for the current track.")
                        }
                    },
                    onGeneratePodcast = { navigator.navigate(com.musically.studio.ui.navigation.Route.PodcastOnboarding) },
                    onGenerateAudiobook = { navigator.navigate(com.musically.studio.ui.navigation.Route.PodcastOnboarding) }
                )
            }
        }
    }
}
