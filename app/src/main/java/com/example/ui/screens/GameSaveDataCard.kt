package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.hardware.SaveDataImporter
import com.example.model.GameEntity
import com.example.ui.components.GlassCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Per-game save data: load a finished (100%) memory card just for this game. The file type is
 * recognised from its header, so it does not matter what the file is called (.ps2, .mc2, .mcd, .bin ...).
 */
@Composable
fun GameSaveDataCard(game: GameEntity, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasCard by remember(game.id) { mutableStateOf(SaveDataImporter.hasGameCard(context, game.id)) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) { SaveDataImporter.importForGame(context, uri, game.id) }
                message = result.fold(
                    onSuccess = { it },
                    onFailure = { it.message ?: it.javaClass.simpleName }
                )
                hasCard = SaveDataImporter.hasGameCard(context, game.id)
                busy = false
            }
        }
    }

    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Save Data Game Ini (Tamat / 100%)", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Pilih memory card PS2 yang berisi save tamat game ini (.ps2 / .mc2 / .mcd / .bin / .vm2, " +
                    "8 MB). Jenis file dikenali dari isinya, jadi nama/ekstensi bebas. Kartu ini hanya dipakai " +
                    "untuk game ini, lalu terbaca otomatis saat game dijalankan.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (hasCard) "Status: kartu khusus game ini terpasang." else "Status: memakai memory card Slot 1 bersama.",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { picker.launch(arrayOf("*/*")) },
                    enabled = !busy,
                    modifier = Modifier.testTag("import_game_save_button"),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Load save data tamat") }
                if (hasCard) {
                    OutlinedButton(
                        onClick = {
                            SaveDataImporter.deleteGameCard(context, game.id)
                            hasCard = false
                            message = "Kartu khusus game ini dihapus; game kembali memakai Slot 1."
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Pakai Slot 1") }
                }
            }
            if (busy) Text("Mengimpor\u2026", style = MaterialTheme.typography.labelMedium)
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
        }
    }
}
