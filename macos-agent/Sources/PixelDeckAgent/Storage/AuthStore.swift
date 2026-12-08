import Foundation
import Security

struct PairedDevice: Codable, Sendable, Identifiable, Equatable {
    let id: String
    let token: String
    let deviceName: String
    let pairedAt: Date
}

private struct PersistedAuthData: Codable {
    var devices: [PairedDevice]
}

actor AuthStore {
    private let fileURL: URL
    private(set) var currentPIN: String
    private(set) var pairedDevices: [PairedDevice] = []

    init() {
        let appSupport = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first!
        let dir = appSupport.appendingPathComponent("PixelDeck", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        self.fileURL = dir.appendingPathComponent("auth.json")
        self.currentPIN = Self.generateRandomPIN()
        self.pairedDevices = Self.loadDevices(from: fileURL)
    }

    func regeneratePIN() -> String {
        currentPIN = Self.generateRandomPIN()
        return currentPIN
    }

    func getPIN() -> String {
        currentPIN
    }

    func getPairedDevices() -> [PairedDevice] {
        pairedDevices
    }

    func revokeAllDevices() {
        pairedDevices.removeAll()
        persist()
    }

    func revokeDevice(id: String) {
        pairedDevices.removeAll { $0.id == id }
        persist()
    }

    enum AuthOutcome: Sendable {
        case success(token: String, deviceName: String)
        case failure(reason: String)
    }

    func authenticate(request: AuthRequestPayload) -> AuthOutcome {
        // 1. Validate persistent token for silent reconnection
        if let token = request.token, !token.isEmpty {
            if let existing = pairedDevices.first(where: { $0.token == token }) {
                return .success(token: existing.token, deviceName: request.deviceName.isEmpty ? existing.deviceName : request.deviceName)
            }
            return .failure(reason: "Token inválido o revocado. Ingresa el PIN de 4 dígitos.")
        }

        // 2. Validate 4-digit pairing PIN
        if let pin = request.pin?.trimmingCharacters(in: .whitespacesAndNewlines), !pin.isEmpty {
            guard pin == currentPIN else {
                return .failure(reason: "PIN incorrecto. Verifica el código en la barra de menú de macOS.")
            }

            let newToken = Self.generateSecureToken()
            let device = PairedDevice(
                id: UUID().uuidString,
                token: newToken,
                deviceName: request.deviceName.isEmpty ? "Android Pixel" : request.deviceName,
                pairedAt: Date()
            )
            // Keep max 10 paired devices
            pairedDevices.append(device)
            if pairedDevices.count > 10 {
                pairedDevices.removeFirst(pairedDevices.count - 10)
            }
            persist()
            // Rotate PIN after successful pairing for security
            currentPIN = Self.generateRandomPIN()
            return .success(token: newToken, deviceName: device.deviceName)
        }

        return .failure(reason: "Se requiere un PIN de 4 dígitos o un token válido.")
    }

    private func persist() {
        do {
            let encoder = JSONEncoder()
            encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
            let data = try encoder.encode(PersistedAuthData(devices: pairedDevices))
            try data.write(to: fileURL, options: .atomic)
            try FileManager.default.setAttributes([.posixPermissions: 0o600], ofItemAtPath: fileURL.path)
        } catch {
            fputs("[AuthStore] Failed to persist auth data: \(error)\n", stderr)
        }
    }

    private static func loadDevices(from url: URL) -> [PairedDevice] {
        guard let data = try? Data(contentsOf: url),
              let decoded = try? JSONDecoder().decode(PersistedAuthData.self, from: data) else {
            return []
        }
        return decoded.devices
    }

    private static func generateRandomPIN() -> String {
        var byte: UInt32 = 0
        let status = SecRandomCopyBytes(kSecRandomDefault, MemoryLayout<UInt32>.size, &byte)
        let value = status == errSecSuccess ? Int(byte % 10_000) : Int.random(in: 0..<10_000)
        return String(format: "%04d", value)
    }

    private static func generateSecureToken() -> String {
        var bytes = [UInt8](repeating: 0, count: 32)
        let status = SecRandomCopyBytes(kSecRandomDefault, bytes.count, &bytes)
        if status != errSecSuccess {
            for idx in bytes.indices {
                bytes[idx] = UInt8.random(in: 0...255)
            }
        }
        return "pd_" + bytes.map { String(format: "%02x", $0) }.joined()
    }
}
