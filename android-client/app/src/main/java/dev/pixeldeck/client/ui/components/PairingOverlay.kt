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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.KeyOff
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pixeldeck.client.network.ConnectionUiState
import dev.pixeldeck.client.network.DiscoveredMac
import dev.pixeldeck.client.ui.theme.OledColors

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE6000000))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(0.88f)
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Conexión con Mac",
                        color = OledColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = OledColors.TextSecondary)
                    }
                }

                val statusText = when (connectionState) {
                    is ConnectionUiState.Connected -> "Conectado a ${connectionState.serverName} (${connectionState.host}:${connectionState.port})"
                    is ConnectionUiState.Connecting -> "Conectando a ${connectionState.host}:${connectionState.port}..."
                    is ConnectionUiState.PairingRequired -> "Ingresa el PIN de 4 dígitos de tu Mac"
                    is ConnectionUiState.Searching -> "Buscando _pixeldeck._tcp por Bonjour..."
                    is ConnectionUiState.Disconnected -> "Desconectado: ${connectionState.reason ?: "reintentando..."}"
                }

                Text(
                    text = statusText,
                    color = if (connectionState is ConnectionUiState.Connected) OledColors.IosGreen else OledColors.TextSecondary,
                    fontSize = 13.sp
                )

                if (connectionState is ConnectionUiState.PairingRequired && !connectionState.errorMessage.isNullOrBlank()) {
                    Text(
                        text = connectionState.errorMessage,
                        color = OledColors.IosRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Bonjour discovered devices
                if (discoveredMacs.isNotEmpty()) {
                    Text(
                        text = "MACS DETECTADAS (BONJOUR)",
                        color = OledColors.TextTertiary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    discoveredMacs.take(3).forEach { mac ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(OledColors.GlassElevated)
                                .border(1.dp, OledColors.SubtleBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectMac(mac.hostAddress, mac.port)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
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

                // Manual IP fallback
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

                if (connectionState is ConnectionUiState.Connected) {
                    Button(
                        onClick = onForgetToken,
                        colors = ButtonDefaults.buttonColors(containerColor = OledColors.IosRed.copy(alpha = 0.2f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.KeyOff, contentDescription = null, tint = OledColors.IosRed, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Desvincular y reingresar PIN", color = OledColors.IosRed, fontSize = 12.sp)
                    }
                }
            }

            // Right: 4-Digit PIN Keypad
            Column(
                modifier = Modifier.weight(0.95f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "PIN DE EMPAREJAMIENTO",
                    color = OledColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )

                // 4 PIN Boxes
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (i in 0 until 4) {
                        val char = pinDigits.getOrNull(i)?.toString() ?: ""
                        Box(
                            modifier = Modifier
                                .size(width = 48.dp, height = 54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(OledColors.PureBlack)
                                .border(
                                    width = 1.5.dp,
                                    color = if (char.isNotEmpty()) OledColors.IosBlue else OledColors.GlassBorder,
                                    shape = RoundedCornerShape(14.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = char,
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Compact Numeric Keypad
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
                                                isOk && pinDigits.length == 4 -> OledColors.IosGreen
                                                isOk -> OledColors.GlassElevated.copy(alpha = 0.5f)
                                                else -> OledColors.GlassElevated
                                            }
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            when {
                                                isDel -> if (pinDigits.isNotEmpty()) pinDigits = pinDigits.dropLast(1)
                                                isOk -> if (pinDigits.length == 4) {
                                                    onSubmitPin(pinDigits)
                                                    pinDigits = ""
                                                }
                                                else -> if (pinDigits.length < 4) {
                                                    pinDigits += key
                                                    if (pinDigits.length == 4) {
                                                        onSubmitPin(pinDigits)
                                                        pinDigits = ""
                                                    }
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        isDel -> Icon(Icons.Rounded.Backspace, contentDescription = "Borrar", tint = OledColors.TextSecondary, modifier = Modifier.size(18.dp))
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
