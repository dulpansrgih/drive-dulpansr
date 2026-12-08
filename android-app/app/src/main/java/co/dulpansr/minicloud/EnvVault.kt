package co.dulpansr.minicloud

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class EnvVault(private val context: Context) {
    private data class CachedAuth(
        val expiresAt: Long,
        val passwordMac: ByteArray,
        val pinMac: ByteArray,
    )

    private val mutex = Mutex()
    private val memoryKey = ByteArray(32).also(SecureRandom()::nextBytes)
    private var encryptedCache: ByteArray? = null
    private var cacheExpiresAt = 0L
    @Volatile
    private var cachedAuth: CachedAuth? = null

    suspend fun sync() = mutex.withLock {
        encryptedCache = null
        cachedAuth = null
        cacheExpiresAt = 0L
        fetchAndCache()
    }

    suspend fun verify(password: String, pin: String): Boolean {
        val currentAuth = cachedAuth
        if (currentAuth != null && currentAuth.expiresAt > System.currentTimeMillis()) {
            return MessageDigest.isEqual(hmac(password), currentAuth.passwordMac) &&
                MessageDigest.isEqual(hmac(pin), currentAuth.pinMac)
        }
        return mutex.withLock {
            val env = readCachedOrFetch()
            val passwordMatches = constantTimeEquals(password, env.getValue("PASSWORD"))
            val pinMatches = constantTimeEquals(pin, env.getValue("PIN"))
            passwordMatches && pinMatches
        }
    }

    suspend fun tunnelToken(): String = mutex.withLock {
        readCachedOrFetch()["CLOUDFLARE_TUNNEL_TOKEN"].orEmpty()
    }

    private suspend fun readCachedOrFetch(): Map<String, String> {
        val cached = encryptedCache
        if (cached != null && cacheExpiresAt > System.currentTimeMillis()) {
            return decrypt(cached)
        }
        encryptedCache = null
        return fetchAndCache()
    }

    private suspend fun fetchAndCache(): Map<String, String> = withContext(Dispatchers.IO) {
        val endpoint = AppConfig.vaultUrl(context)
        val key = AppConfig.vaultKey(context)
        require(endpoint.isNotBlank()) { "ENV_VAULT_URL belum dikonfigurasi." }
        require(key.length in 32..512) { "ENV_VAULT_KEY tidak valid atau belum dikonfigurasi." }

        val parsed = URL(endpoint)
        require(parsed.protocol == "https" ||
            (parsed.protocol == "http" && parsed.host in setOf("localhost", "127.0.0.1"))) {
            "ENV_VAULT_URL harus menggunakan HTTPS."
        }
        require(Regex("/v1/[a-z0-9]+(?:-[a-z0-9]+)+/?").matches(parsed.path)) {
            "ENV_VAULT_URL harus berupa endpoint project /v1/{id-slug}."
        }
        require(parsed.userInfo == null && parsed.query == null && parsed.ref == null) {
            "ENV_VAULT_URL tidak boleh memiliki userinfo, query, atau fragment."
        }

        val connection = parsed.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("x-env-vault-key", key)
            connection.setRequestProperty("Cache-Control", "no-store")
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val payload = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                throw IllegalStateException("Gateway menolak permintaan (HTTP $status).")
            }
            val root = JSONObject(payload)
            val statusObject = root.optJSONObject("projectStatus")
            if (statusObject?.optBoolean("active") != true) {
                throw IllegalStateException("Project Environment Vault tidak aktif.")
            }
            val env = root.optJSONObject("env")
                ?: throw IllegalStateException("Respons gateway tidak memiliki objek env.")
            val values = mapOf(
                "PASSWORD" to (env.opt("PASSWORD") as? String).orEmpty(),
                "PIN" to (env.opt("PIN") as? String).orEmpty(),
                "CLOUDFLARE_TUNNEL_TOKEN" to
                    (env.opt("CLOUDFLARE_TUNNEL_TOKEN") as? String).orEmpty(),
            )
            require(values.getValue("PASSWORD").isNotEmpty() && values.getValue("PIN").isNotEmpty()) {
                "Environment gateway harus memiliki key PASSWORD dan PIN."
            }
            encryptedCache = encrypt(values)
            val expiresAt = System.currentTimeMillis() + 4 * 60 * 1000L
            cacheExpiresAt = expiresAt
            cachedAuth = CachedAuth(
                expiresAt = expiresAt,
                passwordMac = hmac(values.getValue("PASSWORD")),
                pinMac = hmac(values.getValue("PIN")),
            )
            values
        } finally {
            connection.disconnect()
        }
    }

    private fun encrypt(values: Map<String, String>): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val iv = ByteArray(12).also(SecureRandom()::nextBytes)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(memoryKey, "AES"), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(JSONObject(values).toString().toByteArray(Charsets.UTF_8))
        return iv + encrypted
    }

    private fun decrypt(payload: ByteArray): Map<String, String> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(memoryKey, "AES"),
            GCMParameterSpec(128, payload.copyOfRange(0, 12)),
        )
        val json = JSONObject(cipher.doFinal(payload.copyOfRange(12, payload.size)).toString(Charsets.UTF_8))
        return mapOf(
            "PASSWORD" to json.getString("PASSWORD"),
            "PIN" to json.getString("PIN"),
            "CLOUDFLARE_TUNNEL_TOKEN" to json.optString("CLOUDFLARE_TUNNEL_TOKEN", ""),
        )
    }

    private fun hmac(value: String): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(memoryKey, "HmacSHA256"))
        return mac.doFinal(value.toByteArray(Charsets.UTF_8))
    }

    private fun constantTimeEquals(left: String, right: String): Boolean =
        MessageDigest.isEqual(left.toByteArray(Charsets.UTF_8), right.toByteArray(Charsets.UTF_8))

    companion object {
        fun parseBasicCredentials(header: String?): Pair<String, String>? {
            if (header == null || !header.startsWith("Basic ", ignoreCase = true)) return null
            val decoded = runCatching {
                String(Base64.decode(header.substringAfter(' '), Base64.DEFAULT), Charsets.UTF_8)
            }.getOrNull() ?: return null
            val separator = decoded.indexOf(':')
            if (separator < 0) return null
            val passwordAndPin = decoded.substring(separator + 1)
            val delimiter = passwordAndPin.lastIndexOf('#')
            if (delimiter <= 0 || delimiter == passwordAndPin.lastIndex) return null
            return passwordAndPin.substring(0, delimiter) to passwordAndPin.substring(delimiter + 1)
        }

        @Volatile
        private var sharedInstance: EnvVault? = null

        fun shared(context: Context): EnvVault =
            sharedInstance ?: synchronized(this) {
                sharedInstance ?: EnvVault(context.applicationContext).also { sharedInstance = it }
            }
    }
}
