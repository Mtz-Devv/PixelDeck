# PixelDeck

Monorepo nativo que convierte un teléfono Android OLED (como Google Pixel) en un **dock inteligente estilo iOS StandBy + Stream Deck 5×3** conectado por Wi-Fi 6 / 5 GHz a tu Mac (Apple Silicon).

---

## Estructura del Monorepo

```text
PixelDeck/
├── macos-agent/            # App nativa de barra de menú en macOS (Swift 6 / SwiftUI / AppKit / SPM)
├── android-client/         # App nativa de Android (Kotlin / Jetpack Compose / Gradle CLI)
├── shared-protocol/
│   └── PROTOCOL.md         # Especificación exacta del protocolo JSON sobre WebSocket
├── .gitignore
└── README.md
```

---

## Requisitos Previos

### macOS (`macos-agent`)
- macOS 14.0 (Sonoma) o superior (Apple Silicon recomendado).
- Swift 6.0+ / Xcode Command Line Tools (`xcode-select --install`).
- Opcional: **Spotify** (para control y carátula multimedia) y **Kitty** (`/Applications/kitty.app` o `brew install --cask kitty`) para las acciones `RUN_SCRIPT`.

### Android (`android-client`)
- JDK 17+ (`JAVA_HOME` configurado).
- Android SDK Command-Line Tools con `platform-tools`, `platforms;android-35` y `build-tools;35.0.0` (`ANDROID_HOME` configurado).
- Teléfono Android con Depuración USB (`adb`) o Wi-Fi en la misma red local que la Mac.

> Si aún no tienes JDK 17 o Android SDK en tu Mac, puedes instalarlos por terminal sin Android Studio:
> ```bash
> brew install --cask temurin@17 android-commandlinetools
> export JAVA_HOME=$(/usr/libexec/java_home -v 17)
> export ANDROID_HOME="$HOME/Library/Android/sdk"
> mkdir -p "$ANDROID_HOME"
> sdkmanager --sdk_root="$ANDROID_HOME" "platform-tools" "platforms;android-35" "build-tools;35.0.0"
> yes | sdkmanager --sdk_root="$ANDROID_HOME" --licenses
> ```

---

## 1. Compilar y Ejecutar `macos-agent`

### Opción A: Compilar y ejecutar directamente con Swift Package Manager
```bash
cd ~/Documents/PixelDeck/macos-agent
swift build
swift run PixelDeckAgent
```

### Opción B: Generar el bundle nativo `.app` (`LSUIElement = true`, sin ícono en el Dock)
```bash
cd ~/Documents/PixelDeck/macos-agent
chmod +x build-app.sh
./build-app.sh
open ./PixelDeckAgent.app
```

> **Permisos recomendados en macOS:**
> - **Red Local:** Acepta el diálogo de permiso para permitir descubrimiento Bonjour (`_pixeldeck._tcp`) y WebSocket.
> - **Accesibilidad:** Haz clic en **Activar** dentro del popover de la barra de menú (o en *Ajustes del Sistema → Privacidad y Seguridad → Accesibilidad*) para habilitar la lectura y descarte de notificaciones de macOS.
> - **Automatización:** Acepta el permiso de AppleEvents cuando controle Spotify por primera vez.

Los archivos de configuración y tokens persistentes se almacenan localmente en:
- `~/Library/Application Support/PixelDeck/deck_config.json`
- `~/Library/Application Support/PixelDeck/auth.json` (permisos `0600`)

---

## 2. Compilar e Instalar `android-client` (100% por CLI)

```bash
cd ~/Documents/PixelDeck/android-client
chmod +x gradlew

# Compilar APK Debug
./gradlew assembleDebug

# Instalar directamente en tu Pixel conectado por USB/Wi-Fi (adb)
./gradlew installDebug

# (Opcional) Iniciar la app desde terminal
adb shell am start -n dev.pixeldeck.client/.MainActivity
```

El APK generado se encuentra en:
`android-client/app/build/outputs/apk/debug/app-debug.apk`

> **Nota sobre `gradlew`:** Si `gradle/wrapper/gradle-wrapper.jar` no existe todavía, el script `gradlew` incluido lo descarga automáticamente de la distribución oficial de Gradle `8.11.1` en la primera ejecución.

---

## 3. Vinculación y Uso

1. Inicia `PixelDeckAgent` en tu Mac; aparecerá el ícono de cuadrícula en la barra de menú junto al Wi-Fi.
2. Haz clic en el ícono para ver el **PIN aleatorio de 4 dígitos** y el estado de conexión.
3. Abre **PixelDeck** en tu Android (en orientación horizontal, conectado al mismo Wi-Fi 5 GHz).
4. La app detectará automáticamente tu Mac vía Bonjour (`_pixeldeck._tcp`) y pedirá el **PIN de 4 dígitos** solo la primera vez.
5. Tras autenticarse, se emite un **token persistente** para reconexiones automáticas silenciosas y heartbeat `PING`/`PONG` cada 5 segundos.
6. Abre **"Abrir Editor de Deck"** en macOS para arrastrar botones en la cuadrícula `5×3`, elegir íconos (SF Symbols o `.app`), configurar acciones (`LAUNCH_APP`, `RUN_SCRIPT` en Kitty, `MEDIA_COMMAND`) y guardar para sincronizar en tiempo real.

---

## Protocolo

Consulta la especificación completa de mensajes, descubrimiento Bonjour y flujo de autenticación en [shared-protocol/PROTOCOL.md](shared-protocol/PROTOCOL.md).
