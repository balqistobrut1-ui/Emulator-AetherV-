package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.hardware.ControllerState
import com.example.hardware.Ps2Button
import com.example.model.EmulatorSettings
import com.example.ui.components.VirtualDualShockOverlay

private val editGroups = listOf(
    "Face" to listOf(Ps2Button.CROSS, Ps2Button.CIRCLE, Ps2Button.TRIANGLE, Ps2Button.SQUARE),
    "D-Pad" to listOf(Ps2Button.UP, Ps2Button.DOWN, Ps2Button.LEFT, Ps2Button.RIGHT),
    "Start / Select" to listOf(Ps2Button.START, Ps2Button.SELECT),
    "Shoulder" to listOf(Ps2Button.L1, Ps2Button.L2, Ps2Button.R1, Ps2Button.R2)
)

@Composable
fun TouchLayoutEditorScreen(settings: EmulatorSettings, onUpdateSettings: ((EmulatorSettings) -> EmulatorSettings) -> Unit, onResetLayout: () -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var selected by remember { mutableStateOf(setOf(Ps2Button.CROSS)) }
    val selectedLabel = selected.joinToString(" + ") { it.name }
    val selectedScale = selected.map { settings.touchButtonScale[it.name] ?: 1f }.average().toFloat()
    val selectedOpacity = selected.map { settings.touchButtonOpacity[it.name] ?: 1f }.average().toFloat()
    Box(Modifier.fillMaxSize().background(Color(0xFF0A0D14)).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Surface(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(12.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp), color = Color(0xFF151924).copy(alpha = 0.96f)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Editor Kontroler Touch", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text("Pilih satu tombol atau preset kelompok. Atur ukuran dan transparansi tombol terpilih, lalu geser tombol di layar untuk posisinya.", color = Color(0xFFCBD5E1), style = MaterialTheme.typography.bodySmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) { editGroups.forEach { (label, buttons) -> FilterChip(selected == buttons.toSet(), onClick = { selected = buttons.toSet() }, label = { Text(label) }) } }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(3.dp)) { Ps2Button.values().forEach { button -> FilterChip(button in selected, onClick = { selected = if (button in selected) { if (selected.size > 1) selected - button else selected } else selected + button }, label = { Text(button.name.take(3)) }) } }
                Text("Ukuran • $selectedLabel", color = Color.White, style = MaterialTheme.typography.labelMedium)
                Slider(selectedScale.coerceIn(0.5f, 2f), onValueChange = { value -> onUpdateSettings { s -> s.copy(touchButtonScale = s.touchButtonScale + selected.associate { it.name to value }) } }, valueRange = 0.5f..2f)
                Text("Transparansi • ${(selectedOpacity * 100).toInt()}%", color = Color.White, style = MaterialTheme.typography.labelMedium)
                Slider(selectedOpacity.coerceIn(0.1f, 1f), onValueChange = { value -> onUpdateSettings { s -> s.copy(touchButtonOpacity = s.touchButtonOpacity + selected.associate { it.name to value }) } }, valueRange = 0.1f..1f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onResetLayout) { Text("Reset seluruh layout") }
                    Button(onClick = onClose, modifier = Modifier.testTag("close_touch_editor_button")) { Text("Selesai & Simpan") }
                }
            }
        }
        VirtualDualShockOverlay(settings, ControllerState(), { _, _ -> }, { _, _, _ -> }, isEditMode = true, onDragGroup = { group, dx, dy ->
            onUpdateSettings { s -> when (group) {
                "dpad" -> s.copy(dpadOffsetX = s.dpadOffsetX + dx, dpadOffsetY = s.dpadOffsetY + dy)
                "face" -> s.copy(faceOffsetX = s.faceOffsetX + dx, faceOffsetY = s.faceOffsetY + dy)
                "lstick" -> s.copy(leftStickOffsetX = s.leftStickOffsetX + dx, leftStickOffsetY = s.leftStickOffsetY + dy)
                "rstick" -> s.copy(rightStickOffsetX = s.rightStickOffsetX + dx, rightStickOffsetY = s.rightStickOffsetY + dy)
                else -> s
            } }
        }, onDragButton = { button, dx, dy ->
            val targets = if (button in selected) selected else setOf(button)
            onUpdateSettings { s ->
                s.copy(
                    touchButtonOffsetX = s.touchButtonOffsetX + targets.associate { it.name to ((s.touchButtonOffsetX[it.name] ?: 0f) + dx) },
                    touchButtonOffsetY = s.touchButtonOffsetY + targets.associate { it.name to ((s.touchButtonOffsetY[it.name] ?: 0f) + dy) }
                )
            }
        })
    }
}
