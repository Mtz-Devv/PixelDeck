# PixelDeck

Monorepo nativo que convierte un teléfono Android OLED (como Google Pixel) en un **dock inteligente estilo iOS StandBy + Stream Deck 5×3** conectado por Wi-Fi 6 / 5 GHz a tu Mac (Apple Silicon) con **cifrado de extremo a extremo (`ECDH P-256 + AES-256-GCM`)**.

---

## Estructura del Monorepo

```text
PixelDeck/
├── macos-agent/            # App nativa de barra de menú en macOS (Swift 6 / SwiftUI / AppKit / CoreAudio / SPM)
├── android-client/         # App nativa de Android (Kotlin 2.1 / Jetpack Compose / ViewModel / Keystore)
├── shared-protocol/
│   └── PROTOCOL.md         # Especificación v1.1 del protocolo cifrado sobre WebSocket
├── .github/workflows/
│   └── ci.yml              # Integración continua (macOS Swift 6 + Android SDK 35 / R8)
├── LICENSE
├── .gitignore
└── README.md
```

---

## Características Principales

- **Seguridad E2EE en LAN:** Handshake efímero `ECDH P-256` firmado con identidad `ECDSA` persistente en Keychain, verificación TOFU anti-MITM, cifrado `AES-256-GCM`, PIN de **6 dígitos** con expiración de 5 minutos y bloqueo antifuerza bruta, y almacenamiento cifrado en **macOS Keychain** y **Android Keystore**.
- **Alto Rendimiento y Ahorro de Batería:**
  - En macOS: control instantáneo de volumen y micrófono por **CoreAudio HAL**, eventos `DistributedNotificationCenter` para **Spotify y Apple Music** sin reenviar carátulas repetidas (`artworkId`), `AXObserver` con debounce para notificaciones y **0% de CPU en reposo** cuando no hay clientes conectados.
  - En Android: pausa automática de `NsdManager` / `MulticastLock` tras conectar, **Modo Noche automático** por sensor de luz ambiental (`< 3 lux`), pixel-shifting OLED sin recortes y caché LRU por bytes con SHA-256.

---

## Requisitos Previos

### macOS (`macos-agent`)
- macOS 14.0 (Sonoma) o superior (Apple Silicon recomendado).
- Swift 6.0+ / Xcode Command Line Tools (`xcode-select --install`).
- Opcional: **Spotify** o **Apple Music** (para multimedia) y **Kitty** o **Terminal.app** para acciones `RUN_SCRIPT`.

### Android (`android-client`)
- JDK 17+ (`openjdk@17` o `temurin@17`).
- Android SDK Command-Line Tools con `platform-tools`, `platforms;android-35` y `build-tools;35.0.0`.
- Teléfono Android con Depuración USB (`adb`) o Depuración inalámbrica en la misma red local que la Mac.

> **Instalación rápida por terminal en macOS (Apple Silicon con Homebrew):**
> ```bash
> brew install openjdk@17
> brew install --cask android-commandlinetools
>
> # Configurar JAVA_HOME (openjdk@17 de Homebrew es keg-only) y ANDROID_HOME de forma permanente
> cat << 'EOF' >> ~/.zshrc
> export JAVA_HOME="/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
> export ANDROID_HOME="$HOME/Library/Android/sdk"
> export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
> EOF
> source ~/.zshrc
>
> # Descargar paquetes requeridos del Android SDK 35 y adb
> mkdir -p "$ANDROID_HOME"
> yes | sdkmanager --sdk_root="$ANDROID_HOME" --licenses
> sdkmanager --sdk_root="$ANDROID_HOME" "platform-tools" "platforms;android-35" "build-tools;35.0.0"
> ```

---

## 1. Compilar y Ejecutar `macos-agent`

### Opción A: Compilar, probar y ejecutar con Swift Package Manager
```bash
cd ~/Documents/PixelDeck/macos-agent
swift test
swift run PixelDeckAgent
```

### Opción B: Generar el bundle nativo `.app` (`LSUIElement = true`, con ícono `.icns`)
```bash
cd ~/Documents/PixelDeck/macos-agent
chmod +x build-app.sh
./build-app.sh
open ./PixelDeckAgent.app
```

---

## 2. Compilar e Instalar `android-client` (100% por CLI)

> `gradlew` detecta automáticamente `openjdk@17` de Homebrew y `$HOME/Library/Android/sdk`, y verifica la integridad SHA-256 de Gradle `8.11.1`.

```bash
cd ~/Documents/PixelDeck/android-client
chmod +x gradlew

# Ejecutar tests unitarios y compilar APK Debug
./gradlew testDebugUnitTest assembleDebug

# Instalar directamente en tu Pixel conectado por USB/Wi-Fi (adb)
./gradlew installDebug

# (Opcional) Iniciar la app desde terminal
adb shell am start -n dev.pixeldeck.client/.MainActivity
```

El APK generado se encuentra en:
`android-client/app/build/outputs/apk/debug/app-debug.apk`

---

## 3. Vinculación y Uso

1. Inicia `PixelDeckAgent` en tu Mac; haz clic en su ícono de barra de menú para ver el **PIN temporal de 6 dígitos** y la huella ECDSA.
2. Abre **PixelDeck** en tu Android (en orientación horizontal, en la misma red Wi-Fi).
3. La app descubrirá tu Mac vía Bonjour (`_pixeldeck._tcp`), negociará el canal cifrado `ECDH P-256 + AES-256-GCM` y pedirá el **PIN de 6 dígitos** solo la primera vez.
4. Tras vincularse, fija la huella criptográfica del servidor (TOFU) y guarda el token en **Android Keystore** para reconexiones silenciosas.
5. Usa **"Abrir Editor de Deck"** en macOS para organizar botones `5×3`, importar/exportar perfiles JSON y sincronizar en tiempo real.

---

## Protocolo

Consulta la especificación completa en [shared-protocol/PROTOCOL.md](shared-protocol/PROTOCOL.md).
