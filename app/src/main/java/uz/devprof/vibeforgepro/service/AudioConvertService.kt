package uz.devprof.vibeforgepro.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import uz.devprof.vibeforgepro.R
import uz.devprof.vibeforgepro.bridge.NativeAudioBridge
import uz.devprof.vibeforgepro.model.AudioTrackItem
import uz.devprof.vibeforgepro.model.EffectConfig
import uz.devprof.vibeforgepro.model.TrackStatus
import uz.devprof.vibeforgepro.system.HardwareAudioPipeline
import uz.devprof.vibeforgepro.system.HardwareMonitor
import uz.devprof.vibeforgepro.system.SafStorageManager

class AudioConvertService : Service() {

    companion object {
        private const val CHANNEL_ID = "vibeforge_render_channel"
        private const val NOTIF_ID = 7001

        var pendingQueue: List<AudioTrackItem> = emptyList()
        var activeConfig: EffectConfig = EffectConfig()
        var fallbackOutputTree: Uri? = null

        private val _progressFlow = MutableStateFlow<Map<String, Pair<TrackStatus, Float>>>(emptyMap())
        val progressFlow = _progressFlow.asStateFlow()

        private val _isRunning = MutableStateFlow(false)
        val isRunning = _isRunning.asStateFlow()
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var safManager: SafStorageManager
    private lateinit var hwMonitor: HardwareMonitor
    private var lastNotifUpdateMs = 0L

    override fun onCreate() {
        super.onCreate()
        safManager = SafStorageManager(this)
        hwMonitor = HardwareMonitor(this)
        NativeAudioBridge.nativeInit()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (_isRunning.value) return START_NOT_STICKY

        val notif = buildNotification("64-Bit Smart Studio ishga tushmoqda...", 0, 100)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        _isRunning.value = true
        startAdaptiveBatchRender()
        return START_NOT_STICKY
    }

    private fun startAdaptiveBatchRender() {
        serviceScope.launch {
            val tracks = pendingQueue
            val cfg = activeConfig
            val total = tracks.size
            var completedCount = 0

            val initialMap = tracks.associate { it.id to (TrackStatus.PENDING to 0f) }.toMutableMap()
            _progressFlow.value = initialMap.toMap()

            val telemetry = hwMonitor.readAndSyncTelemetry()
            val semaphore = Semaphore(telemetry.activeThreads.coerceIn(1, 6))

            val jobs = tracks.map { track ->
                async {
                    semaphore.withPermit {
                        hwMonitor.readAndSyncTelemetry()

                        synchronized(initialMap) {
                            initialMap[track.id] = TrackStatus.PROCESSING to 0.2f
                            _progressFlow.value = initialMap.toMap()
                        }

                        val outFd = safManager.createOutputMp3Fd(track, fallbackOutputTree)

                        val success = if (outFd >= 0) {
                            HardwareAudioPipeline.processAudioFile(
                                context = this@AudioConvertService,
                                inputUri = track.uri,
                                outputFd = outFd,
                                config = cfg
                            )
                        } else {
                            false
                        }

                        synchronized(initialMap) {
                            completedCount++
                            initialMap[track.id] =
                                (if (success) TrackStatus.COMPLETED else TrackStatus.FAILED) to 1.0f
                            _progressFlow.value = initialMap.toMap()

                            updateNotification(
                                "Tayyor: $completedCount / $total qo'shiq (${cfg.bitrateKbps}kbps MP3)",
                                completedCount,
                                total
                            )
                        }
                    }
                }
            }

            jobs.awaitAll()
            _isRunning.value = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "VibeForge Pro Konvertatsiya",
            NotificationManager.IMPORTANCE_LOW
        )
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(text: String, progress: Int, max: Int): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("VibeForge Pro • Smart Auto-EQ")
            .setContentText(text)
            .setProgress(max, progress, false)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String, progress: Int, max: Int) {
        val now = System.currentTimeMillis()
        if (progress < max && now - lastNotifUpdateMs < 400L) return
        lastNotifUpdateMs = now

        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification(text, progress, max))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
