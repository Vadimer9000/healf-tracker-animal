package com.petpulse.tracker.core.network.api

import android.util.Base64
import kotlinx.serialization.Serializable
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

@Serializable
data class SignedEntitlementsPayload(
    val uid: String = "",
    val hh: String = "",
    val tier: String = "FREE",
    val prem: Boolean = false,
    val own: Boolean = false,
    val inh: Boolean = false,
    val until: Long? = null,
    val sync: Boolean = false,
    val files: Boolean = false,
    val family: Boolean = false,
    val aiMedia: Boolean = false,
    val trialLim: Int = 3,
    val trialRem: Int = 0,
    val maxMem: Int = 2,
    val iat: Long = 0L,
    val exp: Long = 0L,
    val kid: String = ""
)

/**
 * Verifies server-issued ECDSA P-256 (SHA256withECDSA) signed entitlements tokens
 * using native Android java.security (API 26+, zero external dependencies).
 */
object EntitlementsVerifier {
    private const val SIGNATURE_ALGO = "SHA256withECDSA"

    fun verify(
        token: String,
        publicKeySpkiBase64: String,
        expectedUserId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): SignedEntitlementsPayload? {
        if (token.isBlank() || publicKeySpkiBase64.isBlank()) return null
        val dot = token.indexOf('.')
        if (dot <= 0 || dot >= token.lastIndex || dot != token.lastIndexOf('.')) return null

        val payloadB64 = token.substring(0, dot)
        val sigB64 = token.substring(dot + 1)

        return runCatching {
            val spkiBytes = Base64.decode(publicKeySpkiBase64.trim(), Base64.DEFAULT)
            val publicKey = KeyFactory.getInstance("EC")
                .generatePublic(X509EncodedKeySpec(spkiBytes))

            val sigBytes = Base64.decode(sigB64, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
            val verifier = Signature.getInstance(SIGNATURE_ALGO).apply {
                initVerify(publicKey)
                update(payloadB64.toByteArray(Charsets.US_ASCII))
            }
            if (!verifier.verify(sigBytes)) return null

            val payloadJson = String(
                Base64.decode(payloadB64, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP),
                Charsets.UTF_8
            )
            val parsed = ApiJson.instance.decodeFromString(
                SignedEntitlementsPayload.serializer(),
                payloadJson
            )
            if (expectedUserId.isNotBlank() && parsed.uid != expectedUserId) return null
            if (parsed.exp <= 0L || parsed.exp <= nowMillis) return null
            if (parsed.prem && parsed.until != null && parsed.until <= nowMillis) return null
            parsed
        }.getOrNull()
    }
}
