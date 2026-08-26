/**
 * @AtomicLevel: Template/Page
 * @SemanticPurpose: Android Component for MainViewModel.kt
 */

package com.musically.studio.ui

import android.annotation.SuppressLint
import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.util.Base64
import androidx.compose.runtime.mutableStateListOf
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import android.content.ComponentName
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jan.supabase.functions.functions
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.musically.studio.WearableStreamingService
import com.musically.studio.billing.GenerationBlockReason
import com.musically.studio.billing.PlayBillingManager
import com.musically.studio.billing.SubscriptionTierLimits
import com.musically.studio.billing.TierLimits
import java.time.YearMonth
import com.musically.studio.network.UserSettings
import com.musically.studio.network.PaymentHistoriesItem
import com.musically.studio.logging.CrashlyticsTree
import com.musically.studio.network.GeminiLiveManager
import com.musically.studio.network.MaveTrack
import com.musically.studio.ui.models.AudioDevice
import com.musically.studio.ui.models.ChatMessage
import com.musically.studio.ui.models.DeviceType
import com.musically.studio.ui.navigation.Route
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import timber.log.Timber
import javax.inject.Inject
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.intOrNull

@android.annotation.SuppressLint("MissingPermission")
@HiltViewModel
class MainViewModel @Inject constructor(
    @param:ApplicationContext internal val context: Context,
    val geminiLiveManager: GeminiLiveManager,
    internal val supabaseClient: SupabaseClient,
    internal val dataConnectRepository: com.musically.studio.data.repository.DataConnectRepository,
    internal val chatRepository: com.musically.studio.data.repository.ChatRepository,
    internal val rtdbSessionManager: com.musically.studio.network.RtdbSessionManager
) : ViewModel() {

    internal val playBillingManager = PlayBillingManager(
        context = context,
        onPurchaseAcknowledged = { productId, purchaseToken ->
            viewModelScope.launch {
                try {
                    supabaseClient.functions.invoke("verify-play-subscription") {
                        setBody(buildJsonObject {
                            put("productId", productId)
                            put("purchaseToken", purchaseToken)
                        })
                    }
                    fetchUserSettings()
                } catch (e: Exception) {
                    Timber.e(e, "Failed to verify play subscription")
                }
            }
        }
    )
    val billingProductDetails = playBillingManager.productDetails

    /** The Play product ID of the user's active subscription, or null if on free tier. */
    val currentProductId: StateFlow<String?> = playBillingManager.currentProductId

    /** Entitlement limits derived reactively from [currentProductId]. */
    val tierLimits: TierLimits
        get() = SubscriptionTierLimits.forProductId(currentProductId.value)

    fun launchBillingFlow(activity: Activity, productId: String) {
        playBillingManager.launchBillingFlow(activity, productId)
    }

    fun restorePurchases() {
        playBillingManager.restorePurchases()
    }

    fun executeCloudflareKitesurfAutomatedPayment(
        planId: String = "premium_monthly",
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val response = supabaseClient.functions.invoke("cloudflare-payment") {
                    setBody(buildJsonObject {
                        put("planId", planId)
                    })
                }
                val responseBody = org.json.JSONObject(response.bodyAsText())
                val success = responseBody.optBoolean("success", false)
                val transactionId: String? = responseBody.optString("transactionId", null).takeIf { it.isNotBlank() }
                
                if (success) {
                    onResult(true, transactionId)
                } else {
                    val error = responseBody.optString("error", "Automated payment failed")
                    onResult(false, error)
                }
            } catch (e: Exception) {
                Timber.e(e, "Cloudflare Kitesurf automated payment failed")
                onResult(false, e.message ?: "Automated payment failed")
            }
        }
    }

    internal val prefs = context.getSharedPreferences("mave_prefs", Context.MODE_PRIVATE)

    internal val _hasAcceptedPrivacyPolicy = MutableStateFlow(prefs.getBoolean("has_accepted_privacy_policy", false))
    val hasAcceptedPrivacyPolicy: StateFlow<Boolean> = _hasAcceptedPrivacyPolicy.asStateFlow()

    internal val _hasDeclinedPrivacyPolicy = MutableStateFlow(prefs.getBoolean("has_declined_privacy_policy", false))
    val hasDeclinedPrivacyPolicy: StateFlow<Boolean> = _hasDeclinedPrivacyPolicy.asStateFlow()

    fun acceptPrivacyPolicy() {
        prefs.edit { putBoolean("has_accepted_privacy_policy", true) }
        _hasAcceptedPrivacyPolicy.value = true
        Timber.plant(CrashlyticsTree())
    }

    fun declinePrivacyPolicy() {
        prefs.edit { putBoolean("has_declined_privacy_policy", true) }
        _hasDeclinedPrivacyPolicy.value = true
    }

    fun resetPrivacyPolicy() {
        prefs.edit { putBoolean("has_declined_privacy_policy", false) }
        _hasDeclinedPrivacyPolicy.value = false
    }

    internal val _isMusicAccountConnected = MutableStateFlow(false)
    val isMusicAccountConnected: StateFlow<Boolean> = _isMusicAccountConnected.asStateFlow()

    internal val _tracks = MutableStateFlow<List<MaveTrack>>(emptyList())
    val tracks: StateFlow<List<MaveTrack>> = _tracks.asStateFlow()

    internal val _likedTracks = MutableStateFlow<List<MaveTrack>>(emptyList())
    val likedTracks: StateFlow<List<MaveTrack>> = _likedTracks.asStateFlow()

    internal val _bookmarkedTracks = MutableStateFlow<List<MaveTrack>>(emptyList())
    val bookmarkedTracks: StateFlow<List<MaveTrack>> = _bookmarkedTracks.asStateFlow()

    internal val _downloadedTracks = MutableStateFlow<List<MaveTrack>>(emptyList())
    val downloadedTracks: StateFlow<List<MaveTrack>> = _downloadedTracks.asStateFlow()

    internal val _playlists = MutableStateFlow<List<com.musically.studio.network.MavePlaylist>>(emptyList())
    val playlists: StateFlow<List<com.musically.studio.network.MavePlaylist>> = _playlists.asStateFlow()

    internal val _recentTracks = MutableStateFlow<List<MaveTrack>>(emptyList())
    val recentTracks: StateFlow<List<MaveTrack>> = _recentTracks.asStateFlow()

    internal val _isOfflineMode = MutableStateFlow(false)
    val isOfflineMode: StateFlow<Boolean> = _isOfflineMode.asStateFlow()

    internal val _notificationsEnabled = MutableStateFlow(true)
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    internal val _appsDevicesEnabled = MutableStateFlow(true)
    val appsDevicesEnabled: StateFlow<Boolean> = _appsDevicesEnabled.asStateFlow()

    fun toggleOfflineMode(enabled: Boolean) {
        viewModelScope.launch {
            try {
                updateUserSettings(offlineMode = enabled)
                _isOfflineMode.value = enabled
            } catch (e: Exception) {
                Timber.e(e, "Failed to update offline mode")
            }
        }
    }

    fun toggleNotifications(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            try {
                updateUserSettings(notificationsEnabled = enabled)
                _notificationsEnabled.value = enabled
            } catch (e: Exception) {
                Timber.e(e, "Failed to update notifications")
            }
        }
        val reminderManager = com.musically.studio.notifications.NotificationReminderManager(context)
        if (enabled) {
            reminderManager.scheduleDailyReminder()
            if (reminderManager.hasNotificationPermission()) {
                reminderManager.showReminderNotification(
                    title = "Notifications & Reminders Enabled",
                    message = "You will receive daily reminders for new AI music tracks and podcasts!"
                )
            }
        } else {
            reminderManager.cancelDailyReminder()
        }
    }

    fun toggleAppsDevices(enabled: Boolean) {
        viewModelScope.launch {
            try {
                updateUserSettings(appsDevicesEnabled = enabled)
                _appsDevicesEnabled.value = enabled
            } catch (e: Exception) {
                Timber.e(e, "Failed to update apps & devices settings")
            }
        }
    }

    private val gson = Gson()

    fun loadRecentTracks() {
        val json = prefs.getString("recent_tracks", "[]")
        try {
            val type = object : TypeToken<List<MaveTrack>>() {}.type
            val tracks: List<MaveTrack> = gson.fromJson(json, type) ?: emptyList()
            _recentTracks.value = tracks
        } catch (e: Exception) {
            Timber.e(e, "Failed to parse recent tracks")
            _recentTracks.value = emptyList()
        }
    }

    fun loadDownloadedTracks() {
        val json = prefs.getString("downloaded_tracks", "[]")
        try {
            val type = object : TypeToken<List<MaveTrack>>() {}.type
            val tracks: List<MaveTrack> = gson.fromJson(json, type) ?: emptyList()
            _downloadedTracks.value = tracks
        } catch (e: Exception) {
            Timber.e(e, "Failed to parse downloaded tracks")
            _downloadedTracks.value = emptyList()
        }
    }

    fun addRecentTrack(track: MaveTrack) {
        val current = _recentTracks.value.toMutableList()
        current.removeAll { it.id == track.id }
        current.add(0, track)
        val trimmed = current.take(50)
        _recentTracks.value = trimmed

        val json = gson.toJson(trimmed)
        prefs.edit { putString("recent_tracks", json) }
    }

    internal val _categories = MutableStateFlow<List<com.musically.studio.network.MaveCategory>>(emptyList())
    val categories: StateFlow<List<com.musically.studio.network.MaveCategory>> = _categories.asStateFlow()

    internal val _albums = MutableStateFlow<List<com.musically.studio.network.MaveAlbum>>(emptyList())
    val albums: StateFlow<List<com.musically.studio.network.MaveAlbum>> = _albums.asStateFlow()

    internal val _podcasts = MutableStateFlow<List<com.musically.studio.network.MavePodcast>>(emptyList())
    val podcasts: StateFlow<List<com.musically.studio.network.MavePodcast>> = _podcasts.asStateFlow()

    internal val _audiobooks = MutableStateFlow<List<com.musically.studio.network.MaveAudiobook>>(emptyList())
    val audiobooks: StateFlow<List<com.musically.studio.network.MaveAudiobook>> = _audiobooks.asStateFlow()

    internal val _communityTracks = MutableStateFlow<List<MaveTrack>>(emptyList())
    val communityTracks: StateFlow<List<MaveTrack>> = _communityTracks.asStateFlow()
    
    internal val _isWearableConnected = MutableStateFlow(false)
    val isWearableConnected: StateFlow<Boolean> = _isWearableConnected.asStateFlow()

    val wearableConnectionStatus: StateFlow<String> = WearableStreamingService.connectionStatus
    val wearableBatteryLevel: StateFlow<Int> = WearableStreamingService.batteryLevel

    internal val _catalogErrorMessage = MutableStateFlow<String?>(null)
    val catalogErrorMessage: StateFlow<String?> = _catalogErrorMessage.asStateFlow()

    internal val _searchResults = MutableStateFlow<List<MaveTrack>>(emptyList())
    val searchResults: StateFlow<List<MaveTrack>> = _searchResults.asStateFlow()


    internal val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    internal val _currentPlayingTrack = MutableStateFlow<MaveTrack?>(null)
    val currentPlayingTrack: StateFlow<MaveTrack?> = _currentPlayingTrack.asStateFlow()

    internal val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    internal val _currentCoverUrl = MutableStateFlow<String?>(null)
    val currentCoverUrl: StateFlow<String?> = _currentCoverUrl.asStateFlow()

    internal val _currentVideoUrl = MutableStateFlow<String?>(null)
    val currentVideoUrl: StateFlow<String?> = _currentVideoUrl.asStateFlow()

    internal val _trackProgress = MutableStateFlow(0f)
    val trackProgress: StateFlow<Float> = _trackProgress.asStateFlow()

    internal val _isShuffleEnabled = MutableStateFlow(false)
    val isShuffleEnabled: StateFlow<Boolean> = _isShuffleEnabled.asStateFlow()

    internal val _isRepeatEnabled = MutableStateFlow("none") // "none", "all", "one"
    val isRepeatEnabled: StateFlow<String> = _isRepeatEnabled.asStateFlow()

    internal val _queue = MutableStateFlow<List<MaveTrack>>(emptyList())
    val queue: StateFlow<List<MaveTrack>> = _queue.asStateFlow()

    internal val _originalQueue = MutableStateFlow<List<MaveTrack>>(emptyList())
    
    internal val _queueIndex = MutableStateFlow(-1)
    val queueIndex: StateFlow<Int> = _queueIndex.asStateFlow()

    internal val _isHapticFeedbackEnabled = MutableStateFlow(true)
    val isHapticFeedbackEnabled: StateFlow<Boolean> = _isHapticFeedbackEnabled.asStateFlow()

    // Settings State
    internal val _userSettings = MutableStateFlow<UserSettings?>(null)
    val userSettings: StateFlow<UserSettings?> = _userSettings.asStateFlow()

    internal val _paymentHistory = MutableStateFlow<List<PaymentHistoriesItem>>(emptyList())
    val paymentHistory: StateFlow<List<PaymentHistoriesItem>> = _paymentHistory.asStateFlow()

    internal val _isPremium = MutableStateFlow(false)
    val isPremium: StateFlow<Boolean> = _isPremium.asStateFlow()

    // ---------------------------------------------------------------------------
    // Usage Counters (RTDB — path: users/{uid}/usage/{YYYY-MM}/)
    // Reset is handled by a Cloud Scheduler job (server-side, separate from this PR).
    // ---------------------------------------------------------------------------
    internal val _songsThisMonth = MutableStateFlow(0)
    val songsThisMonth: StateFlow<Int> = _songsThisMonth.asStateFlow()

    internal val _podcastEpsThisMonth = MutableStateFlow(0)
    val podcastEpsThisMonth: StateFlow<Int> = _podcastEpsThisMonth.asStateFlow()

    internal val _realtimeMinutesThisMonth = MutableStateFlow(0)
    val realtimeMinutesThisMonth: StateFlow<Int> = _realtimeMinutesThisMonth.asStateFlow()

    /**
     * Emits whenever a generation attempt is blocked by the quota system.
     * Consumed by [AppNavigation] to navigate to [Route.UsageLimitSheet].
     * Prefer a SharedFlow over a StateFlow here so the event fires once and doesn't
     * re-trigger on re-composition.
     */
    internal val _generationBlockedEvent = MutableSharedFlow<GenerationBlockReason>(extraBufferCapacity = 1)
    val generationBlockedEvent = _generationBlockedEvent.asSharedFlow()

    internal val _stripeUrl = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val stripeUrl = _stripeUrl.asSharedFlow()

    internal val _oauthUrl = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val oauthUrl = _oauthUrl.asSharedFlow()

    internal val _spotifyConnected = MutableStateFlow(false)
    val spotifyConnected = _spotifyConnected.asStateFlow()

    internal val _youtubeConnected = MutableStateFlow(false)
    val youtubeConnected = _youtubeConnected.asStateFlow()

    // Navigation and UI State
    internal val _shouldExpandBottomSheet = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)
    val shouldExpandBottomSheet = _shouldExpandBottomSheet.asSharedFlow()

    internal val _navigationEvent = MutableSharedFlow<Route>(extraBufferCapacity = 1)
    val navigationEvent = _navigationEvent.asSharedFlow()

    internal val _clearNavigationEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val clearNavigationEvent = _clearNavigationEvent.asSharedFlow()

    fun navigateTo(route: Route) {
        viewModelScope.launch {
            _navigationEvent.emit(route)
        }
    }

    fun clearNavigation() {
        viewModelScope.launch {
            _clearNavigationEvent.emit(Unit)
        }
    }

    // Auth Side Effects
    internal val _authSideEffect = MutableSharedFlow<AuthSideEffect>(extraBufferCapacity = 1)
    val authSideEffect = _authSideEffect.asSharedFlow()

    val messages = mutableStateListOf<ChatMessage>()
    
    internal val _thinkingText = MutableStateFlow("")
    val thinkingText: StateFlow<String> = _thinkingText.asStateFlow()

    internal val _currentModality = MutableStateFlow("music")
    val currentModality: StateFlow<String> = _currentModality.asStateFlow()

    internal val _generatedPrompts = MutableStateFlow<List<String>>(emptyList())
    val generatedPrompts: StateFlow<List<String>> = _generatedPrompts.asStateFlow()

    internal val _lyrics = MutableStateFlow<String?>(null)
    val lyrics: StateFlow<String?> = _lyrics.asStateFlow()

    internal var rtdbSyncJob: Job? = null
    internal var currentRtdbUid: String? = null

    var mfaResolver: Any? = null
    // internal var mfaResolver: com.google.firebase.auth.MultiFactorResolver? = null
    
    internal var mediaController: MediaController? = null
    internal var controllerFuture: ListenableFuture<MediaController>? = null

    // Registration State Accumulator
    var regEmail = ""
    var regPassword = ""
    var regBirthday = ""
    var regGender = ""
    var regName = ""

    internal val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    internal val _hasSeenTooltipTour = MutableStateFlow(false)
    val hasSeenTooltipTour: StateFlow<Boolean> = _hasSeenTooltipTour.asStateFlow()

    fun markTooltipTourSeen() {
        _hasSeenTooltipTour.value = true
    }

    // Live Session State
    internal val _isLiveSessionActive = MutableStateFlow(false)
    val isLiveSessionActive: StateFlow<Boolean> = _isLiveSessionActive.asStateFlow()

    internal val _volume = MutableStateFlow(1f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    // Gallery/Video image-to-music state
    internal val _pendingGalleryImageBase64 = MutableStateFlow<String?>(null)
    val pendingGalleryImageBase64: StateFlow<String?> = _pendingGalleryImageBase64.asStateFlow()

    // Wearable frame streaming toggle (default off to preserve battery)
    internal val _isWearableFrameStreamingEnabled = MutableStateFlow(false)
    val isWearableFrameStreamingEnabled: StateFlow<Boolean> = _isWearableFrameStreamingEnabled.asStateFlow()

    internal var wearableFrameJob: Job? = null

    // Throttle wearable frame streaming to 1 frame per 2 seconds to avoid overloading backend
    internal val WEARABLE_FRAME_INTERVAL_MS = 2000L

    internal val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    _isBluetoothEnabled.value = (state == BluetoothAdapter.STATE_ON)
                }
                BluetoothDevice.ACTION_FOUND -> {
                    val device = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    if (device != null && context != null) {
                        try {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                                @android.annotation.SuppressLint("MissingPermission")
                                val name = device.name ?: "Unknown Device"
                                val audioDevice = AudioDevice(
                                    id = device.address,
                                    name = name,
                                    subtitle = "Bluetooth",
                                    type = DeviceType.BLUETOOTH,
                                    isCurrent = false
                                )
                                val currentList = _devices.value.toMutableList()
                                if (currentList.none { it.id == audioDevice.id }) {
                                    currentList.add(audioDevice)
                                    _devices.value = currentList
                                }
                            }
                        } catch (e: SecurityException) {
                            Timber.e(e, "Missing BLUETOOTH_CONNECT permission")
                        }
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _isScanning.value = false
                }
            }
        }
    }

    init {
        loadRecentTracks()
        loadDownloadedTracks()
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
            val maxVolume = audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
            val currentVolume = audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
            _volume.value = if (maxVolume > 0) currentVolume.toFloat() / maxVolume else 1f
        } catch (e: Exception) {
            Timber.e(e, "Failed to read initial volume")
        }

        setupWebSocketCollector()
        setupWearableCollector()
        setupWearableFrameStreaming()
        
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        context.registerReceiver(bluetoothReceiver, filter)

        if (isUserLoggedIn()) {
            startRtdbSync()
        }
        
        val sessionToken = SessionToken(context, ComponentName(context, com.musically.studio.audio.PlaybackService::class.java))
        controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture?.addListener({
            mediaController = controllerFuture?.get()
        }, MoreExecutors.directExecutor())
        
        fetchCatalog()
    }


    fun fetchUserSettings() {
        val user = supabaseClient.auth.currentSessionOrNull()?.user ?: return
        viewModelScope.launch {
            try {
                val response = supabaseClient.functions.invoke("get-user-settings")
                val responseBody = org.json.JSONObject(response.bodyAsText())
                _userSettings.value = UserSettings(
                    id = user.id,
                    theme = responseBody.optString("theme", "system"),
                    parentalControlsEnabled = responseBody.optBoolean("parentalControlsEnabled", false),
                    allowAiAnalysis = responseBody.optBoolean("allowAiAnalysis", true),
                    notificationsEnabled = responseBody.optBoolean("notificationsEnabled", true),
                    appsDevicesEnabled = responseBody.optBoolean("appsDevicesEnabled", true),
                    offlineMode = responseBody.optBoolean("offlineMode", false)
                )
                _isPremium.value = responseBody.optBoolean("isPremium", false)
            } catch (e: Exception) {
                Timber.e(e, "[MAIN_VM] Failed to fetch user settings")
                _userSettings.value = UserSettings(id = user.id)
            }
        }
    }

    /**
     * Reads this month's generation usage from RTDB.
     * Path: users/{uid}/usage/{YYYY-MM}/{counter}
     *
     * RTDB is used rather than Data Connect because counters need fast increments per
     * generation event and monthly resets via Cloud Scheduler — RTDB handles both
     * without index or query complexity.
     */
    internal fun loadUsageCounters() {
        val uid = supabaseClient.auth.currentSessionOrNull()?.user?.id ?: return
        viewModelScope.launch {
            try {
                val response = supabaseClient.postgrest.rpc("get_usage_counters")
                val responseString = response.data
                val responseJson = Json.parseToJsonElement(responseString).jsonObject
                _songsThisMonth.value = responseJson["songsThisMonth"]?.jsonPrimitive?.intOrNull ?: 0
                _podcastEpsThisMonth.value = responseJson["podcastEpsThisMonth"]?.jsonPrimitive?.intOrNull ?: 0
                _realtimeMinutesThisMonth.value = responseJson["realtimeMinutesThisMonth"]?.jsonPrimitive?.intOrNull ?: 0
            } catch (e: Exception) {
                Timber.e(e, "Failed to load usage counters")
            }
        }
    }

    /** Increments a generation counter in RTDB for the current month. */
    internal fun incrementUsageCounter(counter: String, by: Int = 1) {
        val uid = supabaseClient.auth.currentSessionOrNull()?.user?.id ?: return
        viewModelScope.launch {
            try {
                supabaseClient.postgrest.rpc("increment_usage_counter", buildJsonObject {
                    put("counter_name", counter)
                    put("amount", by)
                })
            } catch (e: Exception) {
                Timber.e(e, "Failed to increment usage counter")
            }
        }
    }

    fun updateTheme(theme: String) {
        updateUserSettings(theme = theme)
    }

    fun updateParentalControls(enabled: Boolean) {
        updateUserSettings(parentalControlsEnabled = enabled)
    }

    fun updateUserSettings(
        theme: String? = null,
        parentalControlsEnabled: Boolean? = null,
        allowAiAnalysis: Boolean? = null,
        notificationsEnabled: Boolean? = null,
        appsDevicesEnabled: Boolean? = null,
        offlineMode: Boolean? = null
    ) {
        val currentSettings = _userSettings.value
        viewModelScope.launch {
            try {
                supabaseClient.functions.invoke("update-user-settings") {
                    setBody(buildJsonObject {
                        theme?.let { put("theme", it) }
                        parentalControlsEnabled?.let { put("parentalControlsEnabled", it) }
                        allowAiAnalysis?.let { put("allowAiAnalysis", it) }
                        notificationsEnabled?.let { put("notificationsEnabled", it) }
                        appsDevicesEnabled?.let { put("appsDevicesEnabled", it) }
                        offlineMode?.let { put("offlineMode", it) }
                    })
                }
                fetchUserSettings() // Reload
            } catch (e: Exception) {
                Timber.e(e, "[MAIN_VM] Failed to update settings")
            }
        }
    }

    fun launchStripePortal(returnUrl: String = "lyria://settings") {
        val user = supabaseClient.auth.currentSessionOrNull()?.user
        if (user == null) {
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val response = supabaseClient.functions.invoke("stripe-billing") {
                    setBody(buildJsonObject {
                        put("action", "create_portal_session")
                        put("returnUrl", returnUrl)
                    })
                }
                val url = org.json.JSONObject(response.bodyAsText()).getString("url")
                _stripeUrl.emit(url)
                _isLoading.value = false
            } catch (e: Exception) {
                Timber.e(e, "Error launching Stripe portal")
                _isLoading.value = false
            }
        }
    }

    fun launchStripeCheckout(returnUrl: String = "lyria://settings") {
        val user = supabaseClient.auth.currentSessionOrNull()?.user
        if (user == null) {
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val response = supabaseClient.functions.invoke("stripe-billing") {
                    setBody(buildJsonObject {
                        put("action", "create_checkout_session")
                        put("priceId", "price_1") // Default price ID
                        put("successUrl", returnUrl)
                        put("cancelUrl", returnUrl)
                    })
                }
                val url = org.json.JSONObject(response.bodyAsText()).getString("url")
                _stripeUrl.emit(url)
                _isLoading.value = false
            } catch (e: Exception) {
                Timber.e(e, "Error launching Stripe checkout")
                _isLoading.value = false
            }
        }
    }

    fun connectSpotify() {
        viewModelScope.launch {
            try {
                val response = supabaseClient.functions.invoke("spotify-auth") {
                    setBody(buildJsonObject {
                        put("action", "get_auth_url")
                    })
                }
                val url = org.json.JSONObject(response.bodyAsText()).getString("url")
                _oauthUrl.emit(url)
            } catch (e: Exception) {
                Timber.e(e, "Failed to connect Spotify")
            }
        }
    }

    fun connectYouTube() {
        viewModelScope.launch {
            try {
                val response = supabaseClient.functions.invoke("youtube-auth") {
                    setBody(buildJsonObject {
                        put("action", "get_auth_url")
                    })
                }
                val url = org.json.JSONObject(response.bodyAsText()).getString("url")
                _oauthUrl.emit(url)
            } catch (e: Exception) {
                Timber.e(e, "Failed to connect YouTube")
            }
        }
    }

    internal var categoryJob: kotlinx.coroutines.Job? = null

    internal var playlistJob: kotlinx.coroutines.Job? = null

    internal var albumJob: kotlinx.coroutines.Job? = null

    internal var podcastJob: kotlinx.coroutines.Job? = null

    internal var audiobookJob: kotlinx.coroutines.Job? = null
















    internal fun setupWebSocketCollector() {
        viewModelScope.launch {
            geminiLiveManager.thoughts.collect { thought ->
                _thinkingText.value = thought
            }
        }
        
        viewModelScope.launch {
            geminiLiveManager.transcripts.collect { text ->
                if (text.isNotBlank()) {
                    messages.add(0, ChatMessage(text, false))
                    saveLiveSessionMessage(text, false)
                    WearableStreamingService.updateUi(
                        songTitle = _currentPlayingTrack.value?.name ?: "Mave Studio",
                        coverArtUrl = _currentCoverUrl.value,
                        isPlaying = _isPlaying.value
                    )
                }
            }
        }

        viewModelScope.launch {
            geminiLiveManager.functionCalls.collect { call ->
                try {
                    val name = call.optString("name")
                    val args = call.optJSONObject("args")
                    if (name == "generate_visual_media") {
                        val intent = args?.optString("intent")
                        val pitch = args?.optString("creative_pitch") ?: "Generating visual..."
                        _thinkingText.value = pitch
                        
                        geminiLiveManager.sendResponse(call.optString("id", "0"), name, JSONObject().apply {
                            put("status", "success")
                            put("message", "Triggered $intent generation")
                        })
                    } else if (name == "search_concerts") {
                        val query = args?.optString("query") ?: ""
                        _thinkingText.value = "Searching for $query concerts near you..."
                        
                        viewModelScope.launch {
                            try {
                                val locationManager = com.musically.studio.location.LocationManager(context)
                                val location = locationManager.getCurrentLocation()
                                
                                val functionArgs = mutableMapOf<String, Any>("q" to query)
                                if (location != null) {
                                    functionArgs["lat"] = location.latitude
                                    functionArgs["lon"] = location.longitude
                                    functionArgs["range"] = "50mi"
                                }
                                
                                // Invoke search-concerts on Supabase Edge Functions
                                val jsonStr = JSONObject(functionArgs as Map<*, *>).toString()
                                val response = supabaseClient.functions.invoke("search-concerts") {
                                    setBody(jsonStr)
                                }
                                val jsonResponse = JSONObject(response.bodyAsText())
                                
                                geminiLiveManager.sendResponse(call.optString("id", "0"), name, jsonResponse)
                            } catch (e: Exception) {
                                Timber.e(e, "Failed to search concerts")
                                geminiLiveManager.sendResponse(call.optString("id", "0"), name, JSONObject().apply {
                                    put("error", e.message)
                                })
                            }
                        }
                    } else {
                        viewModelScope.launch {
                            try {
                                val kebabName = name.replace("_", "-")
                                val argsJsonStr = args?.toString() ?: "{}"
                                val response = supabaseClient.functions.invoke(kebabName) {
                                    setBody(argsJsonStr)
                                }
                                val responseBody = response.bodyAsText()
                                val jsonResponse = JSONObject(responseBody)
                                geminiLiveManager.sendResponse(call.optString("id", "0"), name, jsonResponse)
                            } catch (e: Exception) {
                                Timber.e(e, "Failed to execute tool on backend")
                                geminiLiveManager.sendResponse(call.optString("id", "0"), name, JSONObject().apply {
                                    put("error", e.message)
                                })
                            }
                        }
                    }
                } catch (e: Exception) {
                    Timber.e(e, "Failed to handle tool call")
                }
            }
        }
    }

    fun startRtdbSync() {
        val user = supabaseClient.auth.currentSessionOrNull()?.user ?: return
        val uid = user.id
        currentRtdbUid = uid
        
        rtdbSyncJob?.cancel()
        rtdbSyncJob = viewModelScope.launch {
            rtdbSessionManager.observeSessionState(uid).collect { data ->
                try {
                    val isThinking = data?.get("isThinking") as? Boolean ?: false
                    if (isThinking) {
                        val chunk = data?.get("chunk") as? String ?: ""
                        if (chunk.length > _thinkingText.value.length) {
                            _thinkingText.value = chunk
                        }
                    } else {
                        _thinkingText.value = ""
                    }
                    
                    (data?.get("isPlaying") as? Boolean)?.let { _isPlaying.value = it }
                    (data?.get("progress") as? Number)?.let { _trackProgress.value = it.toFloat() }
                    (data?.get("coverArtUrl") as? String)?.let { _currentCoverUrl.value = it }
                    (data?.get("videoMotionUrl") as? String)?.let { _currentVideoUrl.value = it }
                } catch (e: Exception) {
                    Timber.e(e, "RTDB Sync Parse Error")
                }
            }
        }
    }

    fun generateMusicFromCameraImage(imageBase64: String) {
        viewModelScope.launch {
            try {
                _catalogErrorMessage.value = null
                _thinkingText.value = "Analyzing visual atmosphere & vibe from camera capture..."
                val response = supabaseClient.functions.invoke("generate-music") {
                    setBody(buildJsonObject {
                        put("image_base64", imageBase64)
                    })
                }
                val responseBody = org.json.JSONObject(response.bodyAsText())
                if (responseBody.optBoolean("success", false)) {
                    _thinkingText.value = "Generation complete!"
                    // Trigger refresh to load the new generated music
                    fetchCatalog()
                } else {
                    _catalogErrorMessage.value = responseBody.optString("error", "Failed to generate music.")
                    _thinkingText.value = ""
                }
            } catch (e: Exception) {
                Timber.e(e, "Failed to generate music from camera image")
                _thinkingText.value = ""
                _catalogErrorMessage.value = "We couldn't process your camera image. Please try again."
            }
        }
    }




    /** Starts the live real-time Mave session (WebSocket + RTDB sync). */

    /** Clears the live chat session history and resets the session */

    /** Stops the live session including any ongoing recording. */

    /** Legacy alias kept for compatibility. */






    


    // --- Playback Controls ---





















    /**
     * Processes a gallery-picked or camera-captured image for music generation.
     * Sends the image to the backend orchestration layer which calls Gemini to generate
     * music prompts from visual context.
     */

    /** Called when the user has selected a gallery image (base64 encoded). */

    /** Clear any pending gallery image state. */









    internal var userTracksJob: kotlinx.coroutines.Job? = null
    internal var likedTracksJob: kotlinx.coroutines.Job? = null


    internal var communityTrackJob: kotlinx.coroutines.Job? = null

    internal val _userVibes = MutableStateFlow<List<MaveTrack>>(emptyList())
    val userVibes: StateFlow<List<MaveTrack>> = _userVibes.asStateFlow()

    internal val _devices = MutableStateFlow<List<AudioDevice>>(emptyList())
    val devices: StateFlow<List<AudioDevice>> = _devices.asStateFlow()

    internal val _isBluetoothEnabled = MutableStateFlow(false)
    val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

    internal val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    // Account deletion state
    internal val _accountDeletionState = MutableStateFlow<AccountDeletionState>(AccountDeletionState.Idle)
    val accountDeletionState: StateFlow<AccountDeletionState> = _accountDeletionState.asStateFlow()

    fun loadAudioDevices() {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val isBluetoothOn = outputs.any { 
            it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || 
            it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        }
        _isBluetoothEnabled.value = isBluetoothOn
        @Suppress("DEPRECATION")
        val isWiredOn = audioManager.isWiredHeadsetOn

        val actualDevices = outputs.map { deviceInfo ->
            val type = when (deviceInfo.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_BLE_HEADSET -> DeviceType.BLUETOOTH
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> DeviceType.PHONE
                else -> DeviceType.SPEAKER
            }
            
            val isCurrent = when (deviceInfo.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET -> isBluetoothOn
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> isWiredOn
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> !isBluetoothOn && !isWiredOn
                else -> false
            }
            
            AudioDevice(
                id = deviceInfo.id.toString(),
                name = deviceInfo.productName.toString().takeIf { it.isNotBlank() } ?: "Unknown Audio Device",
                subtitle = if (type == DeviceType.BLUETOOTH) "Bluetooth" else "Local",
                type = type,
                isCurrent = isCurrent
            )
        }.distinctBy { it.name }
        
        val devicesToEmit = if (actualDevices.isNotEmpty() && actualDevices.none { it.isCurrent }) {
            actualDevices.mapIndexed { index, device -> if (index == 0) device.copy(isCurrent = true) else device }
        } else actualDevices
        _devices.value = devicesToEmit
    }

    fun selectDevice(device: AudioDevice) {
        val currentDevices = _devices.value.toMutableList()
        val updatedDevices = currentDevices.map { 
            it.copy(isCurrent = it.id == device.id)
        }
        _devices.value = updatedDevices

        if (device.type == DeviceType.BLUETOOTH && device.id.contains(":")) {
            // It's a MAC address. Attempt to create a bond (pair)
            try {
                val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
                val btDevice = adapter?.getRemoteDevice(device.id)
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                    if (btDevice?.bondState == BluetoothDevice.BOND_NONE) {
                        btDevice.createBond()
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "Failed to pair with device")
            }
        }

        // Real Meta Wearable devices will be handled here if selected
        if (device.name.contains("Meta", ignoreCase = true) || device.name.contains("Ray-Ban", ignoreCase = true)) {
            val intent = Intent(context, WearableStreamingService::class.java).apply {
                putExtra("DEVICE_ID", device.id)
            }
            context.startForegroundService(intent)
        }
    }

    fun startBluetoothDiscovery(activityContext: Context) {
        val adapter = (activityContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        if (adapter == null) {
            Timber.e("Bluetooth not supported on this device")
            return
        }

        if (ContextCompat.checkSelfPermission(activityContext, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
            Timber.e("Missing BLUETOOTH_SCAN permission")
            return
        }

        if (adapter.isDiscovering) {
            adapter.cancelDiscovery()
        }
        
        _isScanning.value = true
        adapter.startDiscovery()
    }


    /**
     * Signs the current user out of Firebase Auth and disconnects all active sessions.
     * Callers should navigate to the Login screen upon completion.
     */

    /**
     * Permanently deletes the Firebase Auth account and all associated RTDB session data.
     *
     * Firebase requires a recent sign-in before account deletion. If the current credential
     * is too old, Firebase throws FirebaseAuthRecentLoginRequiredException — in that case
     * the UI should prompt the user to re-authenticate first.
     *
     * Per Play Store policy this must be discoverable from the account/profile screen.
     */

    /** Resets the deletion state after the UI has handled it. */

    override fun onCleared() {
        if (_isRecording.value) {
            stopRecording()
        }
        geminiLiveManager.disconnect()
        rtdbSyncJob?.cancel()
        rtdbSyncJob = null
        try {
            context.unregisterReceiver(bluetoothReceiver)
        } catch (e: Exception) {
            Timber.e(e, "Failed to unregister bluetoothReceiver")
        }
    }

    fun getUserDisplayName(): String {
        return supabaseClient.auth.currentSessionOrNull()?.user?.userMetadata?.get("full_name")?.toString()?.replace("\"", "") ?: "User"
    }

    fun getUserPhotoUrl(): String? {
        return supabaseClient.auth.currentSessionOrNull()?.user?.userMetadata?.get("avatar_url")?.toString()?.replace("\"", "")
    }

}

sealed interface AuthSideEffect {
    data object LaunchVerifiedEmail : AuthSideEffect
    data class LaunchMfaVerification(val resolver: Any) : AuthSideEffect
    data class RequireEmailSetup(val uid: String) : AuthSideEffect
    data object SignedOut : AuthSideEffect
    data object AccountDeleted : AuthSideEffect
}

sealed interface AccountDeletionState {
    data object Idle : AccountDeletionState
    data object Loading : AccountDeletionState
    data object Deleted : AccountDeletionState
    data class Error(val message: String) : AccountDeletionState
}
