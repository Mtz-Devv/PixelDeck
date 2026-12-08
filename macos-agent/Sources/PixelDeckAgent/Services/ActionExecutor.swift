import AppKit
import Foundation

/// Executes configured DeckButton actions on macOS.
final class ActionExecutor: Sendable {
    private let spotifyService: SpotifyService

    init(spotifyService: SpotifyService) {
        self.spotifyService = spotifyService
    }

    func execute(button: DeckButton) async -> ActionAckPayload {
        switch button.action.type {
        case .launchApp:
            return await launchApp(button: button)
        case .runScript:
            return runKittyScript(button: button)
        case .mediaCommand:
            guard let command = button.action.mediaCommand else {
                return ActionAckPayload(buttonId: button.id, success: false, message: "Sin comando multimedia asignado")
            }
            let (ok, msg) = await spotifyService.executeCommand(command)
            return ActionAckPayload(buttonId: button.id, success: ok, message: msg)
        }
    }

    @MainActor
    private func launchApp(button: DeckButton) async -> ActionAckPayload {
        guard let rawPath = button.action.appPath, !rawPath.isEmpty else {
            return ActionAckPayload(buttonId: button.id, success: false, message: "Ruta de .app vacía")
        }

        let expandedPath = (rawPath as NSString).expandingTildeInPath
        let url = URL(fileURLWithPath: expandedPath)

        guard FileManager.default.fileExists(atPath: expandedPath) else {
            return ActionAckPayload(buttonId: button.id, success: false, message: "No se encontró: \(url.lastPathComponent)")
        }

        let config = NSWorkspace.OpenConfiguration()
        config.activates = true

        do {
            _ = try await NSWorkspace.shared.openApplication(at: url, configuration: config)
            return ActionAckPayload(buttonId: button.id, success: true, message: "Abierto \(url.deletingPathExtension().lastPathComponent)")
        } catch {
            return ActionAckPayload(buttonId: button.id, success: false, message: error.localizedDescription)
        }
    }

    private func runKittyScript(button: DeckButton) -> ActionAckPayload {
        let rawDir = (button.action.workingDirectory ?? "~").trimmingCharacters(in: .whitespacesAndNewlines)
        let expandedDir = ((rawDir.isEmpty ? "~" : rawDir) as NSString).expandingTildeInPath
        let command = (button.action.command ?? "").trimmingCharacters(in: .whitespacesAndNewlines)

        let shellCommand: String
        if command.isEmpty {
            shellCommand = "exec $SHELL -l"
        } else {
            shellCommand = "\(command); exec $SHELL -l"
        }

        let kittyCandidates = [
            "/Applications/kitty.app/Contents/MacOS/kitty",
            "/opt/homebrew/bin/kitty",
            "/usr/local/bin/kitty",
            (NSHomeDirectory() as NSString).appendingPathComponent("Applications/kitty.app/Contents/MacOS/kitty")
        ]

        let process = Process()
        if let kittyBin = kittyCandidates.first(where: { FileManager.default.isExecutableFile(atPath: $0) }) {
            process.executableURL = URL(fileURLWithPath: kittyBin)
            process.arguments = [
                "--single-instance=no",
                "--directory", expandedDir,
                "/bin/zsh", "-lc", shellCommand
            ]
        } else {
            // Fallback using `open -na kitty` if kitty is installed via another path
            process.executableURL = URL(fileURLWithPath: "/usr/bin/open")
            process.arguments = [
                "-na", "kitty",
                "--args",
                "--directory", expandedDir,
                "/bin/zsh", "-lc", shellCommand
            ]
        }

        do {
            try process.run()
            return ActionAckPayload(buttonId: button.id, success: true, message: "Ejecutado en Kitty")
        } catch {
            return ActionAckPayload(buttonId: button.id, success: false, message: "Error iniciando Kitty: \(error.localizedDescription)")
        }
    }
}
