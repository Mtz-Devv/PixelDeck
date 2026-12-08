import AppKit
import Combine
import SwiftUI

@main
struct PixelDeckAgentMain {
    static func main() {
        let app = NSApplication.shared
        let delegate = AppDelegate()
        app.delegate = delegate
        app.setActivationPolicy(.accessory) // No Dock icon (LSUIElement behavior even via `swift run`)
        app.run()
    }
}

@MainActor
final class AppDelegate: NSObject, NSApplicationDelegate, NSWindowDelegate {
    private var statusItem: NSStatusItem?
    private var popover: NSPopover?
    private var editorWindow: NSWindow?
    private var cancellables = Set<AnyCancellable>()

    private let coordinator = AgentCoordinator()

    func applicationDidFinishLaunching(_ notification: Notification) {
        NSApp.setActivationPolicy(.accessory)
        coordinator.start()
        setupStatusBar()
    }

    func applicationWillTerminate(_ notification: Notification) {
        coordinator.stop()
    }

    private func setupStatusBar() {
        let item = NSStatusBar.system.statusItem(withLength: NSStatusItem.variableLength)
        if let button = item.button {
            button.image = NSImage(systemSymbolName: "rectangle.grid.3x2.fill", accessibilityDescription: "PixelDeck")
            button.imagePosition = .imageLeading
            button.action = #selector(togglePopover(_:))
            button.target = self
        }
        self.statusItem = item

        let popover = NSPopover()
        popover.behavior = .transient
        popover.animates = true
        popover.contentViewController = NSHostingController(
            rootView: MenuBarPopoverView(
                coordinator: coordinator,
                onOpenDeckEditor: { [weak self] in
                    self?.popover?.performClose(nil)
                    self?.openDeckEditor()
                },
                onQuit: {
                    NSApp.terminate(nil)
                }
            )
        )
        self.popover = popover

        // Update status bar icon badge based on client connection state
        coordinator.$connectedClients
            .receive(on: DispatchQueue.main)
            .sink { [weak self] clients in
                guard let button = self?.statusItem?.button else { return }
                let symbolName = clients.isEmpty ? "rectangle.grid.3x2" : "rectangle.grid.3x2.fill"
                button.image = NSImage(systemSymbolName: symbolName, accessibilityDescription: "PixelDeck")
                button.toolTip = clients.isEmpty
                    ? "PixelDeck · Esperando Pixel"
                    : "PixelDeck · Conectado a \(clients.map(\.deviceName).joined(separator: ", "))"
            }
            .store(in: &cancellables)
    }

    @objc private func togglePopover(_ sender: AnyObject?) {
        guard let popover, let button = statusItem?.button else { return }
        if popover.isShown {
            popover.performClose(sender)
        } else {
            popover.show(relativeTo: button.bounds, of: button, preferredEdge: .minY)
            NSApp.activate(ignoringOtherApps: true)
        }
    }

    private func openDeckEditor() {
        if let existing = editorWindow {
            existing.makeKeyAndOrderFront(nil)
            NSApp.activate(ignoringOtherApps: true)
            return
        }

        let hosting = NSHostingController(rootView: DeckEditorView(coordinator: coordinator))
        let window = NSWindow(contentViewController: hosting)
        window.title = "PixelDeck — Editor de Deck"
        window.styleMask = [.titled, .closable, .miniaturizable, .resizable]
        window.setContentSize(NSSize(width: 1120, height: 680))
        window.center()
        window.isReleasedWhenClosed = false
        window.delegate = self

        self.editorWindow = window
        window.makeKeyAndOrderFront(nil)
        NSApp.activate(ignoringOtherApps: true)
    }

    func windowWillClose(_ notification: Notification) {
        // Keep agent alive in menu bar when editor window closes
    }
}
