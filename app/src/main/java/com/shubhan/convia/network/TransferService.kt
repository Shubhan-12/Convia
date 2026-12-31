package com.shubhan.convia.network

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.shubhan.convia.MainActivity
import com.shubhan.convia.R
import com.shubhan.convia.core.FileRegistry
import com.shubhan.convia.core.SessionStore
import com.shubhan.convia.core.ThumbnailManager
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.autohead.AutoHeadResponse
import io.ktor.server.plugins.conditionalheaders.ConditionalHeaders
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.partialcontent.PartialContent
import io.ktor.server.request.receive
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "TransferService"

@kotlinx.serialization.Serializable
data class PinDto(val pin: String = "")

@kotlinx.serialization.Serializable
data class SessionInfoResponse(
    val requiresPin: Boolean,
    val sessionId: String,
    val remainingMs: Long,
    val expired: Boolean
)

@kotlinx.serialization.Serializable
data class VerifyPinResponse(
    val success: Boolean,
    val token: String
)

@kotlinx.serialization.Serializable
data class ErrorResponse(
    val error: String
)

@kotlinx.serialization.Serializable
data class TextItemDto(
    val id: String,
    val text: String,
    val timestamp: Long,
    val sender: String
)

@kotlinx.serialization.Serializable
data class SendTextRequestDto(
    val text: String = "",
    val sender: String = "browser"
)

class TransferService : Service() {
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val channelId = "transfer_service_channel"
    private val alertChannelId = "transfer_alert_channel"
    private val notificationId = 1001
    private val pausedNotificationId = 1002
    private val networkLostNotificationId = 1003

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var locksHeld = false

    @Volatile
    private var server: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null

    private val engineRequested = AtomicBoolean(false)
    private var watchdogJob: Job? = null
    private var expirationJob: Job? = null

    private val authorizedTokens = ConcurrentHashMap<String, Boolean>()
    private val failedAttempts = ConcurrentHashMap<String, MutableList<Long>>()

    private val thumbnailManager by lazy { ThumbnailManager.get(applicationContext) }

    private val indexHtmlBytes by lazy {
        assets.open("index.html").use { it.readBytes() }
    }

    companion object {
        const val ACTION_START = "ACTION_START_SERVER"
        const val ACTION_STOP = "ACTION_STOP_SERVER"
        const val ACTION_RESUME_SHARING = "com.shubhan.convia.ACTION_RESUME_SHARING"
        const val EXTRA_IP = "EXTRA_IP"
        const val EXTRA_PORT = "EXTRA_PORT"
        const val EXTRA_SESSION = "EXTRA_SESSION"

        @Volatile
        var currentSessionId: String? = null
            private set

        @Volatile
        var activePort: Int = 0
            private set

        @Volatile
        var boundIp: String? = null
            private set

        @Volatile
        var isEngineRunning: Boolean = false
            private set

        @Volatile
        var currentPin: String? = null
            private set

        @Volatile
        var sessionExpirationTimeMs: Long = 0L
            private set

        @Volatile
        var sessionDurationHours: Int = 6

        val sharedTextList = CopyOnWriteArrayList<TextItemDto>()

        fun setDuration(hours: Int) {
            sessionDurationHours = hours.coerceIn(1, 24)
        }

        fun addTextItem(text: String, sender: String = "android"): TextItemDto {
            val item = TextItemDto(
                id = newSessionIdStatic(),
                text = text,
                timestamp = System.currentTimeMillis(),
                sender = sender
            )
            sharedTextList.add(0, item)
            return item
        }

        fun clearTextItems() {
            sharedTextList.clear()
        }

        private fun newSessionIdStatic(): String {
            val bytes = ByteArray(32)
            SecureRandom().nextBytes(bytes)
            return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }

        fun start(context: Context, ip: String, port: Int = 0, sessionId: String? = null) {
            val intent = Intent(context, TransferService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_IP, ip)
                if (port > 0) putExtra(EXTRA_PORT, port)
                if (sessionId != null) putExtra(EXTRA_SESSION, sessionId)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, TransferService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopServerGracefully()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val ip = intent.getStringExtra(EXTRA_IP) ?: "0.0.0.0"
                val wantedPort = intent.getIntExtra(EXTRA_PORT, 0)
                val wantedSession = intent.getStringExtra(EXTRA_SESSION)

                val notification = createNotification()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
                } else {
                    startForeground(notificationId, notification)
                }

                acquireHardwareLocks()
                startServer(ip, wantedPort, wantedSession)
                return START_STICKY
            }
            else -> return START_NOT_STICKY
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopEngineNow(0, 500)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun isRateLimited(ip: String): Boolean {
        val now = System.currentTimeMillis()
        val attempts = failedAttempts.getOrPut(ip) { java.util.Collections.synchronizedList(mutableListOf()) }
        synchronized(attempts) {
            attempts.removeAll { now - it > 60_000 }
            return attempts.size >= 5
        }
    }

    private fun recordFailedAttempt(ip: String) {
        val now = System.currentTimeMillis()
        val attempts = failedAttempts.getOrPut(ip) { java.util.Collections.synchronizedList(mutableListOf()) }
        synchronized(attempts) {
            attempts.add(now)
        }
    }

    private fun isAuthorized(call: ApplicationCall): Boolean {
        val pin = currentPin ?: return true
        val tokenHeader = call.request.headers["X-Session-Token"]
        val tokenQuery = call.request.queryParameters["token"]
        val pinQuery = call.request.queryParameters["pin"]

        if (!tokenHeader.isNullOrEmpty() && authorizedTokens[tokenHeader] == true) return true
        if (!tokenQuery.isNullOrEmpty() && authorizedTokens[tokenQuery] == true) return true
        if (!pinQuery.isNullOrEmpty() && pinQuery == pin) return true

        return false
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                channelId,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_description)
                setShowBadge(false)
            }
        )

        manager.createNotificationChannel(
            NotificationChannel(
                alertChannelId,
                getString(R.string.notification_alert_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.notification_alert_channel_description)
                setShowBadge(false)
            }
        )
    }

    private fun createNotification(): android.app.Notification {
        val stopIntent = Intent(this, TransferService::class.java).apply { action = ACTION_STOP }
        val stopPendingIntent = PendingIntent.getService(
            this, 0, stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, channelId)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_content))
            .setSmallIcon(R.drawable.ic_convia_share)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppPendingIntent(1))
            .setOngoing(true)
            .addAction(
                R.drawable.ic_convia_share_off,
                getString(R.string.notification_action_stop),
                stopPendingIntent
            )
            .build()
    }

    private fun openAppPendingIntent(requestCode: Int, action: String? = null): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            if (action != null) this.action = action
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            this, requestCode, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun postAlert(id: Int, title: String, text: String, pendingIntent: PendingIntent) {
        val notification = NotificationCompat.Builder(this, alertChannelId)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setSmallIcon(R.drawable.ic_convia_share_off)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java)?.notify(id, notification)
    }

    private fun postPausedNotification() {
        postAlert(
            pausedNotificationId,
            getString(R.string.notification_paused_title),
            getString(R.string.notification_paused_text),
            openAppPendingIntent(2, ACTION_RESUME_SHARING)
        )
    }

    private fun postNetworkLostNotification() {
        postAlert(
            networkLostNotificationId,
            getString(R.string.notification_network_lost_title),
            getString(R.string.notification_network_lost_text),
            openAppPendingIntent(3)
        )
    }

    private fun newSessionId(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun startServer(hostIp: String, wantedPort: Int, wantedSession: String?) {
        if (isEngineRunning || !engineRequested.compareAndSet(false, true)) return

        serviceScope.launch {
            try {
                activePort = if (wantedPort > 0 && NetworkManager.isPortFree(wantedPort)) {
                    wantedPort
                } else {
                    NetworkManager.findAvailablePort()
                }

                val sessionId = wantedSession ?: newSessionId()
                currentSessionId = sessionId
                boundIp = hostIp

                currentPin = "%04d".format(SecureRandom().nextInt(9000) + 1000)
                val duration = SessionStore.getSessionDurationHours(applicationContext)
                sessionExpirationTimeMs = System.currentTimeMillis() + (duration * 3600 * 1000L)

                authorizedTokens.clear()
                failedAttempts.clear()
                sharedTextList.clear()
                Log.d(TAG, "Starting server for session $sessionId on $hostIp:$activePort with PIN $currentPin, expires in $duration hours")

                val engine = embeddedServer(CIO, port = activePort, host = hostIp) {
                    install(PartialContent)
                    install(AutoHeadResponse)
                    install(ConditionalHeaders)
                    install(ContentNegotiation) {
                        json(Json {
                            prettyPrint = true
                            isLenient = true
                            ignoreUnknownKeys = true
                        })
                    }

                    routing {
                        route("/share/$sessionId") {
                            get {
                                try {
                                    call.respondBytes(indexHtmlBytes, ContentType.Text.Html)
                                } catch (e: Exception) {
                                    Log.e(TAG, "Error serving portal page", e)
                                    call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Portal unavailable"))
                                }
                            }

                            get("/api/session-info") {
                                try {
                                    val remainingMs = (sessionExpirationTimeMs - System.currentTimeMillis()).coerceAtLeast(0)
                                    call.respond(SessionInfoResponse(
                                        requiresPin = (currentPin != null),
                                        sessionId = currentSessionId ?: "",
                                        remainingMs = remainingMs,
                                        expired = (remainingMs <= 0)
                                    ))
                                } catch (e: Exception) {
                                    Log.e(TAG, "Exception in GET /api/session-info", e)
                                    call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Server error"))
                                }
                            }

                            post("/api/verify-pin") {
                                try {
                                    val clientIp = call.request.local.remoteHost
                                    if (isRateLimited(clientIp)) {
                                        Log.w(TAG, "Rate limit exceeded for $clientIp")
                                        return@post call.respond(HttpStatusCode.TooManyRequests, ErrorResponse("Too many attempts. Please wait 1 minute."))
                                    }
                                    if (sessionExpirationTimeMs > 0 && System.currentTimeMillis() >= sessionExpirationTimeMs) {
                                        Log.w(TAG, "Verify PIN attempt on expired session from $clientIp")
                                        return@post call.respond(HttpStatusCode.Gone, ErrorResponse("Session expired"))
                                    }

                                    val submittedPin = call.request.queryParameters["pin"]
                                        ?: runCatching { call.receive<PinDto>().pin }.getOrNull()
                                        ?: runCatching {
                                            val bodyText = call.receiveText()
                                            val jsonEl = Json.parseToJsonElement(bodyText)
                                            if (jsonEl is JsonObject) {
                                                (jsonEl["pin"] as? JsonPrimitive)?.content
                                            } else bodyText.trim()
                                        }.getOrNull()

                                    Log.d(TAG, "PIN verification request from $clientIp. Submitted: '$submittedPin', Active PIN: '$currentPin'")

                                    if (!submittedPin.isNullOrBlank() && submittedPin == currentPin) {
                                        val token = newSessionId()
                                        authorizedTokens[token] = true
                                        Log.d(TAG, "PIN verification SUCCESS for $clientIp, issued token: $token")
                                        call.respond(HttpStatusCode.OK, VerifyPinResponse(success = true, token = token))
                                    } else {
                                        recordFailedAttempt(clientIp)
                                        Log.w(TAG, "PIN verification FAILED for $clientIp (submitted: '$submittedPin')")
                                        call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Incorrect PIN. Please check the code on your phone screen."))
                                    }
                                } catch (e: Exception) {
                                    Log.e(TAG, "Exception during PIN verification", e)
                                    call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Internal server error during verification: ${e.message}"))
                                }
                            }

                            get("/api/files") {
                                try {
                                    if (sessionExpirationTimeMs > 0 && System.currentTimeMillis() >= sessionExpirationTimeMs) {
                                        return@get call.respond(HttpStatusCode.Gone, ErrorResponse("Session expired"))
                                    }
                                    if (!isAuthorized(call)) {
                                        return@get call.respond(HttpStatusCode.Unauthorized, ErrorResponse("PIN verification required"))
                                    }
                                    call.respond(FileRegistry.getAllMetadata())
                                } catch (e: Exception) {
                                    Log.e(TAG, "Exception in GET /api/files", e)
                                    call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Server error"))
                                }
                            }

                            get("/api/text") {
                                try {
                                    if (sessionExpirationTimeMs > 0 && System.currentTimeMillis() >= sessionExpirationTimeMs) {
                                        return@get call.respond(HttpStatusCode.Gone, ErrorResponse("Session expired"))
                                    }
                                    if (!isAuthorized(call)) {
                                        return@get call.respond(HttpStatusCode.Unauthorized, ErrorResponse("PIN verification required"))
                                    }
                                    call.respond(sharedTextList.toList())
                                } catch (e: Exception) {
                                    Log.e(TAG, "Exception in GET /api/text", e)
                                    call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Server error"))
                                }
                            }

                            post("/api/text") {
                                try {
                                    if (sessionExpirationTimeMs > 0 && System.currentTimeMillis() >= sessionExpirationTimeMs) {
                                        return@post call.respond(HttpStatusCode.Gone, ErrorResponse("Session expired"))
                                    }
                                    if (!isAuthorized(call)) {
                                        return@post call.respond(HttpStatusCode.Unauthorized, ErrorResponse("PIN verification required"))
                                    }
                                    val req = runCatching { call.receive<SendTextRequestDto>() }.getOrNull()
                                        ?: runCatching {
                                            val text = call.receiveText()
                                            SendTextRequestDto(text = text, sender = "browser")
                                        }.getOrNull()

                                    if (req != null && req.text.isNotBlank()) {
                                        val item = addTextItem(req.text, req.sender)
                                        call.respond(HttpStatusCode.OK, item)
                                    } else {
                                        call.respond(HttpStatusCode.BadRequest, ErrorResponse("Text content cannot be empty"))
                                    }
                                } catch (e: Exception) {
                                    Log.e(TAG, "Exception in POST /api/text", e)
                                    call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Server error"))
                                }
                            }

                            delete("/api/text") {
                                try {
                                    if (sessionExpirationTimeMs > 0 && System.currentTimeMillis() >= sessionExpirationTimeMs) {
                                        return@delete call.respond(HttpStatusCode.Gone, ErrorResponse("Session expired"))
                                    }
                                    if (!isAuthorized(call)) {
                                        return@delete call.respond(HttpStatusCode.Unauthorized, ErrorResponse("PIN verification required"))
                                    }
                                    clearTextItems()
                                    call.respond(HttpStatusCode.OK, ErrorResponse("Cleared"))
                                } catch (e: Exception) {
                                    Log.e(TAG, "Exception in DELETE /api/text", e)
                                    call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Server error"))
                                }
                            }

                            get("/preview/{fileId}") {
                                try {
                                    if (sessionExpirationTimeMs > 0 && System.currentTimeMillis() >= sessionExpirationTimeMs) {
                                        return@get call.respond(HttpStatusCode.Gone)
                                    }
                                    if (!isAuthorized(call)) {
                                        return@get call.respond(HttpStatusCode.Unauthorized)
                                    }
                                    val id = call.parameters["fileId"] ?: return@get call.respond(HttpStatusCode.BadRequest)
                                    val metadata = FileRegistry.getMetadata(id) ?: return@get call.respond(HttpStatusCode.NotFound)
                                    val uri = FileRegistry.getUri(id) ?: return@get call.respond(HttpStatusCode.NotFound)

                                    val thumbBytes = thumbnailManager.getThumbnail(metadata.name, uri, metadata.size, metadata.lastModified)

                                    if (thumbBytes != null) {
                                        call.response.header(HttpHeaders.CacheControl, "public, max-age=86400")
                                        return@get call.respondBytes(thumbBytes, ContentType.Image.JPEG)
                                    }
                                    call.respond(HttpStatusCode.NoContent)
                                } catch (e: Exception) {
                                    Log.e(TAG, "Exception in GET /preview", e)
                                    call.respond(HttpStatusCode.InternalServerError)
                                }
                            }

                            get("/file/{fileId}") {
                                try {
                                    if (sessionExpirationTimeMs > 0 && System.currentTimeMillis() >= sessionExpirationTimeMs) {
                                        return@get call.respond(HttpStatusCode.Gone)
                                    }
                                    if (!isAuthorized(call)) {
                                        return@get call.respond(HttpStatusCode.Unauthorized)
                                    }
                                    val id = call.parameters["fileId"] ?: return@get call.respond(HttpStatusCode.BadRequest)
                                    val metadata = FileRegistry.getMetadata(id)
                                    val uri = FileRegistry.getUri(id)

                                    if (metadata == null || uri == null) {
                                        return@get call.respond(HttpStatusCode.NotFound)
                                    }

                                    val type = runCatching { ContentType.parse(metadata.mimeType) }
                                        .getOrDefault(ContentType.Application.OctetStream)

                                    val asAttachment = call.request.queryParameters["download"] == "1"
                                    call.response.header(HttpHeaders.ContentDisposition, contentDisposition(metadata.name, asAttachment))

                                    call.respond(UriFileContent(applicationContext, uri, type, metadata.size))
                                } catch (e: Exception) {
                                    Log.e(TAG, "Exception in GET /file", e)
                                    call.respond(HttpStatusCode.InternalServerError)
                                }
                            }
                        }
                    }
                }

                server = engine
                engine.start(wait = false)
                isEngineRunning = true

                SessionStore.clear(applicationContext)
                startNetworkWatchdog(hostIp)
                startExpirationWatchdog()

            } catch (e: Exception) {
                Log.e(TAG, "Error starting server", e)
                runCatching { server?.stop(0, 500) }
                server = null
                isEngineRunning = false
                activePort = 0
                currentSessionId = null
                boundIp = null
                currentPin = null
                sessionExpirationTimeMs = 0L
                engineRequested.set(false)
                releaseHardwareLocks()
                stopSelf()
            }
        }
    }

    private fun startNetworkWatchdog(hostIp: String) {
        watchdogJob?.cancel()
        if (hostIp == "0.0.0.0") return
        watchdogJob = serviceScope.launch {
            var misses = 0
            while (isActive) {
                delay(3000)
                val result = NetworkManager.refreshNetworkData()
                val ips = listOfNotNull(result.hotspotIp, result.wifiIp, result.unknownIp)
                misses = if (hostIp in ips) 0 else misses + 1
                if (misses >= 2) {
                    postNetworkLostNotification()
                    stopServerGracefully()
                    break
                }
            }
        }
    }

    private fun startExpirationWatchdog() {
        expirationJob?.cancel()
        expirationJob = serviceScope.launch {
            while (isActive) {
                delay(5000)
                if (sessionExpirationTimeMs > 0 && System.currentTimeMillis() >= sessionExpirationTimeMs) {
                    postPausedNotification()
                    stopServerGracefully()
                    break
                }
            }
        }
    }

    private fun stopEngineNow(graceMs: Long, timeoutMs: Long) {
        watchdogJob?.cancel()
        watchdogJob = null
        expirationJob?.cancel()
        expirationJob = null

        val s = server
        server = null
        runCatching { s?.stop(graceMs, timeoutMs) }
        activePort = 0
        currentSessionId = null
        boundIp = null
        currentPin = null
        sessionExpirationTimeMs = 0L
        authorizedTokens.clear()
        failedAttempts.clear()
        sharedTextList.clear()

        isEngineRunning = false
        engineRequested.set(false)
        releaseHardwareLocks()
    }

    private fun stopServerGracefully() {
        SessionStore.clear(this)
        getSystemService(NotificationManager::class.java)?.cancel(pausedNotificationId)

        serviceScope.launch {
            stopEngineNow(1000, 2000)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun acquireHardwareLocks() {
        if (locksHeld) return
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "convia:WakeLock")?.apply {
            setReferenceCounted(false)
            runCatching { acquire(10 * 3600 * 1000L) }
        }

        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        wifiLock = wm?.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "convia:WifiLock")?.apply {
            setReferenceCounted(false)
            runCatching { acquire() }
        }
        locksHeld = true
    }

    private fun releaseHardwareLocks() {
        if (!locksHeld) return
        runCatching { wakeLock?.let { if (it.isHeld) it.release() } }
        runCatching { wifiLock?.let { if (it.isHeld) it.release() } }
        wakeLock = null
        wifiLock = null
        locksHeld = false
    }

    private fun contentDisposition(filename: String, asAttachment: Boolean): String {
        val mode = if (asAttachment) "attachment" else "inline"
        val ascii = filename.replace("[^\\x20-\\x7E]".toRegex(), "_").replace("\"", "\\\"")
        val encoded = java.net.URLEncoder.encode(filename, "UTF-8").replace("+", "%20")
        return "$mode; filename=\"$ascii\"; filename*=UTF-8''$encoded"
    }
}
