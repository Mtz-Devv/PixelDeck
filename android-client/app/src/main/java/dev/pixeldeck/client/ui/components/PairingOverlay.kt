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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.KeyOff
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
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
    isPortrait: Boolean,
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

    val connectionInfoSection: @Composable (Modifier) -> Unit = { sectionModifier ->
        Column(
            modifier = sectionModifier,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Conexión",
                    color = OledColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Light
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = OledColors.TextTertiary)
                }
            }

            val statusText = when (connectionState) {
                is ConnectionUiState.Connected -> "Conectado · ${connectionState.serverName}"
                is ConnectionUiState.Connecting -> "Conectando a ${connectionState.host}:${connectionState.port}..."
                is ConnectionUiState.PairingRequired -> "Ingresa el PIN de 6 dígitos"
                is ConnectionUiState.Searching -> "Buscando Mac en Wi-Fi..."
                is ConnectionUiState.Disconnected -> "Desconectado · ${connectionState.reason ?: "reintentando..."}"
            }

            Text(
                text = statusText,
                color = if (connectionState is ConnectionUiState.Connected) OledColors.IosGreen else OledColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal
            )

            if (!fingerprint.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = OledColors.TextTertiary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = fingerprint,
                        color = OledColors.TextTertiary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            if (connectionState is ConnectionUiState.PairingRequired && !connectionState.errorMessage.isNullOrBlank()) {
                Text(
                    text = connectionState.errorMessage,
                    color = OledColors.IosRed,
                    fontSize = 12.sp
                )
            }

            if (discoveredMacs.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    discoveredMacs.take(2).forEach { mac ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(OledColors.GlassElevated)
                                .clickable { onSelectMac(mac.hostAddress, mac.port) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Computer, contentDescription = null, tint = OledColors.TextSecondary, modifier = Modifier.size(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mac.displayHost, color = OledColors.TextPrimary, fontSize = 13.sp)
                                Text("${mac.hostAddress}:${mac.port}", color = OledColors.TextTertiary, fontSize = 11.sp)
                            }
                            Text("Conectar", color = OledColors.IosBlue, fontSize = 12.sp)
                        }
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
                    placeholder = { Text("IP manual", fontSize = 12.sp, color = OledColors.TextTertiary) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OledColors.TextSecondary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.08f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
                OutlinedTextField(
                    value = manualPort,
                    onValueChange = { manualPort = it.filter(Char::isDigit).take(5) },
                    placeholder = { Text("8765", fontSize = 12.sp, color = OledColors.TextTertiary) },
                    singleLine = true,
                    modifier = Modifier.width(74.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OledColors.TextSecondary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.08f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(OledColors.TextPrimary)
                        .clickable {
                            val portInt = manualPort.toIntOrNull() ?: 8765
                            if (manualHost.isNotBlank()) {
                                onSelectMac(manualHost.trim(), portInt)
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Ir", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }

            if (connectionState is ConnectionUiState.Connected ||
                (connectionState is ConnectionUiState.PairingRequired && !connectionState.errorMessage.isNullOrBlank())
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onForgetToken)
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.KeyOff, contentDescription = null, tint = OledColors.IosRed, modifier = Modifier.size(14.dp))
                    Text("Desvincular y reingresar PIN", color = OledColors.IosRed, fontSize = 12.sp)
                }
            }
        }
    }

    val pinKeypadSection: @Composable (Modifier) -> Unit = { sectionModifier ->
        Column(
            modifier = sectionModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Minimalist 6-digit underline PIN slots
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in 0 until PIN_LENGTH) {
                    val char = pinDigits.getOrNull(i)?.toString() ?: ""
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = char.ifEmpty { " " },
                            color = OledColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Light
                        )
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(1.5.dp)
                                .background(
                                    if (char.isNotEmpty()) OledColors.TextPrimary
                                    else Color.White.copy(alpha = 0.16f)
                                )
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
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEach { key ->
                            val isOk = key == "OK"
                            val isDel = key == "DEL"
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isOk && pinDigits.length == PIN_LENGTH) OledColors.TextPrimary
                                        else OledColors.GlassSurface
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
                                    isDel -> Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Borrar", tint = OledColors.TextSecondary, modifier = Modifier.size(22.dp))
                                    isOk -> Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "Enviar",
                                        tint = if (pinDigits.length == PIN_LENGTH) Color.Black else OledColors.TextTertiary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    else -> Text(key, color = OledColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Light, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF0000000))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        if (isPortrait) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF08080A))
                    .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                connectionInfoSection(Modifier.fillMaxWidth())
                HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.07f))
                pinKeypadSection(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF08080A))
                    .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
                    .padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(26.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                connectionInfoSection(Modifier.weight(1f))
                pinKeypadSection(Modifier.weight(0.95f))
            }
        }
    }
}
