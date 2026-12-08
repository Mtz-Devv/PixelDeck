# PixelDeck WebSocket Protocol Specification (v1.1)

PixelDeck uses a bidirectional JSON-over-WebSocket protocol over local Wi-Fi (optimized for Wi-Fi 6 / 5 GHz LANs) protected by **ephemeral ECDH P-256 key agreement, TOFU ECDSA server identity pinning, and AES-256-GCM envelope encryption**.

---

## 1. Service Discovery (Bonjour / mDNS)

- **Service Type:** `_pixeldeck._tcp.`
- **Transport:** RFC 6455 WebSocket over TCP (`ws://<host>:<port>`) with mandatory application-layer **ECDH P-256 + AES-256-GCM** encryption
- **Default Port:** `8765` (falls back to an ephemeral port if occupied; clients MUST always use the port resolved via mDNS)
- **Peer-to-Peer (AWDL):** Disabled (`includePeerToPeer = false`) so the service is only reachable within the trusted local network
- **Max Inbound Frame Size:** `64 KB` (`65536` bytes)
- **Max Concurrent Connections:** `8`
- **TXT Record Keys:**
  - `version`: `"1.1"`
  - `host`: macOS localized computer name (e.g. `"MacBook Pro"`)

---

## 2. Message Envelope

Every WebSocket **text** frame MUST be a UTF-8 encoded JSON object with the following envelope:

```json
{
  "type": "MESSAGE_TYPE",
  "timestamp": 1733640000000,
  "payload": {}
}
```

| Field | Type | Description |
| :--- | :--- | :--- |
| `type` | `string` | Message discriminator (uppercase snake_case). |
| `timestamp` | `int64` | Unix epoch timestamp in **milliseconds**. |
| `payload` | `object` | Message-specific JSON object (`{}` when empty). |

---

## 3. Cryptographic Handshake, Pairing & Heartbeat

### 3.1 Ephemeral ECDH + TOFU Identity Handshake
1. **Server Hello (`Mac -> Pixel`):** Immediately upon WebSocket open, macOS generates a fresh ephemeral `P-256` keypair and a 16-byte `serverNonce`, signs `ephemeralPublicKeyDER || serverNonce` with its persistent Keychain `P-256` identity key (`SHA256withECDSA`), and sends `SERVER_HELLO`.
2. **Client Verification & Hello (`Pixel -> Mac`):**
   - Android verifies the ECDSA signature against `identityPublicKey`.
   - If Android already holds a pinned `serverFingerprint` (`SHA-256(identityPublicKeyDER)`), it verifies the fingerprint matches (blocking active MITM attacks).
   - Android generates its own ephemeral `P-256` keypair and 16-byte `clientNonce`, sends `CLIENT_HELLO`, and both peers derive a 256-bit session key via:
     `HKDF-SHA256(ikm = ECDH(P-256), salt = serverNonce || clientNonce, info = "PixelDeck-v2-AES256GCM", L = 32)`
3. **Encrypted Transport (`ENCRYPTED`):**
   - After `CLIENT_HELLO`, all frames in both directions are wrapped inside `type: "ENCRYPTED"` using **AES-256-GCM** (random 96-bit `iv`, `ct = ciphertext || 128-bit GCM tag`).

### 3.2 Authentication & Brute-Force Protection
- **Silent Reconnect:** If Android holds a persistent `token` (encrypted at rest via Android Keystore), it sends `AUTH_REQUEST` with `token`.
- **Initial Pairing:** Otherwise, Android prompts for the **6-digit PIN** displayed in the macOS menu bar popover and sends `AUTH_REQUEST` with `pin`.
  - PINs expire after **5 minutes** (automatically refreshed when opening the macOS popover if expired, or manually on demand).
  - PINs and tokens are verified in **constant time**.
  - After **5 failed PIN attempts**, pairing locks out for **60 seconds**, the current PIN is immediately rotated, and the offending connection is closed.
- On `AUTH_RESULT(success: true)`:
  - Android pins the server's `identityPublicKey` SHA-256 fingerprint (TOFU) and stores the token in Android Keystore-backed encrypted preferences.
  - macOS stores paired device tokens in **macOS Keychain** and immediately pushes initial snapshots: `DECK_CONFIG`, `SYSTEM_METRICS`, `MEDIA_STATE`, and active `MAC_NOTIFICATION` items.
- Unauthenticated sessions are automatically pruned after **90 seconds** regardless of `PING` traffic.

### 3.3 Heartbeat (`PING` / `PONG`)
- Android sends `PING` every **5 seconds**.
- macOS immediately responds with `PONG`.
- If Android receives no traffic for **15 seconds**, it closes the socket and reconnects with exponential backoff (`1s -> 2s -> 4s -> 8s -> 10s max`).
- macOS closes idle authenticated connections after **20 seconds** without inbound traffic.

---

## 4. Handshake & Wrapper Payloads

### 4.1 `SERVER_HELLO` (`Mac -> Pixel`, cleartext handshake)
```json
{
  "type": "SERVER_HELLO",
  "timestamp": 1733640000000,
  "payload": {
    "ephemeralPublicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE...",
    "identityPublicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE...",
    "serverNonce": "r4d9s8a1...",
    "signature": "MEUCIQ..."
  }
}
```

### 4.2 `CLIENT_HELLO` (`Pixel -> Mac`, cleartext handshake)
```json
{
  "type": "CLIENT_HELLO",
  "timestamp": 1733640000020,
  "payload": {
    "ephemeralPublicKey": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE...",
    "clientNonce": "9f8e7d6c..."
  }
}
```

### 4.3 `ENCRYPTED` (Bidirectional AES-256-GCM envelope)
```json
{
  "type": "ENCRYPTED",
  "timestamp": 1733640000050,
  "payload": {
    "iv": "base64-12-bytes",
    "ct": "base64-ciphertext-plus-16-byte-gcm-tag"
  }
}
```

---

## 5. Pixel -> Mac Inner Messages

### 5.1 `AUTH_REQUEST`
```json
{
  "type": "AUTH_REQUEST",
  "timestamp": 1733640000000,
  "payload": {
    "pin": "482915",
    "token": null,
    "deviceName": "Pixel 9 Pro"
  }
}
```

### 5.2 `EXECUTE_ACTION`
```json
{
  "type": "EXECUTE_ACTION",
  "timestamp": 1733640001000,
  "payload": {
    "buttonId": "550e8400-e29b-41d4-a716-446655440000"
  }
}
```

### 5.3 `MEDIA_COMMAND`
Supported `command` values: `PLAY_PAUSE`, `NEXT`, `PREVIOUS`, `VOL_UP`, `VOL_DOWN`, `MUTE_MIC`.

### 5.4 `DISMISS_NOTIFICATION`
```json
{
  "type": "DISMISS_NOTIFICATION",
  "timestamp": 1733640003000,
  "payload": {
    "notificationId": "notif-8f3c2a1b"
  }
}
```

### 5.5 `PING`
Keep-alive heartbeat sent every 5 seconds.

---

## 6. Mac -> Pixel Inner Messages

### 6.1 `AUTH_RESULT`
`{ "success": true, "token": "pd_...", "serverName": "MacBook Pro", "reason": null }`

### 6.2 `PONG`
Empty payload `{}`.

### 6.3 `DECK_CONFIG`
Complete configuration of Stream Deck pages and buttons (`5x3` grid, `slotIndex` `0..14`).

### 6.4 `SYSTEM_METRICS`
Pushed every **2 seconds** while at least one authenticated client is connected:
```json
{
  "type": "SYSTEM_METRICS",
  "timestamp": 1733640002000,
  "payload": {
    "cpuPercent": 24.6,
    "ramUsedGb": 11.42,
    "ramTotalGb": 32.0,
    "tempCelsius": 46.5,
    "outputVolume": 54,
    "isMicMuted": false
  }
}
```

### 6.5 `MEDIA_STATE`
Media playback state (Spotify or Apple Music). To minimize Wi-Fi bandwidth and GC churn, `artworkBase64` is only populated when the track artwork changes (`artworkId` differs) or on initial client snapshot; subsequent progress updates omit `artworkBase64` (`null`) while keeping the same `artworkId`:
```json
{
  "type": "MEDIA_STATE",
  "timestamp": 1733640002500,
  "payload": {
    "isPlaying": true,
    "track": "Midnight City",
    "artist": "M83",
    "album": "Hurry Up, We're Dreaming",
    "durationMs": 243000,
    "progressMs": 92400,
    "artworkId": "art_6c91f20b",
    "artworkBase64": "/9j/4AAQSkZJRgABAQ..."
  }
}
```

### 6.6 `MAC_NOTIFICATION` & `NOTIFICATION_DISMISSED`
- `MAC_NOTIFICATION`: pushed when a new macOS notification banner is detected.
- `NOTIFICATION_DISMISSED`: `{ "notificationId": "notif-8f3c2a1b" }` broadcast to all connected clients when a notification is dismissed so multiple screens stay synchronized.

### 6.7 `ACTION_ACK`
`{ "buttonId": "...", "success": true, "message": "Abierto Safari" }`
