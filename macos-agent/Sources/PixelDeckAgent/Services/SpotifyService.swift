import AppKit
import Foundation

/// Reads Spotify playback metadata/artwork and dispatches media & system audio commands via NSAppleScript.
final class SpotifyService: @unchecked Sendable {
    private let queue = DispatchQueue(label: "dev.pixeldeck.spotify", qos: .utility)
    private var timer: DispatchSourceTimer?

    private var cachedArtworkURL: String = ""
    private var cachedArtworkBase64: String?
    private var lastEmittedState: MediaStatePayload?
    private var savedMicVolume: Int = 75

    private let onStateUpdate: @Sendable (MediaStatePayload) -> Void

    init(onStateUpdate: @escaping @Sendable (MediaStatePayload) -> Void) {
        self.onStateUpdate = onStateUpdate
    }

    func start(intervalSeconds: TimeInterval = 1.5) {
        queue.async { [weak self] in
            guard let self else { return }
            self.timer?.cancel()
            let timer = DispatchSource.makeTimerSource(queue: self.queue)
            timer.schedule(deadline: .now() + 0.5, repeating: intervalSeconds)
            timer.setEventHandler { [weak self] in
                self?.pollSpotify()
            }
            timer.resume()
            self.timer = timer
        }
    }

    func stop() {
        queue.async { [weak self] in
            self?.timer?.cancel()
            self?.timer = nil
        }
    }

    func currentStateSnapshot() -> MediaStatePayload {
        queue.sync {
            lastEmittedState ?? .idle
        }
    }

    func executeCommand(_ command: MediaCommandType) async -> (Bool, String) {
        await withCheckedContinuation { continuation in
            queue.async { [weak self] in
                guard let self else {
                    continuation.resume(returning: (false, "SpotifyService unavailable"))
                    return
                }
                let result = self.runCommandSync(command)
                // Immediately refresh Spotify state after a playback command
                if command == .playPause || command == .next || command == .previous {
                    self.queue.asyncAfter(deadline: .now() + 0.25) { [weak self] in
                        self?.pollSpotify(forceEmit: true)
                    }
                }
                continuation.resume(returning: result)
            }
        }
    }

    // MARK: - Polling

    private func pollSpotify(forceEmit: Bool = false) {
        let script = """
        if application "Spotify" is running then
            tell application "Spotify"
                try
                    set pState to player state as string
                    if pState is "stopped" then
                        return "STOPPED"
                    end if
                    set tName to name of current track
                    set tArtist to artist of current track
                    set tAlbum to album of current track
                    set tDuration to duration of current track
                    set tPos to player position
                    set tArt to artwork url of current track
                    return pState & "|||" & tName & "|||" & tArtist & "|||" & tAlbum & "|||" & (tDuration as string) & "|||" & (tPos as string) & "|||" & tArt
                on error
                    return "STOPPED"
                end try
            end tell
        else
            return "NOT_RUNNING"
        end if
        """

        guard let output = runAppleScript(script) else { return }

        if output == "NOT_RUNNING" || output == "STOPPED" {
            let idle = MediaStatePayload.idle
            if forceEmit || lastEmittedState != idle {
                lastEmittedState = idle
                onStateUpdate(idle)
            }
            return
        }

        let parts = output.components(separatedBy: "|||")
        guard parts.count >= 7 else { return }

        let isPlaying = parts[0].lowercased() == "playing"
        let track = parts[1]
        let artist = parts[2]
        let album = parts[3]
        // Spotify returns duration in milliseconds and player position in seconds
        let durationMs = Int64(Double(parts[4].replacingOccurrences(of: ",", with: ".")) ?? 0)
        let positionSec = Double(parts[5].replacingOccurrences(of: ",", with: ".")) ?? 0
        let progressMs = Int64(positionSec * 1000.0)
        let artworkURL = parts[6]

        if artworkURL != cachedArtworkURL {
            cachedArtworkURL = artworkURL
            cachedArtworkBase64 = nil
            if !artworkURL.isEmpty {
                fetchArtworkAsync(urlString: artworkURL)
            }
        }

        let state = MediaStatePayload(
            isPlaying: isPlaying,
            track: track,
            artist: artist,
            album: album,
            durationMs: max(0, durationMs),
            progressMs: max(0, progressMs),
            artworkBase64: cachedArtworkBase64
        )

        let changedSignificantly: Bool
        if let prev = lastEmittedState {
            changedSignificantly =
                prev.isPlaying != state.isPlaying ||
                prev.track != state.track ||
                prev.artist != state.artist ||
                prev.artworkBase64 != state.artworkBase64 ||
                abs(prev.progressMs - state.progressMs) >= 1000
        } else {
            changedSignificantly = true
        }

        if forceEmit || changedSignificantly {
            lastEmittedState = state
            onStateUpdate(state)
        }
    }

    private func fetchArtworkAsync(urlString: String) {
        guard let url = URL(string: urlString) else { return }
        let task = URLSession.shared.dataTask(with: url) { [weak self] data, _, _ in
            guard let self, let data, let resized = Self.resizeToJPEGBase64(data: data, maxDimension: 240) else {
                return
            }
            self.queue.async {
                guard self.cachedArtworkURL == urlString else { return }
                self.cachedArtworkBase64 = resized
                if let current = self.lastEmittedState {
                    let updated = MediaStatePayload(
                        isPlaying: current.isPlaying,
                        track: current.track,
                        artist: current.artist,
                        album: current.album,
                        durationMs: current.durationMs,
                        progressMs: current.progressMs,
                        artworkBase64: resized
                    )
                    self.lastEmittedState = updated
                    self.onStateUpdate(updated)
                }
            }
        }
        task.resume()
    }

    // MARK: - Command Execution

    private func runCommandSync(_ command: MediaCommandType) -> (Bool, String) {
        switch command {
        case .playPause:
            let ok = runAppleScript("""
            if application "Spotify" is running then
                tell application "Spotify" to playpause
                return "OK"
            else
                tell application "Spotify" to activate
                return "OPENED"
            end if
            """) != nil
            return (ok, ok ? "Spotify Play/Pause" : "Error controlando Spotify")

        case .next:
            let ok = runAppleScript("""
            if application "Spotify" is running then
                tell application "Spotify" to next track
                return "OK"
            end if
            return "NOT_RUNNING"
            """) == "OK"
            return (ok, ok ? "Siguiente pista" : "Spotify no está en ejecución")

        case .previous:
            let ok = runAppleScript("""
            if application "Spotify" is running then
                tell application "Spotify" to previous track
                return "OK"
            end if
            return "NOT_RUNNING"
            """) == "OK"
            return (ok, ok ? "Pista anterior" : "Spotify no está en ejecución")

        case .volUp:
            let out = runAppleScript("""
            set curVol to output volume of (get volume settings)
            set newVol to curVol + 6
            if newVol > 100 then set newVol to 100
            set volume output volume newVol
            return newVol as string
            """)
            return (out != nil, out.map { "Volumen: \($0)%" } ?? "Error ajustando volumen")

        case .volDown:
            let out = runAppleScript("""
            set curVol to output volume of (get volume settings)
            set newVol to curVol - 6
            if newVol < 0 then set newVol to 0
            set volume output volume newVol
            return newVol as string
            """)
            return (out != nil, out.map { "Volumen: \($0)%" } ?? "Error ajustando volumen")

        case .muteMic:
            let currentStr = runAppleScript("return (input volume of (get volume settings)) as string")
            let currentInput = Int(currentStr ?? "0") ?? 0
            if currentInput > 0 {
                savedMicVolume = currentInput
                let ok = runAppleScript("set volume input volume 0\nreturn \"OK\"") != nil
                return (ok, "Micrófono silenciado")
            } else {
                let restore = max(25, savedMicVolume)
                let ok = runAppleScript("set volume input volume \(restore)\nreturn \"OK\"") != nil
                return (ok, "Micrófono activado (\(restore)%)")
            }
        }
    }

    private func runAppleScript(_ source: String) -> String? {
        var errorDict: NSDictionary?
        guard let script = NSAppleScript(source: source) else { return nil }
        let descriptor = script.executeAndReturnError(&errorDict)
        if errorDict != nil {
            return nil
        }
        return descriptor.stringValue
    }

    private static func resizeToJPEGBase64(data: Data, maxDimension: CGFloat) -> String? {
        guard let image = NSImage(data: data) else { return nil }
        let targetSize = NSSize(width: maxDimension, height: maxDimension)
        guard let bitmap = NSBitmapImageRep(
            bitmapDataPlanes: nil,
            pixelsWide: Int(maxDimension),
            pixelsHigh: Int(maxDimension),
            bitsPerSample: 8,
            samplesPerPixel: 4,
            hasAlpha: true,
            isPlanar: false,
            colorSpaceName: .deviceRGB,
            bytesPerRow: 0,
            bitsPerPixel: 0
        ) else { return nil }

        bitmap.size = targetSize
        NSGraphicsContext.saveGraphicsState()
        NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: bitmap)
        NSGraphicsContext.current?.imageInterpolation = .high
        image.draw(in: NSRect(origin: .zero, size: targetSize), from: .zero, operation: .copy, fraction: 1.0)
        NSGraphicsContext.restoreGraphicsState()

        guard let jpeg = bitmap.representation(using: .jpeg, properties: [.compressionFactor: 0.72]) else {
            return nil
        }
        return jpeg.base64EncodedString()
    }
}
