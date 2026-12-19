package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.hardware.AppStorage
import com.example.ui.components.GlassCard

/**
 * Lets the user move AetherV's data to a visible folder, /storage/emulated/0/AetherV, where BIOS
 * files and save data can be dropped in with any file manager.
 */
@Composable
fun StorageAccessCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(AppStorage.hasPublicAccess(context)) }
    var refresh by remember { mutableIntStateOf(0) }

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = AppStorage.hasPublicAccess(context)
                refresh++
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    val legacyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = AppStorage.hasPublicAccess(context)
        refresh++
    }

    val root = remember(granted, refresh) {
        if (granted) AppStorage.ensureLayout(context) else AppStorage.privateRoot(context)
    }
    val needsRestart = remember(granted, refresh) { AppStorage.needsRestart(context) }

    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Storage, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Folder Data AetherV", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                text = root.absolutePath,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = if (granted) {
                    "Aktif. Taruh file di sub-folder: bios/ (BIOS), memcards/ (memory card, mis. mcd001.ps2), " +
                        "sstates/ (save state). Folder ini bisa dibuka dengan file manager biasa."
                } else {
                    "Saat ini data disimpan di folder privat Android/data yang disembunyikan Android. Aktifkan " +
                        "akses semua file agar data pindah ke /storage/emulated/0/AetherV dan mudah kamu isi."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (needsRestart) {
                Text(
                    text = "Tutup aplikasi sepenuhnya lalu buka lagi agar folder baru dipakai.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (!granted) {
                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            val appIntent = Intent(
                                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                Uri.parse("package:" + context.packageName)
                            )
                            runCatching { context.startActivity(appIntent) }.onFailure {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                                }
                            }
                        } else {
                            legacyPermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        }
                    },
                    modifier = Modifier.testTag("enable_public_storage_button"),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Aktifkan folder /AetherV") }
            }
        }
    }
}
