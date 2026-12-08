import Foundation
import Network

struct ConnectedClientInfo: Sendable, Equatable, Identifiable {
    let id: UUID
    let deviceName: String
    let endpointDescription: String
    let connectedAt: Date
    let lastHeartbeatAt: Date
}

enum ServerInboundEvent: Sendable {
    case authRequest(clientId: UUID, payload: AuthRequestPayload)
    case executeAction(clientId: UUID, payload: ExecuteActionPayload)
    case mediaCommand(clientId: UUID, payload: MediaCommandPayload)
    case dismissNotification(clientId: UUID, payload: DismissNotificationPayload)
    case clientDisconnected(clientId: UUID)
}

final class WebSocketServer: @unchecked Sendable {
    private let queue = DispatchQueue(label: "dev.pixeldeck.websocket.server", qos: .userInitiated)
    private var listener: NWListener?
    private var sessions: [UUID: ClientSession] = [:]
    private var pruneTimer: DispatchSourceTimer?

    private let preferredPort: UInt16
    private let serviceType = "_pixeldeck._tcp"
    private let serverDisplayName: String

    private let onListenerStateChange: @Sendable (Bool, UInt16, String?) -> Void
    private let onClientsChanged: @Sendable ([ConnectedClientInfo]) -> Void
    private let onInboundEvent: @Sendable (ServerInboundEvent) -> Void

    init(
        preferredPort: UInt16 = 8765,
        onListenerStateChange: @escaping @Sendable (Bool, UInt16, String?) -> Void,
        onClientsChanged: @escaping @Sendable ([ConnectedClientInfo]) -> Void,
        onInboundEvent: @escaping @Sendable (ServerInboundEvent) -> Void
    ) {
        self.preferredPort = preferredPort
        self.serverDisplayName = Host.current().localizedName ?? ProcessInfo.processInfo.hostName
        self.onListenerStateChange = onListenerStateChange
        self.onClientsChanged = onClientsChanged
        self.onInboundEvent = onInboundEvent
    }

    func start() {
        queue.async { [weak self] in
            guard let self else { return }
            self.startListener(port: NWEndpoint.Port(rawValue: self.preferredPort))
            self.startPruneTimer()
        }
    }

    func stop() {
        queue.async { [weak self] in
            guard let self else { return }
            self.pruneTimer?.cancel()
            self.pruneTimer = nil
            self.listener?.cancel()
            self.listener = nil
            for session in self.sessions.values {
                session.connection.cancel()
            }
            self.sessions.removeAll()
            self.notifyClientsChanged()
            self.onListenerStateChange(false, 0, nil)
        }
    }

    func markAuthenticated(clientId: UUID, deviceName: String) {
        queue.async { [weak self] in
            guard let self, let session = self.sessions[clientId] else { return }
            session.isAuthenticated = true
            session.deviceName = deviceName
            session.lastActivity = Date()
            self.notifyClientsChanged()
        }
    }

    func disconnectAllAuthenticated() {
        queue.async { [weak self] in
            guard let self else { return }
            let toRemove = self.sessions.values.filter { $0.isAuthenticated }
            for session in toRemove {
                session.connection.cancel()
                self.sessions.removeValue(forKey: session.id)
            }
            self.notifyClientsChanged()
        }
    }

    func send<P: Codable & Sendable>(to clientId: UUID, type: MessageType, payload: P) {
        let envelope = WireEnvelope(type: type, payload: payload)
        guard let data = try? JSONEncoder().encode(envelope) else { return }
        queue.async { [weak self] in
            guard let self, let session = self.sessions[clientId] else { return }
            self.sendRaw(data, over: session.connection)
        }
    }

    func broadcast<P: Codable & Sendable>(type: MessageType, payload: P) {
        let envelope = WireEnvelope(type: type, payload: payload)
        guard let data = try? JSONEncoder().encode(envelope) else { return }
        queue.async { [weak self] in
            guard let self else { return }
            for session in self.sessions.values where session.isAuthenticated {
                self.sendRaw(data, over: session.connection)
            }
        }
    }

    // MARK: - Private Listener Setup

    private func startListener(port: NWEndpoint.Port?) {
        let parameters = NWParameters.tcp
        parameters.allowLocalEndpointReuse = true
        parameters.includePeerToPeer = true

        let wsOptions = NWProtocolWebSocket.Options()
        wsOptions.autoReplyPing = true
        wsOptions.maximumMessageSize = 8 * 1024 * 1024 // 8 MB
        parameters.defaultProtocolStack.applicationProtocols.insert(wsOptions, at: 0)

        do {
            let newListener: NWListener
            if let port {
                newListener = try NWListener(using: parameters, on: port)
            } else {
                newListener = try NWListener(using: parameters)
            }

            let sanitizedName = "PixelDeck-\(serverDisplayName)"
            var txtRecord = NWTXTRecord()
            txtRecord["version"] = "1"
            txtRecord["host"] = serverDisplayName

            newListener.service = NWListener.Service(
                name: sanitizedName,
                type: serviceType,
                domain: nil,
                txtRecord: txtRecord
            )

            newListener.stateUpdateHandler = { [weak self] state in
                guard let self else { return }
                switch state {
                case .ready:
                    let actualPort = newListener.port?.rawValue ?? self.preferredPort
                    self.onListenerStateChange(true, actualPort, nil)
                case .failed(let error):
                    // If preferred port failed (e.g., EADDRINUSE), retry on ephemeral port
                    if port != nil {
                        newListener.cancel()
                        self.startListener(port: nil)
                    } else {
                        self.onListenerStateChange(false, 0, error.localizedDescription)
                    }
                case .cancelled:
                    self.onListenerStateChange(false, 0, nil)
                default:
                    break
                }
            }

            newListener.newConnectionHandler = { [weak self] connection in
                self?.handleNewConnection(connection)
            }

            newListener.start(queue: queue)
            self.listener = newListener
        } catch {
            if port != nil {
                startListener(port: nil)
            } else {
                onListenerStateChange(false, 0, error.localizedDescription)
            }
        }
    }

    private func handleNewConnection(_ connection: NWConnection) {
        let session = ClientSession(connection: connection)
        let sessionId = session.id
        sessions[sessionId] = session

        connection.stateUpdateHandler = { [weak self] state in
            guard let self else { return }
            switch state {
            case .ready:
                self.receiveNextMessage(for: sessionId)
            case .failed, .cancelled:
                self.removeSession(id: sessionId)
            default:
                break
            }
        }

        connection.start(queue: queue)
    }

    private func receiveNextMessage(for clientId: UUID) {
        guard let session = sessions[clientId] else { return }
        session.connection.receiveMessage { [weak self] content, context, isComplete, error in
            guard let self else { return }

            if let error {
                fputs("[WebSocketServer] Receive error for \(clientId): \(error)\n", stderr)
                self.removeSession(id: clientId)
                return
            }

            if let wsMetadata = context?.protocolMetadata(definition: NWProtocolWebSocket.definition) as? NWProtocolWebSocket.Metadata {
                switch wsMetadata.opcode {
                case .close:
                    self.removeSession(id: clientId)
                    return
                case .ping:
                    self.touchSession(clientId)
                case .pong:
                    self.touchSession(clientId)
                case .text, .binary:
                    if let data = content, !data.isEmpty {
                        self.handleInboundData(data, from: clientId)
                    }
                default:
                    break
                }
            } else if let data = content, !data.isEmpty {
                self.handleInboundData(data, from: clientId)
            }

            if isComplete || error == nil {
                self.receiveNextMessage(for: clientId)
            }
        }
    }

    private func handleInboundData(_ data: Data, from clientId: UUID) {
        guard let session = sessions[clientId] else { return }
        session.lastActivity = Date()

        let decoder = JSONDecoder()
        guard let header = try? decoder.decode(InboundHeader.self, from: data) else {
            return
        }

        switch header.type {
        case .ping:
            send(to: clientId, type: .pong, payload: EmptyPayload())
            notifyClientsChanged()

        case .authRequest:
            if let envelope = try? decoder.decode(WireEnvelope<AuthRequestPayload>.self, from: data) {
                onInboundEvent(.authRequest(clientId: clientId, payload: envelope.payload))
            }

        case .executeAction:
            guard session.isAuthenticated else { return }
            if let envelope = try? decoder.decode(WireEnvelope<ExecuteActionPayload>.self, from: data) {
                onInboundEvent(.executeAction(clientId: clientId, payload: envelope.payload))
            }

        case .mediaCommand:
            guard session.isAuthenticated else { return }
            if let envelope = try? decoder.decode(WireEnvelope<MediaCommandPayload>.self, from: data) {
                onInboundEvent(.mediaCommand(clientId: clientId, payload: envelope.payload))
            }

        case .dismissNotification:
            guard session.isAuthenticated else { return }
            if let envelope = try? decoder.decode(WireEnvelope<DismissNotificationPayload>.self, from: data) {
                onInboundEvent(.dismissNotification(clientId: clientId, payload: envelope.payload))
            }

        default:
            break
        }
    }

    private func sendRaw(_ data: Data, over connection: NWConnection) {
        let metadata = NWProtocolWebSocket.Metadata(opcode: .text)
        let context = NWConnection.ContentContext(
            identifier: "pixeldeck-json",
            metadata: [metadata]
        )
        connection.send(content: data, contentContext: context, isComplete: true, completion: .contentProcessed { error in
            if let error {
                fputs("[WebSocketServer] Send error: \(error)\n", stderr)
            }
        })
    }

    private func touchSession(_ clientId: UUID) {
        sessions[clientId]?.lastActivity = Date()
    }

    private func removeSession(id: UUID) {
        guard let removed = sessions.removeValue(forKey: id) else { return }
        removed.connection.cancel()
        notifyClientsChanged()
        onInboundEvent(.clientDisconnected(clientId: id))
    }

    private func startPruneTimer() {
        pruneTimer?.cancel()
        let timer = DispatchSource.makeTimerSource(queue: queue)
        timer.schedule(deadline: .now() + 5, repeating: 5)
        timer.setEventHandler { [weak self] in
            guard let self else { return }
            let now = Date()
            let staleIds = self.sessions.values
                .filter { now.timeIntervalSince($0.lastActivity) > 20.0 }
                .map(\.id)
            for id in staleIds {
                self.removeSession(id: id)
            }
        }
        timer.resume()
        pruneTimer = timer
    }

    private func notifyClientsChanged() {
        let infos = sessions.values
            .filter { $0.isAuthenticated }
            .sorted { $0.connectedAt < $1.connectedAt }
            .map { session in
                ConnectedClientInfo(
                    id: session.id,
                    deviceName: session.deviceName,
                    endpointDescription: Self.formatEndpoint(session.connection.endpoint),
                    connectedAt: session.connectedAt,
                    lastHeartbeatAt: session.lastActivity
                )
            }
        onClientsChanged(infos)
    }

    private static func formatEndpoint(_ endpoint: NWEndpoint) -> String {
        switch endpoint {
        case .hostPort(let host, let port):
            return "\(host):\(port)"
        default:
            return endpoint.debugDescription
        }
    }
}

private final class ClientSession {
    let id = UUID()
    let connection: NWConnection
    let connectedAt = Date()
    var lastActivity = Date()
    var isAuthenticated = false
    var deviceName = "Android Pixel"

    init(connection: NWConnection) {
        self.connection = connection
    }
}
