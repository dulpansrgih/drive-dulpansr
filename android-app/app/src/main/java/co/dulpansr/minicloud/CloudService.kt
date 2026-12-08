package co.dulpansr.minicloud

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

object ServiceStatus {
    @Volatile
    var status: String = "Server berhenti"
        private set
    @Volatile
    var startedAtMillis: Long = 0L
        private set
    @Volatile
    var latestLog: String = "Belum ada aktivitas"
        private set
    @Volatile
    var tunnelStatus: String = "Tunnel belum dijalankan"
        private set
    private val logHistory = mutableListOf<String>()

    @Synchronized
    fun update(value: String) {
        status = value
        if (value == "Server aktif" && startedAtMillis == 0L) {
            startedAtMillis = System.currentTimeMillis()
        } else if (value == "Server berhenti" || value.startsWith("Gagal memulai server:")) {
            startedAtMillis = 0L
        }
        appendLog(value)
    }

    @Synchronized
    fun log(value: String) {
        latestLog = value
        val time = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))
        appendLog("[$time] $value")
        Log.i("PersonalMiniCloud", value)
    }

    fun updateTunnel(value: String) {
        tunnelStatus = value
        log(value)
    }

    @Synchronized
    fun recentLogs(): String = logHistory.takeLast(30).joinToString("\n")

    @Synchronized
    fun clearLogs() {
        logHistory.clear()
        latestLog = "Log dibersihkan"
    }

    private fun appendLog(value: String) {
        latestLog = value
        logHistory.add(value)
        if (logHistory.size > 60) logHistory.removeAt(0)
    }
}

class CloudService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var server: io.ktor.server.engine.EmbeddedServer<*, *>? = null
    private var ftpServer: FtpServer? = null
    private var tunnelProcess: Process? = null
    private var tunnelJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            AppConfig.setServerEnabled(this, false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelfResult(startId)
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_START) {
            AppConfig.setServerEnabled(this, true)
        }
        if (!AppConfig.serverEnabled(this)) {
            stopSelfResult(startId)
            return START_NOT_STICKY
        }
        try {
            if (server == null) ServiceStatus.update("Server sedang dimulai")
            startForeground(NOTIFICATION_ID, createNotification())
            acquireWakeLock()
            acquireWifiLock()
            if (server == null) {
                server = embeddedServer(CIO, host = "0.0.0.0", port = 8080) {
                    install(CallLogging)
                    val application = this
                    CloudServer(this@CloudService).installCloudRoutes(application)
                }.start(wait = false)
                runCatching {
                    FtpServer(this@CloudService).also {
                        it.start()
                        ftpServer = it
                    }
                    val ip = FtpServer.localIpAddress() ?: "IP-HP-LOKAL"
                    ServiceStatus.log("FTP aktif di $ip:${FtpServer.DEFAULT_PORT}")
                }.onFailure { error ->
                    Log.w(TAG, "FTP server startup failed.", error)
                    ServiceStatus.log("FTP gagal dimulai: ${error.message ?: "kesalahan"}")
                }
                ServiceStatus.update("Server aktif")
                startForeground(NOTIFICATION_ID, createNotification())
                startTunnelIfConfigured()
            } else if (intent?.action == ACTION_RESTART_TUNNEL) {
                tunnelJob?.cancel()
                tunnelJob = null
                tunnelProcess?.destroy()
                tunnelProcess = null
                startTunnelIfConfigured()
            }
        } catch (error: Exception) {
            Log.e(TAG, "Server startup failed.", error)
            ServiceStatus.update("Gagal memulai server: ${error.message ?: "kesalahan tidak diketahui"}")
            AppConfig.setServerEnabled(this, false)
            stopSelf()
        }
        return START_STICKY
    }

    private fun startTunnelIfConfigured() {
        if (tunnelJob?.isActive == true) return
        tunnelJob = scope.launch {
            var retryDelayMs = TUNNEL_INITIAL_RETRY_MS
            while (isActive && AppConfig.serverEnabled(this@CloudService)) {
                var process: Process? = null
                var processStartedAt = 0L
                try {
                    ServiceStatus.updateTunnel("Mengambil token Cloudflare dari Vault.")
                    val token = EnvVault.shared(this@CloudService).tunnelToken()
                    if (token.isBlank()) {
                        ServiceStatus.updateTunnel("CLOUDFLARE_TUNNEL_TOKEN belum tersedia.")
                        return@launch
                    }
                    val binary = File(applicationInfo.nativeLibraryDir, "libcloudflared.so")
                    check(binary.isFile) {
                        "Executable Cloudflare Tunnel Android ARM64 tidak tersedia di APK."
                    }
                    check(binary.canExecute()) {
                        "Executable Cloudflare Tunnel tidak memiliki izin untuk dijalankan."
                    }
                    val processBuilder = ProcessBuilder(
                        binary.absolutePath,
                        "tunnel",
                        "--no-autoupdate",
                        "run",
                        "--token",
                        token,
                    ).redirectErrorStream(true)
                    processBuilder.environment()["GODEBUG"] = "netdns=cgo"
                    val startedProcess = processBuilder.start()
                    process = startedProcess
                    processStartedAt = System.currentTimeMillis()
                    tunnelProcess = startedProcess
                    ServiceStatus.updateTunnel("Konektor berjalan; menunggu koneksi Cloudflare.")
                    startedProcess.inputStream.bufferedReader().useLines { lines ->
                        lines.forEach { line ->
                            if (tunnelProcess !== startedProcess) return@forEach
                            val safeLine = line.replace(token, "[redacted]").take(240)
                            ServiceStatus.log(safeLine)
                            if (safeLine.contains("registered tunnel connection", ignoreCase = true)) {
                                ServiceStatus.updateTunnel("Tunnel terhubung ke Cloudflare.")
                            }
                        }
                    }
                    val exitCode = startedProcess.waitFor()
                    if (tunnelProcess === startedProcess) {
                        tunnelProcess = null
                        ServiceStatus.updateTunnel("Tunnel keluar dengan kode $exitCode.")
                    }
                } catch (error: Exception) {
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    Log.e(TAG, "Cloudflare Tunnel startup failed.", error)
                    if (process == null || tunnelProcess === process) {
                        ServiceStatus.updateTunnel(
                            "Tunnel gagal: ${error.message ?: "binary Android arm64 tidak tersedia"}",
                        )
                    }
                } finally {
                    if (tunnelProcess === process) tunnelProcess = null
                    process?.destroy()
                }

                if (isActive && AppConfig.serverEnabled(this@CloudService)) {
                    if (processStartedAt > 0L &&
                        System.currentTimeMillis() - processStartedAt >= TUNNEL_STABLE_PERIOD_MS
                    ) {
                        retryDelayMs = TUNNEL_INITIAL_RETRY_MS
                    }
                    ServiceStatus.updateTunnel(
                        "Tunnel akan dicoba ulang dalam ${retryDelayMs / 1_000} detik.",
                    )
                    delay(retryDelayMs)
                    retryDelayMs = (retryDelayMs * 2).coerceAtMost(TUNNEL_MAX_RETRY_MS)
                }
            }
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val manager = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$TAG:server").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun acquireWifiLock() {
        if (wifiLock?.isHeld == true) return
        val manager = applicationContext.getSystemService(WIFI_SERVICE) as? WifiManager ?: return
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            WifiManager.WIFI_MODE_FULL_LOW_LATENCY
        } else {
            @Suppress("DEPRECATION")
            WifiManager.WIFI_MODE_FULL_HIGH_PERF
        }
        wifiLock = manager.createWifiLock(mode, "$TAG:wifi").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun createNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Dulpansr Drive", NotificationManager.IMPORTANCE_LOW),
            )
        }
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Dulpansr Drive")
                .setContentText(notificationStatus())
                .setSmallIcon(R.drawable.ic_notification)
                .setContentIntent(openApp)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("Dulpansr Drive")
                .setContentText(notificationStatus())
                .setSmallIcon(R.drawable.ic_notification)
                .setContentIntent(openApp)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .build()
        }
    }

    private fun notificationStatus(): String =
        if (ServiceStatus.status == "Server aktif") {
            "Server aktif - berjalan di latar belakang"
        } else {
            ServiceStatus.status
        }

    override fun onDestroy() {
        runCatching { tunnelProcess?.destroy() }
        tunnelProcess = null
        runCatching { ftpServer?.stop() }
        ftpServer = null
        runCatching { server?.stop(500, 1_000) }
        server = null
        if (wakeLock?.isHeld == true) wakeLock?.release()
        wakeLock = null
        if (wifiLock?.isHeld == true) wifiLock?.release()
        wifiLock = null
        ServiceStatus.updateTunnel("Tunnel berhenti.")
        scope.cancel()
        if (!ServiceStatus.status.startsWith("Gagal memulai server:")) {
            ServiceStatus.update("Server berhenti")
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "co.dulpansr.minicloud.START"
        const val ACTION_STOP = "co.dulpansr.minicloud.STOP"
        const val ACTION_RESTART_TUNNEL = "co.dulpansr.minicloud.RESTART_TUNNEL"
        private const val TAG = "PersonalMiniCloud"
        const val CHANNEL_ID = "mini_cloud_server"
        private const val NOTIFICATION_ID = 4118
        private const val TUNNEL_INITIAL_RETRY_MS = 5_000L
        private const val TUNNEL_MAX_RETRY_MS = 60_000L
        private const val TUNNEL_STABLE_PERIOD_MS = 120_000L
    }
}
