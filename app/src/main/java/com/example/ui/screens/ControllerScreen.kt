package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.hardware.ConnectedGamepadInfo
import com.example.hardware.ControllerState
import com.example.hardware.Ps2Button
import com.example.model.EmulatorSettings
import com.example.ui.components.GlassCard
import com.example.ui.theme.StatusOptimalGreen
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControllerScreen(
    settings: EmulatorSettings,
    controllerState: ControllerState,
    connectedGamepads: List<ConnectedGamepadInfo>,
    onRefreshGamepads: () -> Unit,
    onOpenTouchEditor: () -> Unit,
    onResetTouchLayout: () -> Unit,
    onUpdateSettings: ((EmulatorSettings) -> EmulatorSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Kontroler & Touch DualShock 2", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Dukungan otomatis untuk gamepad Bluetooth/USB-C dan tombol sentuh multi-touch di layar HP.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Physical Gamepads Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Gamepad, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Gamepad Fisik (Bluetooth / OTG)", style = MaterialTheme.typography.titleLarge)
                        }
                        TextButton(onClick = onRefreshGamepads) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Scan")
                        }
                    }

                    if (connectedGamepads.isEmpty()) {
                        Text(
                            text = "Tidak ada gamepad fisik terdeteksi. Sambungkan DualSense, Xbox, atau stick Bluetooth/USB-C untuk langsung memakainya (atau gunakan tombol layar HP).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        connectedGamepads.forEach { pad ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = StatusOptimalGreen.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, StatusOptimalGreen.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(pad.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "Port 1 • Terhubung & Siap Pakai",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = StatusOptimalGreen
                                        )
                                    }
                                    Text("ID #${pad.id}", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    SettingToggleRow(
                        title = "Auto-Hide Tombol Layar",
                        subtitle = "Sembunyikan tombol sentuh otomatis saat gamepad fisik terhubung",
                        checked = settings.autoHideTouchOnGamepad
                    ) { onUpdateSettings { s -> s.copy(autoHideTouchOnGamepad = it) } }
                }
            }
        }

        // Live Input Tester
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Tester Input Real-Time", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Sumber: ${controllerState.lastEventSource}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    Text(
                        text = "Tekan tombol apa saja di gamepad fisikmu untuk mengecek respon:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Ps2Button.entries.forEach { btn ->
                            val isActive = btn in controllerState.pressedButtons
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                }
                            ) {
                                Text(
                                    text = btn.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isActive) {
                                        MaterialTheme.colorScheme.onSecondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = String.format("L-Stick: (%.2f, %.2f)", controllerState.leftStickX, controllerState.leftStickY),
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = String.format("R-Stick: (%.2f, %.2f)", controllerState.rightStickX, controllerState.rightStickY),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        // Virtual Touch Controller Customization
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.TouchApp, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Pengaturan Tombol Layar (Touch)", style = MaterialTheme.typography.titleLarge)
                    }

                    Column {
                        Text(
                            text = "Transparansi Tombol: ${(settings.touchOpacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = settings.touchOpacity,
                            onValueChange = { v -> onUpdateSettings { it.copy(touchOpacity = v) } },
                            valueRange = 0.25f..1.0f
                        )

                        Text(
                            text = "Ukuran Tombol: ${(settings.touchScale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = settings.touchScale,
                            onValueChange = { v -> onUpdateSettings { it.copy(touchScale = v) } },
                            valueRange = 0.75f..1.35f
                        )
                    }

                    SettingToggleRow(
                        title = "Getar Sentuh (Haptic Feedback)",
                        subtitle = "Beri getaran ringan saat tombol layar PS2 ditekan",
                        checked = settings.touchHapticEnabled
                    ) { onUpdateSettings { s -> s.copy(touchHapticEnabled = it) } }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenTouchEditor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_touch_editor_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Geser Tata Letak")
                        }
                        OutlinedButton(
                            onClick = onResetTouchLayout,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Reset")
                        }
                    }
                }
            }
        }
    }
}
