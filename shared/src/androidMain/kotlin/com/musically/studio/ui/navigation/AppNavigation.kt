/**
 * @AtomicLevel: Organism
 * @SemanticPurpose: Android Component for AppNavigation.kt
 */

package com.musically.studio.ui.navigation

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.style.rememberUpdatedStyleState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.ui.unit.dp
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect


import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.ui.NavDisplay
import com.musically.studio.ui.MainViewModel
import com.musically.studio.ui.bookmarkTrack
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaveApp(
    viewModel: MainViewModel,
    onAcknowledgePermissions: () -> Unit,
    hasPermissions: Boolean
) {
    val sessionStatus by viewModel.supabaseClient.auth.sessionStatus.collectAsStateWithLifecycle()
    val isAuthenticated = sessionStatus is io.github.jan.supabase.auth.status.SessionStatus.Authenticated
    var startRoute by remember(isAuthenticated) { 
        androidx.compose.runtime.mutableStateOf<Route>(
            if (isAuthenticated) Route.Home else Route.Welcome
        )
    }


        val adaptiveInfo = currentWindowAdaptiveInfoV2()
        val topLevelRoutes = setOf<Route>(Route.Welcome, Route.Home, Route.Library, Route.Search, Route.Chat, Route.Camera)
        
        val sceneStrategies: List<SceneStrategy<Route>> = listOf(
            BottomSheetSceneStrategy(),
            androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy(),
            SinglePaneSceneStrategy()
        )

        val navigationState = rememberNavigationState(
            startRoute = startRoute,
            topLevelRoutes = topLevelRoutes,
            serializer = androidx.savedstate.compose.serialization.serializers.MutableStateSerializer(Route.serializer())
        )
        val navigator = remember { Navigator(navigationState) }
    LaunchedEffect(isAuthenticated) {
        if (isAuthenticated) {
            navigator.clearAll()
            navigationState.topLevelRoute = Route.Home
        }
    }
    
    val currentPlayingTrack by viewModel.currentPlayingTrack.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.shouldExpandBottomSheet.collectLatest { expand ->
            if (expand) sheetState.expand()
        }
    }
    
    LaunchedEffect(Unit) {
        viewModel.navigationEvent.collectLatest { route ->
            navigator.navigate(route)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.clearNavigationEvent.collectLatest {
            navigator.clearAll()
            if (viewModel.supabaseClient.auth.currentSessionOrNull() != null) {
                startRoute = Route.Home
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.generationBlockedEvent.collectLatest { reason ->
            navigator.navigate(Route.UsageLimitSheet(reason.name))
        }
    }

    val currentRoute = navigationState.backStacks[navigationState.topLevelRoute]?.last() ?: navigationState.topLevelRoute
    val showNavSuite = currentRoute in listOf(Route.Home, Route.Library, Route.Search, Route.Chat, Route.Camera) || currentRoute is Route.AlbumView || currentRoute is Route.UserProfile
    
    val layoutType = if (showNavSuite) {
        val defaultType = NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(adaptiveInfo)
        if (defaultType == NavigationSuiteType.NavigationDrawer) NavigationSuiteType.None else defaultType
    } else NavigationSuiteType.None

    val entryProvider = maveEntryProvider(
        viewModel = viewModel,
        navigator = navigator,
        hasPermissions = hasPermissions,
        onAcknowledgePermissions = onAcknowledgePermissions,
        onMenuClick = {
            coroutineScope.launch { drawerState.open() }
        },
        onLikeClick = { id -> viewModel.bookmarkTrack(id) },
        onDownloadClick = { id -> 
            val track = viewModel.tracks.value.find { it.id == id } ?: viewModel.communityTracks.value.find { it.id == id }
            coroutineScope.launch {
                try {
                    val token = viewModel.supabaseClient.auth.currentAccessTokenOrNull()
                    val url = track?.audioUrl ?: return@launch
                    val request = android.app.DownloadManager.Request(url.toUri())
                        .setTitle(track.name)
                        .setDescription("Downloading track")
                        .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, "${track.name.replace(" ", "_")}.mp3")
                        .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    
                    if (token != null) {
                        request.addRequestHeader("Authorization", "Bearer $token")
                    }
                    val downloadManager = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
                    downloadManager.enqueue(request)
                } catch (e: Exception) {
                    timber.log.Timber.e(e, "Failed to enqueue download")
                }
            }
        }
    )

    val isOnboarding = currentRoute is Route.Welcome || currentRoute is Route.SignIn || currentRoute is Route.MfaEnrollment || currentRoute is Route.MfaVerification

    if (!isAuthenticated) {
        Box(modifier = Modifier.fillMaxSize()) {
            val isOnboardingRoutes = navigationState.toEntries(entryProvider).filter { entry ->
                true // Temporary workaround, just pass all generated entries
            }
            NavDisplay(
                entries = isOnboardingRoutes,
                onBack = { navigator.goBack() },
                transitionSpec = maveTransitionSpec(),
                popTransitionSpec = mavePopTransitionSpec(),
                sceneStrategies = sceneStrategies
            )
        }
    } else {
        val displayFeatures = emptyList<androidx.window.layout.DisplayFeature>()
        com.example.jetcaster.ui.JetcasterApp(
            displayFeatures = displayFeatures,
            mainViewModel = viewModel
        )
    }
}

