package dev.pixeldeck.client.network

import dev.pixeldeck.client.model.ClientHelloPayload
import dev.pixeldeck.client.model.EncryptedEnvelopePayload
import dev.pixeldeck.client.model.ServerHelloPayload
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class ServerIdentityMismatchException(
    val expectedFingerprint: String,
    val actualFingerprint: String
) : SecurityException(
    "La identidad criptográfica de la Mac cambió ($actualFingerprint ≠ $expectedFingerprint). Posible MITM o reinstalación; desvincula para reemparejar."
)

/**
 * Ephemeral ECDH P-256 + ECDSA TOFU verification + RFC 5869 HKDF-SHA256 + AES-256-GCM transport cipher.
 * Byte-compatible with Swift CryptoKit `ServerCryptoHandshake` on macOS.
 */
class ClientCryptoSession private constructor(
    private val aesKeyBytes: ByteArray,
    val serverFingerprint: String
) {
    private val secureRandom = SecureRandom()

    fun seal(plaintext: String): EncryptedEnvelopePayload {
        val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(aesKeyBytes, "AES"), GCMParameterSpec(128, iv))
        val ctWithTag = cipher.doFinal(plaintext.encodeToByteArray())
        val encoder = Base64.getEncoder()
        return EncryptedEnvelopePayload(
            iv = encoder.encodeToString(iv),
            ct = encoder.encodeToString(ctWithTag)
        )
    }

    fun open(payload: EncryptedEnvelopePayload): String {
        val decoder = Base64.getDecoder()
        val iv = decoder.decode(payload.iv)
        require(iv.size == 12) { "Invalid GCM IV length" }
        val ctWithTag = decoder.decode(payload.ct)
        require(ctWithTag.size >= 16) { "Invalid GCM ciphertext length" }

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(aesKeyBytes, "AES"), GCMParameterSpec(128, iv))
        return cipher.doFinal(ctWithTag).decodeToString()
    }

    data class HandshakeResult(
        val session: ClientCryptoSession,
        val clientHello: ClientHelloPayload
    )

    companion object {
        private val HKDF_INFO = "PixelDeck-v2-AES256GCM".encodeToByteArray()

        fun establishFromServerHello(
            serverHello: ServerHelloPayload,
            pinnedFingerprint: String?
        ): HandshakeResult {
            val decoder = Base64.getDecoder()
            val encoder = Base64.getEncoder()

            val serverEphPubDER = decoder.decode(serverHello.ephemeralPublicKey)
            val serverIdPubDER = decoder.decode(serverHello.identityPublicKey)
            val serverNonce = decoder.decode(serverHello.serverNonce)
            val signatureDER = decoder.decode(serverHello.signature)
            require(serverNonce.size in 16..64) { "Invalid server nonce size" }

            // 1. Verify ECDSA P-256 signature over (ephemeralPublicKeyDER || serverNonce)
            val keyFactory = KeyFactory.getInstance("EC")
            val serverIdentityPub = keyFactory.generatePublic(X509EncodedKeySpec(serverIdPubDER))
            val verifier = Signature.getInstance("SHA256withECDSA")
            verifier.initVerify(serverIdentityPub)
            verifier.update(serverEphPubDER)
            verifier.update(serverNonce)
            if (!verifier.verify(signatureDER)) {
                throw SecurityException("Firma ECDSA inválida en SERVER_HELLO")
            }

            // 2. Verify TOFU pinned server identity fingerprint if previously paired
            val fingerprint = computeFingerprintHex(serverIdPubDER)
            if (!pinnedFingerprint.isNullOrBlank() &&
                !constantTimeEquals(pinnedFingerprint, fingerprint)
            ) {
                throw ServerIdentityMismatchException(
                    expectedFingerprint = pinnedFingerprint,
                    actualFingerprint = fingerprint
                )
            }

            // 3. Generate client ephemeral P-256 keypair + 16-byte clientNonce
            val kpg = KeyPairGenerator.getInstance("EC")
            kpg.initialize(ECGenParameterSpec("secp256r1"))
            val clientKeyPair = kpg.generateKeyPair()
            val clientNonce = ByteArray(16).also { SecureRandom().nextBytes(it) }

            // 4. Compute ECDH shared secret & HKDF-SHA256 256-bit AES key
            val serverEphemeralPub = keyFactory.generatePublic(X509EncodedKeySpec(serverEphPubDER))
            val keyAgreement = KeyAgreement.getInstance("ECDH")
            keyAgreement.init(clientKeyPair.private)
            keyAgreement.doPhase(serverEphemeralPub, true)
            val sharedSecret = keyAgreement.generateSecret()

            val salt = serverNonce + clientNonce
            val derivedKey = hkdfSha256(ikm = sharedSecret, salt = salt, info = HKDF_INFO)

            val clientHello = ClientHelloPayload(
                ephemeralPublicKey = encoder.encodeToString(clientKeyPair.public.encoded),
                clientNonce = encoder.encodeToString(clientNonce)
            )

            return HandshakeResult(
                session = ClientCryptoSession(derivedKey, fingerprint),
                clientHello = clientHello
            )
        }

        fun computeFingerprintHex(identityPublicKeyDER: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(identityPublicKeyDER)
            return digest.take(8).joinToString(":") { "%02X".format(it) }
        }

        internal fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray): ByteArray {
            val extractMac = Mac.getInstance("HmacSHA256")
            val effectiveSalt = if (salt.isEmpty()) ByteArray(32) else salt
            extractMac.init(SecretKeySpec(effectiveSalt, "HmacSHA256"))
            val prk = extractMac.doFinal(ikm)

            val expandMac = Mac.getInstance("HmacSHA256")
            expandMac.init(SecretKeySpec(prk, "HmacSHA256"))
            expandMac.update(info)
            expandMac.update(0x01.toByte())
            return expandMac.doFinal() // 32 bytes (256-bit AES key)
        }

        internal fun constantTimeEquals(a: String, b: String): Boolean {
            val aBytes = a.encodeToByteArray()
            val bBytes = b.encodeToByteArray()
            var diff = aBytes.size xor bBytes.size
            val maxLen = maxOf(aBytes.size, bBytes.size)
            for (i in 0 until maxLen) {
                val x = if (i < aBytes.size) aBytes[i].toInt() else 0
                val y = if (i < bBytes.size) bBytes[i].toInt() else 0
                diff = diff or (x xor y)
            }
            return diff == 0
        }
    }
}
