package com.shyam.autotypex1.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.shyam.autotypex1.AutoTypeApplication
import com.shyam.autotypex1.MainActivity
import com.shyam.autotypex1.R
import com.shyam.autotypex1.bluetooth.ConnectionState
import com.shyam.autotypex1.core.typing.ElapsedTimeFormatter
import com.shyam.autotypex1.core.typing.HumanTypingEngine
import com.shyam.autotypex1.core.typing.KeyboardSink
import com.shyam.autotypex1.core.typing.TypingState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Foreground service keeping the Bluetooth HID connection and human typing session alive.
 */
class HidConnectionService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sessionMutex = Mutex()
    private var observerJob: Job? = null
    private var typingJob: Job? = null
    private var progressThrottleJob: Job? = null
    private var wakeLockRenewJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private lateinit var typingEngine: HumanTypingEngine
    private var activeScriptText: String? = null
    private var sessionDeviceAddress: String? = null
    private var lastNotificationPostMs: Long = 0L
    private var lastNotifiedKey: NotificationStateKey? = null

    private data class NotificationStateKey(
        val connStateClass: Class<out ConnectionState>,
        val typingStateClass: Class<out TypingState>
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Service onCreate")
        ensureNotificationChannel()

        val appContainer = (application as AutoTypeApplication).appContainer
        val sink = object : KeyboardSink {
            override suspend fun send(report: ByteArray): Boolean {
                return appContainer.hidConnectionManager.sendHidReport(report)
            }

            override fun isCapsLockOn(): Boolean {
                return appContainer.hidConnectionManager.isCapsLockOn()
            }

            override suspend fun requestDisconnect() {
                appContainer.hidConnectionManager.disconnect()
            }
        }
        typingEngine = HumanTypingEngine(sink = sink)

        val powerManager = getSystemService(PowerManager::class.java)
        wakeLock = powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)?.apply {
            setReferenceCounted(false)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "Service onStartCommand action=${intent?.action} flags=$flags startId=$startId")
        val appContainer = (application as AutoTypeApplication).appContainer

        when (intent?.action) {
            ACTION_DISCONNECT -> {
                scope.launch {
                    sessionMutex.withLock {
                        typingJob?.cancelAndJoin()
                        sessionDeviceAddress = null
                    }
                    appContainer.hidConnectionManager.disconnect()
                }
            }
            ACTION_START_TYPING -> {
                val text = intent.getStringExtra(EXTRA_SCRIPT_TEXT)
                scope.launch {
                    sessionMutex.withLock {
                        val conn = appContainer.hidConnectionManager.connectionState.value
                        if (text != null && conn is ConnectionState.Connected && typingJob?.isActive != true) {
                            activeScriptText = text
                            sessionDeviceAddress = conn.device.address
                            startTypingJob(text, appContainer)
                        }
                    }
                }
            }
            ACTION_PAUSE_TYPING -> typingEngine.pause(linkLost = false)
            ACTION_RESUME_TYPING -> {
                val conn = appContainer.hidConnectionManager.connectionState.value
                if (conn is ConnectionState.Connected && conn.device.address == sessionDeviceAddress) {
                    typingEngine.resume()
                }
            }
            ACTION_RESTART_TYPING -> {
                scope.launch {
                    sessionMutex.withLock {
                        val conn = appContainer.hidConnectionManager.connectionState.value
                        val text = activeScriptText
                        if (text != null && conn is ConnectionState.Connected) {
                            typingJob?.cancelAndJoin()
                            sessionDeviceAddress = conn.device.address
                            startTypingJob(text, appContainer)
                        }
                    }
                }
            }
            ACTION_STOP_TYPING -> {
                scope.launch {
                    sessionMutex.withLock {
                        typingJob?.cancelAndJoin()
                        sessionDeviceAddress = null
                    }
                }
            }
            ACTION_RESET_TYPING -> {
                scope.launch {
                    sessionMutex.withLock {
                        typingJob?.cancelAndJoin()
                        sessionDeviceAddress = null
                        activeScriptText = null
                    }
                }
            }
        }

        val initialState = appContainer.hidConnectionManager.connectionState.value
        val initialTyping = typingEngine.state.value
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(initialState, initialTyping),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            } else {
                0
            }
        )

        if (observerJob == null) {
            observerJob = scope.launch {
                combine(
                    appContainer.hidConnectionManager.connectionState,
                    typingEngine.state
                ) { connState, typeState ->
                    connState to typeState
                }.collect { (connState, typeState) ->
                    handleConnectionInterruption(connState, typeState)
                    val effectiveDeviceAddr = when (typeState) {
                        is TypingState.Starting,
                        is TypingState.Typing,
                        is TypingState.Paused,
                        is TypingState.Interrupted -> sessionDeviceAddress
                        TypingState.Idle,
                        is TypingState.Completed,
                        is TypingState.Stopped -> null
                    }
                    appContainer.typingSessionStateHolder.update(typeState, effectiveDeviceAddr)
                    updateWakeLock(typeState)

                    val controller = appContainer.hidServiceController
                    if (shouldStop(connState, typeState, controller.isAppInForeground, controller.isAddDeviceOpen)) {
                        progressThrottleJob?.cancel()
                        releaseWakeLock()
                        stopForegroundAndSelf()
                    } else {
                        scheduleOrPostNotification(connState, typeState)
                    }
                }
            }
        }

        return START_NOT_STICKY
    }

    private fun startTypingJob(text: String, appContainer: com.shyam.autotypex1.di.AppContainer) {
        typingJob = scope.launch {
            typingEngine.type(
                text = text,
                settings = { appContainer.typingSettingsRepository.settings.value },
                startDelayMs = HumanTypingEngine.START_DELAY_MS
            )
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val appContainer = (application as AutoTypeApplication).appContainer
        val connState = appContainer.hidConnectionManager.connectionState.value
        val typeState = typingEngine.state.value
        Log.d(TAG, "Service onTaskRemoved conn=$connState typing=$typeState")

        if (typingJob?.isActive == true) {
            typingJob?.cancel()
        }
        sessionDeviceAddress = null
        releaseWakeLock()

        if (connState is ConnectionState.Connected) {
            super.onTaskRemoved(rootIntent)
            return
        }
        appContainer.hidServiceController.onTaskRemovedNotConnected()
        appContainer.hidConnectionManager.onTaskRemovedNotConnected()
        stopForegroundAndSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        Log.d(TAG, "Service onDestroy")
        progressThrottleJob?.cancel()
        typingJob?.cancel()
        releaseWakeLock()
        observerJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    private fun handleConnectionInterruption(connState: ConnectionState, typeState: TypingState) {
        val isActiveUnpaused = typeState is TypingState.Starting || typeState is TypingState.Typing
        if (isActiveUnpaused && connState !is ConnectionState.Connected) {
            typingEngine.pause(linkLost = true)
        }
    }

    private fun updateWakeLock(typeState: TypingState) {
        val shouldHold = typeState is TypingState.Starting || typeState is TypingState.Typing
        if (shouldHold) {
            acquireOrRenewWakeLock()
        } else {
            releaseWakeLock()
        }
    }

    private fun acquireOrRenewWakeLock() {
        val lock = wakeLock ?: return
        if (!lock.isHeld) {
            lock.acquire(WAKE_LOCK_TIMEOUT_MS)
        }
        if (wakeLockRenewJob == null) {
            wakeLockRenewJob = scope.launch {
                while (true) {
                    delay(WAKE_LOCK_RENEW_INTERVAL_MS)
                    if (lock.isHeld) {
                        lock.acquire(WAKE_LOCK_TIMEOUT_MS)
                    }
                }
            }
        }
    }

    private fun releaseWakeLock() {
        wakeLockRenewJob?.cancel()
        wakeLockRenewJob = null
        val lock = wakeLock ?: return
        if (lock.isHeld) {
            lock.release()
        }
    }

    private fun shouldStop(
        state: ConnectionState,
        typingState: TypingState,
        isAppInForeground: Boolean,
        isAddDeviceOpen: Boolean
    ): Boolean {
        if (isAppInForeground || isAddDeviceOpen) return false
        if (typingState is TypingState.Starting ||
            typingState is TypingState.Typing ||
            typingState is TypingState.Paused
        ) {
            return false
        }
        return when (state) {
            ConnectionState.Preparing,
            is ConnectionState.Pairing,
            is ConnectionState.Connecting,
            is ConnectionState.Connected,
            ConnectionState.Disconnecting -> false
            ConnectionState.BluetoothOff,
            ConnectionState.Ready,
            is ConnectionState.Failed -> true
        }
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
    }

    private fun scheduleOrPostNotification(connState: ConnectionState, typeState: TypingState) {
        val stateKey = NotificationStateKey(connState::class.java, typeState::class.java)
        val isProgressOnlyUpdate = stateKey == lastNotifiedKey && typeState is TypingState.Typing
        if (!isProgressOnlyUpdate) {
            progressThrottleJob?.cancel()
            progressThrottleJob = null
            postNotificationNow(connState, typeState, stateKey)
            return
        }

        val elapsed = System.currentTimeMillis() - lastNotificationPostMs
        if (elapsed >= PROGRESS_THROTTLE_MS) {
            progressThrottleJob?.cancel()
            progressThrottleJob = null
            postNotificationNow(connState, typeState, stateKey)
        } else if (progressThrottleJob == null) {
            val remaining = PROGRESS_THROTTLE_MS - elapsed
            progressThrottleJob = scope.launch {
                delay(remaining)
                progressThrottleJob = null
                val appContainer = (application as AutoTypeApplication).appContainer
                val latestConn = appContainer.hidConnectionManager.connectionState.value
                val latestTyping = typingEngine.state.value
                postNotificationNow(
                    latestConn,
                    latestTyping,
                    NotificationStateKey(latestConn::class.java, latestTyping::class.java)
                )
            }
        }
    }

    private fun postNotificationNow(
        connState: ConnectionState,
        typeState: TypingState,
        stateKey: NotificationStateKey
    ) {
        lastNotifiedKey = stateKey
        lastNotificationPostMs = System.currentTimeMillis()
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, buildNotification(connState, typeState))
    }

    private fun buildNotification(connState: ConnectionState, typingState: TypingState): Notification {
        val statusText = when (typingState) {
            is TypingState.Starting -> getString(R.string.typing_status_starting)
            is TypingState.Typing -> getString(
                R.string.typing_progress,
                typingState.committed,
                typingState.total,
                ElapsedTimeFormatter.format(typingState.elapsedMillis)
            )
            is TypingState.Paused -> {
                val label = if (typingState.linkLost) {
                    getString(R.string.typing_status_paused_link_lost)
                } else {
                    getString(R.string.typing_status_paused)
                }
                "$label • ${ElapsedTimeFormatter.format(typingState.elapsedMillis)}"
            }
            is TypingState.Interrupted -> typingState.reason
            else -> when (connState) {
                ConnectionState.BluetoothOff -> getString(R.string.status_bluetooth_off)
                ConnectionState.Preparing -> getString(R.string.status_preparing)
                ConnectionState.Ready -> getString(R.string.status_ready)
                is ConnectionState.Pairing -> getString(R.string.status_pairing, connState.device.name)
                is ConnectionState.Connecting -> getString(R.string.status_connecting, connState.device.name)
                is ConnectionState.Connected -> getString(R.string.status_connected, connState.device.name)
                ConnectionState.Disconnecting -> getString(R.string.status_disconnecting)
                is ConnectionState.Failed -> when {
                    connState.isHidUnsupported -> getString(R.string.hid_unsupported_notification)
                    connState.isHidInitializationFailure ->
                        getString(R.string.hid_initialization_failed_notification)
                    else -> connState.reason
                }
            }
        }

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_FROM_NOTIFICATION, true)
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_keyboard)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppPendingIntent)

        val connectedAddr = (connState as? ConnectionState.Connected)?.device?.address
        val isSameDeviceConnected = connectedAddr != null && connectedAddr == sessionDeviceAddress

        when (typingState) {
            is TypingState.Starting,
            is TypingState.Typing -> {
                builder.addAction(
                    R.drawable.ic_keyboard,
                    getString(R.string.action_pause),
                    serviceActionPendingIntent(ACTION_PAUSE_TYPING, REQ_PAUSE)
                )
                builder.addAction(
                    R.drawable.ic_keyboard,
                    getString(R.string.action_stop),
                    serviceActionPendingIntent(ACTION_STOP_TYPING, REQ_STOP)
                )
            }
            is TypingState.Paused,
            is TypingState.Interrupted -> {
                if (isSameDeviceConnected) {
                    builder.addAction(
                        R.drawable.ic_keyboard,
                        getString(R.string.action_resume),
                        serviceActionPendingIntent(ACTION_RESUME_TYPING, REQ_RESUME)
                    )
                }
                builder.addAction(
                    R.drawable.ic_keyboard,
                    getString(R.string.action_stop),
                    serviceActionPendingIntent(ACTION_STOP_TYPING, REQ_STOP)
                )
            }
            TypingState.Idle,
            is TypingState.Completed,
            is TypingState.Stopped -> {
                if (connectedAddr != null) {
                    builder.addAction(
                        R.drawable.ic_link_off,
                        getString(R.string.action_disconnect),
                        serviceActionPendingIntent(ACTION_DISCONNECT, REQ_DISCONNECT)
                    )
                }
            }
        }

        return builder.build()
    }

    private fun serviceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, HidConnectionService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_DISCONNECT = "com.shyam.autotypex1.action.DISCONNECT"
        const val ACTION_START_TYPING = "com.shyam.autotypex1.action.START_TYPING"
        const val ACTION_PAUSE_TYPING = "com.shyam.autotypex1.action.PAUSE_TYPING"
        const val ACTION_RESUME_TYPING = "com.shyam.autotypex1.action.RESUME_TYPING"
        const val ACTION_RESTART_TYPING = "com.shyam.autotypex1.action.RESTART_TYPING"
        const val ACTION_STOP_TYPING = "com.shyam.autotypex1.action.STOP_TYPING"
        const val ACTION_RESET_TYPING = "com.shyam.autotypex1.action.RESET_TYPING"
        const val EXTRA_SCRIPT_TEXT = "extra_script_text"
        const val EXTRA_FROM_NOTIFICATION = "extra_from_notification"

        private const val TAG = "AutoTypeHid"
        private const val CHANNEL_ID = "hid_connection_channel"
        private const val NOTIFICATION_ID = 1001
        private const val PROGRESS_THROTTLE_MS = 1_000L
        private const val WAKE_LOCK_TAG = "AutoTypeX1:TypingWakeLock"
        private const val WAKE_LOCK_TIMEOUT_MS = 10 * 60 * 1_000L
        private const val WAKE_LOCK_RENEW_INTERVAL_MS = 5 * 60 * 1_000L

        private const val REQ_OPEN_APP = 0
        private const val REQ_DISCONNECT = 1
        private const val REQ_PAUSE = 2
        private const val REQ_RESUME = 3
        private const val REQ_STOP = 4
    }
}
