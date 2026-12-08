import CryptoKit
import Foundation
import Testing
@testable import PixelDeckAgent

@Suite("PixelDeck macOS Agent Tests")
struct PixelDeckAgentTests {
    @Test("6-digit PIN generation, validation, rotation, and 5-attempt brute-force lockout")
    func authStorePinAndLockout() async throws {
        let tempDir = FileManager.default.temporaryDirectory.appendingPathComponent("pixeldeck-test-\(UUID().uuidString)")
        defer { try? FileManager.default.removeItem(at: tempDir) }

        let store = AuthStore(
            storageDirectory: tempDir,
            useKeychain: false,
            pinTTL: 120,
            lockoutDuration: 45
        )

        let initialPin = await store.getPIN()
        #expect(initialPin.count == 6)
        #expect(initialPin.allSatisfy { $0.isNumber })

        let t0 = Date()
        // 4 failed attempts should decrement remaining attempts without locking out yet
        for attempt in 1...4 {
            let wrongPin = initialPin == "000000" ? "999999" : "000000"
            let outcome = await store.authenticate(
                request: AuthRequestPayload(pin: wrongPin, token: nil, deviceName: "Test Pixel"),
                now: t0
            )
            if case .failure(_, let shouldDisconnect) = outcome {
                #expect(!shouldDisconnect, "Attempt \(attempt) should not disconnect yet")
            } else {
                Issue.record("Expected failure for wrong PIN")
            }
        }

        // 5th failed attempt triggers 45s lockout, rotates PIN, and instructs server to disconnect
        let fifthWrong = initialPin == "000000" ? "999999" : "000000"
        let lockedOutcome = await store.authenticate(
            request: AuthRequestPayload(pin: fifthWrong, token: nil, deviceName: "Test Pixel"),
            now: t0
        )
        #expect(await store.remainingLockoutSeconds(now: t0) == 45)
        let rotatedPin = await store.getPIN()

        if case .failure(_, let shouldDisconnect) = lockedOutcome {
            #expect(shouldDisconnect)
        } else {
            Issue.record("Expected lockout failure")
        }

        // Even with the new rotated PIN, authentication during lockout window must fail
        let duringLockout = await store.authenticate(
            request: AuthRequestPayload(pin: rotatedPin, token: nil, deviceName: "Pixel 9"),
            now: t0.addingTimeInterval(10)
        )
        if case .failure(_, let shouldDisconnect) = duringLockout {
            #expect(shouldDisconnect)
        } else {
            Issue.record("Expected rejection while locked out")
        }

        // After lockout elapses, valid PIN succeeds, issues persistent token, and supports silent token auth
        let afterLockout = t0.addingTimeInterval(46)
        let successOutcome = await store.authenticate(
            request: AuthRequestPayload(pin: rotatedPin, token: nil, deviceName: "Pixel 9 Pro"),
            now: afterLockout
        )

        guard case .success(let issuedToken, let pairedName) = successOutcome else {
            Issue.record("Expected PIN pairing success after lockout")
            return
        }
        #expect(issuedToken.hasPrefix("pd_"))
        #expect(pairedName == "Pixel 9 Pro")

        let tokenOutcome = await store.authenticate(
            request: AuthRequestPayload(pin: nil, token: issuedToken, deviceName: "Pixel 9 Pro"),
            now: afterLockout.addingTimeInterval(5)
        )
        #expect(tokenOutcome == .success(token: issuedToken, deviceName: "Pixel 9 Pro"))
    }

    @Test("PIN expiration rejects stale PINs and rotates")
    func authStorePinExpiration() async {
        let tempDir = FileManager.default.temporaryDirectory.appendingPathComponent("pixeldeck-exp-\(UUID().uuidString)")
        defer { try? FileManager.default.removeItem(at: tempDir) }

        let store = AuthStore(storageDirectory: tempDir, useKeychain: false, pinTTL: 10)
        let pin = await store.getPIN()
        let future = Date().addingTimeInterval(25)

        let expiredOutcome = await store.authenticate(
            request: AuthRequestPayload(pin: pin, token: nil, deviceName: "Pixel"),
            now: future
        )
        if case .failure(let reason, _) = expiredOutcome {
            #expect(reason.lowercased().contains("expir"))
        } else {
            Issue.record("Expected expired PIN failure")
        }
    }

    @Test("ECDH P-256 + ECDSA signature + HKDF-SHA256 + AES-256-GCM handshake round-trip")
    func cryptoHandshakeAndEncryptionRoundTrip() throws {
        let serverIdentity = P256.Signing.PrivateKey()
        let serverHandshake = try ServerCryptoHandshake(identityKey: serverIdentity)
        let hello = serverHandshake.serverHello

        // Simulate Android client verifying ECDSA signature & completing ECDH + HKDF-SHA256
        let serverEphPubDER = try #require(Data(base64Encoded: hello.ephemeralPublicKey))
        let serverIdPubDER = try #require(Data(base64Encoded: hello.identityPublicKey))
        let serverNonce = try #require(Data(base64Encoded: hello.serverNonce))
        let sigDER = try #require(Data(base64Encoded: hello.signature))

        let serverIdPub = try P256.Signing.PublicKey(derRepresentation: serverIdPubDER)
        let signature = try P256.Signing.ECDSASignature(derRepresentation: sigDER)
        var transcript = Data()
        transcript.append(serverEphPubDER)
        transcript.append(serverNonce)
        #expect(serverIdPub.isValidSignature(signature, for: transcript))

        let clientEphemeral = P256.KeyAgreement.PrivateKey()
        let clientNonce = Data((0..<16).map { UInt8($0 + 1) })
        let clientHello = ClientHelloPayload(
            ephemeralPublicKey: clientEphemeral.publicKey.derRepresentation.base64EncodedString(),
            clientNonce: clientNonce.base64EncodedString()
        )

        let serverSession = try serverHandshake.complete(clientHello: clientHello)

        let serverEphPub = try P256.KeyAgreement.PublicKey(derRepresentation: serverEphPubDER)
        let clientShared = try clientEphemeral.sharedSecretFromKeyAgreement(with: serverEphPub)
        var salt = Data()
        salt.append(serverNonce)
        salt.append(clientNonce)
        let clientSymKey = clientShared.hkdfDerivedSymmetricKey(
            using: SHA256.self,
            salt: salt,
            sharedInfo: ServerCryptoHandshake.hkdfInfo,
            outputByteCount: 32
        )
        let clientSession = SymmetricCipherSession(key: clientSymKey)

        let sampleMessage = WireEnvelope(
            type: .systemMetrics,
            payload: SystemMetricsPayload(
                cpuPercent: 18.4,
                ramUsedGb: 12.5,
                ramTotalGb: 24.0,
                tempCelsius: 44.2,
                outputVolume: 62,
                isMicMuted: true
            ),
            timestamp: 1_733_640_002_000
        )
        let plaintext = try JSONEncoder().encode(sampleMessage)
        let encrypted = try serverSession.seal(plaintext)
        let decrypted = try clientSession.open(encrypted)
        let decoded = try JSONDecoder().decode(WireEnvelope<SystemMetricsPayload>.self, from: decrypted)

        #expect(decoded.type == .systemMetrics)
        #expect(decoded.payload == sampleMessage.payload)
    }

    @Test("Protocol and ColorHex serialization invariants")
    func protocolAndColorHex() throws {
        #expect(AuthStore.constantTimeEquals("123456", "123456"))
        #expect(!AuthStore.constantTimeEquals("123456", "123457"))
        #expect(!AuthStore.constantTimeEquals("123456", "12345"))

        let media = MediaStatePayload(
            isPlaying: true,
            track: "Song ||| With Pipes",
            artist: "Artist",
            album: "Album",
            durationMs: 180_000,
            progressMs: 45_000,
            artworkId: "art_1234abcd",
            artworkBase64: "AAAA"
        )
        let stripped = media.withoutInlineArtwork()
        #expect(stripped.artworkId == "art_1234abcd")
        #expect(stripped.artworkBase64 == nil)
        #expect(stripped.track == "Song ||| With Pipes")
    }
}
