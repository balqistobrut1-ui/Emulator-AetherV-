package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.hardware.AppStorage
import com.example.hardware.SaveDataImporter
import com.example.hardware.SaveDropImporter
import com.example.ui.components.GlassCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Save folders from other consoles/emulators (BESLES-xxxxx, BASLUS-xxxxx, BISLPS-xxxxx ...) and .psu
 * files: drop them in the "saves" folder and they are merged into a folder-type memory card.
 */
@Composable
fun FolderSaveCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val memDir = remember(tick) { SaveDataImporter.memcardDir(context) }
    val savesDir = remember(tick) { AppStorage.savesDir(context).apply { mkdirs() } }
    val folderMode = remember(tick) { SaveDropImporter.isFolderModeEnabled(memDir) }
    val pending = remember(tick) { SaveDropImporter.pendingCount(savesDir) }

    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Save Folder / PSU (BESLES, BASLUS, BISLPS \u2026)", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Taruh folder save (mis. BESLES-54322LEGOBAT) atau file .psu di folder:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = savesDir.absolutePath,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Save diimpor otomatis setiap game dijalankan (atau tekan Impor sekarang) ke memory card " +
                    "FOLDER \"" + SaveDropImporter.FOLDER_CARD_NAME + "\". Mode folder memakai kartu itu sebagai Slot 1 " +
                    "dan tidak menyentuh kartu .ps2 lama; matikan mode folder untuk kembali ke kartu .ps2. " +
                    "Item yang sudah diimpor dipindah ke saves/_imported.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (folderMode) "Mode folder: AKTIF \u2022 menunggu diimpor: $pending item" else "Mode folder: mati",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!folderMode) {
                    Button(
                        onClick = {
                            SaveDropImporter.enableFolderMode(memDir)
                            message = "Mode folder diaktifkan. Taruh save di folder saves, lalu jalankan game."
                            tick++
                        },
                        modifier = Modifier.testTag("enable_folder_mode_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Aktifkan mode folder") }
                } else {
                    Button(
                        onClick = {
                            busy = true
                            scope.launch {
                                val report = withContext(Dispatchers.IO) {
                                    SaveDropImporter.importAll(savesDir, SaveDropImporter.folderCard(memDir))
                                }
                                message = report.summary()
                                busy = false
                                tick++
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.testTag("import_dropped_saves_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Impor sekarang") }
                    OutlinedButton(
                        onClick = {
                            SaveDropImporter.disableFolderMode(memDir)
                            message = "Mode folder dimatikan; game kembali memakai kartu .ps2 Slot 1."
                            tick++
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Matikan mode folder") }
                }
            }
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
        }
    }
}
