import AppKit
import Combine
import Darwin
import Foundation

@MainActor
final class AgentCoordinator: ObservableObject {
    // Server & Auth State
    @Published var isServerRunning: Bool = false
    @Published var serverPort: UInt16 = 8765
    @Published var serverError: String?
    @Published var localIPAddress: String = "127.0.0.1"
    @Published var pairingPIN: String = "----"
    @Published var connectedClients: [ConnectedClientInfo] = []
    @Published var pairedDevicesCount: Int = 0

    // Live Telemetry & Media State
    @Published var metrics: SystemMetricsPayload = .zero
    @Published var mediaState: MediaStatePayload = .idle
    @Published var hasAccessibilityPermission: Bool = false
    @Published var lastActionStatus: String?

    // Deck Configuration
    @Published var deckConfig: DeckConfigPayload

    private let authStore = AuthStore()
    private let configStore = DeckConfigStore()
    private var server: WebSocketServer?
    private var telemetryService: SystemTelemetryService?
    private var spotifyService: SpotifyService?
    private var notificationService: NotificationMonitorService?
    private var actionExecutor: ActionExecutor?

    private let serverName: String = Host.current().localizedName ?? ProcessInfo.processInfo.hostName

    init() {
        self.deckConfig = configStore.load()
        self.localIPAddress = Self.detectLocalIPv4() ?? "127.0.0.1"
    }

    func start() {
        Task {
            pairingPIN = await authStore.getPIN()
            pairedDevicesCount = await authStore.getPairedDevices().count
        }

        let spotify = SpotifyService { [weak self] newState in
            Task { @MainActor in
                guard let self else { return }
                self.mediaState = newState
                self.server?.broadcast(type: .mediaState, payload: newState)
            }
        }
        self.spotifyService = spotify
        self.actionExecutor = ActionExecutor(spotifyService: spotify)

        let wsServer = WebSocketServer(
            preferredPort: 8765,
            onListenerStateChange: { [weak self] running, port, error in
                Task { @MainActor in
                    guard let self else { return }
                    self.isServerRunning = running
                    if port > 0 { self.serverPort = port }
                    self.serverError = error
                    self.localIPAddress = Self.detectLocalIPv4() ?? self.localIPAddress
                }
            },
            onClientsChanged: { [weak self] clients in
                Task { @MainActor in
                    self?.connectedClients = clients
                }
            },
            onInboundEvent: { [weak self] event in
                Task { @MainActor in
                    await self?.handleInboundEvent(event)
                }
            }
        )
        self.server = wsServer
        wsServer.start()

        let telemetry = SystemTelemetryService { [weak self] newMetrics in
            Task { @MainActor in
                guard let self else { return }
                self.metrics = newMetrics
                self.server?.broadcast(type: .systemMetrics, payload: newMetrics)
            }
        }
        self.telemetryService = telemetry
        telemetry.start(intervalSeconds: 2.0)

        spotify.start(intervalSeconds: 1.5)

        let notifMonitor = NotificationMonitorService(
            onNewNotification: { [weak self] payload in
                self?.server?.broadcast(type: .macNotification, payload: payload)
            },
            onPermissionChanged: { [weak self] trusted in
                self?.hasAccessibilityPermission = trusted
            }
        )
        self.notificationService = notifMonitor
        self.hasAccessibilityPermission = notifMonitor.isTrusted
        notifMonitor.start()
    }

    func stop() {
        notificationService?.stop()
        spotifyService?.stop()
        telemetryService?.stop()
        server?.stop()
    }

    // MARK: - Actions from UI

    func regeneratePIN() {
        Task {
            pairingPIN = await authStore.regeneratePIN()
        }
    }

    func revokeAllPairedDevices() {
        Task {
            await authStore.revokeAllDevices()
            pairedDevicesCount = 0
            pairingPIN = await authStore.regeneratePIN()
            server?.disconnectAllAuthenticated()
        }
    }

    func requestAccessibilityPermission() {
        notificationService?.requestAccessibilityPermission()
    }

    func saveAndSyncDeckConfig(_ newConfig: DeckConfigPayload) {
        let hydrated = configStore.hydrateIcons(newConfig)
        deckConfig = hydrated
        configStore.save(hydrated)
        server?.broadcast(type: .deckConfig, payload: hydrated)
        lastActionStatus = "Configuración guardada y sincronizada"
    }

    func testExecuteButton(_ button: DeckButton) {
        guard let actionExecutor else { return }
        Task {
            let ack = await actionExecutor.execute(button: button)
            lastActionStatus = ack.message ?? (ack.success ? "Acción ejecutada" : "Error ejecutando acción")
        }
    }

    // MARK: - Inbound WebSocket Handling

    private func handleInboundEvent(_ event: ServerInboundEvent) async {
        switch event {
        case .authRequest(let clientId, let request):
            let outcome = await authStore.authenticate(request: request)
            switch outcome {
            case .success(let token, let deviceName):
                server?.markAuthenticated(clientId: clientId, deviceName: deviceName)
                pairingPIN = await authStore.getPIN()
                pairedDevicesCount = await authStore.getPairedDevices().count

                let result = AuthResultPayload(
                    success: true,
                    token: token,
                    serverName: serverName,
                    reason: nil
                )
                server?.send(to: clientId, type: .authResult, payload: result)

                // Immediately push current Deck config, metrics, media state, and active notifications
                server?.send(to: clientId, type: .deckConfig, payload: deckConfig)
                server?.send(to: clientId, type: .systemMetrics, payload: metrics)
                server?.send(to: clientId, type: .mediaState, payload: mediaState)
                if let notifications = notificationService?.currentActiveNotifications() {
                    for notif in notifications {
                        server?.send(to: clientId, type: .macNotification, payload: notif)
                    }
                }

            case .failure(let reason):
                let result = AuthResultPayload(
                    success: false,
                    token: nil,
                    serverName: serverName,
                    reason: reason
                )
                server?.send(to: clientId, type: .authResult, payload: result)
            }

        case .executeAction(let clientId, let payload):
            guard let button = deckConfig.findButton(byId: payload.buttonId) else {
                let ack = ActionAckPayload(buttonId: payload.buttonId, success: false, message: "Botón no encontrado")
                server?.send(to: clientId, type: .actionAck, payload: ack)
                return
            }
            guard let actionExecutor else { return }
            let ack = await actionExecutor.execute(button: button)
            lastActionStatus = "\(button.label): \(ack.message ?? (ack.success ? "OK" : "Error"))"
            server?.send(to: clientId, type: .actionAck, payload: ack)

        case .mediaCommand(_, let payload):
            guard let spotifyService else { return }
            let (_, msg) = await spotifyService.executeCommand(payload.command)
            lastActionStatus = msg

        case .dismissNotification(_, let payload):
            notificationService?.dismissNotification(id: payload.notificationId)

        case .clientDisconnected:
            break
        }
    }

    // MARK: - Local IP Detection

    private static func detectLocalIPv4() -> String? {
        var address: String?
        var ifaddr: UnsafeMutablePointer<ifaddrs>?
        guard getifaddrs(&ifaddr) == 0, let firstAddr = ifaddr else { return nil }
        defer { freeifaddrs(ifaddr) }

        var ptr: UnsafeMutablePointer<ifaddrs>? = firstAddr
        while let current = ptr {
            let interface = current.pointee
            let addrFamily = interface.ifa_addr.pointee.sa_family
            if addrFamily == UInt8(AF_INET) {
                let name = String(cString: interface.ifa_name)
                if name == "en0" || name == "en1" || name.hasPrefix("en") {
                    var hostname = [CChar](repeating: 0, count: Int(NI_MAXHOST))
                    let result = getnameinfo(
                        interface.ifa_addr,
                        socklen_t(interface.ifa_addr.pointee.sa_len),
                        &hostname,
                        socklen_t(hostname.count),
                        nil,
                        0,
                        NI_NUMERICHOST
                    )
                    if result == 0 {
                        let ip = hostname.withUnsafeBufferPointer { buf in
                            String(cString: buf.baseAddress!)
                        }
                        if name == "en0" {
                            return ip
                        }
                        address = ip
                    }
                }
            }
            ptr = interface.ifa_next
        }
        return address
    }
}
