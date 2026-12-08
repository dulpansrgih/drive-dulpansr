package co.dulpansr.minicloud

import android.content.Context
import android.util.Log
import kotlinx.coroutines.runBlocking
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executors

class FtpServer(private val context: Context, val port: Int = DEFAULT_PORT) {
    private val vault = EnvVault.shared(context)
    private val storage = CloudStorage(context)
    private val executor = Executors.newCachedThreadPool()
    @Volatile
    private var serverSocket: ServerSocket? = null
    @Volatile
    private var running = false

    fun start() {
        if (running) return
        val socket = ServerSocket(port, 32, InetAddress.getByName("0.0.0.0"))
        serverSocket = socket
        running = true
        executor.execute {
            while (running) {
                try {
                    val client = socket.accept()
                    executor.execute { handleClient(client) }
                } catch (_: Exception) {
                    if (running) Log.w(TAG, "FTP accept loop interrupted.")
                }
            }
        }
        Log.i(TAG, "FTP server listening on port $port")
    }

    fun stop() {
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        executor.shutdownNow()
    }

    private fun handleClient(socket: Socket) {
        socket.use { control ->
            control.soTimeout = 0
            val reader = BufferedReader(InputStreamReader(control.getInputStream(), Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(control.getOutputStream(), Charsets.UTF_8))

            fun send(line: String) {
                writer.write(line)
                writer.write("\r\n")
                writer.flush()
            }

            var username: String? = null
            var authenticated = false
            var currentDir = ""
            var passiveServer: ServerSocket? = null
            var restartOffset = 0L
            var renameFrom: String? = null

            fun closePassive() {
                runCatching { passiveServer?.close() }
                passiveServer = null
            }

            fun openDataSocket(): Socket? {
                val pasv = passiveServer ?: return null
                return try {
                    pasv.soTimeout = 30_000
                    pasv.accept()
                } finally {
                    closePassive()
                }
            }

            try {
                send("220 Dulpansr Drive FTP Ready")
                while (running) {
                    val rawLine = reader.readLine() ?: break
                    val spaceIdx = rawLine.indexOf(' ')
                    val cmd = (if (spaceIdx >= 0) rawLine.substring(0, spaceIdx) else rawLine)
                        .trim().uppercase(Locale.ROOT)
                    val arg = if (spaceIdx >= 0) rawLine.substring(spaceIdx + 1) else ""

                    when (cmd) {
                        "USER" -> {
                            username = arg.trim()
                            authenticated = false
                            send("331 Password required (format: PASSWORD#PIN)")
                        }
                        "PASS" -> {
                            if (username == null) {
                                send("503 Login with USER first.")
                                continue
                            }
                            val delimiter = arg.lastIndexOf('#')
                            val ok = if (delimiter > 0 && delimiter < arg.length - 1) {
                                val password = arg.substring(0, delimiter)
                                val pin = arg.substring(delimiter + 1)
                                runCatching { runBlocking { vault.verify(password, pin) } }.getOrDefault(false)
                            } else {
                                false
                            }
                            if (ok) {
                                authenticated = true
                                send("230 Login successful.")
                            } else {
                                authenticated = false
                                send("530 Login incorrect.")
                            }
                        }
                        "SYST" -> send("215 UNIX Type: L8")
                        "FEAT" -> {
                            send("211-Features:")
                            send(" UTF8")
                            send(" SIZE")
                            send(" MDTM")
                            send(" REST STREAM")
                            send(" PASV")
                            send(" EPSV")
                            send(" MFMT")
                            send(" MLST type*;size*;modify*;")
                            send("211 End")
                        }
                        "OPTS" -> {
                            if (arg.trim().uppercase(Locale.ROOT).startsWith("UTF8")) {
                                send("200 UTF8 mode enabled.")
                            } else {
                                send("502 Option not supported.")
                            }
                        }
                        "NOOP" -> send("200 OK.")
                        "QUIT" -> {
                            send("221 Goodbye.")
                            break
                        }
                        else -> {
                            if (!authenticated) {
                                send("530 Please login with USER and PASS.")
                                continue
                            }
                            when (cmd) {
                                "PWD", "XPWD" -> send("257 \"/${currentDir}\" is current directory.")
                                "TYPE" -> send("200 Type set to ${arg.trim()}.")
                                "MODE" -> send("200 Mode set to ${arg.trim()}.")
                                "STRU" -> send("200 Structure set to ${arg.trim()}.")
                                "ALLO" -> send("200 ALLO command ignored.")
                                "MFMT" -> send("213 ${arg.trim()}")
                                "CWD", "XCWD" -> {
                                    val target = resolveFtpPath(currentDir, arg)
                                    val entry = runCatching { storage.entry(target) }.getOrNull()
                                    if (entry != null && entry.directory) {
                                        currentDir = entry.path
                                        send("250 Directory changed to /${currentDir}")
                                    } else {
                                        send("550 Directory not found.")
                                    }
                                }
                                "CDUP", "XCUP" -> {
                                    currentDir = CloudStorage.parentPath(currentDir)
                                    send("250 Directory changed to /${currentDir}")
                                }
                                "PASV" -> {
                                    closePassive()
                                    val dataServer = ServerSocket(0, 8, control.localAddress)
                                    passiveServer = dataServer
                                    val hostBytes = control.localAddress.address
                                    val p1 = dataServer.localPort / 256
                                    val p2 = dataServer.localPort % 256
                                    val addr = "${hostBytes[0].toInt() and 0xFF},${hostBytes[1].toInt() and 0xFF}," +
                                        "${hostBytes[2].toInt() and 0xFF},${hostBytes[3].toInt() and 0xFF},$p1,$p2"
                                    send("227 Entering Passive Mode ($addr).")
                                }
                                "EPSV" -> {
                                    closePassive()
                                    val dataServer = ServerSocket(0, 8, control.localAddress)
                                    passiveServer = dataServer
                                    send("229 Entering Extended Passive Mode (|||${dataServer.localPort}|).")
                                }
                                "REST" -> {
                                    val offset = arg.trim().toLongOrNull()
                                    if (offset != null && offset >= 0L) {
                                        restartOffset = offset
                                        send("350 Restarting at $offset.")
                                    } else {
                                        send("501 Invalid REST offset.")
                                    }
                                }
                                "SIZE" -> {
                                    val target = resolveFtpPath(currentDir, arg)
                                    val entry = runCatching { storage.entry(target) }.getOrNull()
                                    if (entry != null && !entry.directory) {
                                        send("213 ${entry.size}")
                                    } else {
                                        send("550 File not found.")
                                    }
                                }
                                "MDTM" -> {
                                    val target = resolveFtpPath(currentDir, arg)
                                    val entry = runCatching { storage.entry(target) }.getOrNull()
                                    if (entry != null && entry.modified > 0L) {
                                        send("213 ${MDTM_FORMAT.format(Instant.ofEpochMilli(entry.modified))}")
                                    } else {
                                        send("550 File not found.")
                                    }
                                }
                                "LIST", "NLST" -> {
                                    val cleanArg = arg.trim().let {
                                        if (it.startsWith("-")) it.substringAfter(' ', "") else it
                                    }
                                    val target = resolveFtpPath(currentDir, cleanArg)
                                    val items = runCatching { storage.list(target) }.getOrNull()
                                    if (items == null) {
                                        closePassive()
                                        send("550 Failed to list directory.")
                                        continue
                                    }
                                    send("150 Opening data connection for directory listing.")
                                    val data = openDataSocket()
                                    if (data == null) {
                                        send("425 Can't open data connection.")
                                        continue
                                    }
                                    data.use { conn ->
                                        val out = BufferedWriter(OutputStreamWriter(conn.getOutputStream(), Charsets.UTF_8))
                                        items.forEach { item ->
                                            val line = if (cmd == "NLST") item.name else formatUnixListLine(item)
                                            out.write(line)
                                            out.write("\r\n")
                                        }
                                        out.flush()
                                    }
                                    send("226 Directory send OK.")
                                }
                                "MLSD" -> {
                                    val target = resolveFtpPath(currentDir, arg)
                                    val items = runCatching { storage.list(target) }.getOrNull()
                                    if (items == null) {
                                        closePassive()
                                        send("550 Failed to list directory.")
                                        continue
                                    }
                                    send("150 Opening data connection for MLSD.")
                                    val data = openDataSocket()
                                    if (data == null) {
                                        send("425 Can't open data connection.")
                                        continue
                                    }
                                    data.use { conn ->
                                        val out = BufferedWriter(OutputStreamWriter(conn.getOutputStream(), Charsets.UTF_8))
                                        items.forEach { item ->
                                            val type = if (item.directory) "dir" else "file"
                                            val modify = if (item.modified > 0L) {
                                                "modify=${MDTM_FORMAT.format(Instant.ofEpochMilli(item.modified))};"
                                            } else ""
                                            val sizePart = if (!item.directory) "size=${item.size};" else ""
                                            out.write("type=$type;$sizePart$modify ${item.name}\r\n")
                                        }
                                        out.flush()
                                    }
                                    send("226 Directory send OK.")
                                }
                                "RETR" -> {
                                    val offset = restartOffset
                                    restartOffset = 0L
                                    val target = resolveFtpPath(currentDir, arg)
                                    val resolved = runCatching { storage.resolveEntry(target) }.getOrNull()
                                    if (resolved == null || resolved.entry.directory) {
                                        closePassive()
                                        send("550 File not found.")
                                        continue
                                    }
                                    send("150 Opening data connection for ${resolved.entry.name}.")
                                    val data = openDataSocket()
                                    if (data == null) {
                                        send("425 Can't open data connection.")
                                        continue
                                    }
                                    try {
                                        data.use { conn ->
                                            conn.soTimeout = 0
                                            storage.openInput(resolved, offset).use { input ->
                                                conn.getOutputStream().use { output ->
                                                    input.copyTo(output, bufferSize = 64 * 1024)
                                                }
                                            }
                                        }
                                        ServiceStatus.log("[FTP Lokal] Unduh ${resolved.entry.path} (${resolved.entry.size} byte)")
                                        send("226 Transfer complete.")
                                    } catch (_: Exception) {
                                        send("426 Connection closed; transfer aborted.")
                                    }
                                }
                                "STOR" -> {
                                    restartOffset = 0L
                                    val target = resolveFtpPath(currentDir, arg)
                                    send("150 Ok to send data.")
                                    val data = openDataSocket()
                                    if (data == null) {
                                        send("425 Can't open data connection.")
                                        continue
                                    }
                                    try {
                                        val bytes = data.use { conn ->
                                            conn.soTimeout = 0
                                            runCatching { conn.receiveBufferSize = 256 * 1024 }
                                            conn.getInputStream().use { input ->
                                                storage.writeStreamAtomic(target, input)
                                            }
                                        }
                                        ServiceStatus.log("[FTP Lokal] Unggah $target ($bytes byte)")
                                        send("226 Transfer complete.")
                                    } catch (error: Exception) {
                                        ServiceStatus.log("[FTP Lokal] Gagal unggah $target: ${error.message ?: "error"}")
                                        send("550 Failed to write file.")
                                    }
                                }
                                "APPE" -> {
                                    restartOffset = 0L
                                    val target = resolveFtpPath(currentDir, arg)
                                    send("150 Ok to append data.")
                                    val data = openDataSocket()
                                    if (data == null) {
                                        send("425 Can't open data connection.")
                                        continue
                                    }
                                    try {
                                        data.use { conn ->
                                            conn.getInputStream().use { input ->
                                                storage.openOutput(target, append = true).use { output ->
                                                    input.copyTo(output, bufferSize = 64 * 1024)
                                                }
                                            }
                                        }
                                        storage.notifyMediaScanner(target)
                                        send("226 Transfer complete.")
                                    } catch (_: Exception) {
                                        send("550 Failed to append file.")
                                    }
                                }
                                "DELE", "RMD", "XRMD" -> {
                                    val target = resolveFtpPath(currentDir, arg)
                                    if (runCatching { storage.delete(target) }.isSuccess) {
                                        send("250 Deleted.")
                                    } else {
                                        send("550 Delete failed.")
                                    }
                                }
                                "MKD", "XMKD" -> {
                                    val target = resolveFtpPath(currentDir, arg)
                                    if (runCatching { storage.createDirectory(target) }.isSuccess) {
                                        send("257 \"/$target\" created.")
                                    } else {
                                        send("550 Create directory failed.")
                                    }
                                }
                                "RNFR" -> {
                                    val target = resolveFtpPath(currentDir, arg)
                                    if (runCatching { storage.entry(target) }.isSuccess) {
                                        renameFrom = target
                                        send("350 Ready for RNTO.")
                                    } else {
                                        renameFrom = null
                                        send("550 File not found.")
                                    }
                                }
                                "RNTO" -> {
                                    val from = renameFrom
                                    renameFrom = null
                                    if (from == null) {
                                        send("503 Bad sequence of commands.")
                                        continue
                                    }
                                    val to = resolveFtpPath(currentDir, arg)
                                    if (runCatching { storage.move(from, to, overwrite = true) }.isSuccess) {
                                        storage.notifyMediaScanner(to)
                                        send("250 Rename successful.")
                                    } else {
                                        send("550 Rename failed.")
                                    }
                                }
                                else -> send("502 Command not implemented.")
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Client disconnected or timed out.
            } finally {
                closePassive()
            }
        }
    }

    private fun resolveFtpPath(currentDir: String, rawArg: String): String {
        val trimmed = rawArg.trim()
        val combined = when {
            trimmed.isEmpty() || trimmed == "." -> currentDir
            trimmed.startsWith("/") -> trimmed.trimStart('/')
            currentDir.isEmpty() -> trimmed
            else -> "$currentDir/$trimmed"
        }
        val stack = mutableListOf<String>()
        combined.split('/').forEach { segment ->
            when (segment) {
                "", "." -> Unit
                ".." -> if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
                else -> stack += segment
            }
        }
        return stack.joinToString("/")
    }

    private fun formatUnixListLine(entry: CloudEntry): String {
        val perms = if (entry.directory) "drwxr-xr-x" else "-rw-r--r--"
        val size = if (entry.directory) 0L else entry.size
        val date = LIST_FORMAT.format(Instant.ofEpochMilli(entry.modified.coerceAtLeast(0L)))
        return "$perms 1 owner group $size $date ${entry.name}"
    }

    companion object {
        const val DEFAULT_PORT = 2121
        private const val TAG = "DulpansrFtp"
        private val MDTM_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss", Locale.US)
            .withZone(ZoneOffset.UTC)
        private val LIST_FORMAT = DateTimeFormatter.ofPattern("MMM dd HH:mm", Locale.US)
            .withZone(ZoneOffset.UTC)

        fun localIpAddress(): String? =
            runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                    .filter { it.isUp && !it.isLoopback }
                val ipv4Addresses = interfaces.flatMap { networkInterface ->
                    networkInterface.inetAddresses.toList()
                        .filterIsInstance<Inet4Address>()
                        .filter { !it.isLoopbackAddress && !it.isAnyLocalAddress }
                        .map { networkInterface.name to it }
                }
                ipv4Addresses.firstOrNull {
                    it.first.startsWith("wlan", ignoreCase = true) && it.second.isSiteLocalAddress
                }?.second?.hostAddress
                    ?: ipv4Addresses.firstOrNull { it.second.isSiteLocalAddress }?.second?.hostAddress
            }.getOrNull()
    }
}
