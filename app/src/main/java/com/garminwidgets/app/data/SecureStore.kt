package com.garminwidgets.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the Garmin Personal API key and cached 24h bearer token encrypted with
 * an Android Keystore AES-256-GCM key, alongside the latest synced metrics snapshot.
 */
class SecureStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun saveApiKey(apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            clearApiKey()
            return
        }
        prefs.edit()
            .putString(KEY_API_KEY_ENC, encrypt(trimmed))
            .remove(KEY_BEARER_TOKEN_ENC)
            .remove(KEY_BEARER_EXPIRES_AT)
            .remove(KEY_BEARER_FINGERPRINT)
            .apply()
    }

    fun getApiKey(): String? {
        val enc = prefs.getString(KEY_API_KEY_ENC, null) ?: return null
        return runCatching { decrypt(enc) }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    fun hasApiKey(): Boolean = getApiKey() != null

    fun clearApiKey() {
        prefs.edit()
            .remove(KEY_API_KEY_ENC)
            .remove(KEY_BEARER_TOKEN_ENC)
            .remove(KEY_BEARER_EXPIRES_AT)
            .remove(KEY_BEARER_FINGERPRINT)
            .apply()
    }

    fun saveBearerToken(apiKey: String, accessToken: String, expiresAtEpochSec: Long) {
        prefs.edit()
            .putString(KEY_BEARER_TOKEN_ENC, encrypt(accessToken))
            .putLong(KEY_BEARER_EXPIRES_AT, expiresAtEpochSec)
            .putString(KEY_BEARER_FINGERPRINT, sha256(apiKey))
            .apply()
    }

    fun getValidBearerToken(apiKey: String, nowEpochSec: Long = System.currentTimeMillis() / 1000L): String? {
        val storedFingerprint = prefs.getString(KEY_BEARER_FINGERPRINT, null) ?: return null
        if (storedFingerprint != sha256(apiKey)) return null
        val expiresAt = prefs.getLong(KEY_BEARER_EXPIRES_AT, 0L)
        if (expiresAt - nowEpochSec <= REFRESH_WINDOW_SECONDS) return null
        val enc = prefs.getString(KEY_BEARER_TOKEN_ENC, null) ?: return null
        return runCatching { decrypt(enc) }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    fun clearBearerToken() {
        prefs.edit()
            .remove(KEY_BEARER_TOKEN_ENC)
            .remove(KEY_BEARER_EXPIRES_AT)
            .remove(KEY_BEARER_FINGERPRINT)
            .apply()
    }

    fun saveSnapshot(snapshot: GarminSnapshot) {
        prefs.edit()
            .putString(KEY_SNAPSHOT, json.encodeToString(snapshot))
            .apply()
    }

    fun getSnapshot(): GarminSnapshot? {
        val raw = prefs.getString(KEY_SNAPSHOT, null) ?: return null
        return runCatching { json.decodeFromString<GarminSnapshot>(raw) }.getOrNull()
    }

    fun setSyncIntervalMinutes(minutes: Long) {
        prefs.edit().putLong(KEY_SYNC_INTERVAL_MIN, minutes.coerceIn(15L, 240L)).apply()
    }

    fun getSyncIntervalMinutes(): Long = prefs.getLong(KEY_SYNC_INTERVAL_MIN, DEFAULT_SYNC_INTERVAL_MIN)

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        keyStore.getKey(KEY_ALIAS, null)?.let { return it as SecretKey }
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + cipherBytes.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLen = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }

    private fun sha256(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val PREFS_NAME = "garmin_widgets_secure_store"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "garmin_widgets_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val REFRESH_WINDOW_SECONDS = 3600L
        const val DEFAULT_SYNC_INTERVAL_MIN = 30L

        private const val KEY_API_KEY_ENC = "api_key_enc"
        private const val KEY_BEARER_TOKEN_ENC = "bearer_token_enc"
        private const val KEY_BEARER_EXPIRES_AT = "bearer_expires_at"
        private const val KEY_BEARER_FINGERPRINT = "bearer_fingerprint"
        private const val KEY_SNAPSHOT = "latest_snapshot"
        private const val KEY_SYNC_INTERVAL_MIN = "sync_interval_min"
    }
}
