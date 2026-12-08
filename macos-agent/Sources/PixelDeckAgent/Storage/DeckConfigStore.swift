import AppKit
import Foundation

enum IconRenderer {
    /// Extracts an application bundle's icon and encodes it as a 96x96 PNG Base64 string.
    @MainActor
    static func appIconBase64(forAppPath path: String, size: CGFloat = 96) -> String? {
        guard FileManager.default.fileExists(atPath: path) else { return nil }
        let icon = NSWorkspace.shared.icon(forFile: path)
        return pngBase64(from: icon, size: size)
    }

    /// Renders an SF Symbol into a monochrome white 96x96 PNG Base64 string so Android displays the exact glyph.
    @MainActor
    static func sfSymbolBase64(symbolName: String, size: CGFloat = 96) -> String? {
        let config = NSImage.SymbolConfiguration(pointSize: size * 0.56, weight: .semibold)
        guard let symbol = NSImage(systemSymbolName: symbolName, accessibilityDescription: nil)?
            .withSymbolConfiguration(config) else {
            return nil
        }

        let targetSize = NSSize(width: size, height: size)
        let rendered = NSImage(size: targetSize)
        rendered.lockFocus()
        defer { rendered.unlockFocus() }

        NSColor.clear.set()
        NSRect(origin: .zero, size: targetSize).fill()

        let repSize = symbol.size
        let scale = min((size * 0.78) / max(repSize.width, 1), (size * 0.78) / max(repSize.height, 1))
        let drawW = repSize.width * scale
        let drawH = repSize.height * scale
        let drawRect = NSRect(
            x: (size - drawW) / 2.0,
            y: (size - drawH) / 2.0,
            width: drawW,
            height: drawH
        )

        symbol.draw(in: drawRect, from: .zero, operation: .sourceOver, fraction: 1.0)
        NSColor.white.set()
        drawRect.fill(using: .sourceAtop)

        return pngBase64(from: rendered, size: size)
    }

    @MainActor
    static func pngBase64(from image: NSImage, size: CGFloat) -> String? {
        let targetSize = NSSize(width: size, height: size)
        guard let bitmap = NSBitmapImageRep(
            bitmapDataPlanes: nil,
            pixelsWide: Int(size),
            pixelsHigh: Int(size),
            bitsPerSample: 8,
            samplesPerPixel: 4,
            hasAlpha: true,
            isPlanar: false,
            colorSpaceName: .deviceRGB,
            bytesPerRow: 0,
            bitsPerPixel: 0
        ) else {
            return nil
        }
        bitmap.size = targetSize

        NSGraphicsContext.saveGraphicsState()
        NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: bitmap)
        NSGraphicsContext.current?.imageInterpolation = .high
        image.draw(in: NSRect(origin: .zero, size: targetSize), from: .zero, operation: .copy, fraction: 1.0)
        NSGraphicsContext.restoreGraphicsState()

        guard let pngData = bitmap.representation(using: .png, properties: [:]) else {
            return nil
        }
        return pngData.base64EncodedString()
    }
}

@MainActor
final class DeckConfigStore {
    private let fileURL: URL

    init() {
        let appSupport = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first!
        let dir = appSupport.appendingPathComponent("PixelDeck", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        self.fileURL = dir.appendingPathComponent("deck_config.json")
    }

    func load() -> DeckConfigPayload {
        if let data = try? Data(contentsOf: fileURL),
           let decoded = try? JSONDecoder().decode(DeckConfigPayload.self, from: data),
           !decoded.pages.isEmpty {
            return hydrateIcons(decoded)
        }
        let defaults = hydrateIcons(DeckConfigPayload.defaultConfig())
        save(defaults)
        return defaults
    }

    func save(_ config: DeckConfigPayload) {
        let hydrated = hydrateIcons(config)
        do {
            let encoder = JSONEncoder()
            encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
            let data = try encoder.encode(hydrated)
            try data.write(to: fileURL, options: .atomic)
        } catch {
            fputs("[DeckConfigStore] Failed to save config: \(error)\n", stderr)
        }
    }

    /// Populates `iconBase64` for every button so Android can render both real `.app` icons and SF Symbols.
    func hydrateIcons(_ config: DeckConfigPayload) -> DeckConfigPayload {
        var copy = config
        for pIdx in copy.pages.indices {
            for bIdx in copy.pages[pIdx].buttons.indices {
                var button = copy.pages[pIdx].buttons[bIdx]
                switch button.iconType {
                case .appIcon:
                    if button.iconBase64 == nil, let appPath = button.action.appPath {
                        button.iconBase64 = IconRenderer.appIconBase64(forAppPath: appPath)
                    }
                case .sfSymbol:
                    if let name = button.iconName, !name.isEmpty {
                        button.iconBase64 = IconRenderer.sfSymbolBase64(symbolName: name)
                    }
                }
                copy.pages[pIdx].buttons[bIdx] = button
            }
        }
        return copy
    }
}
