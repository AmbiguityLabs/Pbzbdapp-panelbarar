package com.example.security

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import org.json.JSONObject

/**
 * Hardware-backed Android Keystore AES-256-GCM encryption for session tokens,
 * PBKDF2-HMAC-SHA256 hashing for local preview credentials, and strict URL validation.
 */
object CryptoManager {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "panel_bazaar_session_aes_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_LENGTH = 12
    private const val ENC_PREFIX = "v1:"

    private fun deleteKeyQuietly() {
        runCatching {
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            if (ks.containsAlias(KEY_ALIAS)) {
                ks.deleteEntry(KEY_ALIAS)
            }
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = runCatching { ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry }.getOrNull()
        if (existing != null) return existing.secretKey

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        repeat(2) { attempt ->
            try {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
                val iv = cipher.iv
                val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
                val combined = ByteArray(iv.size + encrypted.size)
                System.arraycopy(iv, 0, combined, 0, iv.size)
                System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
                return ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
            } catch (_: Exception) {
                if (attempt == 0) deleteKeyQuietly()
            }
        }
        return ""
    }

    fun decrypt(cipherText: String): String? {
        if (cipherText.isEmpty()) return null
        if (!cipherText.startsWith(ENC_PREFIX)) return null
        return try {
            val combined = Base64.decode(cipherText.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
            if (combined.size <= IV_LENGTH) return null
            val iv = combined.copyOfRange(0, IV_LENGTH)
            val encrypted = combined.copyOfRange(IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun hashPassword(password: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(password.toCharArray(), salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP) + ":" + Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    fun verifyPassword(password: String, storedHash: String): Boolean {
        val parts = storedHash.split(":")
        if (parts.size != 2) return false
        return try {
            val salt = Base64.decode(parts[0], Base64.NO_WRAP)
            val expected = Base64.decode(parts[1], Base64.NO_WRAP)
            val actual = pbkdf2(password.toCharArray(), salt)
            constantTimeEquals(expected, actual)
        } catch (_: Exception) {
            false
        }
    }

    private fun pbkdf2(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, 65_536, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }
}

object SafeUrlHelper {
    /**
     * Normalizes product/logo image URLs stored in Supabase:
     * - Trims whitespace
     * - Converts protocol-relative //host/path -> https://host/path
     * - Upgrades http:// -> https:// (matching usesCleartextTraffic="false")
     * - Resolves relative Supabase Storage paths against [supabaseBaseUrl]
     * - Converts Google Drive share links into direct image download URLs
     */
    fun normalizeImageUrl(rawUrl: String?, supabaseBaseUrl: String): String {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) return ""
        if (trimmed.startsWith("data:image/", ignoreCase = true)) return trimmed

        // Google Drive share link -> direct view image
        val driveRegex = Regex("https?://drive\\.google\\.com/(?:file/d/|open\\?id=)([a-zA-Z0-9_-]+)")
        driveRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { fileId ->
            return "https://drive.google.com/uc?export=view&id=$fileId"
        }

        return when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("/storage/", ignoreCase = true) && supabaseBaseUrl.startsWith("https://") ->
                supabaseBaseUrl.trimEnd('/') + trimmed
            trimmed.startsWith("/") && supabaseBaseUrl.startsWith("https://") ->
                supabaseBaseUrl.trimEnd('/') + trimmed
            !trimmed.contains("://") && supabaseBaseUrl.startsWith("https://") ->
                supabaseBaseUrl.trimEnd('/') + "/storage/v1/object/public/" + trimmed.trimStart('/')
            else -> ""
        }
    }

    /**
     * Opens only validated HTTPS URLs (and optional tel: links when explicitly allowed).
     * Blocks javascript:, file:, content:, intent:, or unencrypted http: redirects.
     */
    fun openExternalUrl(context: Context, rawUrl: String, allowTel: Boolean = false): Boolean {
        val trimmed = rawUrl.trim()
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        val allowed = when {
            scheme == "https" && !uri.host.isNullOrBlank() -> true
            allowTel && scheme == "tel" -> true
            else -> false
        }
        if (!allowed) return false
        return runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            true
        }.getOrDefault(false)
    }
}

object JwtHelper {
    fun isTokenExpired(jwt: String?, leewaySeconds: Long = 45L): Boolean {
        if (jwt.isNullOrBlank()) return true
        val parts = jwt.split(".")
        if (parts.size < 2) return true
        return try {
            val payloadBytes = Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val json = JSONObject(String(payloadBytes, Charsets.UTF_8))
            val exp = json.optLong("exp", 0L)
            if (exp <= 0L) return false
            val nowSec = System.currentTimeMillis() / 1000L
            nowSec >= (exp - leewaySeconds)
        } catch (_: Exception) {
            true
        }
    }
}
