package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.AaiyraLiveClient
import com.example.audio.AudioStreamEngine
import com.example.audio.WakeWordDetector
import com.example.data.AaiyraPreferences
import com.example.model.AaiyraStateBus
import com.example.model.AssistantPhase
import com.example.tools.DeviceToolExecutor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "AaiyraVoiceService"
private const val NOTIFICATION_ID = 4201

class AaiyraVoiceService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var preferences: AaiyraPreferences
    private lateinit var audioEngine: AudioStreamEngine
    private lateinit var toolExecutor: DeviceToolExecutor
    private lateinit var liveClient: AaiyraLiveClient

    private var wakeLock: PowerManager.WakeLock? = null
    private var activeJob: Job? = null
    private var isLiveModeActive = false

    override fun onCreate() {
        super.onCreate()
        preferences = AaiyraPreferences(this)
        audioEngine = AudioStreamEngine()
        toolExecutor = DeviceToolExecutor(this)
        liveClient = AaiyraLiveClient(
            audioEngine = audioEngine,
            toolExecutor = toolExecutor,
            onPhaseChange = { phase, err ->
                AaiyraStateBus.setPhase(phase, err)
                updateNotificationForPhase(phase)
            },
            onUserAmplitude = { amp ->
                AaiyraStateBus.setAmplitudes(user = amp)
            },
            onAssistantAmplitude = { amp ->
                AaiyraStateBus.setAmplitudes(assistant = amp)
            },
            onToolBadge = { badge ->
                AaiyraStateBus.setActiveTool(badge)
            },
            isMutedProvider = { AaiyraStateBus.state.value.isMuted },
        )

        ensureNotificationChannel()
        AaiyraStateBus.update {
            it.copy(
                selectedVoice = preferences.voicePersona,
                wakeSensitivity = preferences.wakeSensitivity,
                backgroundWakeEnabled = preferences.backgroundWakeEnabled,
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START_WAKE_GUARD

        if (!hasMicPermission()) {
            Log.w(TAG, "Microphone permission missing; cannot start voice foreground service.")
            AaiyraStateBus.update {
                it.copy(
                    isServiceRunning = false,
                    phase = AssistantPhase.IDLE,
                )
            }
            stopSelf()
            return START_NOT_STICKY
        }

        startAsForeground(buildNotification(isLive = action == ACTION_WAKE_NOW))
        AaiyraStateBus.update { it.copy(isServiceRunning = true) }

        when (action) {
            ACTION_START_WAKE_GUARD -> startWakeWordLoop()
            ACTION_WAKE_NOW -> startLiveSession(preRollPcm = null)
            ACTION_INTERRUPT -> {
                if (isLiveModeActive) {
                    liveClient.interruptPlayback()
                }
            }
            ACTION_SLEEP -> {
                if (preferences.backgroundWakeEnabled) {
                    startWakeWordLoop()
                } else {
                    stopAllAndSelf()
                }
            }
            ACTION_TOGGLE_MUTE -> {
                val next = !AaiyraStateBus.state.value.isMuted
                AaiyraStateBus.update { it.copy(isMuted = next) }
            }
            ACTION_STOP_ALL -> stopAllAndSelf()
        }

        return START_STICKY
    }

    private fun startWakeWordLoop() {
        isLiveModeActive = false
        releaseWakeLock()
        activeJob?.cancel()
        AaiyraStateBus.setPhase(AssistantPhase.WAKE_LISTENING)
        AaiyraStateBus.setAmplitudes(user = 0f, assistant = 0f, wakeProgress = 0f)
        updateNotificationForPhase(AssistantPhase.WAKE_LISTENING)

        activeJob = serviceScope.launch {
            val detector = WakeWordDetector(
                audioEngine = audioEngine,
                sensitivityProvider = { preferences.wakeSensitivity },
                onEnergyUpdate = { amp, progress ->
                    AaiyraStateBus.setAmplitudes(user = amp, wakeProgress = progress)
                },
                onWakeDetected = { preRoll ->
                    serviceScope.launch {
                        audioEngine.playWakeChime()
                        startLiveSession(preRollPcm = preRoll)
                    }
                },
            )
            detector.listenLoop()
        }
    }

    private fun startLiveSession(preRollPcm: ByteArray?) {
        isLiveModeActive = true
        acquireWakeLock()
        activeJob?.cancel()
        AaiyraStateBus.update { it.copy(isMuted = false, wakeEnergyProgress = 0f) }

        activeJob = serviceScope.launch {
            val persona = preferences.voicePersona
            liveClient.runLiveSession(persona = persona, preRollPcm = preRollPcm)

            // After session ends, return to wake-word standby if enabled & not in error state
            val phase = AaiyraStateBus.state.value.phase
            if (phase != AssistantPhase.ERROR && preferences.backgroundWakeEnabled) {
                delay(250L)
                startWakeWordLoop()
            } else if (phase != AssistantPhase.ERROR) {
                releaseWakeLock()
                isLiveModeActive = false
                AaiyraStateBus.setPhase(AssistantPhase.IDLE)
                updateNotificationForPhase(AssistantPhase.IDLE)
            } else {
                releaseWakeLock()
                isLiveModeActive = false
            }
        }
    }

    private fun stopAllAndSelf() {
        isLiveModeActive = false
        activeJob?.cancel()
        activeJob = null
        releaseWakeLock()
        serviceScope.launch {
            liveClient.closeSession()
        }
        AaiyraStateBus.update {
            it.copy(
                phase = AssistantPhase.IDLE,
                isServiceRunning = false,
                isMuted = false,
                userAmplitude = 0f,
                assistantAmplitude = 0f,
                wakeEnergyProgress = 0f,
                activeTool = null,
                errorDetail = null,
            )
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startAsForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotificationForPhase(phase: AssistantPhase) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val isLive = phase == AssistantPhase.CONNECTING ||
            phase == AssistantPhase.LISTENING ||
            phase == AssistantPhase.SPEAKING ||
            phase == AssistantPhase.INTERRUPTED ||
            phase == AssistantPhase.THINKING ||
            phase == AssistantPhase.EXECUTING
        manager.notify(NOTIFICATION_ID, buildNotification(isLive = isLive))
    }

    private fun buildNotification(isLive: Boolean): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val actionIntent = Intent(this, AaiyraVoiceService::class.java).apply {
            action = if (isLive) ACTION_SLEEP else ACTION_WAKE_NOW
        }
        val actionPending = PendingIntent.getService(
            this,
            1,
            actionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, AaiyraVoiceService::class.java).apply {
            action = ACTION_STOP_ALL
        }
        val stopPending = PendingIntent.getService(
            this,
            2,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = getString(if (isLive) R.string.notif_title_live else R.string.notif_title_listening)
        val text = getString(if (isLive) R.string.notif_text_live else R.string.notif_text_listening)
        val actionLabel = getString(if (isLive) R.string.notif_action_stop else R.string.notif_action_wake)

        return NotificationCompat.Builder(this, getString(R.string.notif_channel_id))
            .setSmallIcon(R.drawable.ic_aaiyra_notif)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPending)
            .addAction(0, actionLabel, actionPending)
            .addAction(0, getString(R.string.action_sleep), stopPending)
            .build()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                getString(R.string.notif_channel_id),
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java) ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Aaiyra::VoiceSessionWakeLock")
            .apply {
                setReferenceCounted(false)
                acquire(15 * 60 * 1000L)
            }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        }
    }

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    override fun onDestroy() {
        activeJob?.cancel()
        releaseWakeLock()
        audioEngine.releaseOutput()
        serviceScope.cancel()
        AaiyraStateBus.update {
            it.copy(
                isServiceRunning = false,
                phase = AssistantPhase.IDLE,
                userAmplitude = 0f,
                assistantAmplitude = 0f,
            )
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START_WAKE_GUARD = "com.example.action.START_WAKE_GUARD"
        const val ACTION_WAKE_NOW = "com.example.action.WAKE_NOW"
        const val ACTION_INTERRUPT = "com.example.action.INTERRUPT"
        const val ACTION_SLEEP = "com.example.action.SLEEP"
        const val ACTION_TOGGLE_MUTE = "com.example.action.TOGGLE_MUTE"
        const val ACTION_STOP_ALL = "com.example.action.STOP_ALL"

        fun dispatch(context: Context, action: String) {
            val intent = Intent(context, AaiyraVoiceService::class.java).apply {
                this.action = action
            }
            if (action == ACTION_STOP_ALL) {
                context.startService(intent)
                return
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
