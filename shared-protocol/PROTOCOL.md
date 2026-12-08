# PixelDeck WebSocket Protocol Specification (v1)

PixelDeck uses a bidirectional JSON-over-WebSocket protocol over local Wi-Fi (optimized for Wi-Fi 6 / 5 GHz LANs).

---

## 1. Service Discovery (Bonjour / mDNS)

- **Service Type:** `_pixeldeck._tcp.`
- **Transport:** RFC 6455 WebSocket over TCP (`ws://<host>:<port>`)
- **Default Port:** `8765` (falls back to an ephemeral port if occupied; clients MUST always use the port resolved via mDNS).
- **TXT Record Keys:**
  - `version`: `"1"`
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

## 3. Connection Lifecycle, Pairing & Heartbeat

1. **Discovery & Connect:** Android discovers `_pixeldeck._tcp` via `NsdManager`, resolves IPv4/port, and opens a WebSocket connection.
2. **Authentication:**
   - **Silent Reconnect:** If Android holds a previously issued `token`, it immediately sends `AUTH_REQUEST` with `token`.
   - **Initial Pairing:** Otherwise, Android prompts the user for the 4-digit PIN displayed in the macOS menu bar popover and sends `AUTH_REQUEST` with `pin`.
   - macOS validates the PIN or token and responds with `AUTH_RESULT`.
   - On `success: true`, macOS persists the issued token (in `~/Library/Application Support/PixelDeck/auth.json`) and immediately pushes initial snapshots: `DECK_CONFIG`, `SYSTEM_METRICS`, and `MEDIA_STATE`.
   - Any non-`AUTH_REQUEST` / non-`PING` message received before authentication is rejected and ignored.
3. **Heartbeat (`PING` / `PONG`):**
   - Android sends `PING` every **5 seconds**.
   - macOS immediately responds with `PONG`.
   - If Android receives no `PONG` for **15 seconds**, it closes the socket and reconnects with exponential backoff (`1s -> 2s -> 4s -> 8s -> 10s max`).
   - macOS closes idle connections after **20 seconds** without inbound traffic.

---

## 4. Pixel -> Mac Messages

### 4.1 `AUTH_REQUEST`
Authenticate using either a 4-digit pairing PIN or a persistent token.

```json
{
  "type": "AUTH_REQUEST",
  "timestamp": 1733640000000,
  "payload": {
    "pin": "4829",
    "token": null,
    "deviceName": "Pixel 9 Pro"
  }
}
```

| Field | Type | Required | Description |
| :--- | :--- | :--- | :--- |
| `pin` | `string?` | One of `pin` / `token` | 4-digit pairing PIN shown in macOS popover. |
| `token` | `string?` | One of `pin` / `token` | Persistent token from a previous `AUTH_RESULT`. |
| `deviceName` | `string` | Yes | Friendly client device name shown in macOS popover. |

### 4.2 `EXECUTE_ACTION`
Trigger a configured Stream Deck button by its unique ID.

```json
{
  "type": "EXECUTE_ACTION",
  "timestamp": 1733640001000,
  "payload": {
    "buttonId": "550e8400-e29b-41d4-a716-446655440000"
  }
}
```

### 4.3 `MEDIA_COMMAND`
Send a media or audio control command directly to macOS / Spotify.

```json
{
  "type": "MEDIA_COMMAND",
  "timestamp": 1733640002000,
  "payload": {
    "command": "PLAY_PAUSE"
  }
}
```

Supported `command` values:
- `PLAY_PAUSE` — Toggle Spotify playback
- `NEXT` — Next Spotify track
- `PREVIOUS` — Previous Spotify track
- `VOL_UP` — Increase macOS system output volume (+6%)
- `VOL_DOWN` — Decrease macOS system output volume (-6%)
- `MUTE_MIC` — Toggle macOS default input microphone mute (`0%` / restore previous input volume)

### 4.4 `DISMISS_NOTIFICATION`
Dismiss a macOS notification mirrored to the Android StandBy feed.

```json
{
  "type": "DISMISS_NOTIFICATION",
  "timestamp": 1733640003000,
  "payload": {
    "notificationId": "notif-8f3c2a1b"
  }
}
```

### 4.5 `PING`
Keep-alive heartbeat sent every 5 seconds.

```json
{
  "type": "PING",
  "timestamp": 1733640005000,
  "payload": {}
}
```

---

## 5. Mac -> Pixel Messages

### 5.1 `AUTH_RESULT`
Response to `AUTH_REQUEST`.

```json
{
  "type": "AUTH_RESULT",
  "timestamp": 1733640000100,
  "payload": {
    "success": true,
    "token": "pd_9f2a8c1e7b4d6031a8f5e2c9d0b14763",
    "serverName": "MacBook Pro",
    "reason": null
  }
}
```

### 5.2 `PONG`
Response to `PING`.

```json
{
  "type": "PONG",
  "timestamp": 1733640005010,
  "payload": {}
}
```

### 5.3 `DECK_CONFIG`
Complete configuration of Stream Deck pages and buttons (`5x3` grid, `slotIndex` `0..14`). Sent immediately after authentication and whenever saved in the macOS Deck Editor.

```json
{
  "type": "DECK_CONFIG",
  "timestamp": 1733640000200,
  "payload": {
    "pages": [
      {
        "id": "page-main",
        "name": "Principal",
        "buttons": [
          {
            "id": "btn-kitty-dev",
            "slotIndex": 0,
            "label": "Dev Server",
            "accentColor": "#0A84FF",
            "iconType": "SF_SYMBOL",
            "iconName": "terminal.fill",
            "iconBase64": null,
            "action": {
              "type": "RUN_SCRIPT",
              "appPath": null,
              "workingDirectory": "~/Documents",
              "command": "git status && ls -la",
              "mediaCommand": null
            }
          }
        ]
      }
    ]
  }
}
```

**Button Schema:**
- `slotIndex`: `0..14` (`row = slotIndex / 5`, `col = slotIndex % 5`).
- `accentColor`: Hex color string `#RRGGBB`.
- `iconType`: `"SF_SYMBOL"` or `"APP_ICON"`.
- `iconName`: SF Symbol name when `iconType == "SF_SYMBOL"`.
- `iconBase64`: Optional Base64-encoded PNG (always populated for `APP_ICON`, and also rendered as a fallback PNG for `SF_SYMBOL` so Android renders native macOS SF Symbols accurately).
- `action.type`:
  - `"LAUNCH_APP"`: uses `appPath` (path to `.app` bundle).
  - `"RUN_SCRIPT"`: opens Kitty terminal at `workingDirectory` and executes `command`.
  - `"MEDIA_COMMAND"`: uses `mediaCommand` (`PLAY_PAUSE`, `NEXT`, `PREVIOUS`, `VOL_UP`, `VOL_DOWN`, `MUTE_MIC`).

### 5.4 `SYSTEM_METRICS`
Pushed every **2 seconds** to authenticated clients.

```json
{
  "type": "SYSTEM_METRICS",
  "timestamp": 1733640002000,
  "payload": {
    "cpuPercent": 24.6,
    "ramUsedGb": 11.42,
    "ramTotalGb": 32.0,
    "tempCelsius": 46.5
  }
}
```

### 5.5 `MEDIA_STATE`
Spotify playback state, pushed on track/state change and periodically during playback.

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
    "artworkBase64": "/9j/4AAQSkZJRgABAQ..."
  }
}
```

### 5.6 `MAC_NOTIFICATION`
Pushed whenever a new macOS notification banner is detected via `AXUIElement` on `NotificationCenter`.

```json
{
  "type": "MAC_NOTIFICATION",
  "timestamp": 1733640004000,
  "payload": {
    "id": "notif-8f3c2a1b",
    "appName": "Messages",
    "bundleId": "com.apple.MobileSMS",
    "title": "Alex",
    "body": "¿Revisamos el PR en 5 minutos?",
    "appIconBase64": "iVBORw0KGgoAAA..."
  }
}
```

### 5.7 `ACTION_ACK`
Sent immediately after processing `EXECUTE_ACTION`, triggering a visual confirmation flash on the Android Deck tile.

```json
{
  "type": "ACTION_ACK",
  "timestamp": 1733640001120,
  "payload": {
    "buttonId": "550e8400-e29b-41d4-a716-446655440000",
    "success": true,
    "message": "Launched Safari"
  }
}
```
