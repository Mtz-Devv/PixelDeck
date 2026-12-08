import AppKit
import ApplicationServices
import Foundation

/// Monitors macOS NotificationCenter banners via AXUIElement with safe Accessibility permission handling.
@MainActor
final class NotificationMonitorService {
    private var pollTimer: Timer?
    private var axObserver: AXObserver?
    private var observedPID: pid_t?

    // Map notification ID -> AXUIElement for dismiss support
    private var activeElements: [String: AXUIElement] = [:]
    // Track seen notification fingerprints to avoid duplicates while banner stays visible
    private var seenFingerprints: [String: String] = [:] // fingerprint -> notificationId
    private var activePayloads: [String: MacNotificationPayload] = [:]
    private var iconCache: [String: String] = [:] // appName -> base64 PNG

    private let onNewNotification: (MacNotificationPayload) -> Void
    private let onPermissionChanged: (Bool) -> Void

    private(set) var isTrusted: Bool = AXIsProcessTrusted()

    init(
        onNewNotification: @escaping (MacNotificationPayload) -> Void,
        onPermissionChanged: @escaping (Bool) -> Void
    ) {
        self.onNewNotification = onNewNotification
        self.onPermissionChanged = onPermissionChanged
    }

    func start() {
        refreshPermissionStatus(prompt: false)
        pollTimer?.invalidate()
        pollTimer = Timer.scheduledTimer(withTimeInterval: 1.5, repeats: true) { [weak self] _ in
            Task { @MainActor in
                self?.tick()
            }
        }
    }

    func stop() {
        pollTimer?.invalidate()
        pollTimer = nil
        tearDownObserver()
    }

    func requestAccessibilityPermission() {
        let options = ["AXTrustedCheckOptionPrompt" as CFString: kCFBooleanTrue!] as CFDictionary
        let trusted = AXIsProcessTrustedWithOptions(options)
        updateTrusted(trusted)

        if !trusted,
           let settingsURL = URL(string: "x-apple.systempreferences:com.apple.preference.security?Privacy_Accessibility") {
            NSWorkspace.shared.open(settingsURL)
        }
    }

    func currentActiveNotifications() -> [MacNotificationPayload] {
        Array(activePayloads.values)
    }

    func dismissNotification(id: String) {
        if let element = activeElements[id] {
            attemptAXDismiss(element: element)
        }
        activeElements.removeValue(forKey: id)
        activePayloads.removeValue(forKey: id)
        seenFingerprints = seenFingerprints.filter { $0.value != id }
    }

    // MARK: - Polling & AXObserver

    private func tick() {
        refreshPermissionStatus(prompt: false)
        guard isTrusted else {
            tearDownObserver()
            return
        }

        guard let ncApp = NSRunningApplication.runningApplications(withBundleIdentifier: "com.apple.notificationcenterui").first else {
            tearDownObserver()
            return
        }

        if observedPID != ncApp.processIdentifier {
            attachObserver(to: ncApp.processIdentifier)
        }

        scanNotificationCenterWindows(pid: ncApp.processIdentifier)
    }

    private func refreshPermissionStatus(prompt: Bool) {
        let trusted: Bool
        if prompt {
            let options = ["AXTrustedCheckOptionPrompt" as CFString: kCFBooleanTrue!] as CFDictionary
            trusted = AXIsProcessTrustedWithOptions(options)
        } else {
            trusted = AXIsProcessTrusted()
        }
        updateTrusted(trusted)
    }

    private func updateTrusted(_ newValue: Bool) {
        if newValue != isTrusted {
            isTrusted = newValue
            onPermissionChanged(newValue)
        }
    }

    private func attachObserver(to pid: pid_t) {
        tearDownObserver()

        var observer: AXObserver?
        let callback: AXObserverCallback = { _, _, _, refcon in
            guard let refcon else { return }
            let monitor = Unmanaged<NotificationMonitorService>.fromOpaque(refcon).takeUnretainedValue()
            Task { @MainActor in
                if let pid = monitor.observedPID {
                    monitor.scanNotificationCenterWindows(pid: pid)
                }
            }
        }

        let err = AXObserverCreate(pid, callback, &observer)
        guard err == .success, let observer else { return }

        let appElement = AXUIElementCreateApplication(pid)
        let refcon = Unmanaged.passUnretained(self).toOpaque()

        AXObserverAddNotification(observer, appElement, kAXWindowCreatedNotification as CFString, refcon)
        AXObserverAddNotification(observer, appElement, kAXLayoutChangedNotification as CFString, refcon)
        CFRunLoopAddSource(CFRunLoopGetMain(), AXObserverGetRunLoopSource(observer), .defaultMode)

        self.axObserver = observer
        self.observedPID = pid
    }

    private func tearDownObserver() {
        if let observer = axObserver {
            CFRunLoopRemoveSource(CFRunLoopGetMain(), AXObserverGetRunLoopSource(observer), .defaultMode)
        }
        axObserver = nil
        observedPID = nil
    }

    // MARK: - AX Tree Scanning

    private func scanNotificationCenterWindows(pid: pid_t) {
        let appElement = AXUIElementCreateApplication(pid)
        var windowsValue: CFTypeRef?
        let result = AXUIElementCopyAttributeValue(appElement, kAXWindowsAttribute as CFString, &windowsValue)
        guard result == .success, let windows = windowsValue as? [AXUIElement] else {
            return
        }

        var currentlyVisibleFingerprints = Set<String>()

        for window in windows {
            let bannerNodes = findBannerNodes(in: window, depth: 0)
            for node in bannerNodes {
                let texts = collectStaticTexts(in: node, depth: 0)
                guard !texts.isEmpty else { continue }

                let (appName, title, body) = parseBannerTexts(texts, node: node)
                guard !title.isEmpty || !body.isEmpty else { continue }

                let fingerprint = "\(appName)|\(title)|\(body)"
                currentlyVisibleFingerprints.insert(fingerprint)

                if let existingId = seenFingerprints[fingerprint] {
                    activeElements[existingId] = node
                    continue
                }

                let notifId = "notif-\(UUID().uuidString.prefix(12))"
                let (bundleId, iconBase64) = resolveAppMetadata(appName: appName)

                let payload = MacNotificationPayload(
                    id: notifId,
                    appName: appName,
                    bundleId: bundleId,
                    title: title,
                    body: body,
                    appIconBase64: iconBase64
                )

                seenFingerprints[fingerprint] = notifId
                activeElements[notifId] = node
                activePayloads[notifId] = payload
                onNewNotification(payload)
            }
        }

        // Prune banners that have disappeared from macOS screen so repeated identical notifications can re-trigger later
        for (fingerprint, id) in seenFingerprints where !currentlyVisibleFingerprints.contains(fingerprint) {
            seenFingerprints.removeValue(forKey: fingerprint)
            activeElements.removeValue(forKey: id)
        }
    }

    private func findBannerNodes(in element: AXUIElement, depth: Int) -> [AXUIElement] {
        guard depth < 8 else { return [] }

        let subrole = copyStringAttribute(element, kAXSubroleAttribute as CFString) ?? ""
        if subrole == "AXNotificationCenterBanner" || subrole == "AXNotificationCenterAlert" {
            return [element]
        }

        let role = copyStringAttribute(element, kAXRoleAttribute as CFString) ?? ""
        let roleDesc = (copyStringAttribute(element, kAXRoleDescriptionAttribute as CFString) ?? "").lowercased()
        if role == "AXGroup" && (roleDesc.contains("notification") || roleDesc.contains("notificación")) {
            return [element]
        }

        var found: [AXUIElement] = []
        for child in copyChildren(element) {
            found.append(contentsOf: findBannerNodes(in: child, depth: depth + 1))
        }
        return found
    }

    private func collectStaticTexts(in element: AXUIElement, depth: Int) -> [String] {
        guard depth < 7 else { return [] }
        var texts: [String] = []

        let role = copyStringAttribute(element, kAXRoleAttribute as CFString) ?? ""
        if role == (kAXStaticTextRole as String) {
            if let value = copyStringAttribute(element, kAXValueAttribute as CFString),
               !value.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                texts.append(value.trimmingCharacters(in: .whitespacesAndNewlines))
            } else if let title = copyStringAttribute(element, kAXTitleAttribute as CFString),
                      !title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                texts.append(title.trimmingCharacters(in: .whitespacesAndNewlines))
            }
        }

        for child in copyChildren(element) {
            texts.append(contentsOf: collectStaticTexts(in: child, depth: depth + 1))
        }
        return texts
    }

    private func parseBannerTexts(_ texts: [String], node: AXUIElement) -> (appName: String, title: String, body: String) {
        // Deduplicate sequential identical lines
        var cleaned: [String] = []
        for item in texts {
            if cleaned.last != item {
                cleaned.append(item)
            }
        }

        let nodeDesc = copyStringAttribute(node, kAXDescriptionAttribute as CFString) ?? ""
        let inferredApp = nodeDesc
            .components(separatedBy: ",")
            .first?
            .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""

        if cleaned.count >= 3 {
            return (cleaned[0], cleaned[1], cleaned.dropFirst(2).joined(separator: " "))
        } else if cleaned.count == 2 {
            let app = inferredApp.isEmpty ? "macOS" : inferredApp
            return (app, cleaned[0], cleaned[1])
        } else if cleaned.count == 1 {
            let app = inferredApp.isEmpty ? "macOS" : inferredApp
            return (app, cleaned[0], "")
        }
        return ("macOS", "", "")
    }

    private func attemptAXDismiss(element: AXUIElement) {
        // 1. Try custom/standard AXCancel or AXClose actions on the banner
        var actionsRef: CFArray?
        if AXUIElementCopyActionNames(element, &actionsRef) == .success,
           let actions = actionsRef as? [String] {
            if let closeAction = actions.first(where: {
                let lower = $0.lowercased()
                return lower.contains("close") || lower.contains("cancel") || lower.contains("clear") || lower.contains("cerrar")
            }) {
                AXUIElementPerformAction(element, closeAction as CFString)
                return
            }
        }

        // 2. Fallback: find Close/Clear button child and press it
        if let closeButton = findCloseButton(in: element, depth: 0) {
            AXUIElementPerformAction(closeButton, kAXPressAction as CFString)
        }
    }

    private func findCloseButton(in element: AXUIElement, depth: Int) -> AXUIElement? {
        guard depth < 6 else { return nil }
        let role = copyStringAttribute(element, kAXRoleAttribute as CFString) ?? ""
        if role == (kAXButtonRole as String) {
            let title = (copyStringAttribute(element, kAXTitleAttribute as CFString) ?? "").lowercased()
            let desc = (copyStringAttribute(element, kAXDescriptionAttribute as CFString) ?? "").lowercased()
            if title.contains("close") || title.contains("cerrar") || desc.contains("close") || desc.contains("cerrar") || desc.contains("clear") {
                return element
            }
        }
        for child in copyChildren(element) {
            if let found = findCloseButton(in: child, depth: depth + 1) {
                return found
            }
        }
        return nil
    }

    private func copyChildren(_ element: AXUIElement) -> [AXUIElement] {
        var value: CFTypeRef?
        let result = AXUIElementCopyAttributeValue(element, kAXChildrenAttribute as CFString, &value)
        guard result == .success, let children = value as? [AXUIElement] else {
            return []
        }
        return children
    }

    private func copyStringAttribute(_ element: AXUIElement, _ attribute: CFString) -> String? {
        var value: CFTypeRef?
        let result = AXUIElementCopyAttributeValue(element, attribute, &value)
        guard result == .success else { return nil }
        return value as? String
    }

    private func resolveAppMetadata(appName: String) -> (bundleId: String, iconBase64: String?) {
        if let running = NSWorkspace.shared.runningApplications.first(where: {
            ($0.localizedName ?? "").caseInsensitiveCompare(appName) == .orderedSame
        }) {
            let bundleId = running.bundleIdentifier ?? "com.apple.notificationcenter"
            if let cached = iconCache[appName] {
                return (bundleId, cached)
            }
            if let icon = running.icon, let base64 = IconRenderer.pngBase64(from: icon, size: 64) {
                iconCache[appName] = base64
                return (bundleId, base64)
            }
            return (bundleId, nil)
        }

        // Check /Applications/<appName>.app
        let candidatePath = "/Applications/\(appName).app"
        if FileManager.default.fileExists(atPath: candidatePath) {
            let bundleId = Bundle(path: candidatePath)?.bundleIdentifier ?? "app.\(appName.lowercased())"
            let base64 = iconCache[appName] ?? IconRenderer.appIconBase64(forAppPath: candidatePath, size: 64)
            if let base64 {
                iconCache[appName] = base64
            }
            return (bundleId, base64)
        }

        return ("com.apple.macos", nil)
    }
}
