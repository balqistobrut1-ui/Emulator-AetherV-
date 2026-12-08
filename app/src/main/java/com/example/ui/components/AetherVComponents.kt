package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DeviceHardwareProfile
import com.example.model.EmulatorSettings
import com.example.model.GraphicsBackend
import com.example.ui.theme.LocalCardGlassAlpha
import com.example.ui.theme.StatusOptimalGreen
import com.example.ui.theme.StatusThermalRed
import com.example.ui.theme.StatusWarmAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val alpha = LocalCardGlassAlpha.current.coerceIn(0.45f, 1f)
    val baseColor = if (elevated) {
        MaterialTheme.colorScheme.surfaceVariant
    } else {
        MaterialTheme.colorScheme.surface
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = baseColor.copy(alpha = alpha),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        tonalElevation = if (elevated) 4.dp else 1.dp
    ) {
        Column(content = content)
    }
}

@Composable
fun HardwareAutoTuneBanner(
    profile: DeviceHardwareProfile,
    settings: EmulatorSettings,
    onAutoOptimize: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeBackend = resolveEffectiveBackend(settings.graphicsBackend, profile)
    val thermalColor = when {
        profile.thermalStatusCode >= 3 -> StatusThermalRed
        profile.thermalStatusCode >= 2 -> StatusWarmAmber
        else -> StatusOptimalGreen
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = "Hardware GPU & CPU",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(10.dp).size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = profile.gpuRenderer.ifBlank { "Mendeteksi GPU..." },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${profile.cpuCores} Core • ${profile.totalRamMb} MB RAM • Vulkan ${profile.vulkanVersionLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                Surface(
                    shape = CircleShape,
                    color = thermalColor.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, thermalColor.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(7.dp),
                            shape = CircleShape,
                            color = thermalColor
                        ) {}
                        Text(
                            text = activeBackend.shortTag,
                            style = MaterialTheme.typography.labelMedium,
                            color = thermalColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Aktif: ${activeBackend.label} • ${settings.resolutionScale}x • EE ${settings.eeCycleRate}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Suhu: ${profile.thermalLabel}" +
                            if (profile.batteryTempC > 0f) " (${profile.batteryTempC}°C)" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.width(10.dp))

                Button(
                    onClick = onAutoOptimize,
                    modifier = Modifier.testTag("auto_optimize_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Auto-Tune")
                }
            }
        }
    }
}

fun resolveEffectiveBackend(
    selected: GraphicsBackend,
    profile: DeviceHardwareProfile
): GraphicsBackend {
    return if (selected == GraphicsBackend.AUTO) profile.recommendedBackend else selected
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}

fun formatPlayTime(seconds: Long): String {
    if (seconds <= 0L) return "Belum dimainkan"
    val mins = seconds / 60
    val hrs = mins / 60
    return when {
        hrs > 0 -> "${hrs}j ${mins % 60}m"
        mins > 0 -> "${mins}m"
        else -> "${seconds}d"
    }
}

fun formatTimestamp(millis: Long): String {
    if (millis <= 0L) return "-"
    val sdf = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
    return sdf.format(Date(millis))
}
