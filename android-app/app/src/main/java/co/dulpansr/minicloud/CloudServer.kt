package co.dulpansr.minicloud

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.Log
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.request.receiveChannel
import io.ktor.server.request.receiveParameters
import io.ktor.server.request.receive
import io.ktor.server.request.receiveStream
import io.ktor.server.request.uri
import io.ktor.utils.io.readAvailable
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondOutputStream
import io.ktor.server.response.respondRedirect
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.delete
import io.ktor.server.routing.method
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.RoutingContext
import io.ktor.server.routing.routing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.URI
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CloudServer(private val context: Context) {
    private val vault = EnvVault.shared(context)
    private val storage = CloudStorage(context)
    private val guestAccess = GuestAccessStore(context)
    private val sessionPreferences =
        context.getSharedPreferences(SESSION_PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val uploadCache = File(context.cacheDir, "dulpansr-drive/uploads")
    private val uploads = ConcurrentHashMap<String, UploadState>()
    private val lanTransferSessions = ConcurrentHashMap<String, LanTransferSession>()
    private val shareLinks = ConcurrentHashMap<String, ShareLink>()
    private val guestSessions = ConcurrentHashMap<String, GuestSession>()
    private val thumbSemaphore = Semaphore(3)

    init {
        check(uploadCache.isDirectory || uploadCache.mkdirs()) {
            "Folder cache upload tidak dapat dibuat."
        }
        uploadCache.listFiles { file -> file.name.startsWith("upload-") && file.name.endsWith(".part") }
            ?.forEach(File::delete)
        restoreSessions()
    }

    fun installCloudRoutes(application: Application) {
        application.routing {
            route("/dav") {
                registerDav(HttpMethod.Options) { "" }
                registerDav(HttpMethod("PROPFIND")) { "" }
                registerDav(HttpMethod("PROPPATCH")) { "" }
                registerDav(HttpMethod.Get) { "" }
                registerDav(HttpMethod.Head) { "" }
                registerDav(HttpMethod.Put) { "" }
                registerDav(HttpMethod.Delete) { "" }
                registerDav(HttpMethod("MKCOL")) { "" }
                registerDav(HttpMethod("MOVE")) { "" }
                registerDav(HttpMethod("COPY")) { "" }
                registerDav(HttpMethod("LOCK")) { "" }
                registerDav(HttpMethod("UNLOCK")) { "" }
            }
            route("/dav/{path...}") {
                registerDav(HttpMethod.Options) { call.parameters.getAll("path")?.joinToString("/") ?: "" }
                registerDav(HttpMethod("PROPFIND")) {
                    call.parameters.getAll("path")?.joinToString("/") ?: ""
                }
                registerDav(HttpMethod("PROPPATCH")) {
                    call.parameters.getAll("path")?.joinToString("/") ?: ""
                }
                registerDav(HttpMethod.Get) { call.parameters.getAll("path")?.joinToString("/") ?: "" }
                registerDav(HttpMethod.Head) { call.parameters.getAll("path")?.joinToString("/") ?: "" }
                registerDav(HttpMethod.Put) { call.parameters.getAll("path")?.joinToString("/") ?: "" }
                registerDav(HttpMethod.Delete) { call.parameters.getAll("path")?.joinToString("/") ?: "" }
                registerDav(HttpMethod("MKCOL")) {
                    call.parameters.getAll("path")?.joinToString("/") ?: ""
                }
                registerDav(HttpMethod("MOVE")) {
                    call.parameters.getAll("path")?.joinToString("/") ?: ""
                }
                registerDav(HttpMethod("COPY")) {
                    call.parameters.getAll("path")?.joinToString("/") ?: ""
                }
                registerDav(HttpMethod("LOCK")) {
                    call.parameters.getAll("path")?.joinToString("/") ?: ""
                }
                registerDav(HttpMethod("UNLOCK")) {
                    call.parameters.getAll("path")?.joinToString("/") ?: ""
                }
            }

            post("/api/login") {
                withErrors {
                    val body = JSONObject(readTextLimited(call.receiveStream(), MAX_JSON_BYTES))
                    val password = body.optString("password")
                    val pin = body.optString("pin")
                    if (password.isBlank() || pin.isBlank()) {
                        call.respondJson(HttpStatusCode.BadRequest, error = "Password dan PIN wajib diisi.")
                    } else if (verify(call, password, pin)) {
                        ServiceStatus.log("[Web ${requestSource(call)}] Login berhasil")
                        setSessionCookie(call, createSession())
                        call.respondJson(HttpStatusCode.OK, JSONObject().put("ok", true))
                    }
                }
            }

            get("/api/session") {
                val session = sessionCookie(call)
                if (session != null && isSessionValid(session)) {
                    call.respondJson(HttpStatusCode.OK, JSONObject().put("ok", true))
                } else {
                    clearSessionCookie(call)
                    call.respondJson(HttpStatusCode.Unauthorized, error = "Sesi tidak aktif.")
                }
            }

            get("/api/guests") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    val guests = withContext(Dispatchers.IO) { guestAccess.list() }
                    val items = JSONArray()
                    guests.forEach { guest ->
                        items.put(
                            JSONObject()
                                .put("id", guest.id)
                                .put("name", guest.name)
                                .put("createdAt", guest.createdAt)
                                .put("shareCount", guest.shares.size),
                        )
                    }
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.respondJson(HttpStatusCode.OK, JSONObject().put("guests", items))
                }
            }

            post("/api/guests") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    val body = JSONObject(readTextLimited(call.receiveStream(), MAX_JSON_BYTES))
                    val created = withContext(Dispatchers.IO) {
                        guestAccess.create(body.optString("name"))
                    }
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.respondJson(
                        HttpStatusCode.Created,
                        JSONObject()
                            .put("id", created.guest.id)
                            .put("name", created.guest.name)
                            .put("pin", created.pin)
                            .put("createdAt", created.guest.createdAt)
                            .put("shareCount", 0),
                    )
                }
            }

            delete("/api/guests/{id}") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    val id = call.parameters["id"].orEmpty()
                    val removed = withContext(Dispatchers.IO) { guestAccess.remove(id) }
                    if (!removed) {
                        call.respondJson(HttpStatusCode.NotFound, error = "Tamu tidak ditemukan.")
                        return@withErrors
                    }
                    guestSessions.entries.removeIf { it.value.guestId == id }
                    call.respondJson(HttpStatusCode.OK, JSONObject().put("ok", true))
                }
            }

            get("/api/guest-access") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    val segments = storage.normalize(call.request.queryParameters["path"].orEmpty())
                    require(segments.isNotEmpty()) { "Pilih file atau folder terlebih dahulu." }
                    val path = segments.joinToString("/")
                    val entry = withContext(Dispatchers.IO) { storage.entry(path) }
                    val guests = withContext(Dispatchers.IO) { guestAccess.list() }
                    val items = JSONArray()
                    guests.forEach { guest ->
                        items.put(
                            JSONObject()
                                .put("id", guest.id)
                                .put("name", guest.name)
                                .put("shared", guest.shares.any { it.path == path }),
                        )
                    }
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.respondJson(
                        HttpStatusCode.OK,
                        JSONObject()
                            .put("path", path)
                            .put("name", entry.name)
                            .put("guests", items),
                    )
                }
            }

            post("/api/guest-access") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    val body = JSONObject(readTextLimited(call.receiveStream(), MAX_JSON_BYTES))
                    val segments = storage.normalize(body.optString("path"))
                    require(segments.isNotEmpty()) { "Pilih file atau folder terlebih dahulu." }
                    require(!(AppConfig.isAllVolumesSelected(context) && segments.size == 1)) {
                        "Pilih folder di dalam memori; seluruh memori tidak dapat dibagikan."
                    }
                    val path = segments.joinToString("/")
                    val entry = withContext(Dispatchers.IO) { storage.entry(path) }
                    val ids = body.optJSONArray("guestIds") ?: JSONArray()
                    val guestIds = buildSet {
                        for (index in 0 until ids.length()) add(ids.getString(index))
                    }
                    withContext(Dispatchers.IO) {
                        guestAccess.updateShare(path, entry.name, entry.directory, guestIds)
                    }
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.respondJson(HttpStatusCode.OK, JSONObject().put("ok", true))
                }
            }

            post("/api/guest/login") {
                withErrors {
                    if (!GuestAuthAttemptLimiter.canAttempt()) {
                        call.response.header(HttpHeaders.RetryAfter, "60")
                        call.respondJson(
                            HttpStatusCode.TooManyRequests,
                            error = "Terlalu banyak percobaan PIN tamu. Coba lagi satu menit kemudian.",
                        )
                        return@withErrors
                    }
                    val body = JSONObject(readTextLimited(call.receiveStream(), MAX_JSON_BYTES))
                    val guest = withContext(Dispatchers.IO) {
                        guestAccess.findByPin(body.optString("pin"))
                    }
                    if (guest == null) {
                        GuestAuthAttemptLimiter.recordFailure()
                        call.respondJson(HttpStatusCode.Unauthorized, error = "PIN tamu tidak valid.")
                        return@withErrors
                    }
                    GuestAuthAttemptLimiter.recordSuccess()
                    setGuestSessionCookie(call, createGuestSession(guest.id))
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.respondJson(HttpStatusCode.OK, JSONObject().put("ok", true))
                }
            }

            get("/api/guest/session") {
                withErrors {
                    val guest = findGuestSession(call)?.second
                    if (guest == null) {
                        guestUnauthorized(call)
                        return@withErrors
                    }
                    val shares = JSONArray()
                    guest.shares.forEach { share ->
                        shares.put(
                            JSONObject()
                                .put("id", share.id)
                                .put("name", share.name)
                                .put("directory", share.directory),
                        )
                    }
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.respondJson(
                        HttpStatusCode.OK,
                        JSONObject().put("name", guest.name).put("shares", shares),
                    )
                }
            }

            post("/api/guest/logout") {
                clearGuestSessionCookie(call)
                call.respondJson(HttpStatusCode.OK, JSONObject().put("ok", true))
            }

            get("/api/guest/files/{shareId}") {
                withErrors {
                    val guest = findGuestSession(call)?.second
                    if (guest == null) {
                        guestUnauthorized(call)
                        return@withErrors
                    }
                    val share = guest.shares.firstOrNull { it.id == call.parameters["shareId"] }
                    if (share == null || !share.directory) {
                        call.respondJson(HttpStatusCode.NotFound, error = "Folder tamu tidak ditemukan.")
                        return@withErrors
                    }
                    val relativePath = storage.normalize(
                        call.request.queryParameters["path"].orEmpty(),
                    ).joinToString("/")
                    val path = (storage.normalize(share.path) + storage.normalize(relativePath))
                        .joinToString("/")
                    val entry = withContext(Dispatchers.IO) { storage.entry(path) }
                    if (!entry.directory) {
                        call.respondJson(HttpStatusCode.NotFound, error = "Folder tamu tidak ditemukan.")
                        return@withErrors
                    }
                    val entries = withContext(Dispatchers.IO) { storage.list(path) }
                    val items = JSONArray()
                    entries.forEach { child ->
                        items.put(
                            JSONObject()
                                .put("name", child.name)
                                .put(
                                    "path",
                                    listOf(relativePath, child.name)
                                        .filter(String::isNotEmpty)
                                        .joinToString("/"),
                                )
                                .put("directory", child.directory)
                                .put("size", child.size),
                        )
                    }
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.response.header("Referrer-Policy", "no-referrer")
                    call.respondJson(
                        HttpStatusCode.OK,
                        JSONObject()
                            .put("name", entry.name)
                            .put("rootName", share.name)
                            .put("path", relativePath)
                            .put("items", items),
                    )
                }
            }

            get("/api/guest/file/{shareId}") {
                withErrors {
                    val guest = findGuestSession(call)?.second
                    if (guest == null) {
                        guestUnauthorized(call)
                        return@withErrors
                    }
                    val share = guest.shares.firstOrNull { it.id == call.parameters["shareId"] }
                    if (share == null) {
                        call.respond(HttpStatusCode.NotFound)
                        return@withErrors
                    }
                    val relativePath = storage.normalize(
                        call.request.queryParameters["path"].orEmpty(),
                    ).joinToString("/")
                    if ((!share.directory && relativePath.isNotEmpty()) ||
                        (share.directory && relativePath.isEmpty())
                    ) {
                        call.respond(HttpStatusCode.NotFound)
                        return@withErrors
                    }
                    val path = if (share.directory) {
                        (storage.normalize(share.path) + storage.normalize(relativePath))
                            .joinToString("/")
                    } else {
                        share.path
                    }
                    val entry = withContext(Dispatchers.IO) { storage.entry(path) }
                    if (entry.directory) {
                        call.respond(HttpStatusCode.NotFound)
                        return@withErrors
                    }
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.response.header("Referrer-Policy", "no-referrer")
                    call.response.header("X-Robots-Tag", "noindex, nofollow")
                    respondFile(path, forceDownload = true)
                }
            }

            post("/api/share") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    val body = JSONObject(readTextLimited(call.receiveStream(), MAX_JSON_BYTES))
                    val segments = storage.normalize(body.optString("path"))
                    require(segments.isNotEmpty()) { "Pilih file atau folder yang akan dibagikan." }
                    require(!(AppConfig.isAllVolumesSelected(context) && segments.size == 1)) {
                        "Pilih folder di dalam memori; seluruh memori tidak dapat dibagikan."
                    }
                    val path = segments.joinToString("/")
                    val entry = withContext(Dispatchers.IO) { storage.entry(path) }
                    val now = System.currentTimeMillis()
                    shareLinks.entries.removeIf { it.value.expiresAt <= now }
                    if (shareLinks.size >= MAX_ACTIVE_SHARE_LINKS) {
                        call.respondJson(
                            HttpStatusCode.TooManyRequests,
                            error = "Batas tautan aktif tercapai. Coba lagi setelah tautan lama kedaluwarsa.",
                        )
                        return@withErrors
                    }
                    val token = ByteArray(SHARE_TOKEN_BYTES).also(random::nextBytes).let {
                        Base64.getUrlEncoder().withoutPadding().encodeToString(it)
                    }
                    val share = ShareLink(path, entry.name, entry.directory, now + SHARE_TTL_MS)
                    shareLinks[hashShareToken(token)] = share
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.respondJson(
                        HttpStatusCode.Created,
                        JSONObject()
                            .put("token", token)
                            .put("name", entry.name)
                            .put("directory", entry.directory)
                            .put("expiresAt", share.expiresAt),
                    )
                }
            }

            post("/api/lan-transfer/sessions") {
                withErrors {
                    if (!isLanRequest(call)) {
                        call.respondJson(HttpStatusCode.Forbidden, error = "Transfer hanya tersedia di jaringan lokal.")
                        return@withErrors
                    }
                    if (!authorize(call)) return@withErrors
                    val localIp = FtpServer.localIpAddress()
                    if (localIp == null) {
                        call.respondJson(HttpStatusCode.ServiceUnavailable, error = "Alamat IP Wi-Fi tidak ditemukan.")
                        return@withErrors
                    }
                    val body = JSONObject(readTextLimited(call.receiveStream(), MAX_JSON_BYTES))
                    val mode = when (body.optString("mode")) {
                        "send" -> LanTransferMode.SEND
                        "receive" -> LanTransferMode.RECEIVE
                        else -> throw IllegalArgumentException("Pilih kirim atau terima file.")
                    }
                    val paths = if (mode == LanTransferMode.SEND) {
                        val requestedPaths = body.optJSONArray("paths")
                            ?: throw IllegalArgumentException("Pilih file yang akan dikirim.")
                        require(requestedPaths.length() in 1..MAX_LAN_TRANSFER_FILES) {
                            "Pilih antara 1 dan $MAX_LAN_TRANSFER_FILES file."
                        }
                        buildList {
                            for (index in 0 until requestedPaths.length()) {
                                val path = storage.normalize(requestedPaths.getString(index)).joinToString("/")
                                val entry = withContext(Dispatchers.IO) { storage.entry(path) }
                                require(!entry.directory) { "Folder tidak dapat dikirim; pilih file di dalamnya." }
                                add(path)
                            }
                        }.distinct().also {
                            require(it.size == requestedPaths.length()) { "Daftar file berisi pilihan duplikat." }
                        }
                    } else {
                        emptyList()
                    }
                    val destination = if (mode == LanTransferMode.RECEIVE) {
                        val path = storage.normalize(body.optString("destination")).joinToString("/")
                        val entry = withContext(Dispatchers.IO) { storage.entry(path) }
                        require(entry.directory) { "Tujuan penerimaan harus berupa folder." }
                        path
                    } else {
                        ""
                    }
                    val now = System.currentTimeMillis()
                    lanTransferSessions.entries.removeIf { it.value.expiresAt <= now }
                    if (lanTransferSessions.size >= MAX_LAN_TRANSFER_SESSIONS) {
                        call.respondJson(
                            HttpStatusCode.TooManyRequests,
                            error = "Terlalu banyak sesi transfer aktif. Batalkan sesi lama terlebih dahulu.",
                        )
                        return@withErrors
                    }
                    val token = ByteArray(32).also(random::nextBytes).let {
                        Base64.getUrlEncoder().withoutPadding().encodeToString(it)
                    }
                    val session = LanTransferSession(
                        mode = mode,
                        paths = paths,
                        destination = destination,
                        expiresAt = now + LAN_TRANSFER_TTL_MS,
                    )
                    lanTransferSessions[hashLanTransferToken(token)] = session
                    val url = "http://$localIp:$LOCAL_SERVER_PORT/lan/#$token"
                    call.respondJson(
                        HttpStatusCode.Created,
                        JSONObject()
                            .put("token", token)
                            .put("url", url)
                            .put("expiresAt", session.expiresAt),
                    )
                }
            }

            post("/api/lan-transfer/qr") {
                withErrors {
                    if (!isLanRequest(call)) {
                        call.respondJson(HttpStatusCode.Forbidden, error = "Transfer hanya tersedia di jaringan lokal.")
                        return@withErrors
                    }
                    if (!authorize(call)) return@withErrors
                    val body = JSONObject(readTextLimited(call.receiveStream(), MAX_JSON_BYTES))
                    val session = findLanTransferSession(body.optString("token"))
                    if (session == null) {
                        call.respondJson(HttpStatusCode.Gone, error = "Sesi transfer sudah berakhir.")
                        return@withErrors
                    }
                    val token = body.getString("token")
                    val localIp = FtpServer.localIpAddress()
                        ?: throw IllegalStateException("Alamat IP Wi-Fi tidak ditemukan.")
                    val contents = "http://$localIp:$LOCAL_SERVER_PORT/lan/#$token"
                    val matrix = QRCodeWriter().encode(contents, BarcodeFormat.QR_CODE, QR_IMAGE_SIZE, QR_IMAGE_SIZE)
                    val bitmap = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
                    try {
                        val pixels = IntArray(matrix.width * matrix.height)
                        for (y in 0 until matrix.height) {
                            for (x in 0 until matrix.width) {
                                pixels[y * matrix.width + x] =
                                    if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                            }
                        }
                        bitmap.setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
                        val png = ByteArrayOutputStream().use { output ->
                            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                                "QR transfer tidak dapat dibuat."
                            }
                            output.toByteArray()
                        }
                        call.response.header(HttpHeaders.CacheControl, "no-store")
                        call.respondBytes(png, ContentType.Image.PNG)
                    } finally {
                        bitmap.recycle()
                    }
                }
            }

            get("/api/lan-transfer/session") {
                withErrors {
                    if (!isLanRequest(call)) {
                        call.respondJson(HttpStatusCode.Forbidden, error = "Transfer hanya tersedia di jaringan lokal.")
                        return@withErrors
                    }
                    val session = findLanTransferSession(call.request.headers[LAN_TRANSFER_TOKEN_HEADER])
                    if (session == null) {
                        call.respondJson(HttpStatusCode.Gone, error = "Sesi transfer sudah berakhir.")
                        return@withErrors
                    }
                    val response = JSONObject()
                        .put("mode", session.mode.value)
                        .put("expiresAt", session.expiresAt)
                    if (session.mode == LanTransferMode.SEND) {
                        val items = JSONArray()
                        session.paths.forEach { path ->
                            val entry = withContext(Dispatchers.IO) { storage.entry(path) }
                            require(!entry.directory) { "File yang dipilih tidak lagi tersedia." }
                            items.put(
                                JSONObject()
                                    .put("name", entry.name)
                                    .put("size", entry.size)
                                    .put("mimeType", entry.mimeType),
                            )
                        }
                        response.put("items", items)
                    } else {
                        val destination = withContext(Dispatchers.IO) { storage.entry(session.destination) }
                        response.put("destinationName", destination.name)
                    }
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.respondJson(HttpStatusCode.OK, response)
                }
            }

            post("/api/lan-transfer/download/{index}") {
                withErrors {
                    if (!isLanRequest(call)) {
                        call.respondJson(HttpStatusCode.Forbidden, error = "Transfer hanya tersedia di jaringan lokal.")
                        return@withErrors
                    }
                    val token = call.receiveParameters()["token"]
                    val session = findLanTransferSession(token)
                    if (session == null || session.mode != LanTransferMode.SEND) {
                        call.respondJson(HttpStatusCode.Gone, error = "Sesi kirim file sudah berakhir.")
                        return@withErrors
                    }
                    val index = call.parameters["index"]?.toIntOrNull()
                        ?: throw IllegalArgumentException("Nomor file tidak valid.")
                    val path = session.paths.getOrNull(index)
                        ?: throw NoSuchElementException("File tidak ditemukan.")
                    respondFile(path, forceDownload = true)
                }
            }

            post("/api/lan-transfer/upload") {
                withErrors {
                    if (!isLanRequest(call)) {
                        call.respondJson(HttpStatusCode.Forbidden, error = "Transfer hanya tersedia di jaringan lokal.")
                        return@withErrors
                    }
                    val session = findLanTransferSession(call.request.headers[LAN_TRANSFER_TOKEN_HEADER])
                    if (session == null || session.mode != LanTransferMode.RECEIVE) {
                        call.respondJson(HttpStatusCode.Gone, error = "Sesi terima file sudah berakhir.")
                        return@withErrors
                    }
                    val encodedName = call.request.headers[LAN_TRANSFER_NAME_HEADER]
                        ?: throw IllegalArgumentException("Nama file tidak tersedia.")
                    val name = URLDecoder.decode(encodedName, Charsets.UTF_8.name())
                    require(name.isNotBlank() && name !in setOf(".", "..")) { "Nama file tidak valid." }
                    require(!name.contains('/') && !name.contains('\\') && !name.contains('\u0000')) {
                        "Nama file tidak valid."
                    }
                    val path = listOf(session.destination, name).filter(String::isNotEmpty).joinToString("/")
                    session.uploadMutex.withLock {
                        val existing = withContext(Dispatchers.IO) { storage.resolve(path) }
                        if (existing != null) {
                            call.respondJson(HttpStatusCode.Conflict, error = "File dengan nama tersebut sudah ada.")
                        } else {
                            val expectedLength = call.request.headers[HttpHeaders.ContentLength]?.toLongOrNull()
                            val written = withContext(Dispatchers.IO) {
                                call.receiveStream().use { input ->
                                    storage.writeStreamAtomic(path, input, expectedLength)
                                }
                            }
                            ServiceStatus.log("[LAN] Terima $name ($written byte)")
                            call.respondJson(
                                HttpStatusCode.Created,
                                JSONObject().put("ok", true).put("name", name).put("size", written),
                            )
                        }
                    }
                }
            }

            delete("/api/lan-transfer/sessions") {
                withErrors {
                    if (!isLanRequest(call)) {
                        call.respondJson(HttpStatusCode.Forbidden, error = "Transfer hanya tersedia di jaringan lokal.")
                        return@withErrors
                    }
                    if (!authorize(call)) return@withErrors
                    val body = JSONObject(readTextLimited(call.receiveStream(), MAX_JSON_BYTES))
                    val token = body.optString("token")
                    if (token.isNotBlank()) {
                        lanTransferSessions.remove(hashLanTransferToken(token))
                    }
                    call.respondJson(HttpStatusCode.OK, JSONObject().put("ok", true))
                }
            }

            get("/api/logs") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    call.respondJson(
                        HttpStatusCode.OK,
                        JSONObject().put("logs", ServiceStatus.recentLogs()),
                    )
                }
            }

            post("/api/logout") {
                clearSessionCookie(call)
                call.respondJson(HttpStatusCode.OK, JSONObject().put("ok", true))
            }

            post("/api/sync-env") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    vault.sync()
                    context.startService(
                        android.content.Intent(context, CloudService::class.java)
                            .setAction(CloudService.ACTION_RESTART_TUNNEL),
                    )
                    call.respondJson(HttpStatusCode.OK, JSONObject().put("ok", true))
                }
            }

            get("/api/files") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    val path = call.request.queryParameters["path"].orEmpty()
                    val isVirtualRoot = path.trim('/').isEmpty() && AppConfig.isAllVolumesSelected(context)
                    val entries = withContext(Dispatchers.IO) { storage.list(path) }
                    val jsonEntries = JSONArray()
                    entries.forEach { entry ->
                        jsonEntries.put(
                            JSONObject()
                                .put("name", entry.name)
                                .put("path", entry.path)
                                .put("directory", entry.directory)
                                .put("protectedRoot", isVirtualRoot)
                                .put("size", entry.size)
                                .put("modified", entry.modified)
                                .put("mimeType", entry.mimeType),
                        )
                    }
                    call.respondJson(
                        HttpStatusCode.OK,
                        JSONObject().put("path", path)
                            .put("isVirtualRoot", isVirtualRoot)
                            .put("items", jsonEntries),
                    )
                }
            }

            get("/api/public-share/{token}/files") {
                withErrors {
                    val share = findShareLink(call.parameters["token"])
                    if (share == null) {
                        call.response.header(HttpHeaders.CacheControl, "no-store")
                        call.respondJson(HttpStatusCode.Gone, error = "Tautan berbagi tidak tersedia atau sudah kedaluwarsa.")
                        return@withErrors
                    }
                    if (!share.directory) {
                        call.respond(HttpStatusCode.NotFound)
                        return@withErrors
                    }
                    val relativePath = storage.normalize(
                        call.request.queryParameters["path"].orEmpty(),
                    ).joinToString("/")
                    val path = resolveSharedPath(share, relativePath)
                    val entry = withContext(Dispatchers.IO) { storage.entry(path) }
                    if (!entry.directory) {
                        call.respond(HttpStatusCode.NotFound)
                        return@withErrors
                    }
                    val entries = withContext(Dispatchers.IO) { storage.list(path) }
                    val items = JSONArray()
                    entries.forEach { child ->
                        items.put(
                            JSONObject()
                                .put("name", child.name)
                                .put("path", listOf(relativePath, child.name).filter(String::isNotEmpty).joinToString("/"))
                                .put("directory", child.directory)
                                .put("size", child.size)
                                .put("modified", child.modified)
                                .put("mimeType", child.mimeType),
                        )
                    }
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.response.header("Referrer-Policy", "no-referrer")
                    call.respondJson(
                        HttpStatusCode.OK,
                        JSONObject()
                            .put("name", entry.name)
                            .put("rootName", share.name)
                            .put("path", relativePath)
                            .put("expiresAt", share.expiresAt)
                            .put("items", items),
                    )
                }
            }

            get("/api/public-share/{token}/file") {
                withErrors {
                    val share = findShareLink(call.parameters["token"])
                    if (share == null) {
                        call.response.header(HttpHeaders.CacheControl, "no-store")
                        call.respondJson(HttpStatusCode.Gone, error = "Tautan berbagi tidak tersedia atau sudah kedaluwarsa.")
                        return@withErrors
                    }
                    if (!share.directory) {
                        call.respond(HttpStatusCode.NotFound)
                        return@withErrors
                    }
                    val relativePath = storage.normalize(
                        call.request.queryParameters["path"].orEmpty(),
                    ).joinToString("/")
                    if (relativePath.isEmpty()) {
                        call.respond(HttpStatusCode.NotFound)
                        return@withErrors
                    }
                    val path = resolveSharedPath(share, relativePath)
                    val entry = withContext(Dispatchers.IO) { storage.entry(path) }
                    if (entry.directory) {
                        call.respond(HttpStatusCode.NotFound)
                        return@withErrors
                    }
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.response.header("Referrer-Policy", "no-referrer")
                    call.response.header("X-Robots-Tag", "noindex, nofollow")
                    respondFile(path)
                }
            }

            get("/api/storage") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    val (name, capacity, volumeBreakdown) = withContext(Dispatchers.IO) {
                        val isAll = AppConfig.isAllVolumesSelected(context)
                        val volumesJson = JSONArray()
                        if (isAll) {
                            AppConfig.storageVolumes(context).forEach { vol ->
                                runCatching {
                                    val stats = android.os.StatFs(vol.directory.path)
                                    volumesJson.put(
                                        JSONObject()
                                            .put("name", vol.label)
                                            .put("availableBytes", stats.availableBytes)
                                            .put("totalBytes", stats.totalBytes),
                                    )
                                }
                            }
                        } else {
                            val singleCap = storage.capacity()
                            if (singleCap != null) {
                                val label = AppConfig.storageRoot(context).name ?: "Storage"
                                volumesJson.put(
                                    JSONObject()
                                        .put("name", label)
                                        .put("availableBytes", singleCap.first)
                                        .put("totalBytes", singleCap.second),
                                )
                            }
                        }
                        val rootName = if (isAll) "Semua Memori" else (AppConfig.storageRoot(context).name ?: "Storage")
                        Triple(rootName, storage.capacity(), volumesJson)
                    }
                    call.respondJson(
                        HttpStatusCode.OK,
                        JSONObject().put("name", name)
                            .put("availableBytes", capacity?.first ?: JSONObject.NULL)
                            .put("totalBytes", capacity?.second ?: JSONObject.NULL)
                            .put("volumes", volumeBreakdown),
                    )
                }
            }

            get("/api/file") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    respondFile(
                        rawPath = call.request.queryParameters["path"].orEmpty(),
                        forceDownload = call.request.queryParameters["download"] == "1",
                    )
                }
            }

            get("/api/download-zip") {
                withErrors {
                    downloadSelectedZip(call.request.queryParameters.getAll("path").orEmpty())
                }
            }

            post("/api/download-zip") {
                withErrors {
                    downloadSelectedZip(call.receiveParameters().getAll("path").orEmpty())
                }
            }

            get("/api/thumb") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    respondThumbnail(
                        rawPath = call.request.queryParameters["path"].orEmpty(),
                        maxDimension = (call.request.queryParameters["size"]?.toIntOrNull() ?: 360)
                            .coerceIn(96, 1440),
                    )
                }
            }

            post("/api/mkdir") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    val body = JSONObject(readTextLimited(call.receiveStream(), MAX_JSON_BYTES))
                    storage.createDirectory(body.getString("path"))
                    call.respondJson(HttpStatusCode.Created, JSONObject().put("ok", true))
                }
            }

            post("/api/rename") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    val body = JSONObject(readTextLimited(call.receiveStream(), MAX_JSON_BYTES))
                    storage.rename(body.getString("path"), body.getString("name"))
                    call.respondJson(HttpStatusCode.OK, JSONObject().put("ok", true))
                }
            }

            post("/api/move") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    transferSelectedItems(call, move = true)
                }
            }

            post("/api/copy") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    transferSelectedItems(call, move = false)
                }
            }

            delete("/api/file") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    storage.delete(call.request.queryParameters["path"].orEmpty())
                    call.respondJson(HttpStatusCode.OK, JSONObject().put("ok", true))
                }
            }

            post("/api/upload-chunk") {
                withErrors {
                    if (!authorize(call)) return@withErrors
                    acceptChunk()
                }
            }

            get("/") {
                ServiceStatus.log("[Web ${requestSource(call)}] Buka halaman")
                serveAsset("index.html")
            }
            get("/active") {
                ServiceStatus.log("[Web ${requestSource(call)}] Buka Drive")
                serveAsset("index.html")
            }
            get("/active/") {
                ServiceStatus.log("[Web ${requestSource(call)}] Buka Drive")
                serveAsset("index.html")
            }
            get("/docs") {
                serveAsset("docs.html")
            }
            get("/docs/") {
                serveAsset("docs.html")
            }
            get("/changelog") {
                serveAsset("changelog.html")
            }
            get("/changelog/") {
                serveAsset("changelog.html")
            }
            get("/share") {
                val session = sessionCookie(call)
                val authenticated = session != null && isSessionValid(session)
                if (session != null && !authenticated) clearSessionCookie(call)
                if (authenticated) {
                    call.respondRedirect("/active")
                } else {
                    serveAsset("guest.html")
                }
            }
            get("/share/") {
                val session = sessionCookie(call)
                val authenticated = session != null && isSessionValid(session)
                if (session != null && !authenticated) clearSessionCookie(call)
                if (authenticated) {
                    call.respondRedirect("/active")
                } else {
                    serveAsset("guest.html")
                }
            }
            get("/share/{token}") {
                withErrors {
                    val share = findShareLink(call.parameters["token"])
                    if (share == null) {
                        call.response.header(HttpHeaders.CacheControl, "no-store")
                        call.respondText(
                            "Tautan berbagi tidak tersedia atau sudah kedaluwarsa.",
                            ContentType.Text.Plain,
                            HttpStatusCode.Gone,
                        )
                        return@withErrors
                    }
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.response.header("Referrer-Policy", "no-referrer")
                    call.response.header("X-Robots-Tag", "noindex, nofollow")
                    if (share.directory) {
                        serveAsset("shared-folder.html")
                    } else {
                        respondFile(share.path)
                    }
                }
            }
            get("/lan-transfer") {
                serveAsset("lan-transfer.html")
            }
            get("/lan-transfer/") {
                serveAsset("lan-transfer.html")
            }
            get("/lan") {
                serveAsset("lan-peer.html")
            }
            get("/lan/") {
                serveAsset("lan-peer.html")
            }
            get("/favicon.png") {
                serveLauncherIcon(64)
            }
            get("/app-icon-192.png") {
                serveLauncherIcon(192)
            }
            get("/app-icon-512.png") {
                serveLauncherIcon(512)
            }
            route("/") {
                method(HttpMethod.Options) {
                    handle {
                        call.response.header(
                            HttpHeaders.Allow,
                            "OPTIONS, PROPFIND, PROPPATCH, GET, HEAD, PUT, DELETE, MKCOL, MOVE, COPY, LOCK, UNLOCK",
                        )
                        call.response.header("DAV", "1, 2")
                        call.response.header("MS-Author-Via", "DAV")
                        call.respond(HttpStatusCode.OK)
                    }
                }
            }
            route("/{asset...}") {
                get {
                    val assetPath = call.parameters.getAll("asset")?.joinToString("/") ?: ""
                    if (assetPath.startsWith("api/") || assetPath.startsWith("dav/")) {
                        call.respond(HttpStatusCode.NotFound)
                    } else {
                        serveAsset(assetPath)
                    }
                }
            }
        }
    }

    private suspend fun transferSelectedItems(call: ApplicationCall, move: Boolean) {
        val verb = if (move) "dipindahkan" else "disalin"
        val countKey = if (move) "movedCount" else "copiedCount"
        val body = JSONObject(readTextLimited(call.receiveStream(), MAX_JSON_BYTES))
        val sourcePaths = body.getJSONArray("paths")
        require(sourcePaths.length() > 0) {
            "Pilih file atau folder yang akan $verb."
        }
        val destinationSegments = storage.normalize(body.getString("destination"))
        require(!(destinationSegments.isEmpty() && AppConfig.isAllVolumesSelected(context))) {
            "Pilih memori terlebih dahulu untuk menentukan folder tujuan."
        }
        val normalizedSources = (0 until sourcePaths.length()).map { index ->
            storage.normalize(sourcePaths.getString(index))
        }
        require(normalizedSources.all { it.isNotEmpty() }) { "Path sumber tidak valid." }
        val sourceSet = normalizedSources.map { it.joinToString("/") }.toSet()
        require(sourceSet.size == normalizedSources.size) { "Path sumber tidak boleh duplikat." }
        require(normalizedSources.none { segments ->
            (1 until segments.size).any { depth ->
                segments.take(depth).joinToString("/") in sourceSet
            }
        }) { "Pilih folder atau item di dalamnya, bukan keduanya sekaligus." }

        val destinationPath = destinationSegments.joinToString("/")
        val destinationEntry = withContext(Dispatchers.IO) { storage.entry(destinationPath) }
        require(destinationEntry.directory) { "Folder tujuan tidak valid." }
        val sources = withContext(Dispatchers.IO) {
            normalizedSources.map { segments ->
                val path = segments.joinToString("/")
                val entry = storage.entry(path)
                require(!(AppConfig.isAllVolumesSelected(context) && segments.size == 1)) {
                    "Memori utama tidak dapat $verb."
                }
                if (entry.directory) {
                    require(destinationSegments != segments &&
                        destinationSegments.take(segments.size) != segments) {
                        "Folder tidak dapat $verb ke dalam dirinya sendiri."
                    }
                }
                val targetPath = (destinationSegments + entry.name).joinToString("/")
                if (targetPath != path || !move) {
                    require(storage.resolve(targetPath) == null) { "File tujuan sudah ada." }
                }
                path to targetPath
            }
        }
        require(sources.map { it.second }.distinct().size == sources.size) {
            "Nama tujuan item terpilih saling bertabrakan."
        }

        var completedCount = 0
        for ((sourcePath, targetPath) in sources) {
            try {
                withContext(Dispatchers.IO) {
                    if (move) storage.move(sourcePath, targetPath) else storage.copy(sourcePath, targetPath)
                }
                completedCount += 1
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val detail = error.message ?: "Operasi gagal."
                val message = if (completedCount > 0) {
                    "$completedCount dari ${sources.size} item sudah $verb sebelum gagal: $detail"
                } else {
                    detail
                }
                call.respondJson(
                    HttpStatusCode.Conflict,
                    JSONObject().put("error", message).put(countKey, completedCount),
                )
                return
            }
        }

        call.respondJson(
            HttpStatusCode.OK,
            JSONObject().put("ok", true).put(countKey, completedCount),
        )
    }

    private fun io.ktor.server.routing.Route.registerDav(
        httpMethod: HttpMethod,
        path: RoutingContext.() -> String,
    ) {
        method(httpMethod) {
            handle {
                handleDav(path(this), httpMethod)
            }
        }
    }

    private suspend fun RoutingContext.handleDav(rawPath: String, method: HttpMethod) {
        withErrors {
            if (method == HttpMethod.Options) {
                call.response.header(
                    HttpHeaders.Allow,
                    "OPTIONS, PROPFIND, PROPPATCH, GET, HEAD, PUT, DELETE, MKCOL, MOVE, COPY, LOCK, UNLOCK",
                )
                call.response.header("DAV", "1, 2")
                call.response.header("MS-Author-Via", "DAV")
                call.respond(HttpStatusCode.NoContent)
                return@withErrors
            }
            if (!authorize(call, allowSession = false)) return@withErrors
            when (method.value) {
                "PROPFIND" -> {
                    drainRequestBody(call)
                    propfind(rawPath)
                }
                "PROPPATCH" -> {
                    drainRequestBody(call)
                    proppatch(rawPath)
                }
                "GET" -> respondFile(rawPath)
                "HEAD" -> respondFile(rawPath, headOnly = true)
                "PUT" -> {
                    val expectedLength = call.request.headers[HttpHeaders.ContentLength]?.toLongOrNull()
                    val written = withContext(Dispatchers.IO) {
                        call.receiveStream().use { input ->
                            storage.writeStreamAtomic(rawPath, input, expectedLength)
                        }
                    }
                    ServiceStatus.log("[DAV ${requestSource(call)}] Unggah $rawPath ($written byte)")
                    call.respond(HttpStatusCode.Created)
                }
                "MKCOL" -> {
                    storage.createDirectory(rawPath)
                    call.respond(HttpStatusCode.Created)
                }
                "DELETE" -> {
                    storage.delete(rawPath)
                    call.respond(HttpStatusCode.NoContent)
                }
                "MOVE" -> transferDav(rawPath, move = true)
                "COPY" -> transferDav(rawPath, move = false)
                "LOCK" -> {
                    drainRequestBody(call)
                    lockDav(rawPath)
                }
                "UNLOCK" -> call.respond(HttpStatusCode.NoContent)
                else -> call.respond(HttpStatusCode.MethodNotAllowed)
            }
        }
    }

    private suspend fun authorize(call: ApplicationCall, allowSession: Boolean = true): Boolean {
        if (allowSession) {
            val session = sessionCookie(call)
            if (session != null) {
                if (isSessionValid(session)) return true
                clearSessionCookie(call)
            }
        }
        val credentials = EnvVault.parseBasicCredentials(call.request.headers[HttpHeaders.Authorization]) ?: run {
            unauthorized(call)
            return false
        }
        return verify(call, credentials.first, credentials.second)
    }

    private suspend fun verify(call: ApplicationCall, password: String, pin: String): Boolean {
        if (!AuthAttemptLimiter.canAttempt()) {
            call.response.header(HttpHeaders.RetryAfter, "60")
            call.respondJson(
                HttpStatusCode.TooManyRequests,
                error = "Terlalu banyak percobaan gagal. Coba lagi satu menit kemudian.",
            )
            return false
        }
        return try {
            if (vault.verify(password, pin)) {
                AuthAttemptLimiter.recordSuccess()
                true
            } else {
                AuthAttemptLimiter.recordFailure()
                unauthorized(call)
                false
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            Log.e(TAG, "Environment validation failed.", error)
            call.respondJson(
                HttpStatusCode.ServiceUnavailable,
                error = error.message ?: "Validasi environment tidak tersedia.",
            )
            false
        }
    }

    private fun createSession(): String {
        val now = System.currentTimeMillis()
        val preferencesEditor = sessionPreferences.edit()
        activeSessions.entries.forEach { (token, expiry) ->
            if (expiry <= now && activeSessions.remove(token, expiry)) preferencesEditor.remove(token)
        }
        val token = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString(ByteArray(32).also(random::nextBytes))
        val key = sessionKey(token)
        val expiry = now + SESSION_TTL_MS
        activeSessions[key] = expiry
        preferencesEditor.putLong(key, expiry).apply()
        return token
    }

    private fun restoreSessions() {
        val now = System.currentTimeMillis()
        val preferencesEditor = sessionPreferences.edit()
        sessionPreferences.all.forEach { (key, storedExpiry) ->
            val expiry = storedExpiry as? Long
            if (expiry == null || expiry <= now) {
                preferencesEditor.remove(key)
            } else {
                val currentExpiry = activeSessions[key]
                if (currentExpiry == null || expiry > currentExpiry) activeSessions[key] = expiry
            }
        }
        preferencesEditor.apply()
    }

    private fun sessionKey(token: String): String =
        java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
            MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8)),
        )

    private fun sessionCookie(call: ApplicationCall): String? =
        call.request.headers[HttpHeaders.Cookie]
            ?.split(';')
            ?.firstNotNullOfOrNull { cookie ->
                if (cookie.substringBefore('=').trim() == SESSION_COOKIE_NAME) {
                    cookie.substringAfter('=', "").trim().takeIf(String::isNotEmpty)
                } else {
                    null
                }
            }

    private fun isSessionValid(token: String): Boolean {
        val key = sessionKey(token)
        val expiry = activeSessions[key] ?: return false
        if (expiry > System.currentTimeMillis()) return true
        if (activeSessions.remove(key, expiry)) sessionPreferences.edit().remove(key).apply()
        return false
    }

    private fun createGuestSession(guestId: String): String {
        val now = System.currentTimeMillis()
        guestSessions.entries.removeIf { it.value.expiresAt <= now }
        val token = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(ByteArray(32).also(random::nextBytes))
        guestSessions[sessionKey(token)] = GuestSession(guestId, now + GUEST_SESSION_TTL_MS)
        return token
    }

    private fun findGuestSession(call: ApplicationCall): Pair<GuestSession, GuestAccessStore.Guest>? {
        val token = guestSessionCookie(call) ?: return null
        val key = sessionKey(token)
        val session = guestSessions[key]
        if (session == null || session.expiresAt <= System.currentTimeMillis()) {
            guestSessions.remove(key)
            clearGuestSessionCookie(call)
            return null
        }
        val guest = guestAccess.find(session.guestId)
        if (guest == null) {
            guestSessions.remove(key, session)
            clearGuestSessionCookie(call)
            return null
        }
        return session to guest
    }

    private fun setSessionCookie(call: ApplicationCall, token: String) {
        val secure = call.request.headers["X-Forwarded-Proto"]
            ?.substringBefore(',')
            ?.trim()
            ?.equals("https", ignoreCase = true) == true
        val secureAttribute = if (secure) "; Secure" else ""
        call.response.header(
            "Set-Cookie",
            "$SESSION_COOKIE_NAME=$token; Max-Age=$SESSION_TTL_SECONDS; Path=/; HttpOnly; SameSite=Lax$secureAttribute",
        )
    }

    private fun guestSessionCookie(call: ApplicationCall): String? =
        call.request.headers[HttpHeaders.Cookie]
            ?.split(';')
            ?.firstNotNullOfOrNull { cookie ->
                if (cookie.substringBefore('=').trim() == GUEST_SESSION_COOKIE_NAME) {
                    cookie.substringAfter('=', "").trim().takeIf(String::isNotEmpty)
                } else {
                    null
                }
            }

    private fun setGuestSessionCookie(call: ApplicationCall, token: String) {
        val secure = call.request.headers["X-Forwarded-Proto"]
            ?.substringBefore(',')
            ?.trim()
            ?.equals("https", ignoreCase = true) == true
        val secureAttribute = if (secure) "; Secure" else ""
        call.response.header(
            "Set-Cookie",
            "$GUEST_SESSION_COOKIE_NAME=$token; Max-Age=$GUEST_SESSION_TTL_SECONDS; Path=/; HttpOnly; SameSite=Lax$secureAttribute",
        )
    }

    private fun clearGuestSessionCookie(call: ApplicationCall) {
        guestSessionCookie(call)?.let { token -> guestSessions.remove(sessionKey(token)) }
        val secure = call.request.headers["X-Forwarded-Proto"]
            ?.substringBefore(',')
            ?.trim()
            ?.equals("https", ignoreCase = true) == true
        val secureAttribute = if (secure) "; Secure" else ""
        call.response.header(
            "Set-Cookie",
            "$GUEST_SESSION_COOKIE_NAME=; Max-Age=0; Path=/; HttpOnly; SameSite=Lax$secureAttribute",
        )
    }

    private fun clearSessionCookie(call: ApplicationCall) {
        sessionCookie(call)?.let { token ->
            val key = sessionKey(token)
            activeSessions.remove(key)
            sessionPreferences.edit().remove(key).apply()
        }
        val secure = call.request.headers["X-Forwarded-Proto"]
            ?.substringBefore(',')
            ?.trim()
            ?.equals("https", ignoreCase = true) == true
        val secureAttribute = if (secure) "; Secure" else ""
        call.response.header(
            "Set-Cookie",
            "$SESSION_COOKIE_NAME=; Max-Age=0; Path=/; HttpOnly; SameSite=Lax$secureAttribute",
        )
    }

    private suspend fun guestUnauthorized(call: ApplicationCall) {
        call.response.header(HttpHeaders.CacheControl, "no-store")
        call.respondJson(HttpStatusCode.Unauthorized, error = "PIN tamu tidak valid atau sesi berakhir.")
    }

    private suspend fun unauthorized(call: ApplicationCall) {
        call.response.header(HttpHeaders.WWWAuthenticate, "Basic realm=\"Dulpansr Drive\", charset=\"UTF-8\"")
        call.respondJson(HttpStatusCode.Unauthorized, error = "Password atau PIN tidak valid.")
    }

    private suspend fun io.ktor.server.routing.RoutingContext.propfind(rawPath: String) {
        val depth = call.request.headers["Depth"]?.lowercase() ?: "1"
        val (rootEntry, children, capacity) = withContext(Dispatchers.IO) {
            val root = storage.entry(rawPath)
            val children = if (root.directory && depth != "0") storage.list(rawPath) else emptyList()
            val quota = if (root.directory && rawPath.trim('/').isEmpty()) storage.capacity() else null
            Triple(root, children, quota)
        }
        val entries = if (rootEntry.directory && depth != "0") {
            listOf(rootEntry) + children
        } else listOf(rootEntry)
        val quotaUsed = capacity?.let { (it.second - it.first).coerceAtLeast(0L) }
        val xml = buildString {
            append("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            append("<d:multistatus xmlns:d=\"DAV:\">")
            entries.forEach { entry ->
                val encodedPath = entry.path.split('/')
                    .filter(String::isNotEmpty)
                    .joinToString("/") { encodePathSegment(it) }
                val href = when {
                    encodedPath.isEmpty() -> "/dav/"
                    entry.directory -> "/dav/$encodedPath/"
                    else -> "/dav/$encodedPath"
                }
                append("<d:response><d:href>${xmlEscape(href)}</d:href>")
                append("<d:propstat><d:prop><d:displayname>${xmlEscape(entry.name)}</d:displayname>")
                append("<d:resourcetype>${if (entry.directory) "<d:collection/>" else ""}</d:resourcetype>")
                if (!entry.directory) {
                    append("<d:getcontentlength>${entry.size}</d:getcontentlength>")
                    append("<d:getcontenttype>${xmlEscape(entry.mimeType)}</d:getcontenttype>")
                    append("<d:getetag>${etagFor(entry)}</d:getetag>")
                }
                if (entry.modified > 0L) {
                    append("<d:creationdate>${isoDate(entry.modified)}</d:creationdate>")
                    append("<d:getlastmodified>${httpDate(entry.modified)}</d:getlastmodified>")
                }
                if (entry.directory && capacity != null && quotaUsed != null) {
                    append("<d:quota-used-bytes>$quotaUsed</d:quota-used-bytes>")
                    append("<d:quota-available-bytes>${capacity.first}</d:quota-available-bytes>")
                }
                append("</d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>")
            }
            append("</d:multistatus>")
        }
        call.respondText(xml, ContentType.parse("application/xml; charset=utf-8"), HttpStatusCode.MultiStatus)
    }

    private suspend fun io.ktor.server.routing.RoutingContext.proppatch(rawPath: String) {
        val href = davHref(rawPath)
        val xml = buildString {
            append("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            append("<d:multistatus xmlns:d=\"DAV:\">")
            append("<d:response><d:href>${xmlEscape(href)}</d:href>")
            append("<d:propstat><d:prop/><d:status>HTTP/1.1 200 OK</d:status></d:propstat>")
            append("</d:response></d:multistatus>")
        }
        call.respondText(xml, ContentType.parse("application/xml; charset=utf-8"), HttpStatusCode.MultiStatus)
    }

    private suspend fun io.ktor.server.routing.RoutingContext.lockDav(rawPath: String) {
        val token = "urn:uuid:${java.util.UUID.randomUUID()}"
        val href = davHref(rawPath)
        val timeout = call.request.headers["Timeout"] ?: "Second-3600"
        val depth = call.request.headers["Depth"] ?: "0"
        call.response.header("Lock-Token", "<$token>")
        val xml = buildString {
            append("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            append("<d:prop xmlns:d=\"DAV:\"><d:lockdiscovery><d:activelock>")
            append("<d:locktype><d:write/></d:locktype>")
            append("<d:lockscope><d:exclusive/></d:lockscope>")
            append("<d:depth>${xmlEscape(depth)}</d:depth>")
            append("<d:timeout>${xmlEscape(timeout)}</d:timeout>")
            append("<d:locktoken><d:href>${xmlEscape(token)}</d:href></d:locktoken>")
            append("<d:lockroot><d:href>${xmlEscape(href)}</d:href></d:lockroot>")
            append("</d:activelock></d:lockdiscovery></d:prop>")
        }
        call.respondText(xml, ContentType.parse("application/xml; charset=utf-8"), HttpStatusCode.OK)
    }

    private fun davHref(rawPath: String): String {
        val encodedPath = rawPath.split('/')
            .filter(String::isNotEmpty)
            .joinToString("/") { encodePathSegment(it) }
        return if (encodedPath.isEmpty()) "/dav/" else "/dav/$encodedPath"
    }

    private fun etagFor(entry: CloudEntry): String =
        "W/\"${entry.size.toString(16)}-${entry.modified.toString(16)}\""

    private suspend fun io.ktor.server.routing.RoutingContext.respondFile(
        rawPath: String,
        headOnly: Boolean = false,
        forceDownload: Boolean = false,
    ) {
        val resolved = withContext(Dispatchers.IO) { storage.resolveEntry(rawPath) }
        val entry = resolved.entry
        if (entry.directory) {
            call.respond(HttpStatusCode.Conflict)
            return
        }
        val etag = etagFor(entry)
        val lastModified = if (entry.modified > 0L) httpDate(entry.modified) else null
        call.response.header(HttpHeaders.ETag, etag)
        if (lastModified != null) {
            call.response.header(HttpHeaders.LastModified, lastModified)
        }
        call.response.header(HttpHeaders.AcceptRanges, "bytes")

        val rangeHeader = call.request.headers[HttpHeaders.Range]
        val ifRange = call.request.headers[HttpHeaders.IfRange]
        val rangeAllowed = ifRange == null || ifRange == etag || (lastModified != null && ifRange == lastModified)

        if (rangeHeader == null && call.request.headers[HttpHeaders.IfNoneMatch] == etag) {
            call.respond(HttpStatusCode.NotModified)
            return
        }

        val range = if (rangeAllowed) rangeHeader?.let { parseRange(it, entry.size) } else null
        if (rangeAllowed && rangeHeader != null && range == null) {
            call.response.header(HttpHeaders.ContentRange, "bytes */${entry.size}")
            call.respond(HttpStatusCode.RequestedRangeNotSatisfiable)
            return
        }
        val start = range?.first ?: 0L
        val end = range?.last ?: (entry.size - 1).coerceAtLeast(0)
        val length = if (entry.size == 0L) 0L else end - start + 1
        val status = if (range == null) HttpStatusCode.OK else HttpStatusCode.PartialContent
        call.response.header(HttpHeaders.ContentLength, length.toString())
        val dispositionType = if (forceDownload) "attachment" else "inline"
        call.response.header(
            HttpHeaders.ContentDisposition,
            "$dispositionType; filename*=UTF-8''${encodePathSegment(entry.name)}",
        )
        if (range != null) call.response.header(HttpHeaders.ContentRange, "bytes $start-$end/${entry.size}")
        if (headOnly) {
            call.respond(status)
            return
        }
        if (start == 0L) {
            val proto = if (call.request.uri.startsWith("/dav")) "DAV" else "Web"
            ServiceStatus.log("[$proto ${requestSource(call)}] Unduh ${entry.path} (${entry.size} byte)")
        }
        val contentType = runCatching { ContentType.parse(entry.mimeType) }
            .getOrDefault(ContentType.Application.OctetStream)
        call.respondOutputStream(contentType, status, contentLength = length) {
            val output = this
            withContext(Dispatchers.IO) {
                storage.openInput(resolved, start).use { input ->
                    copyRange(input, output, length)
                }
            }
        }
    }

    private suspend fun io.ktor.server.routing.RoutingContext.respondThumbnail(
        rawPath: String,
        maxDimension: Int,
    ) {
        val resolved = withContext(Dispatchers.IO) { storage.resolveEntry(rawPath) }
        val entry = resolved.entry
        if (entry.directory) {
            call.respond(HttpStatusCode.NotFound)
            return
        }
        val etag = "W/\"thumb-$maxDimension-${entry.size.toString(16)}-${entry.modified.toString(16)}\""
        if (call.request.headers[HttpHeaders.IfNoneMatch] == etag) {
            call.respond(HttpStatusCode.NotModified)
            return
        }
        val jpegBytes = thumbSemaphore.withPermit {
            withContext(Dispatchers.IO) {
                decodeThumbnailJpeg(resolved, maxDimension)
            }
        }
        if (jpegBytes == null) {
            call.respond(HttpStatusCode.UnsupportedMediaType)
            return
        }
        call.response.header(HttpHeaders.ETag, etag)
        call.response.header(HttpHeaders.CacheControl, "private, max-age=3600")
        call.respondBytes(jpegBytes, ContentType.Image.JPEG)
    }

    private suspend fun io.ktor.server.routing.RoutingContext.downloadSelectedZip(paths: List<String>) {
        if (!authorize(call)) return
        val selected = paths.map(String::trim).filter(String::isNotEmpty)
        require(selected.isNotEmpty()) { "Pilih minimal satu file atau folder untuk diunduh." }
        respondZip(selected)
    }

    private suspend fun io.ktor.server.routing.RoutingContext.respondZip(paths: List<String>) {
        val entries = withContext(Dispatchers.IO) { paths.map(storage::resolveEntry) }
        ServiceStatus.log("[Web ${requestSource(call)}] Unduh ZIP (${paths.size} item)")
        call.response.header(
            HttpHeaders.ContentDisposition,
            "attachment; filename=\"Dulpansr-Drive-files.zip\"",
        )
        call.respondOutputStream(ContentType.Application.Zip, HttpStatusCode.OK) {
            val output = this
            withContext(Dispatchers.IO) {
                ZipOutputStream(java.io.BufferedOutputStream(output, 64 * 1024)).use { zip ->
                    zip.setLevel(java.util.zip.Deflater.BEST_SPEED)
                    val addedNames = HashSet<String>()
                    entries.forEach { resolved ->
                        addEntryToZip(zip, resolved, resolved.entry.name.ifBlank { "file" }, addedNames)
                    }
                }
            }
        }
    }

    private fun addEntryToZip(
        zip: ZipOutputStream,
        resolved: ResolvedEntry,
        entryName: String,
        addedNames: MutableSet<String>,
    ) {
        if (resolved.entry.directory) {
            val dirName = if (entryName.endsWith("/")) entryName else "$entryName/"
            if (addedNames.add(dirName)) {
                zip.putNextEntry(ZipEntry(dirName))
                zip.closeEntry()
            }
            val children = storage.list(resolved.entry.path)
            children.forEach { child ->
                val childResolved = storage.resolveEntry(child.path)
                addEntryToZip(zip, childResolved, "$dirName${child.name}", addedNames)
            }
            return
        }
        if (!addedNames.add(entryName)) return
        val zipEntry = ZipEntry(entryName).apply {
            if (resolved.entry.modified > 0L) time = resolved.entry.modified
        }
        zip.putNextEntry(zipEntry)
        storage.openInput(resolved, 0L).use { input ->
            input.copyTo(zip, bufferSize = 64 * 1024)
        }
        zip.closeEntry()
    }

    private fun decodeThumbnailJpeg(resolved: ResolvedEntry, maxDimension: Int): ByteArray? {
        val ext = resolved.entry.name.substringAfterLast('.', "").lowercase()
        val isVideo = resolved.entry.mimeType.startsWith("video/") || ext in VIDEO_EXTENSIONS
        val bitmap: Bitmap = (if (isVideo) {
            decodeVideoThumbnail(resolved, maxDimension)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = when {
                resolved.file != null -> ImageDecoder.createSource(resolved.file)
                resolved.uri != null -> ImageDecoder.createSource(context.contentResolver, resolved.uri)
                else -> return null
            }
            runCatching {
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val width = info.size.width.coerceAtLeast(1)
                    val height = info.size.height.coerceAtLeast(1)
                    val scale = maxDimension.toFloat() / maxOf(width, height).toFloat()
                    if (scale < 1f) {
                        decoder.setTargetSize(
                            (width * scale).toInt().coerceAtLeast(1),
                            (height * scale).toInt().coerceAtLeast(1),
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrNull()
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            storage.openInput(resolved, 0L).use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sampleSize = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            storage.openInput(resolved, 0L).use { BitmapFactory.decodeStream(it, null, opts) }
        }) ?: return null

        return try {
            val out = java.io.ByteArrayOutputStream()
            val quality = if (maxDimension > 600) 88 else 78
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeVideoThumbnail(resolved: ResolvedEntry, maxDimension: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            when {
                resolved.file != null -> retriever.setDataSource(resolved.file.absolutePath)
                resolved.uri != null -> retriever.setDataSource(context, resolved.uri)
                else -> return null
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    -1L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    maxDimension,
                    maxDimension,
                )
            } else {
                retriever.getFrameAtTime(-1L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private suspend fun io.ktor.server.routing.RoutingContext.transferDav(
        rawPath: String,
        move: Boolean,
    ) {
        val destinationHeader = call.request.headers["Destination"]
            ?: throw IllegalArgumentException("Header Destination wajib diisi.")
        val destinationUri = URI(destinationHeader)
        require(destinationUri.path.startsWith("/dav/") || destinationUri.path == "/dav") {
            "Destination harus berada di /dav."
        }
        val destination = destinationUri.path.removePrefix("/dav").trim('/')
        val overwrite = call.request.headers["Overwrite"]?.equals("T", ignoreCase = true) ?: true
        if (move) storage.move(rawPath, destination, overwrite)
        else storage.copy(rawPath, destination, overwrite)
        call.respond(HttpStatusCode.Created)
    }

    private suspend fun io.ktor.server.routing.RoutingContext.acceptChunk() {
        val uploadId = call.request.queryParameters["uploadId"].orEmpty()
        val path = call.request.queryParameters["path"].orEmpty()
        val index = call.request.queryParameters["index"]?.toIntOrNull()
            ?: throw IllegalArgumentException("index chunk tidak valid.")
        val total = call.request.queryParameters["total"]?.toIntOrNull()
            ?: throw IllegalArgumentException("total chunk tidak valid.")
        require(uploadId.matches(Regex("[A-Za-z0-9_-]{1,80}"))) { "uploadId tidak valid." }
        require(total in 1..1_000_000 && index in 0 until total) { "Rentang chunk tidak valid." }
        val length = call.request.headers[HttpHeaders.ContentLength]?.toLongOrNull()
        require(length == null || length in 0..MAX_CHUNK_BYTES) { "Ukuran chunk melebihi batas." }
        val state = uploads[uploadId]
        if (index == 0) {
            val staleBefore = System.currentTimeMillis() - 30 * 60 * 1000L
            uploads.entries.toList().forEach { (id, old) ->
                if (old.updatedAt < staleBefore) {
                    uploads.remove(id)
                    old.file.delete()
                }
            }
            if (state != null) {
                uploads.remove(uploadId)
                state.file.delete()
            }
            require(uploads.size < MAX_ACTIVE_UPLOADS) { "Terlalu banyak upload aktif." }
            val directTarget = withContext(Dispatchers.IO) { storage.resolveDirectTargetFile(path) }
            val directParent = directTarget?.parentFile?.takeIf { it.isDirectory }
            val tempFile = if (directParent != null) {
                File(directParent, ".dulpansr-part-${randomSuffix()}")
            } else {
                File(uploadCache, "upload-${randomSuffix()}.part")
            }
            val created = UploadState(
                file = tempFile,
                path = path,
                total = total,
                directTarget = if (directParent != null) directTarget else null,
            )
            uploads[uploadId] = created
        }
        val current = uploads[uploadId] ?: throw IllegalArgumentException("Chunk pertama harus memiliki index 0.")
        current.mutex.withLock {
            current.updatedAt = System.currentTimeMillis()
            require(current.path == path && current.total == total && current.nextIndex == index) {
                "Urutan atau metadata chunk tidak cocok."
            }
            try {
                val bytes = call.receive<ByteArray>()
                require(bytes.size.toLong() <= MAX_CHUNK_BYTES) { "Request body melebihi batas ukuran." }
                require(length == null || bytes.size.toLong() == length) { "Chunk tidak lengkap." }
                withContext(Dispatchers.IO) {
                    val output = if (index > 0) current.file.appendOutputStream()
                    else current.file.outputStream()
                    java.io.BufferedOutputStream(output, 256 * 1024).use { out ->
                        out.write(bytes)
                    }
                }
            } catch (error: Exception) {
                ServiceStatus.log("[Web ${requestSource(call)}] Gagal unggah $path: ${error.message ?: "error"}")
                uploads.remove(uploadId)
                current.file.delete()
                throw error
            }
            current.nextIndex += 1
            val completed = current.nextIndex == total
            if (completed) {
                try {
                    val fileSize = current.file.length()
                    val directTarget = current.directTarget
                    if (directTarget != null) {
                        withContext(Dispatchers.IO) {
                            if (directTarget.exists() && !directTarget.delete()) {
                                throw java.io.IOException("File tujuan tidak dapat ditimpa.")
                            }
                            if (!current.file.renameTo(directTarget)) {
                                current.file.inputStream().use { input ->
                                    storage.writeStreamAtomic(path, input, fileSize)
                                }
                            } else {
                                storage.notifyMediaScanner(path)
                            }
                        }
                    } else {
                        withContext(Dispatchers.IO) {
                            current.file.inputStream().use { input ->
                                storage.writeStreamAtomic(path, input, fileSize)
                            }
                        }
                    }
                    ServiceStatus.log("[Web ${requestSource(call)}] Unggah $path ($fileSize byte)")
                } finally {
                    uploads.remove(uploadId)
                    current.file.delete()
                }
            }
            call.respondJson(
                if (completed) HttpStatusCode.Created else HttpStatusCode.OK,
                JSONObject().put("ok", true).put("received", current.nextIndex).put("total", total)
                    .put("complete", completed),
            )
        }
    }

    private suspend fun io.ktor.server.routing.RoutingContext.serveAsset(path: String) {
        call.response.header(HttpHeaders.CacheControl, "no-store")
        val safePath = if (path.isBlank()) "index.html" else path
        if (safePath.split('/').any { it == "." || it == ".." || it.isBlank() }) {
            call.respond(HttpStatusCode.NotFound)
            return
        }
        val contentType = when (safePath.substringAfterLast('.', "").lowercase()) {
            "html" -> ContentType.Text.Html
            "css" -> ContentType.Text.CSS
            "js" -> ContentType.Application.JavaScript
            "svg" -> ContentType.Image.SVG
            "webmanifest" -> ContentType.parse("application/manifest+json")
            else -> ContentType.Application.OctetStream
        }
        val bytes = try {
            context.assets.open("web/$safePath").use { it.readBytes() }
        } catch (_: java.io.FileNotFoundException) {
            call.respond(HttpStatusCode.NotFound)
            return
        }
        call.respondBytes(bytes, contentType)
    }

    private suspend fun io.ktor.server.routing.RoutingContext.serveLauncherIcon(size: Int) {
        val drawable = requireNotNull(context.getDrawable(R.mipmap.ic_launcher)) {
            "Ikon aplikasi tidak tersedia."
        }
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        try {
            drawable.setBounds(0, 0, size, size)
            drawable.draw(Canvas(bitmap))
            val png = ByteArrayOutputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    "Ikon aplikasi tidak dapat dibuat."
                }
                output.toByteArray()
            }
            call.response.header(HttpHeaders.CacheControl, "public, max-age=86400")
            call.respondBytes(png, ContentType.Image.PNG)
        } finally {
            bitmap.recycle()
        }
    }

    private fun isLanRequest(call: ApplicationCall): Boolean {
        if (requestSource(call) == "Tunnel") return false
        val address = runCatching { InetAddress.getByName(call.request.local.remoteHost) }.getOrNull()
            ?: return false
        return address.isLoopbackAddress || address.isSiteLocalAddress || address.isLinkLocalAddress
    }

    private fun findLanTransferSession(token: String?): LanTransferSession? {
        if (token == null || token.length != LAN_TRANSFER_TOKEN_LENGTH ||
            token.any { !it.isLetterOrDigit() && it != '-' && it != '_' }
        ) return null
        val key = hashLanTransferToken(token)
        val session = lanTransferSessions[key] ?: return null
        if (session.expiresAt <= System.currentTimeMillis()) {
            lanTransferSessions.remove(key, session)
            return null
        }
        return session
    }

    private fun findShareLink(token: String?): ShareLink? {
        if (token == null || token.length != SHARE_TOKEN_LENGTH ||
            token.any { !it.isLetterOrDigit() && it != '-' && it != '_' }
        ) return null
        val key = hashShareToken(token)
        val share = shareLinks[key] ?: return null
        if (share.expiresAt <= System.currentTimeMillis()) {
            shareLinks.remove(key, share)
            return null
        }
        return share
    }

    private fun resolveSharedPath(share: ShareLink, relativePath: String): String {
        require(share.directory) { "Tautan ini tidak membagikan folder." }
        return (storage.normalize(share.path) + storage.normalize(relativePath)).joinToString("/")
    }

    private fun hashShareToken(token: String): String =
        Base64.getUrlEncoder().withoutPadding()
            .encodeToString(MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8)))

    private fun hashLanTransferToken(token: String): String =
        Base64.getUrlEncoder().withoutPadding()
            .encodeToString(MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8)))

    private suspend fun io.ktor.server.application.ApplicationCall.respondJson(
        status: HttpStatusCode,
        body: JSONObject? = null,
        error: String? = null,
    ) {
        val response = body ?: JSONObject().put("error", error ?: "Request gagal.")
        respondText(response.toString(), ContentType.Application.Json, status)
    }

    private suspend fun io.ktor.server.routing.RoutingContext.withErrors(block: suspend () -> Unit) {
        try {
            block()
        } catch (error: NoSuchElementException) {
            call.respondJson(HttpStatusCode.NotFound, error = error.message ?: "Tidak ditemukan.")
        } catch (error: IllegalArgumentException) {
            call.respondJson(HttpStatusCode.BadRequest, error = error.message ?: "Request tidak valid.")
        } catch (error: SecurityException) {
            call.respondJson(HttpStatusCode.Forbidden, error = error.message ?: "Akses ditolak.")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.e(TAG, "Cloud request failed.", error)
            if (!call.response.isCommitted) {
                call.respondJson(HttpStatusCode.InternalServerError, error = "Operasi gagal; periksa log aplikasi.")
            }
        }
    }

    private data class UploadState(
        val file: File,
        val path: String,
        val total: Int,
        val directTarget: File? = null,
        val mutex: Mutex = Mutex(),
        var nextIndex: Int = 0,
        @Volatile var updatedAt: Long = System.currentTimeMillis(),
    )

    private enum class LanTransferMode(val value: String) {
        SEND("send"),
        RECEIVE("receive"),
    }

    private data class LanTransferSession(
        val mode: LanTransferMode,
        val paths: List<String>,
        val destination: String,
        val expiresAt: Long,
        val uploadMutex: Mutex = Mutex(),
    )

    private data class ShareLink(
        val path: String,
        val name: String,
        val directory: Boolean,
        val expiresAt: Long,
    )

    private data class GuestSession(
        val guestId: String,
        val expiresAt: Long,
    )

    companion object {
        private fun requestSource(call: ApplicationCall): String {
            val h = call.request.headers
            return if (
                h["CF-Connecting-IP"] != null ||
                h["CF-Ray"] != null ||
                h["X-Forwarded-For"] != null
            ) "Tunnel" else "Lokal"
        }

        private const val TAG = "PersonalMiniCloud"
        private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "m4v", "mkv", "avi", "3gp", "webm")
        private const val MAX_CHUNK_BYTES = 32L * 1024 * 1024
        private const val MAX_JSON_BYTES = 16 * 1024L
        private const val MAX_ACTIVE_UPLOADS = 10
        private const val LOCAL_SERVER_PORT = 8080
        private const val LAN_TRANSFER_TTL_MS = 60 * 60 * 1_000L
        private const val MAX_LAN_TRANSFER_SESSIONS = 8
        private const val MAX_LAN_TRANSFER_FILES = 20
        private const val LAN_TRANSFER_TOKEN_LENGTH = 43
        private const val SHARE_TTL_MS = 60 * 60 * 1_000L
        private const val SHARE_TOKEN_BYTES = 32
        private const val SHARE_TOKEN_LENGTH = 43
        private const val MAX_ACTIVE_SHARE_LINKS = 128
        private const val LAN_TRANSFER_TOKEN_HEADER = "X-Lan-Transfer-Token"
        private const val LAN_TRANSFER_NAME_HEADER = "X-Lan-Transfer-Name"
        private const val QR_IMAGE_SIZE = 448
        private const val SESSION_COOKIE_NAME = "dulpansr_session"
        private const val GUEST_SESSION_COOKIE_NAME = "dulpansr_guest_session"
        private const val SESSION_PREFERENCES_NAME = "dulpansr_drive_sessions"
        private const val SESSION_TTL_SECONDS = 360L * 60
        private const val SESSION_TTL_MS = SESSION_TTL_SECONDS * 1_000L
        private const val GUEST_SESSION_TTL_SECONDS = 360L * 60
        private const val GUEST_SESSION_TTL_MS = GUEST_SESSION_TTL_SECONDS * 1_000L
        private val random = SecureRandom()
        private val activeSessions = ConcurrentHashMap<String, Long>()
        private object GuestAuthAttemptLimiter {
            private const val WINDOW_MS = 5 * 60 * 1000L
            private const val BLOCK_MS = 60 * 1000L
            private const val MAX_FAILURES = 5
            private var windowStartedAt = 0L
            private var blockedUntil = 0L
            private var failures = 0

            @Synchronized
            fun canAttempt(): Boolean {
                val now = System.currentTimeMillis()
                if (now < blockedUntil) return false
                if (blockedUntil > 0L) {
                    blockedUntil = 0L
                    windowStartedAt = now
                    failures = 0
                }
                if (windowStartedAt == 0L || now - windowStartedAt >= WINDOW_MS) {
                    windowStartedAt = now
                    failures = 0
                }
                return true
            }

            @Synchronized
            fun recordFailure() {
                val now = System.currentTimeMillis()
                if (windowStartedAt == 0L || now - windowStartedAt >= WINDOW_MS) {
                    windowStartedAt = now
                    failures = 0
                }
                failures += 1
                if (failures >= MAX_FAILURES) blockedUntil = now + BLOCK_MS
            }

            @Synchronized
            fun recordSuccess() {
                windowStartedAt = System.currentTimeMillis()
                failures = 0
                blockedUntil = 0L
            }
        }

        private object AuthAttemptLimiter {
            private const val WINDOW_MS = 5 * 60 * 1000L
            private const val BLOCK_MS = 60 * 1000L
            private const val MAX_FAILURES = 5
            private var windowStartedAt = 0L
            private var blockedUntil = 0L
            private var failures = 0

            @Synchronized
            fun canAttempt(): Boolean {
                val now = System.currentTimeMillis()
                if (now < blockedUntil) return false
                if (blockedUntil > 0L) {
                    blockedUntil = 0L
                    failures = 0
                    windowStartedAt = now
                }
                if (now - windowStartedAt >= WINDOW_MS) {
                    windowStartedAt = now
                    failures = 0
                }
                return true
            }

            @Synchronized
            fun recordFailure() {
                val now = System.currentTimeMillis()
                if (now - windowStartedAt >= WINDOW_MS) {
                    windowStartedAt = now
                    failures = 0
                }
                failures += 1
                if (failures >= MAX_FAILURES) blockedUntil = now + BLOCK_MS
            }

            @Synchronized
            fun recordSuccess() {
                failures = 0
                blockedUntil = 0L
                windowStartedAt = System.currentTimeMillis()
            }
        }

        private fun parseRange(header: String, size: Long): LongRange? {
            if (size <= 0 || !header.startsWith("bytes=")) return null
            val spec = header.removePrefix("bytes=").substringBefore(',')
            val startText = spec.substringBefore('-', "")
            val endText = spec.substringAfter('-', "")
            return if (startText.isEmpty()) {
                val suffix = endText.toLongOrNull()?.takeIf { it > 0 } ?: return null
                (size - suffix.coerceAtMost(size))..(size - 1)
            } else {
                val start = startText.toLongOrNull()?.takeIf { it in 0 until size } ?: return null
                val end = endText.toLongOrNull()?.coerceAtMost(size - 1) ?: (size - 1)
                if (end < start) null else start..end
            }
        }

        private fun copyRange(input: InputStream, output: java.io.OutputStream, length: Long): Long {
            val buffer = ByteArray(256 * 1024)
            var remaining = length
            var copied = 0L
            while (remaining > 0L) {
                val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                val read = input.read(buffer, 0, toRead)
                if (read < 0) break
                copied += read
                remaining -= read
                output.write(buffer, 0, read)
            }
            return copied
        }

        private fun copyLimited(input: InputStream, output: java.io.OutputStream, limit: Long): Long {
            val buffer = ByteArray(64 * 1024)
            var copied = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                copied += read
                require(copied <= limit) { "Request body melebihi batas ukuran." }
                output.write(buffer, 0, read)
            }
            return copied
        }

        private suspend fun drainRequestBody(call: ApplicationCall) {
            val hasLength = (call.request.headers[HttpHeaders.ContentLength]?.toLongOrNull() ?: 0L) > 0L
            val chunked = call.request.headers[HttpHeaders.TransferEncoding]?.isNotBlank() == true
            if (!hasLength && !chunked) return
            withContext(Dispatchers.IO) {
                call.receiveStream().use { input ->
                    val buffer = ByteArray(8 * 1024)
                    var total = 0L
                    while (total < 64 * 1024L) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                    }
                }
            }
        }

        private fun readTextLimited(input: InputStream, limit: Long): String =
            input.use {
                val output = java.io.ByteArrayOutputStream()
                copyLimited(it, output, limit)
                output.toString(Charsets.UTF_8.name())
            }

        private fun encodePathSegment(value: String): String =
            java.net.URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

        private fun xmlEscape(value: String): String = value
            .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&apos;")

        private fun httpDate(epochMillis: Long): String =
            java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME.format(
                java.time.Instant.ofEpochMilli(epochMillis).atZone(java.time.ZoneOffset.UTC),
            )

        private fun isoDate(epochMillis: Long): String =
            java.time.format.DateTimeFormatter.ISO_INSTANT.format(
                java.time.Instant.ofEpochMilli(epochMillis),
            )

        private fun randomSuffix(): String = ByteArray(12).also(random::nextBytes)
            .joinToString("") { "%02x".format(it) }
    }
}

private fun File.appendOutputStream() = java.io.FileOutputStream(this, true)
