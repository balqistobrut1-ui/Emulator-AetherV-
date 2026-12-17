package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.hardware.SaveDataImporter
import com.example.ui.components.GlassCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Import a real PS2 memory card (e.g. a 100% save exported from a PC or another phone). The file is
 * copied into the folder the ARMSX2 core reads, so the game finds the save by itself on next launch.
 */
@Composable
fun SaveDataImportCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingSlot by remember { mutableStateOf(1) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) { SaveDataImporter.importCard(context, uri, pendingSlot) }
                message = result.fold(
                    onSuccess = { it },
                    onFailure = { "Gagal mengimpor: ${it.message ?: it.javaClass.simpleName}" }
                )
                busy = false
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    // Where AetherV keeps its data (public /AetherV folder when allowed)
    StorageAccessCard()

    // Save folders (BESLES-...) and .psu files
    FolderSaveCard()

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SdCard, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Import Save Data (Memory Card PS2)", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                text = "Pilih file memory card PS2 (.ps2 / .mcd / .bin, 8 MB) yang berisi save data game kamu, " +
                    "mis. save 100%. File disalin ke folder memory card emulator, lalu game otomatis membaca " +
                    "save-nya saat dijalankan berikutnya. Kartu lama dicadangkan sebagai .bak.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { pendingSlot = 1; picker.launch(arrayOf("*/*")) },
                    enabled = !busy,
                    modifier = Modifier.testTag("import_save_slot1"),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Import ke Slot 1") }
                Button(
                    onClick = { pendingSlot = 2; picker.launch(arrayOf("*/*")) },
                    enabled = !busy,
                    modifier = Modifier.testTag("import_save_slot2"),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Import ke Slot 2") }
            }
            if (busy) Text("Mengimpor\u2026", style = MaterialTheme.typography.labelMedium)
            message?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    }
}
