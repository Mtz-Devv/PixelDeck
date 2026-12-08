package dev.pixeldeck.client

import dev.pixeldeck.client.data.WeatherRepository
import dev.pixeldeck.client.model.MediaStatePayload
import dev.pixeldeck.client.model.MessageType
import dev.pixeldeck.client.model.ServerHelloPayload
import dev.pixeldeck.client.model.SystemMetricsPayload
import dev.pixeldeck.client.model.WireEnvelope
import dev.pixeldeck.client.network.ClientCryptoSession
import dev.pixeldeck.client.network.NsdDiscoveryManager
import dev.pixeldeck.client.network.ServerIdentityMismatchException
import dev.pixeldeck.client.ui.theme.OledColors
import dev.pixeldeck.client.ui.theme.parseHexColor
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class PixelDeckProtocolAndCryptoTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = true
    }

    @Test
    fun `ECDH P-256 handshake verifies ECDSA signature, enforces TOFU, and encrypts AES-256-GCM`() {
        val encoder = Base64.getEncoder()
        val decoder = Base64.getDecoder()

        // Simulate macOS ServerCryptoHandshake generating P-256 identity & ephemeral keys
        val kpg = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }
        val serverIdentity = kpg.generateKeyPair()
        val serverEphemeral = kpg.generateKeyPair()
        val serverNonce = ByteArray(16).also { SecureRandom().nextBytes(it) }

        val signer = Signature.getInstance("SHA256withECDSA").apply {
            initSign(serverIdentity.private)
            update(serverEphemeral.public.encoded)
            update(serverNonce)
        }
        val signatureDER = signer.sign()

        val serverHello = ServerHelloPayload(
            ephemeralPublicKey = encoder.encodeToString(serverEphemeral.public.encoded),
            identityPublicKey = encoder.encodeToString(serverIdentity.public.encoded),
            serverNonce = encoder.encodeToString(serverNonce),
            signature = encoder.encodeToString(signatureDER)
        )

        // 1. TOFU initial handshake (no prior pinned fingerprint) succeeds
        val result = ClientCryptoSession.establishFromServerHello(
            serverHello = serverHello,
            pinnedFingerprint = null
        )
        assertTrue(result.session.serverFingerprint.matches(Regex("([0-9A-F]{2}:){7}[0-9A-F]{2}")))

        // 2. Simulate macOS server deriving matching AES-256-GCM session key from CLIENT_HELLO
        val clientPub = KeyFactory.getInstance("EC")
            .generatePublic(X509EncodedKeySpec(decoder.decode(result.clientHello.ephemeralPublicKey)))
        val clientNonce = decoder.decode(result.clientHello.clientNonce)
        val serverKA = KeyAgreement.getInstance("ECDH").apply {
            init(serverEphemeral.private)
            doPhase(clientPub, true)
        }
        val serverShared = serverKA.generateSecret()
        val serverKey = ClientCryptoSession.hkdfSha256(
            ikm = serverShared,
            salt = serverNonce + clientNonce,
            info = "PixelDeck-v2-AES256GCM".encodeToByteArray()
        )

        // 3. Encrypt on client -> decrypt on server, and vice versa
        val sampleJson = json.encodeToString(
            WireEnvelope(
                type = MessageType.SYSTEM_METRICS,
                timestamp = 1733640002000L,
                payload = SystemMetricsPayload(
                    cpuPercent = 31.2,
                    ramUsedGb = 14.8,
                    ramTotalGb = 32.0,
                    tempCelsius = 48.5,
                    outputVolume = 70,
                    isMicMuted = true
                )
            )
        )
        val sealed = result.session.seal(sampleJson)
        val serverCipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(serverKey, "AES"),
                GCMParameterSpec(128, decoder.decode(sealed.iv))
            )
        }
        val serverPlaintext = serverCipher.doFinal(decoder.decode(sealed.ct)).decodeToString()
        assertEquals(sampleJson, serverPlaintext)
        assertEquals(sampleJson, result.session.open(sealed))

        // 4. TOFU mismatch (MITM presenting another identity key) MUST throw ServerIdentityMismatchException
        assertThrows(ServerIdentityMismatchException::class.java) {
            ClientCryptoSession.establishFromServerHello(
                serverHello = serverHello,
                pinnedFingerprint = "00:11:22:33:44:55:66:77"
            )
        }
    }

    @Test
    fun `ProtocolModels JSON contract supports deduplicated artworkId and audio metrics`() {
        val raw = """
            {
              "type": "MEDIA_STATE",
              "timestamp": 1733640002500,
              "payload": {
                "isPlaying": true,
                "track": "Track ||| Pipes",
                "artist": "Daft Punk",
                "album": "Discovery",
                "durationMs": 210000,
                "progressMs": 64000,
                "artworkId": "art_a1b2c3d4",
                "artworkBase64": null
              }
            }
        """.trimIndent()

        val decoded = json.decodeFromString<WireEnvelope<MediaStatePayload>>(raw)
        assertEquals(MessageType.MEDIA_STATE, decoded.type)
        assertEquals("Track ||| Pipes", decoded.payload.track)
        assertEquals("art_a1b2c3d4", decoded.payload.artworkId)
        assertNull(decoded.payload.artworkBase64)
    }

    @Test
    fun `IPv4 and IPv6 host normalization formats WebSocket URLs safely`() {
        val ipv4 = InetAddress.getByName("192.168.1.42")
        assertEquals("192.168.1.42", NsdDiscoveryManager.formatHostForWebSocket(ipv4))

        val globalIpv6 = InetAddress.getByName("fd00::1234")
        assertEquals("[fd00:0:0:0:0:0:0:1234]", NsdDiscoveryManager.formatHostForWebSocket(globalIpv6))

        val linkLocalIpv6 = InetAddress.getByName("fe80::1")
        assertNull(NsdDiscoveryManager.formatHostForWebSocket(linkLocalIpv6))

        assertEquals("[fd00::1]", NsdDiscoveryManager.normalizeManualHost("fd00::1%wlan0"))
        assertEquals("192.168.0.10", NsdDiscoveryManager.normalizeManualHost(" 192.168.0.10 "))
    }

    @Test
    fun `Hex color parser and WMO weather translations work accurately`() {
        assertEquals(OledColors.IosGreen, parseHexColor("#30D158"))
        assertEquals(OledColors.IosBlue, parseHexColor("invalid-hex", fallback = OledColors.IosBlue))
        assertEquals("Despejado", WeatherRepository.wmoCodeToSpanish(0))
        assertEquals("Tormenta", WeatherRepository.wmoCodeToSpanish(95))
        assertNotNull(WeatherRepository.wmoCodeToSpanish(999))
    }
}
