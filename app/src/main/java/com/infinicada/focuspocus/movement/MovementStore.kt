package com.infinicada.focuspocus.movement

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import androidx.core.content.edit
import com.infinicada.focuspocus.AppJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypts the few secrets this app keeps. */
interface SecretBox {
    fun seal(plain: String): String

    /** Null when it can't be read, e.g. after the device's keystore was reset. */
    fun open(sealed: String): String?
}

/** AES-GCM under a key that never leaves the Android keystore. */
object KeystoreSecretBox : SecretBox {
    private const val TAG = "KeystoreSecretBox"
    private const val PROVIDER = "AndroidKeyStore"
    private const val ALIAS = "focus_pocus_garmin"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12

    override fun seal(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8)))
    }

    override fun open(sealed: String): String? = try {
        val bytes = Base64.getDecoder().decode(sealed)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV_BYTES))
        }
        cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).toString(Charsets.UTF_8)
    } catch (e: Exception) {
        Log.w(TAG, "Stored secret can't be read: ${e.javaClass.simpleName}")
        null
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).apply {
            init(
                KeyGenParameterSpec.Builder(
                    ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
        }.generateKey()
    }
}

/** What Garmin last said about one day. */
@Serializable
data class MovementProgress(
    /** "yyyyMMdd" */
    val dayKey: String = "",
    val steps: Int = 0,
    /** Minutes of recorded workouts; hand-typed ones are left out. */
    val workoutMinutes: Int = 0
)

/**
 * The Garmin key, its token, the day's progress and the past weeks. A preferences file of its
 * own, so no backup of the app's data can ever include the key.
 */
class MovementStore(
    private val prefs: SharedPreferences,
    private val box: SecretBox = KeystoreSecretBox
) {
    fun hasKey(): Boolean = prefs.contains(API_KEY)

    fun apiKey(): String? = prefs.getString(API_KEY, null)?.let(box::open)

    /** Saves [key]; [expiresAtMillis] is what the user chose when creating it at Garmin. */
    fun saveKey(key: String, expiresAtMillis: Long) {
        val sealed = box.seal(key)
        prefs.edit {
            putString(API_KEY, sealed)
            putLong(KEY_EXPIRES_AT, expiresAtMillis)
            remove(TOKEN)
            remove(TOKEN_EXPIRES_AT)
            remove(LAST_FAILURE)
            remove(LAST_ATTEMPT)
        }
    }

    /** Forgets the key and the past days that were read with it. */
    fun removeKey() = prefs.edit {
        remove(LOG)
        remove(LOG_CHECKED)
        remove(WATCH_SYNCED)
        remove(API_KEY)
        remove(KEY_EXPIRES_AT)
        remove(TOKEN)
        remove(TOKEN_EXPIRES_AT)
        remove(LAST_FAILURE)
        remove(LAST_ATTEMPT)
    }

    val keyExpiresAtMillis: Long get() = prefs.getLong(KEY_EXPIRES_AT, 0L)

    fun token(): GarminToken? {
        val value = prefs.getString(TOKEN, null)?.let(box::open) ?: return null
        return GarminToken(value, prefs.getLong(TOKEN_EXPIRES_AT, 0L))
    }

    fun saveToken(token: GarminToken?) {
        val sealed = token?.let { box.seal(it.value) }
        prefs.edit {
            if (token == null) {
                remove(TOKEN)
                remove(TOKEN_EXPIRES_AT)
            } else {
                putString(TOKEN, sealed)
                putLong(TOKEN_EXPIRES_AT, token.expiresAtMillis)
            }
        }
    }

    fun progress(dayKey: String): MovementProgress =
        prefs.getString(PROGRESS, null)
            ?.let { runCatching { AppJson.json.decodeFromString<MovementProgress>(it) }.getOrNull() }
            ?.takeIf { it.dayKey == dayKey }
            ?: MovementProgress(dayKey)

    fun saveProgress(progress: MovementProgress) = prefs.edit {
        putString(PROGRESS, AppJson.json.encodeToString(progress))
    }

    fun log(): MovementLog =
        prefs.getString(LOG, null)
            ?.let { runCatching { AppJson.json.decodeFromString<MovementLog>(it) }.getOrNull() }
            ?: MovementLog()

    fun saveLog(log: MovementLog) = prefs.edit { putString(LOG, AppJson.json.encodeToString(log)) }

    /** When past days were last read; 0 when that is unfinished or never happened. */
    var logCheckedMillis: Long
        get() = prefs.getLong(LOG_CHECKED, 0L)
        set(value) = prefs.edit { putLong(LOG_CHECKED, value) }

    /** When the watch last sent its data to Garmin; 0 when not known. */
    var watchSyncedMillis: Long
        get() = prefs.getLong(WATCH_SYNCED, 0L)
        set(value) = prefs.edit { putLong(WATCH_SYNCED, value) }

    fun recordSuccess(now: Long) = prefs.edit {
        putLong(LAST_SUCCESS, now)
        remove(LAST_FAILURE)
    }

    fun recordAttempt(now: Long) = prefs.edit { putLong(LAST_ATTEMPT, now) }

    fun recordFailure(failure: GarminFailure) = prefs.edit { putString(LAST_FAILURE, failure.name) }

    val lastAttemptMillis: Long get() = prefs.getLong(LAST_ATTEMPT, 0L)
    val lastSuccessMillis: Long get() = prefs.getLong(LAST_SUCCESS, 0L)
    val lastFailure: GarminFailure?
        get() = GarminFailure.entries.find { it.name == prefs.getString(LAST_FAILURE, null) }

    /** Activities of [dayKey] already looked up: id -> typed in by hand. */
    fun checkedActivities(dayKey: String): Map<Long, Boolean> =
        prefs.getString(CHECKED, null)
            ?.let { runCatching { AppJson.json.decodeFromString<CheckedActivities>(it) }.getOrNull() }
            ?.takeIf { it.dayKey == dayKey }?.manualById
            .orEmpty()

    fun saveCheckedActivities(dayKey: String, manualById: Map<Long, Boolean>) = prefs.edit {
        putString(CHECKED, AppJson.json.encodeToString(CheckedActivities(dayKey, manualById)))
    }

    @Serializable
    private data class CheckedActivities(
        val dayKey: String = "",
        val manualById: Map<Long, Boolean> = emptyMap()
    )

    companion object {
        private const val FILE = "FocusPocusGarmin"
        private const val API_KEY = "apiKey"
        private const val KEY_EXPIRES_AT = "keyExpiresAt"
        private const val TOKEN = "token"
        private const val TOKEN_EXPIRES_AT = "tokenExpiresAt"
        private const val PROGRESS = "progress"
        private const val LOG = "log"
        private const val LOG_CHECKED = "logChecked"
        private const val WATCH_SYNCED = "watchSynced"
        private const val CHECKED = "checkedActivities"
        private const val LAST_ATTEMPT = "lastAttempt"
        private const val LAST_SUCCESS = "lastSuccess"
        private const val LAST_FAILURE = "lastFailure"

        fun of(context: Context): MovementStore =
            MovementStore(context.getSharedPreferences(FILE, Context.MODE_PRIVATE))
    }
}
