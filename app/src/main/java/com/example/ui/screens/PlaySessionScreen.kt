package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.hardware.ConnectedGamepadInfo
import com.example.hardware.ControllerState
import com.example.hardware.HardwareProfiler
import com.example.hardware.Ps2Button
import com.example.model.AspectRatioMode
import com.example.model.DeviceHardwareProfile
import com.example.model.EmulatorSettings
import com.example.model.GameEntity
import com.example.model.GraphicsBackend
import com.example.model.SaveStateEntity
import com.example.ui.components.VirtualDualShockOverlay
import com.example.ui.components.formatTimestamp
import com.example.ui.components.resolveEffectiveBackend
import com.example.ui.theme.Ps2CircleRed
import com.example.ui.theme.Ps2CrossBlue
import com.example.ui.theme.Ps2SquarePink
import com.example.ui.theme.Ps2TriangleGreen
import com.example.ui.theme.StatusOptimalGreen
import com.example.ui.theme.StatusThermalRed
import com.example.ui.theme.StatusWarmAmber
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.isActive

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaySessionScreen(
    game: GameEntity,
    settings: EmulatorSettings,
    hardwareProfile: DeviceHardwareProfile,
    controllerState: ControllerState,
    connectedGamepads: List<ConnectedGamepadInfo>,
    saveStates: List<SaveStateEntity>,
    onTouchButtonChanged: (Ps2Button, Boolean) -> Unit,
    onTouchStickChanged: (Boolean, Float, Float) -> Unit,
    onSaveState: (slot: Int, backendLabel: String, scale: Float) -> Unit,
    onLoadState: (slot: Int, onResult: (SaveStateEntity?) -> Unit) -> Unit,
    onUpdateSettings: ((EmulatorSettings) -> EmulatorSettings) -> Unit,
    onExitSession: (elapsedSeconds: Long, backendLabel: String, scale: Float) -> Unit
) {
    val context = LocalContext.current
    var isPaused by remember { mutableStateOf(false) }
    var isFastForward by remember { mutableStateOf(false) }
    var forceShowTouch by remember { mutableStateOf(false) }
    var toastFeedback by remember { mutableStateOf<String?>(null) }

    var fps by remember { mutableFloatStateOf(60f) }
    var frameMs by remember { mutableFloatStateOf(16.6f) }
    var thermalStatus by remember { mutableIntStateOf(hardwareProfile.thermalStatusCode) }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var simPhase by remember { mutableFloatStateOf(0f) }
    var shipOffsetX by remember { mutableFloatStateOf(0f) }
    var shipOffsetY by remember { mutableFloatStateOf(0f) }

    val activeBackend = remember(game, settings, hardwareProfile) {
        val override = game.customBackendOverride?.let { runCatching { GraphicsBackend.valueOf(it) }.getOrNull() }
        resolveEffectiveBackend(override ?: settings.graphicsBackend, hardwareProfile)
    }

    val activeScale = remember(game, settings, thermalStatus) {
        val base = game.customResolutionScale ?: settings.resolutionScale
        if (settings.thermalGuardEnabled && thermalStatus >= 3) {
            base.coerceAtMost(1.0f)
        } else {
            base
        }
    }

    BackHandler {
        isPaused = !isPaused
    }

    // Real frame-pacing & input-responsive 3D PS2 viewport loop
    LaunchedEffect(isPaused, isFastForward, settings.fastForwardSpeed) {
        var lastFrameNs = 0L
        var framesInWindow = 0
        var windowStartNs = System.nanoTime()
        val sessionStartMs = System.currentTimeMillis()

        while (isActive) {
            withFrameNanos { nowNs ->
                if (lastFrameNs != 0L && !isPaused) {
                    val dtSec = ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
                    val speedMul = if (isFastForward) settings.fastForwardSpeed.toFloat() else 1f
                    simPhase += dtSec * 1.4f * speedMul

                    val moveX = controllerState.leftStickX +
                        (if (Ps2Button.RIGHT in controllerState.pressedButtons) 0.8f else 0f) -
                        (if (Ps2Button.LEFT in controllerState.pressedButtons) 0.8f else 0f)
                    val moveY = controllerState.leftStickY +
                        (if (Ps2Button.DOWN in controllerState.pressedButtons) 0.8f else 0f) -
                        (if (Ps2Button.UP in controllerState.pressedButtons) 0.8f else 0f)

                    shipOffsetX = (shipOffsetX + moveX * dtSec * 0.9f).coerceIn(-0.75f, 0.75f)
                    shipOffsetY = (shipOffsetY + moveY * dtSec * 0.9f).coerceIn(-0.65f, 0.65f)
                    frameMs = (nowNs - lastFrameNs) / 1_000_000f
                }
                lastFrameNs = nowNs
                framesInWindow++
                val windowElapsedNs = nowNs - windowStartNs
                if (windowElapsedNs >= 500_000_000L) {
                    val measured = framesInWindow / (windowElapsedNs / 1_000_000_000f)
                    fps = if (isFastForward) measured * settings.fastForwardSpeed else measured
                    framesInWindow = 0
                    windowStartNs = nowNs
                    thermalStatus = HardwareProfiler.readThermalStatus(context)
                    elapsedSeconds = (System.currentTimeMillis() - sessionStartMs) / 1000L
                }
            }
        }
    }

    val showTouchOverlay = forceShowTouch || !settings.autoHideTouchOnGamepad || connectedGamepads.isEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Aspect Ratio Viewport Container
        val viewportModifier = when (settings.aspectRatio) {
            AspectRatioMode.RATIO_4_3 -> Modifier
                .align(Alignment.Center)
                .fillMaxHeight()
                .aspectRatio(4f / 3f, matchHeightConstraintsFirst = true)
            AspectRatioMode.RATIO_16_9 -> Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
            AspectRatioMode.STRETCH -> Modifier.fillMaxSize()
        }

        Box(
            modifier = viewportModifier
                .background(Color(0xFF04060B))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cx = w / 2f + shipOffsetX * w * 0.35f
                val cy = h / 2f + shipOffsetY * h * 0.35f

                // Background gradient inspired by PS2 Emotion Engine crystal void
                val bgAccent = when {
                    Ps2Button.TRIANGLE in controllerState.pressedButtons -> Ps2TriangleGreen.copy(alpha = 0.28f)
                    Ps2Button.CIRCLE in controllerState.pressedButtons -> Ps2CircleRed.copy(alpha = 0.28f)
                    Ps2Button.SQUARE in controllerState.pressedButtons -> Ps2SquarePink.copy(alpha = 0.28f)
                    Ps2Button.CROSS in controllerState.pressedButtons -> Ps2CrossBlue.copy(alpha = 0.32f)
                    else -> Color(0xFF1D4ED8).copy(alpha = 0.22f)
                }
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(bgAccent, Color(0xFF04060B)),
                        center = Offset(cx, cy),
                        radius = size.maxDimension * 0.68f
                    )
                )

                // Perspective horizon grid scaled by internal resolution setting
                val gridLines = (8 * activeScale).toInt().coerceIn(6, 20)
                val horizonY = h * (0.42f + controllerState.rightStickY * 0.12f)
                val gridColor = Color(0xFF3B82F6).copy(alpha = 0.28f)
                for (i in 0..gridLines) {
                    val t = i.toFloat() / gridLines
                    val y = horizonY + (t * t) * (h - horizonY)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.2f)
                }
                val centerVanishX = w * (0.5f + controllerState.rightStickX * 0.18f)
                for (i in -gridLines..gridLines) {
                    val bottomX = centerVanishX + i * (w / (gridLines * 0.7f))
                    drawLine(gridColor, Offset(centerVanishX, horizonY), Offset(bottomX, h), strokeWidth = 1.2f)
                }

                // Rotating 3D-projected PS2 monolith prism cluster
                val radius = size.minDimension * 0.20f * (1f + if (Ps2Button.R1 in controllerState.pressedButtons) 0.18f else 0f)
                val rot = simPhase + controllerState.rightStickX * 1.5f
                val path = Path()
                val vertices = 6
                for (i in 0 until vertices) {
                    val angle = rot + (i * (2.0 * Math.PI / vertices)).toFloat()
                    val px = cx + cos(angle) * radius
                    val py = cy + sin(angle) * radius * 0.65f
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(
                    path = path,
                    color = Color(0xFF93C5FD),
                    style = Stroke(width = 3.2f)
                )

                // Inner crystal prism
                val innerPath = Path()
                for (i in 0 until 4) {
                    val angle = -rot * 1.4f + (i * (Math.PI / 2.0)).toFloat()
                    val px = cx + cos(angle) * (radius * 0.52f)
                    val py = cy + sin(angle) * (radius * 0.52f)
                    if (i == 0) innerPath.moveTo(px, py) else innerPath.lineTo(px, py)
                }
                innerPath.close()
                drawPath(
                    path = innerPath,
                    color = Color.White.copy(alpha = 0.85f),
                    style = Stroke(width = 2.5f)
                )
            }

            // Subtitle inside viewport showing active game & backend
            Text(
                text = "${game.title} • ${activeBackend.label} • ${activeScale}x",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 190.dp)
            )
        }

        // Top Live Performance HUD & Quick Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (settings.showPerformanceHud) {
                val thermalColor = when {
                    thermalStatus >= 3 -> StatusThermalRed
                    thermalStatus >= 2 -> StatusWarmAmber
                    else -> StatusOptimalGreen
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = String.format("%.1f FPS", fps),
                            style = MaterialTheme.typography.labelMedium,
                            color = thermalColor
                        )
                        Text(
                            text = String.format("%.1fms", frameMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        Text(
                            text = "${activeBackend.shortTag} ${activeScale}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF93C5FD)
                        )
                        if (settings.thermalGuardEnabled && thermalStatus >= 3) {
                            Text(
                                text = "THERMAL GUARD",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusThermalRed
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isFastForward) Color(0xFF2563EB) else Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    IconButton(
                        onClick = { isFastForward = !isFastForward },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("play_fast_forward_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FastForward,
                            contentDescription = "Fast Forward",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    IconButton(
                        onClick = {
                            onSaveState(1, activeBackend.shortTag, activeScale)
                            toastFeedback = "Quick Save ke Slot 1 berhasil!"
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("play_quick_save_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = "Quick Save State",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    IconButton(
                        onClick = { isPaused = true },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("play_pause_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = "Menu Pause",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Virtual Touch Overlay (hidden if physical gamepad connected & Auto-Hide enabled)
        if (showTouchOverlay && !isPaused) {
            VirtualDualShockOverlay(
                settings = settings,
                controllerState = controllerState,
                onButtonChanged = onTouchButtonChanged,
                onStickChanged = onTouchStickChanged
            )
        }

        toastFeedback?.let { msg ->
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF1E293B).copy(alpha = 0.92f)
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        // In-Game Pause Menu Overlay
        if (isPaused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .padding(16.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(game.title, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Renderer: ${activeBackend.label} • Scale ${activeScale}x • ${HardwareProfiler.mapThermalLabel(thermalStatus)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { isPaused = false },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("resume_game_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Lanjutkan")
                            }
                            OutlinedButton(
                                onClick = {
                                    onExitSession(elapsedSeconds, activeBackend.shortTag, activeScale)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exit_game_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.ExitToApp, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Keluar")
                            }
                        }

                        Text("Ganti Renderer Cepat", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(GraphicsBackend.AUTO, GraphicsBackend.VULKAN, GraphicsBackend.OPENGL_ES).forEach { b ->
                                FilterChip(
                                    selected = settings.graphicsBackend == b,
                                    onClick = { onUpdateSettings { it.copy(graphicsBackend = b) } },
                                    label = { Text(b.label) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { forceShowTouch = !forceShowTouch },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (showTouchOverlay) "Sembunyikan Touch" else "Tampilkan Touch")
                            }
                        }

                        Text("Save & Load State (Instan)", style = MaterialTheme.typography.titleMedium)
                        for (slot in 1..3) {
                            val existing = saveStates.firstOrNull { it.slotIndex == slot }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Slot $slot", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = if (existing != null) {
                                                "${formatTimestamp(existing.timestampMillis)} • ${existing.backendUsed} ${existing.resolutionScale}x"
                                            } else {
                                                "Slot Kosong"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                onSaveState(slot, activeBackend.shortTag, activeScale)
                                                toastFeedback = "Tersimpan di Slot $slot"
                                            }
                                        ) {
                                            Text("Save")
                                        }
                                        if (existing != null) {
                                            Button(
                                                onClick = {
                                                    onLoadState(slot) { loaded ->
                                                        toastFeedback = if (loaded != null) {
                                                            "Slot $slot dimuat!"
                                                        } else {
                                                            "Slot $slot kosong"
                                                        }
                                                    }
                                                    isPaused = false
                                                }
                                            ) {
                                                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Load")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
