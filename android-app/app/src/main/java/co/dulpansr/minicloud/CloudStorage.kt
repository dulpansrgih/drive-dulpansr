package co.dulpansr.minicloud

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.os.SystemClock
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.FilterOutputStream
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class CloudEntry(
    val name: String,
    val path: String,
    val directory: Boolean,
    val size: Long,
    val modified: Long,
    val mimeType: String,
)

data class ResolvedEntry(
    val entry: CloudEntry,
    internal val file: File? = null,
    internal val uri: Uri? = null,
)

class CloudStorage(private val context: Context) {
    private fun root() = AppConfig.storageRoot(context)

    fun normalize(rawPath: String): List<String> {
        val result = mutableListOf<String>()
        rawPath.split('/').forEach { encoded ->
            if (encoded.isEmpty()) return@forEach
            val segment = encoded
            require(segment != "." && segment != "..") { "Jalur file tidak valid." }
            require(!segment.contains('/') && !segment.contains('\\') && !segment.contains('\u0000')) {
                "Nama file tidak valid."
            }
            result += segment
        }
        return result
    }

    private fun volumeMountName(volume: AppConfig.StorageVolumeInfo): String =
        volume.label.replace('/', '-').ifBlank { volume.id }

    private fun resolveManagedFile(rawPath: String): File? {
        if (AppConfig.isAllVolumesSelected(context)) {
            val segments = normalize(rawPath)
            if (segments.isEmpty()) return null
            val volume = AppConfig.storageVolumes(context).firstOrNull {
                volumeMountName(it).equals(segments.first(), ignoreCase = true) ||
                    it.id.equals(segments.first(), ignoreCase = true)
            } ?: throw NoSuchElementException("Memori tidak ditemukan.")
            val rootCanonical = volume.directory.canonicalFile
            val rest = segments.drop(1)
            val target = if (rest.isEmpty()) {
                rootCanonical
            } else {
                File(rootCanonical, rest.joinToString(File.separator))
            }
            val targetCanonical = target.canonicalFile
            val rootPrefix = rootCanonical.path.let { if (it.endsWith(File.separator)) it else it + File.separator }
            require(targetCanonical == rootCanonical || targetCanonical.path.startsWith(rootPrefix)) {
                "Jalur file tidak valid."
            }
            return targetCanonical
        }
        val managedRoot = AppConfig.managedDirectory(context) ?: return null
        val segments = normalize(rawPath)
        val rootCanonical = managedRoot.canonicalFile
        val target = if (segments.isEmpty()) {
            rootCanonical
        } else {
            File(rootCanonical, segments.joinToString(File.separator))
        }
        val targetCanonical = target.canonicalFile
        val rootPrefix = rootCanonical.path.let { if (it.endsWith(File.separator)) it else it + File.separator }
        require(targetCanonical == rootCanonical || targetCanonical.path.startsWith(rootPrefix)) {
            "Jalur file tidak valid."
        }
        return targetCanonical
    }

    private fun mimeTypeForName(name: String, isDirectory: Boolean): String {
        if (isDirectory) return DocumentsContract.Document.MIME_TYPE_DIR
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext.isEmpty()) return "application/octet-stream"
        KNOWN_MIME_TYPES[ext]?.let { return it }
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    fun resolve(rawPath: String): DocumentFile? {
        resolveManagedFile(rawPath)?.let { file ->
            return if (file.exists()) DocumentFile.fromFile(file) else null
        }
        var current = root()
        normalize(rawPath).forEach { segment ->
            current = current.findFile(segment) ?: return null
        }
        return current
    }

    fun require(rawPath: String): DocumentFile =
        resolve(rawPath) ?: throw NoSuchElementException("File atau folder tidak ditemukan.")

    fun list(rawPath: String): List<CloudEntry> {
        val prefix = normalize(rawPath).joinToString("/")
        val namespace = listingCacheNamespace()
        val key = "$namespace\u0000$prefix"
        val now = SystemClock.elapsedRealtime()
        listingCache[key]?.let { cached ->
            if (now - cached.cachedAt < LISTING_CACHE_TTL_MS) return cached.entries
            listingCache.remove(key, cached)
        }

        val entries = queryList(rawPath, prefix)
        if (entries.size <= MAX_CACHED_LISTING_ENTRIES) {
            if (listingCache.size >= MAX_CACHED_LISTINGS) {
                listingCache.entries.removeIf { now - it.value.cachedAt >= LISTING_CACHE_TTL_MS }
            }
            if (listingCache.size < MAX_CACHED_LISTINGS) {
                listingCache[key] = CachedListing(now, entries)
            }
        }
        return entries
    }

    private fun queryList(rawPath: String, prefix: String): List<CloudEntry> {
        if (prefix.isEmpty() && AppConfig.isAllVolumesSelected(context)) {
            return AppConfig.storageVolumes(context).map { volume ->
                val mountName = volumeMountName(volume)
                CloudEntry(
                    name = mountName,
                    path = mountName,
                    directory = true,
                    size = 0L,
                    modified = volume.directory.lastModified(),
                    mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
                )
            }
        }
        resolveManagedFile(rawPath)?.let { folder ->
            if (!folder.exists()) throw NoSuchElementException("File atau folder tidak ditemukan.")
            require(folder.isDirectory) { "Path bukan folder." }
            val children = folder.listFiles() ?: emptyArray()
            return children.map { child ->
                val name = child.name
                val directory = child.isDirectory
                val path = listOf(prefix, name).filter(String::isNotEmpty).joinToString("/")
                CloudEntry(
                    name = name,
                    path = path,
                    directory = directory,
                    size = if (!directory) child.length() else 0L,
                    modified = child.lastModified(),
                    mimeType = mimeTypeForName(name, directory),
                )
            }.sortedWith(compareBy<CloudEntry> { !it.directory }.thenBy { it.name.lowercase(Locale.ROOT) })
        }
        val folder = require(rawPath)
        require(folder.isDirectory) { "Path bukan folder." }
        val treeUri = AppConfig.storageUri(context)
        val entries = if (treeUri != null && AppConfig.managedDirectory(context) == null) {
            val documentId = DocumentsContract.getDocumentId(folder.uri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            )
            val cursor = context.contentResolver.query(childrenUri, projection, null, null, null)
                ?: throw IllegalStateException("Daftar isi folder tidak dapat dibaca.")
            cursor.use {
                val nameIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modifiedIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                buildList {
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(nameIndex).orEmpty()
                        val mimeType = cursor.getString(mimeIndex) ?: "application/octet-stream"
                        val directory = mimeType == DocumentsContract.Document.MIME_TYPE_DIR
                        val path = listOf(prefix, name).filter(String::isNotEmpty).joinToString("/")
                        add(
                            CloudEntry(
                                name = name,
                                path = path,
                                directory = directory,
                                size = if (!directory && sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                                    cursor.getLong(sizeIndex)
                                } else {
                                    0L
                                },
                                modified = if (modifiedIndex >= 0 && !cursor.isNull(modifiedIndex)) {
                                    cursor.getLong(modifiedIndex)
                                } else {
                                    0L
                                },
                                mimeType = mimeType,
                            ),
                        )
                    }
                }
            }
        } else {
            folder.listFiles().map { child ->
                val name = child.name.orEmpty()
                val path = listOf(prefix, name).filter(String::isNotEmpty).joinToString("/")
                CloudEntry(
                    name = name,
                    path = path,
                    directory = child.isDirectory,
                    size = if (child.isFile) child.length() else 0L,
                    modified = child.lastModified(),
                    mimeType = child.type ?: "application/octet-stream",
                )
            }
        }
        return entries.sortedWith(compareBy<CloudEntry> { !it.directory }.thenBy { it.name.lowercase(Locale.ROOT) })
    }

    fun createDirectory(rawPath: String) {
        val segments = normalize(rawPath)
        require(segments.isNotEmpty()) { "Nama folder tidak boleh kosong." }
        val parent = resolve(segments.dropLast(1).joinToString("/"))
            ?: throw NoSuchElementException("Folder induk tidak ditemukan.")
        require(parent.isDirectory) { "Folder induk tidak valid." }
        require(parent.findFile(segments.last()) == null) { "Nama tersebut sudah digunakan." }
        requireNotNull(parent.createDirectory(segments.last())) { "Folder tidak dapat dibuat." }
        invalidateListingCache()
    }

    fun delete(rawPath: String) {
        val segments = normalize(rawPath)
        require(segments.isNotEmpty()) { "Folder root tidak dapat dihapus." }
        require(!(AppConfig.isAllVolumesSelected(context) && segments.size == 1)) {
            "Memori utama tidak dapat dihapus."
        }
        deleteDocument(require(rawPath))
    }

    fun rename(rawPath: String, newName: String) {
        val segments = normalize(rawPath)
        require(!(AppConfig.isAllVolumesSelected(context) && segments.size <= 1)) {
            "Memori utama tidak dapat diubah namanya."
        }
        require(newName.isNotBlank() && newName !in setOf(".", "..")) { "Nama baru tidak valid." }
        require(!newName.contains('/') && !newName.contains('\\')) { "Nama baru tidak valid." }
        val document = require(rawPath)
        require(document.renameTo(newName)) { "File atau folder gagal diganti nama." }
        invalidateListingCache()
    }

    fun openInput(rawPath: String): InputStream {
        return openInput(resolveEntry(rawPath), 0L)
    }

    fun openInput(resolved: ResolvedEntry, startOffset: Long = 0L): InputStream {
        require(!resolved.entry.directory) { "Path bukan file." }
        resolved.file?.let { file ->
            val stream = FileInputStream(file)
            if (startOffset > 0L) {
                try {
                    stream.channel.position(startOffset)
                } catch (error: Exception) {
                    stream.close()
                    throw error
                }
            }
            return stream
        }
        val uri = resolved.uri ?: throw IllegalStateException("File tidak dapat dibaca.")
        if (uri.scheme == "file") {
            val stream = FileInputStream(requireNotNull(uri.path))
            if (startOffset > 0L) {
                try {
                    stream.channel.position(startOffset)
                } catch (error: Exception) {
                    stream.close()
                    throw error
                }
            }
            return stream
        }
        if (startOffset > 0L) {
            val pfd = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
            if (pfd != null) {
                val stream = ParcelFileDescriptor.AutoCloseInputStream(pfd)
                val positioned = runCatching {
                    stream.channel.position(startOffset)
                    true
                }.getOrDefault(false)
                if (positioned) return stream
                runCatching { stream.close() }
            }
        }
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("File tidak dapat dibaca.")
        if (startOffset > 0L) {
            var remaining = startOffset
            while (remaining > 0L) {
                val skipped = stream.skip(remaining)
                if (skipped > 0L) remaining -= skipped
                else if (stream.read() == -1) break
                else remaining--
            }
        }
        return stream
    }

    fun openOutput(rawPath: String, append: Boolean = false): OutputStream {
        val segments = normalize(rawPath)
        require(segments.isNotEmpty()) { "Path file tidak valid." }
        invalidateListingCache()
        resolveManagedFile(rawPath)?.let { targetFile ->
            val parentFile = targetFile.parentFile
                ?: throw NoSuchElementException("Folder tujuan tidak ditemukan.")
            if (!parentFile.isDirectory) {
                throw NoSuchElementException("Folder tujuan tidak ditemukan.")
            }
            if (targetFile.exists()) {
                require(targetFile.isFile) { "Nama tujuan sudah digunakan oleh folder." }
            }
            return invalidatingOutput(FileOutputStream(targetFile, append))
        }
        val parent = resolve(segments.dropLast(1).joinToString("/"))
            ?: throw NoSuchElementException("Folder tujuan tidak ditemukan.")
        require(parent.isDirectory) { "Folder tujuan tidak valid." }
        val fileName = segments.last()
        var target = parent.findFile(fileName)
        if (target == null) {
            val mimeType = mimeTypeForName(fileName, isDirectory = false)
            target = parent.createFile(mimeType, fileName)
                ?: throw IllegalStateException("File tidak dapat dibuat.")
            if (target.name != fileName) {
                target.renameTo(fileName)
            }
        }
        require(target.isFile) { "Nama tujuan sudah digunakan oleh folder." }
        if (target.uri.scheme == "file") {
            return invalidatingOutput(FileOutputStream(requireNotNull(target.uri.path), append))
        }
        val mode = if (append) "wa" else "wt"
        return invalidatingOutput(
            context.contentResolver.openOutputStream(target.uri, mode)
                ?: throw IllegalStateException("File tidak dapat ditulis."),
        )
    }

    fun resolveDirectTargetFile(rawPath: String): File? = resolveManagedFile(rawPath)

    fun writeStreamAtomic(rawPath: String, input: InputStream, expectedLength: Long? = null): Long {
        val segments = normalize(rawPath)
        require(segments.isNotEmpty()) { "Path file tidak valid." }
        resolveManagedFile(rawPath)?.let { targetFile ->
            val parentFile = targetFile.parentFile
                ?: throw NoSuchElementException("Folder tujuan tidak ditemukan.")
            if (!parentFile.isDirectory) {
                throw NoSuchElementException("Folder tujuan tidak ditemukan.")
            }
            if (targetFile.exists()) {
                require(targetFile.isFile) { "Nama tujuan sudah digunakan oleh folder." }
            }
            val tempFile = File(parentFile, ".dulpansr-tmp-${System.nanoTime()}")
            var copied = 0L
            try {
                FileOutputStream(tempFile).use { output ->
                    copied = input.copyTo(output, bufferSize = 64 * 1024)
                    output.fd.sync()
                }
                if (expectedLength != null && copied != expectedLength) {
                    throw java.io.IOException("Transfer tidak lengkap ($copied dari $expectedLength byte).")
                }
                if (targetFile.exists() && !targetFile.delete()) {
                    throw java.io.IOException("File tujuan tidak dapat ditimpa.")
                }
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.inputStream().use { src ->
                        FileOutputStream(targetFile).use { dst -> src.copyTo(dst, bufferSize = 64 * 1024) }
                    }
                    tempFile.delete()
                }
                notifyMediaScanner(rawPath)
                invalidateListingCache()
                return copied
            } catch (error: Exception) {
                tempFile.delete()
                invalidateListingCache()
                throw error
            }
        }
        var copied = 0L
        try {
            openOutput(rawPath).use { output ->
                copied = input.copyTo(output, bufferSize = 64 * 1024)
            }
            if (expectedLength != null && copied != expectedLength) {
                throw java.io.IOException("Transfer tidak lengkap ($copied dari $expectedLength byte).")
            }
            notifyMediaScanner(rawPath)
            return copied
        } catch (error: Exception) {
            runCatching { delete(rawPath) }
            throw error
        }
    }

    fun notifyMediaScanner(rawPath: String) {
        runCatching {
            val file = resolveManagedFile(rawPath) ?: return
            if (file.isFile) {
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null)
            }
        }
    }

    fun copy(sourcePath: String, destinationPath: String, overwrite: Boolean = false) {
        val source = require(sourcePath)
        val sourceSegments = normalize(sourcePath)
        val destinationSegments = normalize(destinationPath)
        require(destinationSegments.isNotEmpty()) { "Path tujuan tidak valid." }
        if (source.isDirectory) {
            require(sourceSegments.isNotEmpty() &&
                destinationSegments != sourceSegments &&
                destinationSegments.take(sourceSegments.size) != sourceSegments) {
                "Folder tidak dapat disalin ke dalam dirinya sendiri."
            }
        }
        val target = resolve(destinationPath)
        if (target != null) {
            require(overwrite) { "File tujuan sudah ada." }
            deleteDocument(target)
        }
        try {
            if (source.isDirectory) {
                createDirectory(destinationPath)
                source.listFiles().forEach { child ->
                    val childSource = (sourceSegments + child.name.orEmpty()).joinToString("/")
                    val childDestination = (destinationSegments + child.name.orEmpty()).joinToString("/")
                    copy(childSource, childDestination)
                }
            } else {
                openInput(sourcePath).use { input ->
                    openOutput(destinationPath).use { output -> input.copyTo(output) }
                }
            }
        } catch (error: Exception) {
            try {
                resolve(destinationPath)?.let(::deleteDocument)
            } catch (cleanupError: Exception) {
                error.addSuppressed(cleanupError)
            }
            throw error
        }
    }

    fun move(sourcePath: String, destinationPath: String, overwrite: Boolean = false) {
        val sourceSegments = normalize(sourcePath)
        val destinationSegments = normalize(destinationPath)
        require(sourceSegments.isNotEmpty() && destinationSegments.isNotEmpty()) { "Path tidak valid." }
        require(!(AppConfig.isAllVolumesSelected(context) && sourceSegments.size == 1)) {
            "Memori utama tidak dapat dipindahkan."
        }
        if (sourceSegments == destinationSegments) return
        val destinationParent = resolve(destinationSegments.dropLast(1).joinToString("/"))
            ?: throw NoSuchElementException("Folder tujuan tidak ditemukan.")
        val destination = destinationParent.findFile(destinationSegments.last())
        if (destination != null) {
            require(overwrite) { "File tujuan sudah ada." }
            deleteDocument(destination)
        }
        val originalParent = resolve(sourceSegments.dropLast(1).joinToString("/"))
            ?: throw NoSuchElementException("Folder asal tidak ditemukan.")
        val source = require(sourcePath)
        if (source.isDirectory) {
            require(destinationSegments != sourceSegments &&
                destinationSegments.take(sourceSegments.size) != sourceSegments) {
                "Folder tidak dapat dipindahkan ke dalam dirinya sendiri."
            }
        }
        val wantedName = destinationSegments.last()
        if (originalParent.uri == destinationParent.uri) {
            require(source.renameTo(wantedName)) { "Pemindahan file gagal." }
            invalidateListingCache()
        } else {
            copy(sourcePath, destinationPath)
            deleteDocument(source)
        }
    }

    private fun deleteDocument(document: DocumentFile) {
        deleteDocumentContents(document)
        invalidateListingCache()
    }

    private fun deleteDocumentContents(document: DocumentFile) {
        if (document.isDirectory) {
            document.listFiles().forEach(::deleteDocumentContents)
        }
        require(document.delete()) { "File atau folder gagal dihapus." }
    }

    private fun invalidatingOutput(output: OutputStream): OutputStream =
        object : FilterOutputStream(output) {
            override fun close() {
                try {
                    super.close()
                } finally {
                    invalidateListingCache()
                }
            }
        }

    private fun listingCacheNamespace(): String {
        val storageIdentity = when {
            AppConfig.isAllVolumesSelected(context) ->
                AppConfig.storageVolumes(context).joinToString("|") { it.directory.absolutePath }
            AppConfig.managedDirectory(context) != null ->
                AppConfig.managedDirectory(context)?.absolutePath.orEmpty()
            else -> AppConfig.storageUri(context)?.toString().orEmpty()
        }
        return "${context.packageName}:$storageIdentity"
    }

    private fun invalidateListingCache() {
        val prefix = "${listingCacheNamespace()}\u0000"
        listingCache.keys.removeIf { it.startsWith(prefix) }
    }

    fun entry(rawPath: String): CloudEntry = resolveEntry(rawPath).entry

    fun resolveEntry(rawPath: String): ResolvedEntry {
        val cleanPath = normalize(rawPath).joinToString("/")
        if (cleanPath.isEmpty() && AppConfig.isAllVolumesSelected(context)) {
            return ResolvedEntry(
                entry = CloudEntry(
                    name = "Semua Memori",
                    path = "",
                    directory = true,
                    size = 0L,
                    modified = System.currentTimeMillis(),
                    mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
                ),
            )
        }
        resolveManagedFile(rawPath)?.let { file ->
            if (!file.exists()) throw NoSuchElementException("File atau folder tidak ditemukan.")
            val directory = file.isDirectory
            return ResolvedEntry(
                entry = CloudEntry(
                    name = file.name,
                    path = cleanPath,
                    directory = directory,
                    size = if (!directory) file.length() else 0L,
                    modified = file.lastModified(),
                    mimeType = mimeTypeForName(file.name, directory),
                ),
                file = file,
            )
        }
        val doc = require(rawPath)
        return ResolvedEntry(
            entry = CloudEntry(
                name = doc.name.orEmpty(),
                path = cleanPath,
                directory = doc.isDirectory,
                size = if (doc.isFile) doc.length() else 0L,
                modified = doc.lastModified(),
                mimeType = doc.type ?: "application/octet-stream",
            ),
            uri = doc.uri,
        )
    }

    fun capacity(): Pair<Long, Long>? {
        if (AppConfig.isAllVolumesSelected(context)) {
            val volumes = AppConfig.storageVolumes(context)
            if (volumes.isEmpty()) return null
            var available = 0L
            var total = 0L
            volumes.forEach { volume ->
                val stats = StatFs(volume.directory.path)
                available += stats.availableBytes
                total += stats.totalBytes
            }
            return available to total
        }
        AppConfig.managedDirectory(context)?.let { directory ->
            val stats = StatFs(directory.path)
            return stats.availableBytes to stats.totalBytes
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val uri = AppConfig.storageUri(context) ?: return null
        return capacityForTree(uri)
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private fun capacityForTree(uri: android.net.Uri): Pair<Long, Long>? {
        val volumeId = DocumentsContract.getTreeDocumentId(uri).substringBefore(':')
        val storageManager = context.getSystemService(StorageManager::class.java)
        val volume = storageManager.storageVolumes.firstOrNull {
            if (volumeId.equals("primary", ignoreCase = true)) it.isPrimary
            else it.uuid?.equals(volumeId, ignoreCase = true) == true
        } ?: return null
        val directory = volume.directory ?: return null
        val stats = StatFs(directory.path)
        return stats.availableBytes to stats.totalBytes
    }

    companion object {
        private const val LISTING_CACHE_TTL_MS = 1_000L
        private const val MAX_CACHED_LISTINGS = 128
        private const val MAX_CACHED_LISTING_ENTRIES = 5_000
        private data class CachedListing(
            val cachedAt: Long,
            val entries: List<CloudEntry>,
        )
        private val listingCache = ConcurrentHashMap<String, CachedListing>()

        private val KNOWN_MIME_TYPES = mapOf(
            "heic" to "image/heic",
            "heif" to "image/heif",
            "hif" to "image/heif",
            "jpg" to "image/jpeg",
            "jpeg" to "image/jpeg",
            "png" to "image/png",
            "gif" to "image/gif",
            "webp" to "image/webp",
            "dng" to "image/x-adobe-dng",
            "raw" to "image/x-panasonic-raw",
            "mov" to "video/quicktime",
            "mp4" to "video/mp4",
            "m4v" to "video/x-m4v",
            "mkv" to "video/x-matroska",
            "avi" to "video/x-msvideo",
            "3gp" to "video/3gpp",
            "m4a" to "audio/mp4",
            "aac" to "audio/aac",
            "mp3" to "audio/mpeg",
            "wav" to "audio/wav",
            "flac" to "audio/flac",
            "caf" to "audio/x-caf",
            "pdf" to "application/pdf",
            "doc" to "application/msword",
            "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "xls" to "application/vnd.ms-excel",
            "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "ppt" to "application/vnd.ms-powerpoint",
            "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "txt" to "text/plain",
            "json" to "application/json",
            "zip" to "application/zip",
        )

        fun parentPath(rawPath: String): String =
            rawPath.trimEnd('/').substringBeforeLast('/', "")
    }
}
