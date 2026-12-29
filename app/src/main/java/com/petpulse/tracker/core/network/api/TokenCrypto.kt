package com.petpulse.tracker.core.network.api

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.InvalidKeyException
import java.security.KeyStore
import java.security.UnrecoverableKeyException
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fail-closed AES-GCM wrapper backed by Android Keystore.
 * Never persists new auth tokens as plaintext/Base64 if Keystore fails.
 * Caches successfully decrypted ciphertexts in memory so transient Keystore
 * hiccups during DataStore updates never drop an active session.
 */
@Singleton
class TokenCrypto @Inject constructor() {

    private val decryptedCache = ConcurrentHashMap<String, String>()

    fun clearCache() {
        decryptedCache.clear()
    }

    fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        val encrypted = try {
            encryptWithKeystore(plainText, recreateKey = false)
        } catch (err: Exception) {
            if (err is KeyPermanentlyInvalidatedException ||
                err is UnrecoverableKeyException ||
                err is InvalidKeyException
            ) {
                decryptedCache.clear()
                encryptWithKeystore(plainText, recreateKey = true)
            } else {
                Log.e(TAG, "Android Keystore encryption failed (${err.javaClass.simpleName})")
                throw IllegalStateException("Не удалось безопасно зашифровать сессию", err)
            }
        }
        cachePut(encrypted, plainText)
        return encrypted
    }

    private fun encryptWithKeystore(plainText: String, recreateKey: Boolean): String {
        val key = if (recreateKey) recreateKey() else getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + cipherBytes.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
        return PREFIX_ENC + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decrypt(storedValue: String): String {
        if (storedValue.isEmpty()) return ""
        decryptedCache[storedValue]?.let { return it }

        val decrypted = when {
            storedValue.startsWith(PREFIX_ENC) -> decryptEncWithRetry(storedValue)

            storedValue.startsWith(PREFIX_FALLBACK) -> runCatching {
                // Read-only legacy migration compatibility; new tokens are never written with b64:
                val decoded = Base64.decode(storedValue.removePrefix(PREFIX_FALLBACK), Base64.NO_WRAP)
                String(decoded, Charsets.UTF_8)
            }.getOrDefault("")

            else -> {
                Log.w(TAG, "Ignoring unrecognized stored token format")
                ""
            }
        }
        if (decrypted.isNotEmpty()) {
            cachePut(storedValue, decrypted)
        }
        return decrypted
    }

    private fun decryptEncWithRetry(storedValue: String): String {
        var lastError: Throwable? = null
        repeat(2) { attempt ->
            try {
                val combined = Base64.decode(storedValue.removePrefix(PREFIX_ENC), Base64.NO_WRAP)
                if (combined.size < 2) return ""
                val ivLength = combined[0].toInt() and 0xFF
                if (ivLength <= 0 || 1 + ivLength >= combined.size) return ""
                val iv = combined.copyOfRange(1, 1 + ivLength)
                val cipherBytes = combined.copyOfRange(1 + ivLength, combined.size)
                // Read-only lookup: never generate/overwrite a key while decrypting existing ciphertext
                val key = getExistingKeyOrNull() ?: return ""
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            } catch (err: Exception) {
                lastError = err
                if (err is AEADBadTagException ||
                    err is KeyPermanentlyInvalidatedException ||
                    err is IllegalArgumentException
                ) {
                    Log.w(TAG, "Android Keystore decrypt failed permanently (${err.javaClass.simpleName})")
                    return ""
                }
                if (attempt == 0) {
                    runCatching { Thread.sleep(50L) }
                }
            }
        }
        Log.w(TAG, "Android Keystore decrypt failed (${lastError?.javaClass?.simpleName ?: "unknown"})")
        return ""
    }

    private fun cachePut(cipherText: String, plainText: String) {
        if (decryptedCache.size >= MAX_CACHE_ENTRIES) {
            decryptedCache.clear()
        }
        decryptedCache[cipherText] = plainText
    }

    private fun getExistingKeyOrNull(): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun getOrCreateKey(): SecretKey {
        val existing = getExistingKeyOrNull()
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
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

    private fun recreateKey(): SecretKey {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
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

    companion object {
        private const val TAG = "TokenCrypto"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "petpulse_auth_tokens_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val PREFIX_ENC = "enc1:"
        private const val PREFIX_FALLBACK = "b64:"
        private const val MAX_CACHE_ENTRIES = 64
    }
}
