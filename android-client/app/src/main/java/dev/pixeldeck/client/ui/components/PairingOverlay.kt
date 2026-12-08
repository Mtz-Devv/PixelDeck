package dev.pixeldeck.client.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.KeyOff
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pixeldeck.client.network.ConnectionUiState
import dev.pixeldeck.client.network.DiscoveredMac
import dev.pixeldeck.client.ui.theme.OledColors

private const val PIN_LENGTH = 6

@Composable
fun PairingOverlay(
    connectionState: ConnectionUiState,
    discoveredMacs: List<DiscoveredMac>,
    lastHost: String?,
    lastPort: Int,
    onSelectMac: (String, Int) -> Unit,
    onSubmitPin: (String) -> Unit,
    onForgetToken: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var pinDigits by remember { mutableStateOf("") }
    var manualHost by remember { mutableStateOf(lastHost ?: "") }
    var manualPort by remember { mutableStateOf(lastPort.toString()) }

    val fingerprint = when (connectionState) {
        is ConnectionUiState.Connected -> connectionState.serverFingerprint
        is ConnectionUiState.PairingRequired -> connectionState.serverFingerprint
        else -> null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE6000000))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .clip(RoundedCornerShape(28.dp))
                .background(OledColors.GlassSurface)
                .border(1.dp, OledColors.GlassBorder, RoundedCornerShape(28.dp))
                .padding(22.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Discovered Macs & Connection Info
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Conexión Cifrada con Mac",
                        color = OledColors.TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = OledColors.TextSecondary)
                    }
                }

                val statusText = when (connectionState) {
                    is ConnectionUiState.Connected -> "Cifrado activo con ${connectionState.serverName} (${connectionState.host}:${connectionState.port})"
                    is ConnectionUiState.Connecting -> "Negociando canal ECDH con ${connectionState.host}:${connectionState.port}..."
                    is ConnectionUiState.PairingRequired -> "Ingresa el PIN de 6 dígitos de la barra de menú en tu Mac"
                    is ConnectionUiState.Searching -> "Buscando _pixeldeck._tcp por Bonjour..."
                    is ConnectionUiState.Disconnected -> "Desconectado: ${connectionState.reason ?: "reintentando..."}"
                }

                Text(
                    text = statusText,
                    color = if (connectionState is ConnectionUiState.Connected) OledColors.IosGreen else OledColors.TextSecondary,
                    fontSize = 13.sp
                )

                if (!fingerprint.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = OledColors.IosCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Huella ECDSA: $fingerprint",
                            color = OledColors.IosCyan,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                if (connectionState is ConnectionUiState.PairingRequired && !connectionState.errorMessage.isNullOrBlank()) {
                    Text(
                        text = connectionState.errorMessage,
                        color = OledColors.IosRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (discoveredMacs.isNotEmpty()) {
                    Text(
                        text = "MACS DETECTADAS (BONJOUR)",
                        color = OledColors.TextTertiary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    discoveredMacs.take(2).forEach { mac ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(OledColors.GlassElevated)
                                .border(1.dp, OledColors.SubtleBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectMac(mac.hostAddress, mac.port)
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Computer, contentDescription = null, tint = OledColors.IosBlue)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mac.displayHost, color = OledColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("${mac.hostAddress}:${mac.port}", color = OledColors.TextSecondary, fontSize = 11.sp)
                            }
                            Text("Conectar", color = OledColors.IosBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = manualHost,
                        onValueChange = { manualHost = it },
                        placeholder = { Text("IP manual (ej. 192.168.1.25)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = OledColors.IosBlue,
                            unfocusedBorderColor = OledColors.SubtleBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    OutlinedTextField(
                        value = manualPort,
                        onValueChange = { manualPort = it.filter(Char::isDigit).take(5) },
                        placeholder = { Text("8765", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.width(84.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = OledColors.IosBlue,
                            unfocusedBorderColor = OledColors.SubtleBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    Button(
                        onClick = {
                            val portInt = manualPort.toIntOrNull() ?: 8765
                            if (manualHost.isNotBlank()) {
                                onSelectMac(manualHost.trim(), portInt)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = OledColors.IosBlue),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Ir", fontWeight = FontWeight.SemiBold)
                    }
                }

                if (connectionState is ConnectionUiState.Connected ||
                    (connectionState is ConnectionUiState.PairingRequired && !connectionState.errorMessage.isNullOrBlank())
                ) {
                    Button(
                        onClick = onForgetToken,
                        colors = ButtonDefaults.buttonColors(containerColor = OledColors.IosRed.copy(alpha = 0.2f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.KeyOff, contentDescription = null, tint = OledColors.IosRed, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Desvincular identidad y reingresar PIN", color = OledColors.IosRed, fontSize = 12.sp)
                    }
                }
            }

            // Right: 6-Digit PIN Keypad
            Column(
                modifier = Modifier.weight(0.95f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "PIN DE EMPAREJAMIENTO (6 DÍGITOS)",
                    color = OledColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )

                // 6 PIN Boxes
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    for (i in 0 until PIN_LENGTH) {
                        val char = pinDigits.getOrNull(i)?.toString() ?: ""
                        Box(
                            modifier = Modifier
                                .size(width = 38.dp, height = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(OledColors.PureBlack)
                                .border(
                                    width = 1.5.dp,
                                    color = if (char.isNotEmpty()) OledColors.IosBlue else OledColors.GlassBorder,
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = char,
                                color = Color.White,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("DEL", "0", "OK")
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { key ->
                                val isOk = key == "OK"
                                val isDel = key == "DEL"
                                Box(
                                    modifier = Modifier
                                        .size(width = 68.dp, height = 42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            when {
                                                isOk && pinDigits.length == PIN_LENGTH -> OledColors.IosGreen
                                                isOk -> OledColors.GlassElevated.copy(alpha = 0.5f)
                                                else -> OledColors.GlassElevated
                                            }
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            when {
                                                isDel -> if (pinDigits.isNotEmpty()) pinDigits = pinDigits.dropLast(1)
                                                isOk -> if (pinDigits.length == PIN_LENGTH) {
                                                    onSubmitPin(pinDigits)
                                                    pinDigits = ""
                                                }
                                                else -> if (pinDigits.length < PIN_LENGTH) {
                                                    pinDigits += key
                                                    if (pinDigits.length == PIN_LENGTH) {
                                                        onSubmitPin(pinDigits)
                                                        pinDigits = ""
                                                    }
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        isDel -> Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Borrar", tint = OledColors.TextSecondary, modifier = Modifier.size(18.dp))
                                        isOk -> Icon(Icons.Rounded.Check, contentDescription = "Enviar", tint = Color.White, modifier = Modifier.size(20.dp))
                                        else -> Text(key, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
