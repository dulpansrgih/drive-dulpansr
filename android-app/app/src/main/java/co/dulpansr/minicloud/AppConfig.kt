package co.dulpansr.minicloud

import android.content.Context
import android.app.NotificationManager
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import androidx.documentfile.provider.DocumentFile
import org.json.JSONObject
import java.io.File

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

object AppConfig {
    private const val PREFS = "mini_cloud"
    private const val VAULT_URL = "env_vault_url"
    private const val VAULT_KEY = "env_vault_key"
    private const val STORAGE_URI = "storage_tree_uri"
    private const val STORAGE_VOLUME_ID = "storage_volume_id"
    private const val STORAGE_MODE = "storage_mode"
    private const val THEME_MODE = "theme_mode"
    private const val APP_LANGUAGE = "app_language"
    private const val SERVER_ENABLED = "server_enabled"
    const val ALL_VOLUMES_ID = "all"

    data class StorageVolumeInfo(val id: String, val label: String, val directory: File)

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun vaultUrl(context: Context) =
        prefs(context).getString(VAULT_URL, BuildConfig.ENV_VAULT_URL).orEmpty().trim()

    fun vaultKey(context: Context) =
        prefs(context).getString(VAULT_KEY, BuildConfig.ENV_VAULT_KEY).orEmpty().trim()

    fun themeMode(context: Context): AppThemeMode =
        when (prefs(context).getString(THEME_MODE, null)) {
            "light" -> AppThemeMode.LIGHT
            "dark" -> AppThemeMode.DARK
            else -> AppThemeMode.SYSTEM
        }

    fun languageCode(context: Context): String =
        prefs(context).getString(APP_LANGUAGE, AppLanguage.INDONESIAN.code)
            ?.takeIf { code -> AppLanguage.entries.any { it.code == code } }
            ?: AppLanguage.INDONESIAN.code

    fun saveLanguageCode(context: Context, code: String) {
        require(AppLanguage.entries.any { it.code == code }) {
            "Pilihan bahasa tidak didukung."
        }
        prefs(context).edit().putString(APP_LANGUAGE, code).apply()
    }

    fun serverEnabled(context: Context): Boolean =
        prefs(context).getBoolean(SERVER_ENABLED, false)

    fun setServerEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(SERVER_ENABLED, enabled).apply()
    }

    fun notificationsAllowed(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = manager.getNotificationChannel(CloudService.CHANNEL_ID)
            if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) {
                return false
            }
        }
        return true
    }

    fun saveThemeMode(context: Context, mode: AppThemeMode) {
        val value = when (mode) {
            AppThemeMode.SYSTEM -> "system"
            AppThemeMode.LIGHT -> "light"
            AppThemeMode.DARK -> "dark"
        }
        prefs(context).edit().putString(THEME_MODE, value).apply()
    }

    fun settingsBackup(context: Context): String {
        val preferences = prefs(context)
        val theme = when (themeMode(context)) {
            AppThemeMode.SYSTEM -> "system"
            AppThemeMode.LIGHT -> "light"
            AppThemeMode.DARK -> "dark"
        }
        val storageMode = preferences.getString(STORAGE_MODE, "managed")
            ?.takeIf { it == "saf" } ?: "managed"
        return JSONObject()
            .put("format", "dulpansr-drive-settings")
            .put("version", 1)
            .put("theme", theme)
            .put("envVaultUrl", vaultUrl(context))
            .put("storageMode", storageMode)
            .put("storageVolumeId", selectedVolumeId(context).orEmpty())
            .toString(2)
    }

    fun restoreSettings(context: Context, json: String): Boolean {
        require(json.length <= MAX_SETTINGS_BACKUP_LENGTH) {
            "File cadangan terlalu besar."
        }
        val backup = JSONObject(json)
        require(backup.optString("format") == "dulpansr-drive-settings") {
            "File ini bukan cadangan pengaturan Dulpansr Drive."
        }
        require(backup.optInt("version") == 1) {
            "Versi cadangan ini tidak didukung."
        }
        val theme = when (backup.optString("theme")) {
            "system" -> AppThemeMode.SYSTEM
            "light" -> AppThemeMode.LIGHT
            "dark" -> AppThemeMode.DARK
            else -> throw IllegalArgumentException("Pilihan tema pada cadangan tidak valid.")
        }
        val vaultUrl = backup.optString("envVaultUrl").trim()
        require(vaultUrl.isEmpty() || vaultUrl.startsWith("https://", ignoreCase = true)) {
            "ENV_VAULT_URL di cadangan harus menggunakan HTTPS."
        }
        val storageMode = backup.optString("storageMode", "managed")
        require(storageMode == "managed" || storageMode == "saf") {
            "Mode penyimpanan pada cadangan tidak valid."
        }
        val volumeId = backup.optString("storageVolumeId").trim()
        require(volumeId.length <= 256) { "Pilihan memori pada cadangan tidak valid." }

        prefs(context).edit()
            .putString(THEME_MODE, when (theme) {
                AppThemeMode.SYSTEM -> "system"
                AppThemeMode.LIGHT -> "light"
                AppThemeMode.DARK -> "dark"
            })
            .putString(VAULT_URL, vaultUrl)
            .putString(STORAGE_MODE, storageMode)
            .putString(STORAGE_VOLUME_ID, volumeId)
            .putBoolean(SERVER_ENABLED, false)
            .remove(STORAGE_URI)
            .apply()
        return storageMode == "saf"
    }

    fun storageUri(context: Context) =
        prefs(context).getString(STORAGE_URI, null)?.let(android.net.Uri::parse)

    fun storageVolumes(context: Context): List<StorageVolumeInfo> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            val directory = Environment.getExternalStorageDirectory()
            return listOf(StorageVolumeInfo("primary", "Penyimpanan internal", directory))
        }
        val manager = context.getSystemService(StorageManager::class.java)
        return manager.storageVolumes.mapNotNull { volume ->
            val directory = volume.directory ?: return@mapNotNull null
            if (
                volume.state != Environment.MEDIA_MOUNTED &&
                volume.state != Environment.MEDIA_MOUNTED_READ_ONLY
            ) return@mapNotNull null
            if (!directory.isDirectory || !directory.canRead()) return@mapNotNull null
            val id = if (volume.isPrimary) {
                "primary"
            } else {
                volume.uuid?.takeIf(String::isNotBlank) ?: directory.name.takeIf(String::isNotBlank)
                    ?: return@mapNotNull null
            }
            StorageVolumeInfo(
                id = id,
                label = volume.getDescription(context),
                directory = directory,
            )
        }
    }

    fun selectedVolumeId(context: Context): String? =
        prefs(context).getString(STORAGE_VOLUME_ID, null)

    fun saveStorageVolumeId(context: Context, id: String) {
        prefs(context).edit()
            .putString(STORAGE_VOLUME_ID, id)
            .putString(STORAGE_MODE, "managed")
            .apply()
    }

    fun selectManagedStorage(context: Context) {
        val selected = selectedVolumeId(context)
            ?: storageVolumes(context).firstOrNull()?.id
            ?: "primary"
        saveStorageVolumeId(context, selected)
    }

    fun hasAllFilesAccess(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()

    fun isSafMode(context: Context): Boolean =
        prefs(context).getString(STORAGE_MODE, "managed") == "saf" && storageUri(context) != null

    fun isAllVolumesSelected(context: Context): Boolean =
        prefs(context).getString(STORAGE_MODE, "managed") != "saf" &&
            selectedVolumeId(context) == ALL_VOLUMES_ID &&
            hasAllFilesAccess()

    fun managedDirectory(context: Context): File? {
        if (prefs(context).getString(STORAGE_MODE, "managed") == "saf") return null
        if (!hasAllFilesAccess()) return null
        val selected = selectedVolumeId(context)
        val volumes = storageVolumes(context)
        return when {
            selected == ALL_VOLUMES_ID -> null
            selected == null -> volumes.firstOrNull { it.id == "primary" }?.directory
            else -> volumes.firstOrNull { it.id == selected }?.directory
        }
    }

    fun storageAvailable(context: Context): Boolean =
        isAllVolumesSelected(context) || managedDirectory(context) != null || storageUri(context) != null

    fun storageSelectionIssue(context: Context): String? {
        val preferences = prefs(context)
        if (preferences.getString(STORAGE_MODE, "managed") == "saf") {
            val uri = storageUri(context)
                ?: return "Pilih folder penyimpanan terlebih dahulu."
            val permission = context.contentResolver.persistedUriPermissions
                .firstOrNull { it.uri == uri && it.isReadPermission && it.isWritePermission }
                ?: return "Izin folder sudah tidak aktif. Pilih ulang folder penyimpanan."
            val root = DocumentFile.fromTreeUri(context, permission.uri)
                ?: return "Folder penyimpanan tidak dapat dibuka. Pilih ulang folder."
            return if (root.isDirectory && root.canRead() && root.canWrite()) {
                null
            } else {
                "Folder terpilih tidak memiliki izin baca dan tulis. Pilih folder lain."
            }
        }

        if (!hasAllFilesAccess()) return "Aktifkan Izinkan akses sebelum menjalankan server."
        val selectedId = selectedVolumeId(context)
            ?: return "Pilih memori penyimpanan terlebih dahulu."
        if (selectedId == ALL_VOLUMES_ID) {
            val volumes = storageVolumes(context)
            return if (volumes.any { it.directory.canRead() && it.directory.canWrite() }) {
                null
            } else {
                "Tidak ada memori yang dapat dibaca atau ditulis."
            }
        }
        val selectedVolume = storageVolumes(context).firstOrNull { it.id == selectedId }
            ?: return "Memori yang dipilih tidak tersedia. Pilih memori yang terpasang."
        return if (selectedVolume.directory.canRead() && selectedVolume.directory.canWrite()) {
            null
        } else {
            "Memori yang dipilih tidak dapat dibaca atau ditulis."
        }
    }

    fun save(
        context: Context,
        vaultUrl: String,
        vaultKey: String,
    ) {
        prefs(context).edit()
            .putString(VAULT_URL, vaultUrl.trim())
            .putString(VAULT_KEY, vaultKey.trim())
            .apply()
    }

    fun saveStorageUri(context: Context, uri: android.net.Uri) {
        context.contentResolver.takePersistableUriPermission(
            uri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        prefs(context).edit()
            .putString(STORAGE_URI, uri.toString())
            .putString(STORAGE_MODE, "saf")
            .apply()
    }

    fun storageRoot(context: Context): DocumentFile {
        managedDirectory(context)?.let { return DocumentFile.fromFile(it) }
        val uri = storageUri(context)
            ?: throw IllegalStateException("Pilih folder penyimpanan terlebih dahulu.")
        return DocumentFile.fromTreeUri(context, uri)
            ?: throw IllegalStateException("Folder penyimpanan tidak dapat dibuka.")
    }

    private const val MAX_SETTINGS_BACKUP_LENGTH = 16_384
}
