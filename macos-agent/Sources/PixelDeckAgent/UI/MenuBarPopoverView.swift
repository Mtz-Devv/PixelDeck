import AppKit
import SwiftUI

struct MenuBarPopoverView: View {
    @ObservedObject var coordinator: AgentCoordinator
    let onOpenDeckEditor: () -> Void
    let onQuit: () -> Void

    @State private var copiedPIN = false

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            // Header
            HStack {
                HStack(spacing: 8) {
                    Image(systemName: "rectangle.grid.3x2.fill")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(.blue)
                    VStack(alignment: .leading, spacing: 1) {
                        Text("PixelDeck Agent")
                            .font(.headline)
                        Text(coordinator.isServerRunning
                             ? "Bonjour _pixeldeck._tcp · \(coordinator.localIPAddress):\(coordinator.serverPort)"
                             : (coordinator.serverError ?? "Servidor detenido"))
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                    }
                }
                Spacer()
                Circle()
                    .fill(coordinator.connectedClients.isEmpty ? (coordinator.isServerRunning ? Color.orange : Color.red) : Color.green)
                    .frame(width: 9, height: 9)
            }

            Divider()

            // Connection Status Card
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Text("Estado del Pixel")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.secondary)
                    Spacer()
                    Text(coordinator.connectedClients.isEmpty ? "Esperando conexión" : "Conectado")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(coordinator.connectedClients.isEmpty ? .orange : .green)
                }

                if coordinator.connectedClients.isEmpty {
                    HStack(spacing: 8) {
                        Image(systemName: "wifi")
                            .foregroundStyle(.secondary)
                        Text("Abre PixelDeck en tu Android en la misma red Wi-Fi 5 GHz.")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                } else {
                    ForEach(coordinator.connectedClients) { client in
                        HStack(spacing: 8) {
                            Image(systemName: "iphone.landscape")
                                .foregroundStyle(.green)
                            VStack(alignment: .leading, spacing: 1) {
                                Text(client.deviceName)
                                    .font(.subheadline.weight(.medium))
                                Text(client.endpointDescription)
                                    .font(.caption2)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer()
                            Image(systemName: "checkmark.circle.fill")
                                .foregroundStyle(.green)
                        }
                    }
                }
            }
            .padding(10)
            .background(.quaternary.opacity(0.45), in: RoundedRectangle(cornerRadius: 10))

            // Pairing PIN Card
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Text("PIN de Emparejamiento")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.secondary)
                    Spacer()
                    if coordinator.pairedDevicesCount > 0 {
                        Text("\(coordinator.pairedDevicesCount) vinculado(s)")
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                    }
                }

                HStack(spacing: 10) {
                    Text(coordinator.pairingPIN)
                        .font(.system(size: 28, weight: .bold, design: .monospaced))
                        .tracking(6)
                        .foregroundStyle(.primary)

                    Spacer()

                    Button {
                        NSPasteboard.general.clearContents()
                        NSPasteboard.general.setString(coordinator.pairingPIN, forType: .string)
                        copiedPIN = true
                        DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) {
                            copiedPIN = false
                        }
                    } label: {
                        Image(systemName: copiedPIN ? "checkmark" : "doc.on.doc")
                    }
                    .buttonStyle(.bordered)
                    .help("Copiar PIN")

                    Button {
                        coordinator.regeneratePIN()
                    } label: {
                        Image(systemName: "arrow.clockwise")
                    }
                    .buttonStyle(.bordered)
                    .help("Generar nuevo PIN")
                }

                if coordinator.pairedDevicesCount > 0 {
                    Button(role: .destructive) {
                        coordinator.revokeAllPairedDevices()
                    } label: {
                        Label("Revocar tokens vinculados", systemImage: "key.slash")
                            .font(.caption)
                    }
                    .buttonStyle(.plain)
                    .foregroundStyle(.red)
                }
            }
            .padding(10)
            .background(.quaternary.opacity(0.45), in: RoundedRectangle(cornerRadius: 10))

            // Live Telemetry Strip
            HStack(spacing: 12) {
                TelemetryMiniMetric(label: "CPU", value: String(format: "%.0f%%", coordinator.metrics.cpuPercent), color: .cyan)
                TelemetryMiniMetric(label: "RAM", value: String(format: "%.1f GB", coordinator.metrics.ramUsedGb), color: .green)
                TelemetryMiniMetric(label: "Temp", value: String(format: "%.0f°C", coordinator.metrics.tempCelsius), color: .orange)
            }
            .padding(.horizontal, 6)

            // Accessibility Permission Banner (for macOS Notifications)
            if !coordinator.hasAccessibilityPermission {
                HStack(spacing: 8) {
                    Image(systemName: "exclamationmark.triangle.fill")
                        .foregroundStyle(.yellow)
                    Text("Accesibilidad requerida para leer notificaciones.")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                    Spacer()
                    Button("Activar") {
                        coordinator.requestAccessibilityPermission()
                    }
                    .controlSize(.small)
                    .buttonStyle(.bordered)
                }
                .padding(8)
                .background(Color.yellow.opacity(0.12), in: RoundedRectangle(cornerRadius: 8))
            }

            if let status = coordinator.lastActionStatus {
                Text(status)
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                    .truncationMode(.tail)
            }

            Divider()

            // Primary Actions
            HStack {
                Button {
                    onOpenDeckEditor()
                } label: {
                    Label("Abrir Editor de Deck", systemImage: "square.grid.3x3.topleft.filled")
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.large)

                Button {
                    onQuit()
                } label: {
                    Image(systemName: "power")
                }
                .buttonStyle(.bordered)
                .controlSize(.large)
                .help("Salir de PixelDeck Agent")
            }
        }
        .padding(16)
        .frame(width: 336)
    }
}

private struct TelemetryMiniMetric: View {
    let label: String
    let value: String
    let color: Color

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label)
                .font(.caption2)
                .foregroundStyle(.secondary)
            Text(value)
                .font(.system(.caption, design: .monospaced).weight(.semibold))
                .foregroundStyle(color)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}
