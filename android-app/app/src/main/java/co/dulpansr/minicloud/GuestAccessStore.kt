package co.dulpansr.minicloud

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal class GuestAccessStore(context: Context) {
    data class Share(
        val id: String,
        val path: String,
        val name: String,
        val directory: Boolean,
    )

    data class Guest(
        val id: String,
        val name: String,
        val pinSalt: String,
        val pinHash: String,
        val createdAt: Long,
        val shares: List<Share>,
    )

    data class CreatedGuest(val guest: Guest, val pin: String)

    private val preferences =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    fun list(): List<Guest> = synchronized(lock) { readGuests() }

    fun find(id: String): Guest? = list().firstOrNull { it.id == id }

    fun create(name: String): CreatedGuest = synchronized(lock) {
        val normalizedName = name.trim()
        require(normalizedName.isNotEmpty() && normalizedName.length <= MAX_NAME_LENGTH) {
            "Nama tamu wajib diisi dan maksimal $MAX_NAME_LENGTH karakter."
        }
        val guests = readGuests()
        require(guests.size < MAX_GUESTS) { "Batas $MAX_GUESTS tamu aktif tercapai." }

        val pin = buildString(PIN_LENGTH) {
            repeat(PIN_LENGTH) { append(random.nextInt(10)) }
        }
        val salt = ByteArray(PIN_SALT_BYTES).also(random::nextBytes)
        val guest = Guest(
            id = randomToken(),
            name = normalizedName,
            pinSalt = Base64.encodeToString(salt, Base64.NO_WRAP),
            pinHash = Base64.encodeToString(hashPin(pin, salt), Base64.NO_WRAP),
            createdAt = System.currentTimeMillis(),
            shares = emptyList(),
        )
        writeGuests(guests + guest)
        CreatedGuest(guest, pin)
    }

    fun findByPin(pin: String): Guest? {
        if (!PIN_PATTERN.matches(pin)) return null
        val candidates = list()
        for (guest in candidates) {
            val salt = Base64.decode(guest.pinSalt, Base64.NO_WRAP)
            val expected = Base64.decode(guest.pinHash, Base64.NO_WRAP)
            val actual = hashPin(pin, salt)
            if (MessageDigest.isEqual(expected, actual)) return guest
        }
        return null
    }

    fun updateShare(path: String, name: String, directory: Boolean, guestIds: Set<String>) =
        synchronized(lock) {
            val guests = readGuests()
            require(guests.map(Guest::id).containsAll(guestIds)) {
                "Satu atau beberapa tamu tidak ditemukan."
            }
            val updated = guests.map { guest ->
                val existing = guest.shares.firstOrNull { it.path == path }
                val shares = guest.shares.filterNot { it.path == path }.toMutableList()
                if (guest.id in guestIds) {
                    shares += Share(
                        id = existing?.id ?: randomToken(),
                        path = path,
                        name = name,
                        directory = directory,
                    )
                }
                guest.copy(shares = shares)
            }
            writeGuests(updated)
        }

    fun remove(id: String): Boolean = synchronized(lock) {
        val guests = readGuests()
        val updated = guests.filterNot { it.id == id }
        if (updated.size == guests.size) return@synchronized false
        writeGuests(updated)
        true
    }

    private fun readGuests(): List<Guest> {
        val stored = preferences.getString(GUESTS_KEY, null) ?: return emptyList()
        val json = JSONArray(stored)
        return List(json.length()) { index ->
            val entry = json.getJSONObject(index)
            val shareJson = entry.getJSONArray("shares")
            val shares = List(shareJson.length()) { shareIndex ->
                val share = shareJson.getJSONObject(shareIndex)
                Share(
                    id = share.getString("id"),
                    path = share.getString("path"),
                    name = share.getString("name"),
                    directory = share.getBoolean("directory"),
                )
            }
            Guest(
                id = entry.getString("id"),
                name = entry.getString("name"),
                pinSalt = entry.getString("pinSalt"),
                pinHash = entry.getString("pinHash"),
                createdAt = entry.getLong("createdAt"),
                shares = shares,
            )
        }
    }

    private fun writeGuests(guests: List<Guest>) {
        val json = JSONArray()
        guests.forEach { guest ->
            val shares = JSONArray()
            guest.shares.forEach { share ->
                shares.put(
                    JSONObject()
                        .put("id", share.id)
                        .put("path", share.path)
                        .put("name", share.name)
                        .put("directory", share.directory),
                )
            }
            json.put(
                JSONObject()
                    .put("id", guest.id)
                    .put("name", guest.name)
                    .put("pinSalt", guest.pinSalt)
                    .put("pinHash", guest.pinHash)
                    .put("createdAt", guest.createdAt)
                    .put("shares", shares),
            )
        }
        check(preferences.edit().putString(GUESTS_KEY, json.toString()).commit()) {
            "Data tamu tidak dapat disimpan di perangkat."
        }
    }

    private fun hashPin(pin: String, salt: ByteArray): ByteArray {
        val password = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, PIN_HASH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(password)
                .encoded
        } finally {
            password.clearPassword()
        }
    }

    private fun randomToken(): String =
        java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString(ByteArray(TOKEN_BYTES).also(random::nextBytes))

    companion object {
        private const val PREFERENCES_NAME = "dulpansr_drive_guests"
        private const val GUESTS_KEY = "guest_accounts"
        private const val MAX_GUESTS = 32
        private const val MAX_NAME_LENGTH = 60
        private const val PIN_LENGTH = 6
        private const val LEGACY_PIN_LENGTH = 10
        private const val PIN_SALT_BYTES = 16
        private const val PIN_HASH_BITS = 256
        private const val PBKDF2_ITERATIONS = 60_000
        private const val TOKEN_BYTES = 18
        private val PIN_PATTERN = Regex("(?:[0-9]{$PIN_LENGTH}|[0-9]{$LEGACY_PIN_LENGTH})")
        private val random = SecureRandom()
    }
}
