package com.musically.studio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.IBinder
import com.meta.wearable.dat.camera.Camera
import com.meta.wearable.dat.camera.addCamera
import com.meta.wearable.dat.camera.removeCamera
import com.meta.wearable.dat.camera.Stream
import com.meta.wearable.dat.camera.types.StreamConfiguration
import com.meta.wearable.dat.camera.types.VideoQuality
import androidx.core.app.NotificationCompat
import com.meta.wearable.dat.core.Wearables
import com.meta.wearable.dat.core.types.Permission
import com.meta.wearable.dat.core.types.PermissionStatus
import com.meta.wearable.dat.core.selectors.AutoDeviceSelector
import com.meta.wearable.dat.core.selectors.SpecificDeviceSelector
import com.meta.wearable.dat.core.session.DeviceSession
import com.meta.wearable.dat.core.session.DeviceSessionState
import com.meta.wearable.dat.camera.types.StreamState
import com.meta.wearable.dat.display.Display
import com.meta.wearable.dat.display.addDisplay
import com.meta.wearable.dat.display.removeDisplay
import com.meta.wearable.dat.display.types.DisplayConfiguration
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Base64
import com.musically.studio.glasses.GlassesUIController
import com.meta.wearable.dat.display.views.*

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber

class WearableStreamingService : Service() {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var activeSession: DeviceSession? = null
    private var activeCamera: Camera? = null
    private var activeDisplay: Display? = null
    private var uiController: GlassesUIController? = null

    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    private var isRecording = false
    private var isSessionPaused = false

    private var currentAttempt = 1
    private var sessionStateJob: Job? = null
    private var deviceCollectorJob: Job? = null
    private var displayStateJob: Job? = null
    private var displayReady = false
    private var isDeviceDisplayCapable = false
    private var activeDeviceType: com.meta.wearable.dat.core.types.DeviceType? = null
    private var isShuttingDown = false
    private var reconnectJob: Job? = null

    companion object {
        private val _cameraFrames = MutableSharedFlow<ByteArray>(extraBufferCapacity = 1)
        val cameraFrames = _cameraFrames.asSharedFlow()

        private val _audioFrames = MutableSharedFlow<String>(extraBufferCapacity = 10)
        val audioFrames = _audioFrames.asSharedFlow()

        private val _interactionEvents = MutableSharedFlow<String>(extraBufferCapacity = 10)
        val interactionEvents = _interactionEvents.asSharedFlow()
        
        private val _isServiceActive = MutableStateFlow(false)
        val isServiceActive: StateFlow<Boolean> = _isServiceActive.asStateFlow()
        
        private val _connectionStatus = MutableStateFlow<String>("DISCONNECTED")
        val connectionStatus: StateFlow<String> = _connectionStatus.asStateFlow()

        private val _batteryLevel = MutableStateFlow<Int>(100)
        val batteryLevel: StateFlow<Int> = _batteryLevel.asStateFlow()

        private var instance: WearableStreamingService? = null

        fun updateUi(songTitle: String, coverArtUrl: String? = null, isPlaying: Boolean = false) {
            instance?.updateWearableUi(songTitle, coverArtUrl, isPlaying)
        }
        
        fun clearUi() {
            instance?.clearDisplay()
        }

        fun startVoiceRecording() {
            instance?.startAudioRecording()
        }
        
        fun stopVoiceRecording() {
            instance?.stopAudioRecording()
        }
    }

    override fun onCreate() {
        super.onCreate()
        isShuttingDown = false
        instance = this
        _isServiceActive.value = true
        createNotificationChannel()
        observeWearablesDevices()
    }

    private fun observeWearablesDevices() {
        deviceCollectorJob?.cancel()
        deviceCollectorJob = scope.launch {
            Wearables.devices.collect { devices ->
                // NOTE: getBatteryLevel() is not part of the public MWDAT 0.9.0 API.
                // Battery level cannot be read without a private reflection hack that silently
                // fails on any SDK version that doesn't expose it. Reporting as -1 (unknown).
                if (devices.isNotEmpty() && _batteryLevel.value == 100) {
                    _batteryLevel.value = -1
                    Timber.d("[WEARABLE] getBatteryLevel not available in public MWDAT 0.9.0 — battery reported as unknown (-1)")
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = createNotification()
        
        // Permission Guard for Android 14+ requirements
        val hasCamera = checkSelfPermission(android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val hasMic = checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
        
        if (!hasCamera || !hasMic) {
            Timber.e("Service started without mandatory permissions. Stopping.")
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        val deviceId = intent?.getStringExtra("DEVICE_ID")
        
        scope.launch {
            Wearables.checkPermissionStatus(Permission.CAMERA).onSuccess { status ->
                if (status != PermissionStatus.Granted) {
                    Timber.e("Wearables DAT SDK Camera permission not granted. Stopping.")
                    stopSelf()
                    return@onSuccess
                }
                currentAttempt = 1
                startWearableSession(deviceId)
            }.onFailure { error, _ ->
                Timber.e("Failed to check Wearables permission: ${error.description}")
                stopSelf()
            }
        }
        
        return START_STICKY
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            "wearable_service_channel",
            "Mave Wearable Streaming",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {
        val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        } ?: Intent()
        val pendingIntent = android.app.PendingIntent.getActivity(
            this@WearableStreamingService, 0, intent, android.app.PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this@WearableStreamingService, "wearable_service_channel")
            .setContentTitle("Mave Wearable")
            .setContentText("Streaming POV to Mave Studio...")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
    
    private fun updateNotification(songTitle: String) {
        val notificationManager = getSystemService(NotificationManager::class.java)
        val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        } ?: Intent()
        val pendingIntent = android.app.PendingIntent.getActivity(
            this@WearableStreamingService, 0, intent, android.app.PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this@WearableStreamingService, "wearable_service_channel")
            .setContentTitle("Mave Wearable")
            .setContentText(if (songTitle.isNotEmpty()) "Playing: $songTitle" else "Streaming POV to Mave Studio...")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
        notificationManager.notify(1, notification)
    }

    private fun startWearableSession(deviceId: String?) {
        scope.launch {
            if (Wearables.registrationState.value != com.meta.wearable.dat.core.types.RegistrationState.REGISTERED) {
                Timber.e("User is not registered. Cannot start WearableSession. Start registration first.")
                _isServiceActive.value = false
                stopSelf()
                return@launch
            }
            // Address generic I420 pipeline assumption by explicitly pinning to the specific hardware generation
            // Meta Wearables DAT pipeline is specifically for Ray-Ban Meta and similar smart glasses, not Quest/Horizon.
            val availableDevices = Wearables.devices.value
            val metadata = Wearables.devicesMetadata
            
            val targetDevice = deviceId?.let { id -> 
                availableDevices.find { metadata[it]?.value?.name == id } 
            } ?: availableDevices.find { 
                val type = metadata[it]?.value?.deviceType
                type == com.meta.wearable.dat.core.types.DeviceType.RAYBAN_META ||
                type == com.meta.wearable.dat.core.types.DeviceType.META_GLASSES 
            }
            
            if (availableDevices.isEmpty()) {
                Timber.e("No devices found. Cannot start WearableSession. Please pair your glasses in the Meta AI app.")
                _isServiceActive.value = false
                stopSelf()
                return@launch
            }
            
            if (targetDevice == null) {
                Timber.e("No supported Ray-Ban Meta or Meta Glasses found. Aborting generic connection.")
                _isServiceActive.value = false
                stopSelf()
                return@launch
            }

            val deviceName = metadata[targetDevice]?.value?.name ?: "Unknown"
            val deviceType = metadata[targetDevice]?.value?.deviceType
            activeDeviceType = deviceType
            isDeviceDisplayCapable = metadata[targetDevice]?.value?.isDisplayCapable() ?: false
            
            Timber.i("Pinned to specific hardware generation: $deviceType ($deviceName). Display capable: $isDeviceDisplayCapable")
            val sessionResult = Wearables.createSession(SpecificDeviceSelector(targetDevice))
            
            sessionResult.onSuccess { session ->
                activeSession = session

                sessionStateJob?.cancel()
                sessionStateJob = scope.launch {
                    launch {
                        session.errors.collect { error ->
                            Timber.e("DAT session error: ${error.description}")
                            if (error == com.meta.wearable.dat.core.types.DeviceSessionError.DAT_APP_ON_THE_GLASSES_UPDATE_REQUIRED) {
                                Timber.e("DAT app on glasses requires an update before this session can continue")
                            }
                        }
                    }
                    session.state.collect { state ->
                        Timber.d("Session state changed: $state")
                        _connectionStatus.value = state.name
                        when (state) {
                            DeviceSessionState.STARTED -> {
                                Timber.i("Glasses session STARTED. Resuming stream processing.")
                                isSessionPaused = false
                                attachCapabilities(session)
                            }
                            DeviceSessionState.PAUSED -> {
                                Timber.w("Glasses session PAUSED. Suspending stream processing.")
                                isSessionPaused = true
                            }
                            DeviceSessionState.STOPPED -> {
                                Timber.i("Glasses session STOPPED. Attempting reconnect...")
                                if (!isShuttingDown && activeSession === session) {
                                    handleSessionDropped(deviceId)
                                }
                            }
                            else -> Unit
                        }
                    }
                }

                session.start()
            }.onFailure { error, _ ->
                Timber.e("Failed to create session: ${error.description}")
                handleSessionDropped(deviceId)
            }
        }
    }

    private fun handleSessionDropped(deviceId: String?) {
        try {
            activeDisplay?.let { activeSession?.removeDisplay() }
            activeCamera?.let { activeSession?.removeCamera() }
            activeSession?.stop()
        } catch (e: Exception) {
            Timber.e(e, "Error cleaning up previous session")
        }
        activeDisplay = null
        displayReady = false
        activeCamera = null
        activeSession = null
        uiController = null
        sessionStateJob?.cancel()
        displayStateJob?.cancel()

        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            Timber.i("Session dropped. Re-checking device availability...")
            // Wait before checking to avoid rapid loops if the device is stuck or restarting
            delay(5000L)
            
            Wearables.devices.collect { availableDevices ->
                if (isShuttingDown) return@collect
                val metadata = Wearables.devicesMetadata
                val targetDevice = deviceId?.let { id -> 
                    availableDevices.find { metadata[it]?.value?.name == id } 
                } ?: availableDevices.find { 
                    val type = metadata[it]?.value?.deviceType
                    type == com.meta.wearable.dat.core.types.DeviceType.RAYBAN_META ||
                    type == com.meta.wearable.dat.core.types.DeviceType.META_GLASSES 
                }

                if (targetDevice != null && activeSession == null) {
                    Timber.i("Device available after session drop, attempting to restart session...")
                    startWearableSession(deviceId)
                    this@launch.cancel()
                }
            }
        }
    }

    private fun attachCapabilities(session: DeviceSession) {
        if (activeCamera != null) return
        
        if (isDeviceDisplayCapable && activeDisplay == null) {
            session.addDisplay(DisplayConfiguration()).onSuccess { display ->
                activeDisplay = display
                displayReady = false
                uiController = GlassesUIController(display, activeDeviceType)
                displayStateJob?.cancel()
                displayStateJob = scope.launch {
                    display.state.collect { state ->
                        Timber.d("Display state changed: $state")
                        if (state == com.meta.wearable.dat.display.types.DisplayState.STARTED) {
                            displayReady = true
                            updateWearableUi("", "")
                        }
                    }
                }
            }.onFailure { error, _ ->
                Timber.e("Failed to add Display capability: ${error.description}")
            }
        }
        
        startStream(session)
    }

    private var frameCollectionJob: Job? = null
    private var lastFrameTimeMs = 0L
    private var frameIntervalMs = 1000L / 15L

    private fun startStream(session: DeviceSession) {
        session.removeCamera()
        val targetFps = 7
        frameIntervalMs = 1000L // Cap at 1 FPS for network efficiency
        val config = StreamConfiguration(VideoQuality.LOW, targetFps, false)
        session.addCamera(config).onSuccess { camera ->
            activeCamera = camera
            val stream = camera.stream
            
            scope.launch {
                stream.state.collect { state ->
                    Timber.d("Stream state changed: $state")
                    when (state) {
                        StreamState.STREAMING -> {
                            startFrameCollection(stream)
                        }
                        StreamState.PAUSED, StreamState.STOPPED, StreamState.CLOSED -> {
                            stopFrameCollection()
                            if (state == StreamState.CLOSED) {
                                Timber.i("Stream CLOSED.")
                                activeCamera = null
                            }
                        }
                        else -> Unit
                    }
                }
            }
            
            stream.start().onFailure { error, _ ->
                Timber.e("Failed to start stream: ${error.description}")
            }
        }.onFailure { error, _ ->
            Timber.e("Failed to add Camera capability: ${error.description}")
        }
    }

    private fun startFrameCollection(stream: Stream) {
        if (frameCollectionJob?.isActive == true) return
        frameCollectionJob = scope.launch(Dispatchers.IO) {
            stream.videoStream.collect { frame ->
                if (isSessionPaused) return@collect
                val now = System.currentTimeMillis()
                if (now - lastFrameTimeMs >= frameIntervalMs - 15) { // Subtracted 15ms tolerance for scheduling jitter
                    lastFrameTimeMs = now
                    val bytes = ByteArray(frame.buffer.remaining())
                    frame.buffer.get(bytes)
                    _cameraFrames.emit(bytes)
                }
            }
        }
    }

    private fun stopFrameCollection() {
        frameCollectionJob?.cancel()
        frameCollectionJob = null
    }

    private var autoDismissJob: Job? = null

    fun clearDisplay() {
        if (!isDeviceDisplayCapable || isSessionPaused || !displayReady) return
        autoDismissJob?.cancel()
        scope.launch {
            activeDisplay?.sendContent {
                flexBox(
                    direction = Direction.COLUMN,
                    alignment = Alignment.CENTER,
                    crossAlignment = Alignment.CENTER
                ) {}
            }?.onFailure { error, _ ->
                Timber.e("Failed to clear display: ${error.description}")
            }
        }
    }

    fun updateWearableUi(songTitle: String, coverArtUrl: String? = null, isPlaying: Boolean = false) {
        updateNotification(songTitle)
        if (songTitle.isNotEmpty()) {
            showMusicPlayerCard(songTitle, null, coverArtUrl, isPlaying)
        } else {
            clearDisplay()
        }
    }

    private var playerJob: Job? = null

    fun showMusicPlayerCard(
        title: String,
        subtitle: String? = null,
        coverArtUrl: String? = null,
        isPlaying: Boolean
    ) {
        if (!isDeviceDisplayCapable || isSessionPaused || !displayReady) return
        autoDismissJob?.cancel()
        playerJob?.cancel()
        playerJob = scope.launch {
            // NOTE: coverArtUrl is not rendered on the glasses display.
            // MWDAT flexBox does not support remote image URLs; the album title in `title`
            // already identifies the track. Remove this note when the SDK adds image support.
            if (!coverArtUrl.isNullOrBlank()) {
                Timber.d("[WEARABLE] coverArtUrl not rendered on glasses display — MWDAT flexBox does not support remote images")
            }
            uiController?.showMusicPlayerCard(title, subtitle, isPlaying) {
                emitInteraction("play_pause")
            }

            // Auto-dismiss after 4 seconds per Meta Wearables minimal audio UI guidelines
            autoDismissJob = scope.launch {
                delay(4000L)
                clearDisplay()
            }
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun startAudioRecording() {
        if (isRecording) return
        isRecording = true

        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.startBluetoothSco()
        audioManager.setBluetoothScoOn(true)

        recordingJob = scope.launch(Dispatchers.IO) {
            delay(1000) // Wait for SCO connection

            val sampleRate = 8000
            val bufferSize = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            try {
                val recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )

                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    Timber.e("AudioRecord failed to initialize")
                    recorder.release()
                    isRecording = false
                    return@launch
                }

                audioRecord = recorder
                recorder.startRecording()

                val audioBuffer = ShortArray(bufferSize)
                while (isRecording) {
                    val read = audioRecord?.read(audioBuffer, 0, bufferSize) ?: 0
                    if (read > 0) {
                        val byteBuffer = java.nio.ByteBuffer.allocate(read * 2)
                        byteBuffer.order(java.nio.ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until read) {
                            byteBuffer.putShort(audioBuffer[i])
                        }
                        val base64 = Base64.encodeToString(byteBuffer.array(), Base64.NO_WRAP)
                        _audioFrames.emit(base64)
                    }
                }
            } catch (e: SecurityException) {
                Timber.e(e, "Missing RECORD_AUDIO permission")
                isRecording = false
            }
        }
    }

    private fun stopAudioRecording() {
        isRecording = false
        recordingJob?.cancel()
        audioRecord?.let { recorder ->
            if (recorder.state == AudioRecord.STATE_INITIALIZED) {
                try {
                    recorder.stop()
                } catch (e: Exception) {
                    Timber.e(e, "Error stopping AudioRecord")
                }
            }
            recorder.release()
        }
        audioRecord = null

        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.stopBluetoothSco()
        audioManager.setBluetoothScoOn(false)
    }

    private fun emitInteraction(type: String) {
        scope.launch {
            _interactionEvents.emit(type)
        }
    }

    override fun onDestroy() {
        isShuttingDown = true
        super.onDestroy()
        stopAudioRecording()
        autoDismissJob?.cancel()
        playerJob?.cancel()
        displayStateJob?.cancel()
        stopFrameCollection()
        instance = null
        _isServiceActive.value = false
        
        runBlocking(Dispatchers.IO) {
            val session = activeSession
            if (session != null) {
                try {
                    activeDisplay?.let { session.removeDisplay() }
                    activeCamera?.let { session.removeCamera() }
                    session.stop()
                } catch (e: Exception) {
                    Timber.e(e, "Error during Meta Wearable session cleanup")
                }
            }
        }
        scope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
