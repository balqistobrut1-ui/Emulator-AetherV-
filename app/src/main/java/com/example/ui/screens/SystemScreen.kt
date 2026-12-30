package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import com.example.model.BiosEntity
import com.example.model.DeviceHardwareProfile
import com.example.model.MemoryCardEntity
import com.example.ui.components.GlassCard
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.StatusOptimalGreen

@Composable
fun SystemScreen(
    biosList: List<BiosEntity>,
    memoryCards: List<MemoryCardEntity>,
    hardwareProfile: DeviceHardwareProfile,
    onImportBiosUri: (Uri) -> Unit,
    onActivateBios: (BiosEntity) -> Unit,
    onDeleteBios: (BiosEntity) -> Unit,
    onFormatMemoryCard: (MemoryCardEntity) -> Unit,
    onImportMemoryCardImage: (MemoryCardEntity, Uri) -> Unit,
    onImportSavePackage: (MemoryCardEntity, Uri) -> Unit,
    onToggleMemoryCardMount: (MemoryCardEntity) -> Unit,
    onRefreshHardware: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmFormatCard by remember { mutableStateOf<MemoryCardEntity?>(null) }
    var pendingImportCard by remember { mutableStateOf<MemoryCardEntity?>(null) }
    var pendingSaveCard by remember { mutableStateOf<MemoryCardEntity?>(null) }

    val memoryCardPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val card = pendingImportCard
        if (uri != null && card != null) onImportMemoryCardImage(card, uri)
        pendingImportCard = null
    }

    val savePackagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val card = pendingSaveCard
        if (uri != null && card != null) onImportSavePackage(card, uri)
        pendingSaveCard = null
    }

    val biosPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportBiosUri(uri)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Sistem, BIOS & Memory Card", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Kelola file BIOS PS2, slot Memory Card 8MB, dan diagnostik hardware HP.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // BIOS Manager
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.DeveloperBoard, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("BIOS PS2 Selector", style = MaterialTheme.typography.titleLarge)
                        }
                        Button(
                            onClick = { biosPicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.testTag("import_bios_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Import BIOS")
                        }
                    }

                    if (biosList.isEmpty()) {
                        Text(
                            text = "Belum ada file BIOS (.bin / .rom). Gunakan dump BIOS legal dari konsol PS2 milikmu untuk menjalankan game ritel.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        biosList.forEach { bios ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(bios.fileName, style = MaterialTheme.typography.titleMedium)
                                            if (bios.isActive) {
                                                Spacer(Modifier.width(6.dp))
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "BIOS Aktif",
                                                    tint = StatusOptimalGreen,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${bios.region} • ${formatFileSize(bios.sizeBytes)} • SHA ${bios.fingerprint}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row {
                                        if (!bios.isActive) {
                                            TextButton(onClick = { onActivateBios(bios) }) {
                                                Text("Aktifkan")
                                            }
                                        }
                                        IconButton(onClick = { onDeleteBios(bios) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus BIOS")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Memory Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("File Memory Card PS2", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Impor image kartu .ps2, .mc2, .raw, atau .bin. File divalidasi dan disimpan di penyimpanan privat aplikasi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(memoryCards, key = { it.id }) { card ->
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
                            Icon(Icons.Rounded.SdCard, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Slot ${card.slotNumber} • ${card.name}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${card.usedKb} KB / ${card.totalKb} KB terpakai • Format ${formatTimestamp(card.formattedMillis)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = card.isMounted,
                            onCheckedChange = { onToggleMemoryCardMount(card) }
                        )
                    }

                    LinearProgressIndicator(
                        progress = { (card.usedKb.toFloat() / card.totalKb.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        "Paket yang didukung: .PSU, .MAX, .CBS, .SPS, .PSV. File .XPS belum didukung oleh parser ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = if (card.imagePath != null) {
                            "${card.imageFormat} • ${card.imageSizeBytes / (1024 * 1024)} MB tersimpan"
                        } else {
                            "Belum ada image kartu PS2 asli. Data kapasitas di atas masih metadata UI."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(
                            onClick = {
                                pendingImportCard = card
                                memoryCardPicker.launch(arrayOf("*/*"))
                            }
                        ) {
                            Text("Impor image kartu")
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            enabled = card.imagePath != null,
                            onClick = {
                                pendingSaveCard = card
                                savePackagePicker.launch(arrayOf("*/*"))
                            }
                        ) {
                            Text("Impor paket save")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (card.isMounted) "Slot disiapkan (core PS2 belum terhubung)" else "Slot dinonaktifkan",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = { confirmFormatCard = card }) {
                            Text("Format 8 MB")
                        }
                    }
                }
            }
        }

        // Hardware Profiler Diagnostics
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Storage, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Diagnostik Perangkat", style = MaterialTheme.typography.titleLarge)
                        }
                        TextButton(onClick = onRefreshHardware) {
                            Text("Refresh")
                        }
                    }

                    DiagRow("Perangkat", hardwareProfile.deviceModel)
                    DiagRow("Chipset / SoC", hardwareProfile.socName)
                    DiagRow("GPU Renderer", "${hardwareProfile.gpuVendor} • ${hardwareProfile.gpuRenderer}")
                    DiagRow("Vulkan API", if (hardwareProfile.vulkanSupported) "Didukung (${hardwareProfile.vulkanVersionLabel}, Level ${hardwareProfile.vulkanLevel})" else "Tidak tersedia")
                    DiagRow("CPU & ABI", "${hardwareProfile.cpuCores} Core • ${if (hardwareProfile.maxCpuMhz > 0) "${hardwareProfile.maxCpuMhz} MHz" else "Auto"} • ${if (hardwareProfile.is64Bit) "64-bit ARM64" else "32-bit"}")
                    DiagRow("Memori RAM", "${hardwareProfile.availableRamMb} MB bebas / ${hardwareProfile.totalRamMb} MB total")
                    DiagRow("Thermal & Suhu", "${hardwareProfile.thermalLabel}" + if (hardwareProfile.batteryTempC > 0f) " (${hardwareProfile.batteryTempC}°C)" else "")
                    DiagRow("Tier Rekomendasi", hardwareProfile.recommendedTier.label)

                    if (hardwareProfile.autoTuneReasons.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Alasan Auto-Optimize:", style = MaterialTheme.typography.titleMedium)
                                hardwareProfile.autoTuneReasons.forEach { reason ->
                                    Text("• $reason", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmFormatCard?.let { card ->
        AlertDialog(
            onDismissRequest = { confirmFormatCard = null },
            title = { Text("Format Memory Card Slot ${card.slotNumber}?") },
            text = { Text("Semua data save game simulasi di ${card.name} akan dikosongkan dan diformat ulang menjadi 8 MB.") },
            confirmButton = {
                Button(
                    onClick = {
                        onFormatMemoryCard(card)
                        confirmFormatCard = null
                    }
                ) {
                    Text("Format")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmFormatCard = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.38f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.weight(0.62f)
        )
    }
}
