package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.CycleSkipMode
import com.example.model.GameEntity
import com.example.model.GraphicsBackend
import com.example.ui.components.GlassCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PerGameSettingsScreen(
    game: GameEntity,
    onSave: (GameEntity) -> Unit,
    onPickCover: (GameEntity, Uri) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    var backendOverride by remember(game) { mutableStateOf(game.customBackendOverride) }
    var resOverride by remember(game) { mutableStateOf(game.customResolutionScale) }
    var eeOverride by remember(game) { mutableStateOf(game.customEeCycleRate) }
    var skipOverride by remember(game) { mutableStateOf(game.customCycleSkip) }
    var widescreen by remember(game) { mutableStateOf(game.customWidescreen ?: true) }
    var fps60 by remember(game) { mutableStateOf(game.custom60FpsPatch ?: false) }
    var mtvu by remember(game) { mutableStateOf(game.customMtvu ?: true) }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickCover(game, uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("per_game_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                }
                Column {
                    Text(
                        text = "Profil Per-Game",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "${game.title} (${game.serial})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            TextButton(
                onClick = {
                    backendOverride = null
                    resOverride = null
                    eeOverride = null
                    skipOverride = null
                    widescreen = true
                    fps60 = false
                    mtvu = true
                }
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Reset")
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Cover Art Game", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Pilih gambar dari galeri untuk mempercantik kartu game ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            coverPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Pilih Gambar Cover")
                    }
                    if (!game.coverUriString.isNullOrBlank()) {
                        TextButton(onClick = { onSave(game.copy(coverUriString = null)) }) {
                            Text("Hapus Cover")
                        }
                    }
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Backend Grafis (Per-Game)", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = backendOverride == null,
                        onClick = { backendOverride = null },
                        label = { Text("Ikuti Global") }
                    )
                    listOf(GraphicsBackend.VULKAN, GraphicsBackend.OPENGL_ES, GraphicsBackend.SOFTWARE).forEach { b ->
                        FilterChip(
                            selected = backendOverride == b.name,
                            onClick = { backendOverride = b.name },
                            label = { Text(b.label) }
                        )
                    }
                }

                Text("Skala Resolusi", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = resOverride == null,
                        onClick = { resOverride = null },
                        label = { Text("Global") }
                    )
                    listOf(0.75f, 1.0f, 1.5f, 2.0f, 3.0f).forEach { scale ->
                        FilterChip(
                            selected = resOverride == scale,
                            onClick = { resOverride = scale },
                            label = { Text("${scale}x") }
                        )
                    }
                }

                Text("EE Cycle Rate (Atasi Lag CPU)", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = eeOverride == null,
                        onClick = { eeOverride = null },
                        label = { Text("Global") }
                    )
                    listOf(50, 75, 100, 130).forEach { rate ->
                        FilterChip(
                            selected = eeOverride == rate,
                            onClick = { eeOverride = rate },
                            label = { Text("$rate%") }
                        )
                    }
                }

                Text("Cycle Skipping", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = skipOverride == null,
                        onClick = { skipOverride = null },
                        label = { Text("Global") }
                    )
                    CycleSkipMode.entries.forEach { mode ->
                        FilterChip(
                            selected = skipOverride == mode.name,
                            onClick = { skipOverride = mode.name },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Patch & Akselerasi", style = MaterialTheme.typography.titleMedium)
                SettingToggleRow("MTVU (Multi-Thread VU1)", "Pisahkan thread VU1 untuk FPS lebih stabil", mtvu) {
                    mtvu = it
                }
                SettingToggleRow("Widescreen 16:9 Patch", "Aktifkan rasio layar lebar tanpa distorsi", widescreen) {
                    widescreen = it
                }
                SettingToggleRow("60 FPS Unlock Patch", "Gunakan kode PNACH 60 FPS jika game mendukung", fps60) {
                    fps60 = it
                }
            }
        }

        GameSaveDataCard(game = game)

        Button(
            onClick = {
                onSave(
                    game.copy(
                        customBackendOverride = backendOverride,
                        customResolutionScale = resOverride,
                        customEeCycleRate = eeOverride,
                        customCycleSkip = skipOverride,
                        customWidescreen = widescreen,
                        custom60FpsPatch = fps60,
                        customMtvu = mtvu
                    )
                )
                onClose()
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("save_per_game_button"),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Simpan Profil Per-Game")
        }
    }
}

@Composable
fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
