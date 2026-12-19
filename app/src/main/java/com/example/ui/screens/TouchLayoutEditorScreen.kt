package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.hardware.ControllerState
import com.example.model.EmulatorSettings
import com.example.ui.components.VirtualDualShockOverlay
import kotlin.math.roundToInt

@Composable
fun TouchLayoutEditorScreen(
    settings: EmulatorSettings,
    onUpdateSettings: ((EmulatorSettings) -> EmulatorSettings) -> Unit,
    onResetLayout: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF151924).copy(alpha = 0.92f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Editor Tata Letak Touch DualShock 2",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = "Seret D-Pad, Analog Kiri/Kanan, atau Tombol Aksi ke posisi ternyamanmu.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onResetLayout) {
                        Text("Reset Posisi")
                    }
                    Button(
                        onClick = onClose,
                        modifier = Modifier.testTag("close_touch_editor_button")
                    ) {
                        Text("Selesai & Simpan")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ukuran tombol ${(settings.touchScale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        Slider(
                            value = settings.touchScale,
                            onValueChange = { v -> onUpdateSettings { it.copy(touchScale = v) } },
                            valueRange = 0.75f..1.35f,
                            modifier = Modifier.testTag("touch_size_slider")
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Transparansi ${(settings.touchOpacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        Slider(
                            value = settings.touchOpacity,
                            onValueChange = { v -> onUpdateSettings { it.copy(touchOpacity = v) } },
                            valueRange = 0.25f..1.0f,
                            modifier = Modifier.testTag("touch_opacity_slider")
                        )
                    }
                }
            }
        }

        VirtualDualShockOverlay(
            settings = settings,
            controllerState = ControllerState(),
            onButtonChanged = { _, _ -> },
            onStickChanged = { _, _, _ -> },
            isEditMode = true,
            onDragGroup = { group, dx, dy ->
                onUpdateSettings { s ->
                    when (group) {
                        "dpad" -> s.copy(dpadOffsetX = s.dpadOffsetX + dx, dpadOffsetY = s.dpadOffsetY + dy)
                        "face" -> s.copy(faceOffsetX = s.faceOffsetX + dx, faceOffsetY = s.faceOffsetY + dy)
                        "lstick" -> s.copy(leftStickOffsetX = s.leftStickOffsetX + dx, leftStickOffsetY = s.leftStickOffsetY + dy)
                        "rstick" -> s.copy(rightStickOffsetX = s.rightStickOffsetX + dx, rightStickOffsetY = s.rightStickOffsetY + dy)
                        else -> s
                    }
                }
            }
        )
    }
}
