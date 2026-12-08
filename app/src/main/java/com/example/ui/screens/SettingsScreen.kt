package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode
import com.example.model.AspectRatioMode
import com.example.model.CycleSkipMode
import com.example.model.DeviceHardwareProfile
import com.example.model.EmulatorSettings
import com.example.model.GraphicsBackend
import com.example.model.HardwareDownloadMode
import com.example.ui.components.GlassCard
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: EmulatorSettings,
    hardwareProfile: DeviceHardwareProfile,
    onAutoOptimize: () -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onPickCustomBackground: (Uri) -> Unit,
    onClearCustomBackground: (useBuiltIn: Boolean) -> Unit,
    onUpdateSettings: ((EmulatorSettings) -> EmulatorSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickCustomBackground(uri)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Pengaturan AetherV", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Atur tema Hitam / Putih / Abu-Abu, wallpaper gambar sendiri, serta mesin Vulkan & OpenGL ES.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Theme & Custom User Image Section
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Tampilan & Wallpaper Kustom", style = MaterialTheme.typography.titleLarge)
                    }

                    Text("Pilih Tema Warna Utama", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ThemeSwatchCard(
                            label = "Hitam",
                            swatchColor = Color(0xFF07080B),
                            swatchBorder = Color(0xFF334155),
                            selected = settings.themeMode == AppThemeMode.BLACK,
                            onClick = { onSetThemeMode(AppThemeMode.BLACK) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_black_card")
                        )
                        ThemeSwatchCard(
                            label = "Putih",
                            swatchColor = Color(0xFFF5F6F8),
                            swatchBorder = Color(0xFFCBD5E1),
                            selected = settings.themeMode == AppThemeMode.WHITE,
                            onClick = { onSetThemeMode(AppThemeMode.WHITE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_white_card")
                        )
                        ThemeSwatchCard(
                            label = "Abu-Abu",
                            swatchColor = Color(0xFF2E323A),
                            swatchBorder = Color(0xFF64748B),
                            selected = settings.themeMode == AppThemeMode.GRAY,
                            onClick = { onSetThemeMode(AppThemeMode.GRAY) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_gray_card")
                        )
                    }

                    Text("Gambar Latar Belakang Pengguna", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Pasang foto atau gambar pilihanmu sendiri sebagai latar belakang emulator.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                wallpaperPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("pick_wallpaper_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pilih Gambar Sendiri")
                        }

                        OutlinedButton(
                            onClick = { onClearCustomBackground(true) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Wallpaper Bawaan")
                        }

                        TextButton(
                            onClick = { onClearCustomBackground(false) }
                        ) {
                            Text("Warna Polos Saja")
                        }
                    }

                    Column {
                        Text(
                            text = "Kegelapan Latar (Dim): ${(settings.backgroundDimAlpha * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = settings.backgroundDimAlpha,
                            onValueChange = { v -> onUpdateSettings { it.copy(backgroundDimAlpha = v) } },
                            valueRange = 0.15f..0.90f
                        )

                        Text(
                            text = "Blur Latar Belakang: ${settings.backgroundBlurDp.roundToInt()} dp",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = settings.backgroundBlurDp,
                            onValueChange = { v -> onUpdateSettings { it.copy(backgroundBlurDp = v) } },
                            valueRange = 0f..18f
                        )

                        Text(
                            text = "Transparansi Kartu UI: ${(settings.cardGlassAlpha * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = settings.cardGlassAlpha,
                            onValueChange = { v -> onUpdateSettings { it.copy(cardGlassAlpha = v) } },
                            valueRange = 0.50f..1.0f
                        )
                    }
                }
            }
        }

        // 1-Tap Auto-Optimize + Renderer Selector
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Speed, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Grafis & Anti-Lag (Otomatis / Manual)", style = MaterialTheme.typography.titleLarge)
                    }

                    Button(
                        onClick = onAutoOptimize,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_auto_optimize_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Auto-Optimize Sesuai HP (${hardwareProfile.recommendedTier.label})")
                    }

                    Text("Pilihan Renderer GPU", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (hardwareProfile.vulkanSupported) {
                            "HP ini mendukung Vulkan ${hardwareProfile.vulkanVersionLabel} dan OpenGL ES 3.2."
                        } else {
                            "HP ini tidak mendukung Vulkan secara penuh; OpenGL ES 3.2 direkomendasikan."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GraphicsBackend.entries.forEach { backend ->
                            FilterChip(
                                selected = settings.graphicsBackend == backend,
                                onClick = { onUpdateSettings { it.copy(graphicsBackend = backend) } },
                                label = { Text(backend.label) }
                            )
                        }
                    }

                    Text("Skala Resolusi Internal", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.75f, 1.0f, 1.5f, 2.0f, 3.0f).forEach { scale ->
                            FilterChip(
                                selected = settings.resolutionScale == scale,
                                onClick = { onUpdateSettings { it.copy(resolutionScale = scale) } },
                                label = { Text(if (scale == 1.0f) "1x Native" else "${scale}x") }
                            )
                        }
                    }

                    Text("Rasio Aspek Layar", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AspectRatioMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.aspectRatio == mode,
                                onClick = { onUpdateSettings { it.copy(aspectRatio = mode) } },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
            }
        }

        // Manual CPU & Anti-Lag Tuning
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Tune, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Tuning Manual CPU, Shader & Thermal", style = MaterialTheme.typography.titleLarge)
                    }

                    Text("EE Cycle Rate (Underclocking Anti-Lag)", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(50, 60, 75, 100, 130).forEach { rate ->
                            FilterChip(
                                selected = settings.eeCycleRate == rate,
                                onClick = { onUpdateSettings { it.copy(eeCycleRate = rate) } },
                                label = { Text("$rate%") }
                            )
                        }
                    }

                    Text("Cycle Skipping", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CycleSkipMode.entries.forEach { skip ->
                            FilterChip(
                                selected = settings.cycleSkip == skip,
                                onClick = { onUpdateSettings { it.copy(cycleSkip = skip) } },
                                label = { Text(skip.label) }
                            )
                        }
                    }

                    Text("Hardware Download Mode", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HardwareDownloadMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.hwDownloadMode == mode,
                                onClick = { onUpdateSettings { it.copy(hwDownloadMode = mode) } },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    SettingToggleRow(
                        title = "MTVU (Multi-Threaded VU1)",
                        subtitle = "Gunakan thread terpisah untuk Vector Unit 1",
                        checked = settings.mtvuEnabled
                    ) { onUpdateSettings { s -> s.copy(mtvuEnabled = it) } }

                    SettingToggleRow(
                        title = "Async Shader Compilation",
                        subtitle = "Cegah patah-patah mendadak saat shader baru dimuat",
                        checked = settings.asyncShaderCompilation
                    ) { onUpdateSettings { s -> s.copy(asyncShaderCompilation = it) } }

                    SettingToggleRow(
                        title = "Thermal Guard (Anti-Throttling)",
                        subtitle = "Pantau suhu HP & turunkan beban otomatis jika mulai panas",
                        checked = settings.thermalGuardEnabled
                    ) { onUpdateSettings { s -> s.copy(thermalGuardEnabled = it) } }

                    SettingToggleRow(
                        title = "Widescreen 16:9 PNACH Patch",
                        subtitle = "Perluas kamera 3D agar tidak gepeng di layar HP",
                        checked = settings.widescreenPatch
                    ) { onUpdateSettings { s -> s.copy(widescreenPatch = it) } }

                    SettingToggleRow(
                        title = "60 FPS Unlock Patch",
                        subtitle = "Aktifkan patch kecepatan 60 FPS untuk game yang mendukung",
                        checked = settings.fps60Patch
                    ) { onUpdateSettings { s -> s.copy(fps60Patch = it) } }

                    SettingToggleRow(
                        title = "Live Performance HUD",
                        subtitle = "Tampilkan FPS, Renderer, dan Status Suhu di pojok layar saat main",
                        checked = settings.showPerformanceHud
                    ) { onUpdateSettings { s -> s.copy(showPerformanceHud = it) } }

                    Text("Kecepatan Fast Forward (Turbo)", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 3, 4).forEach { speed ->
                            FilterChip(
                                selected = settings.fastForwardSpeed == speed,
                                onClick = { onUpdateSettings { it.copy(fastForwardSpeed = speed) } },
                                label = { Text("${speed}x Speed") }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatchCard(
    label: String,
    swatchColor: Color,
    swatchBorder: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(swatchColor),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.size(34.dp),
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.5.dp, swatchBorder)
                ) {}
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Tema terpilih",
                        tint = if (label == "Putih") Color.Black else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
