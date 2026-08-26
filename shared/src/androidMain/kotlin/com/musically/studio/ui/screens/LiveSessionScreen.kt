/**
 * @AtomicLevel: Template/Page
 * @SemanticPurpose: Android Component for LiveSessionScreen.kt
 */

package com.musically.studio.ui.screens

import androidx.compose.material3.MaterialTheme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musically.studio.ui.*
import com.musically.studio.ui.MainViewModel
import kotlinx.coroutines.launch
import com.musically.studio.ui.components.feed.ChatBubble
import com.musically.studio.ui.components.core.ThinkingBubble
import com.musically.studio.ui.components.media.EmptySessionState
import com.musically.studio.ui.components.media.SessionWaitingState
import com.musically.studio.ui.components.media.LiveSessionBottomBar
import com.musically.studio.ui.components.media.LiveSessionTopBar


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveSessionScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToCamera: () -> Unit,
    onNavigateToGallery: () -> Unit,
    onMoreOptionsClick: () -> Unit = {}
) {
    val isLiveSessionActive by viewModel.isLiveSessionActive.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val thinkingText by viewModel.thinkingText.collectAsStateWithLifecycle()
    val generatedPrompts by viewModel.generatedPrompts.collectAsStateWithLifecycle()
    val isWearableConnected by viewModel.isWearableConnected.collectAsStateWithLifecycle()
    val isWearableStreamingEnabled by viewModel.isWearableFrameStreamingEnabled.collectAsStateWithLifecycle()
    val wearableConnectionStatus by viewModel.wearableConnectionStatus.collectAsStateWithLifecycle()
    val wearableBatteryLevel by viewModel.wearableBatteryLevel.collectAsStateWithLifecycle()
    val messages = viewModel.messages

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(Unit) {
        if (!isLiveSessionActive) {
            viewModel.startLiveSession()
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            coroutineScope.launch { listState.animateScrollToItem(0) }
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.stopLiveSession() }
    }

    val backgroundGradient = Brush.verticalGradient(
        colors = listOf(androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant, androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant, androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant)
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            LiveSessionTopBar(
                viewModel = viewModel,
                isLiveSessionActive = isLiveSessionActive,
                isWearableConnected = isWearableConnected,
                isWearableStreamingEnabled = isWearableStreamingEnabled,
                wearableConnectionStatus = wearableConnectionStatus,
                wearableBatteryLevel = wearableBatteryLevel,
                generatedPrompts = generatedPrompts,
                onNavigateBack = onNavigateBack,
                onMoreOptionsClick = onMoreOptionsClick
            )
        },
        bottomBar = {
            LiveSessionBottomBar(
                viewModel = viewModel,
                inputText = inputText,
                onInputTextChanged = { inputText = it },
                isRecording = isRecording,
                isLiveSessionActive = isLiveSessionActive,
                context = context,
                onNavigateToCamera = onNavigateToCamera,
                onNavigateToGallery = onNavigateToGallery
            )
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues).background(backgroundGradient)) {
            if (messages.isEmpty() && !isLiveSessionActive) {
                EmptySessionState(onStartSession = { viewModel.startLiveSession() })
            } else if (messages.isEmpty() && thinkingText.isBlank()) {
                SessionWaitingState()
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    var isRefreshing by remember { mutableStateOf(false) }
                    val pullToRefreshState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
                    
                    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                        isRefreshing = isRefreshing,
                        onRefresh = { 
                            isRefreshing = true
                            coroutineScope.launch { 
                                viewModel.refreshLiveSessionHistory()
                                isRefreshing = false 
                            }
                        },
                        state = pullToRefreshState,
                        modifier = Modifier.fillMaxHeight().widthIn(max = 840.dp).fillMaxWidth()
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            reverseLayout = true,
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = paddingValues.calculateTopPadding() + 8.dp,
                                bottom = paddingValues.calculateBottomPadding() + 8.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                        if (thinkingText.isNotBlank()) {
                            item { ThinkingBubble(text = thinkingText) }
                        }
                        items(messages, key = { it.hashCode() }) { message ->
                            ChatBubble(message = message, viewModel = viewModel, modifier = Modifier.animateItem())
                        }
                    }
                    } // Close PullToRefreshBox
                }
            }
            if (messages.isEmpty() && thinkingText.isNotBlank()) {
                ThinkingBubble(
                    text = thinkingText,
                    modifier = Modifier.align(Alignment.TopCenter)
                        .padding(top = paddingValues.calculateTopPadding() + 16.dp)
                        .padding(horizontal = 16.dp)
                )
            }
        }
    }
}
