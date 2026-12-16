package com.example.ui.screens

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.hardware.ConnectedGamepadInfo
import com.example.hardware.ControllerState
import com.example.hardware.HardwareProfiler
import com.example.hardware.Ps2Button
import com.example.hardware.Ps2DiscInfo
import com.example.hardware.Ps2DiscReader
import com.example.hardware.Ps2NativeBridge
import com.example.model.AspectRatioMode
import com.example.model.BiosEntity
import com.example.model.CycleSkipMode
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
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

@Composable
private fun EngineStatusCard(
    title: String,
    discInfo: Ps2DiscInfo?,
    biosName: String?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("engine_status_card"),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xEE0B0F19),
        border = BorderStroke(1.dp, Color(0xFF3B82F6).copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(
                text = Ps2NativeBridge.loadedCoreName,
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF93C5FD)
            )
            Text(
                text = if (discInfo == null) {
                    "Membaca struktur ISO9660 & ELF..."
                } else if (discInfo.errorMessage != null) {
                    "Disc: ${discInfo.errorMessage}"
                } else {
                    "Disc: ${discInfo.volumeId} \u2022 BOOT2: ${discInfo.bootExecutable} \u2022 ${discInfo.videoMode}"
                },
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFE2E8F0)
            )
            Text(
                text = "BIOS: " + (biosName ?: "BELUM DIPILIH (wajib untuk core PCSX2, pilih di tab BIOS & MC)"),
                style = MaterialTheme.typography.labelMedium,
                color = if (biosName == null) Color(0xFFFBBF24) else Color(0xFFE2E8F0)
            )
            Ps2NativeBridge.stages.forEach { stage ->
                Text(
                    text = (if (stage.ok) "\u2713 " else "\u2717 ") + stage.name + ": " + stage.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (stage.ok) Color(0xFF86EFAC) else Color(0xFFFCA5A5)
                )
            }
            Ps2NativeBridge.lastError?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFFBBF24))
            }
        }
    }
}

private enum class PausePage { MAIN, SAVE, LOAD, SETTINGS }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaySessionScreen(
    game: GameEntity,
    activeBios: BiosEntity?,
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
    onResetTouchLayout: () -> Unit,
    onExitSession: (elapsedSeconds: Long, backendLabel: String, scale: Float) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isPaused by remember { mutableStateOf(false) }
    var isEditingTouchInGame by remember { mutableStateOf(false) }
    var pausePage by remember { mutableStateOf(PausePage.MAIN) }
    var showTitleLabel by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    var isFastForward by remember { mutableStateOf(false) }
    var forceShowTouch by remember { mutableStateOf(false) }
    var toastFeedback by remember { mutableStateOf<String?>(null) }
    // The frame loop below lives in a LaunchedEffect that is not restarted when input changes, so it
    // must read the newest state through this holder, not the value captured when it started.
    val latestControllerState by rememberUpdatedState(controllerState)

    var discInfo by remember(game.id) { mutableStateOf<Ps2DiscInfo?>(null) }
    var nativeBooted by remember(game.id) { mutableStateOf(false) }

    var fps by remember { mutableFloatStateOf(0f) }
    var frameMs by remember { mutableFloatStateOf(16.6f) }
    var speedPct by remember { mutableFloatStateOf(0f) }
    var thermalStatus by remember { mutableIntStateOf(hardwareProfile.thermalStatusCode) }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }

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
        if (isEditingTouchInGame) {
            isEditingTouchInGame = false
            isPaused = true
        } else {
            isPaused = !isPaused
        }
    }

    // Inspect the real ISO (ISO9660 / SYSTEM.CNF / ELF header), then bring up the ARMSX2 core:
    // library -> JNI -> resources -> initialize -> BIOS -> settings. The VM thread itself starts
    // when the SurfaceView reports a valid surface (see Ps2NativeBridge.onSurfaceChanged).
    // Keyed on the BIOS being present, not its identity, so the BIOS list finishing its async
    // load starts the session but a later BIOS switch never re-boots a running game.
    LaunchedEffect(game.id, activeBios != null) {
        discInfo = Ps2DiscReader.inspectIso(context, game.uriString)
        if (Ps2NativeBridge.isNativeCoreLoaded && !game.isBuiltInTest && !nativeBooted) {
            val eeRate = game.customEeCycleRate ?: settings.eeCycleRate
            val prepared = withContext(Dispatchers.IO) {
                Ps2NativeBridge.prepare(
                    context = context,
                    bios = activeBios,
                    backend = activeBackend,
                    resolutionScale = activeScale,
                    aspect = settings.aspectRatio,
                    eeCycleRatePercent = eeRate,
                    gameId = game.id,
                    widescreenPatch = game.customWidescreen ?: settings.widescreenPatch
                )
            }
            if (prepared) {
                nativeBooted = true
                Ps2NativeBridge.requestBoot(game.uriString)
            }
        }
    }

    DisposableEffect(game.id) {
        onDispose {
            if (Ps2NativeBridge.isNativeCoreLoaded) {
                Ps2NativeBridge.shutdown()
            }
        }
    }

    // Keep the real VM in sync with AetherV's pause menu and touch-layout editor.
    LaunchedEffect(isPaused, isEditingTouchInGame, nativeBooted) {
        if (nativeBooted && Ps2NativeBridge.isNativeCoreLoaded) {
            Ps2NativeBridge.setPaused(isPaused || isEditingTouchInGame)
        }
    }

    DisposableEffect(lifecycleOwner, isPaused, isEditingTouchInGame, nativeBooted) {
        val observer = LifecycleEventObserver { _, event ->
            if (nativeBooted && Ps2NativeBridge.isNativeCoreLoaded) {
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> Ps2NativeBridge.setPaused(true)
                    Lifecycle.Event.ON_RESUME -> Ps2NativeBridge.setPaused(isPaused || isEditingTouchInGame)
                    else -> Unit
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Real fast-forward: the core's Turbo limiter with the chosen speed scalar.
    LaunchedEffect(isFastForward, settings.fastForwardSpeed, nativeBooted, elapsedSeconds >= 3L) {
        if (nativeBooted && Ps2NativeBridge.isNativeCoreLoaded) {
            Ps2NativeBridge.setFastForward(isFastForward, settings.fastForwardSpeed)
        }
    }

    // In-game graphics changes go straight to the running core (no restart needed).
    LaunchedEffect(
        activeBackend, activeScale, settings.aspectRatio, settings.eeCycleRate, game.customEeCycleRate, nativeBooted,
        elapsedSeconds >= 3L
    ) {
        if (nativeBooted && Ps2NativeBridge.isNativeCoreLoaded) {
            withContext(Dispatchers.IO) {
                Ps2NativeBridge.applyLive(
                    backend = activeBackend,
                    scale = activeScale,
                    aspect = settings.aspectRatio,
                    eeRatePercent = game.customEeCycleRate ?: settings.eeCycleRate
                )
            }
        }
    }

    // The quick-save message used to stay on screen forever.
    LaunchedEffect(toastFeedback) {
        if (toastFeedback != null) {
            delay(1800)
            toastFeedback = null
        }
    }

    // The game title/renderer caption is only useful for a moment after launch.
    LaunchedEffect(game.id) {
        delay(3000)
        showTitleLabel = false
    }

    fun doSaveState(slot: Int) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { Ps2NativeBridge.saveState(slot) }
            if (ok) onSaveState(slot, activeBackend.shortTag, activeScale)
            toastFeedback = if (ok) "State disimpan di slot $slot" else "Gagal menyimpan state (game belum berjalan)"
        }
    }

    fun doLoadState(slot: Int) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { Ps2NativeBridge.loadState(slot) }
            toastFeedback = if (ok) "State slot $slot dimuat" else "Slot $slot kosong atau gagal dimuat"
            if (ok) isPaused = false
        }
    }

    LaunchedEffect(isPaused, isEditingTouchInGame, isFastForward, settings.fastForwardSpeed, nativeBooted) {
        var lastFrameNs = 0L
        var windowStartNs = System.nanoTime()
        val sessionStartMs = System.currentTimeMillis()

        while (isActive) {
            withFrameNanos { nowNs ->
                if (lastFrameNs != 0L && !isPaused && !isEditingTouchInGame) {
                    if (nativeBooted && Ps2NativeBridge.isNativeCoreLoaded) {
                        val input = latestControllerState
                        var mask = 0
                        input.pressedButtons.forEach { btn -> mask = mask or (1 shl btn.ordinal) }
                        Ps2NativeBridge.sendInput(
                            mask,
                            input.leftStickX,
                            input.leftStickY,
                            input.rightStickX,
                            input.rightStickY
                        )
                    }
                }
                lastFrameNs = nowNs
                val windowElapsedNs = nowNs - windowStartNs
                if (windowElapsedNs >= 500_000_000L) {
                    if (nativeBooted && Ps2NativeBridge.isNativeCoreLoaded) {
                        // Real numbers straight from the ARMSX2 core (GS FPS and average frame time).
                        Ps2NativeBridge.pollRuntime()
                        fps = Ps2NativeBridge.fps()
                        frameMs = Ps2NativeBridge.frameTimeMs()
                        speedPct = Ps2NativeBridge.speedPercent()
                    } else {
                        fps = 0f
                        frameMs = 0f
                        speedPct = 0f
                    }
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
        val viewportModifier = when (settings.aspectRatio) {
            AspectRatioMode.RATIO_4_3 -> Modifier
                .align(Alignment.Center)
                .fillMaxHeight()
                .aspectRatio(4f / 3f, matchHeightConstraintsFirst = true)
            AspectRatioMode.RATIO_16_9 -> Modifier
                .align(Alignment.Center)
                .fillMaxHeight()
                .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
            AspectRatioMode.STRETCH -> Modifier.fillMaxSize()
        }

        Box(
            modifier = viewportModifier
                .background(Color(0xFF04060B))
        ) {
            if (nativeBooted && Ps2NativeBridge.isNativeCoreLoaded) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceView(ctx).apply {
                            holder.addCallback(object : SurfaceHolder.Callback {
                                override fun surfaceCreated(holder: SurfaceHolder) {
                                    Ps2NativeBridge.onSurfaceCreated()
                                }
                                override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                                    Ps2NativeBridge.onSurfaceChanged(holder.surface, width, height)
                                }
                                override fun surfaceDestroyed(holder: SurfaceHolder) {
                                    Ps2NativeBridge.onSurfaceDestroyed()
                                }
                            })
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (game.isBuiltInTest) {
                // The old simulated "test game" had no PS2 behind it; it is gone with the fake engine.
                Text(
                    text = "Game uji internal tidak tersedia: AetherV kini hanya menjalankan core ARMSX2 asli.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFFBBF24),
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
            }

            if (showTitleLabel) {
                Text(
                    text = "${game.title} • ${activeBackend.label} • ${activeScale}x",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 52.dp)
                )
            }
        }

        // Top Live Performance HUD (center) & Quick Action Bar (end)
        if (!isEditingTouchInGame) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                if (settings.showPerformanceHud) {
                    val thermalColor = when {
                        thermalStatus >= 3 -> StatusThermalRed
                        thermalStatus >= 2 -> StatusWarmAmber
                        else -> StatusOptimalGreen
                    }
                    val hudBackendLabel = when (activeBackend) {
                        GraphicsBackend.VULKAN -> "Vulkan"
                        GraphicsBackend.SOFTWARE -> "Software"
                        else -> "OpenGL"
                    }
                    val hudSpeed = if (isFastForward) settings.fastForwardSpeed else 1
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .testTag("play_hud_top_center"),
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = String.format("%.1f FPS", fps),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = thermalColor
                                )
                                Box(Modifier.size(width = 1.dp, height = 12.dp).background(Color.White.copy(alpha = 0.25f)))
                                Text(
                                    text = String.format("%.1f ms", frameMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                                Box(Modifier.size(width = 1.dp, height = 12.dp).background(Color.White.copy(alpha = 0.25f)))
                                Text(
                                    text = "$hudBackendLabel ${activeScale}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF93C5FD)
                                )
                                Box(Modifier.size(width = 1.dp, height = 12.dp).background(Color.White.copy(alpha = 0.25f)))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Speed,
                                        contentDescription = "Kecepatan emulasi",
                                        tint = if (isFastForward) Color(0xFF60A5FA) else Color.White.copy(alpha = 0.8f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        // "3x" is the selected multiplier; the percentage is the speed the core really reaches.
                                        text = if (speedPct > 0f) "${hudSpeed}x • ${speedPct.roundToInt()}%" else "${hudSpeed}x",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isFastForward) Color(0xFF60A5FA) else Color.White
                                    )
                                }
                            }
                            if (settings.thermalGuardEnabled && thermalStatus >= 3) {
                                Text(
                                    text = "THERMAL GUARD",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusThermalRed
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.TopEnd),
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
                                .size(36.dp)
                                .testTag("play_fast_forward_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastForward,
                                contentDescription = "Fast Forward",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                    ) {
                        IconButton(
                            onClick = { doSaveState(1) },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("play_quick_save_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdd,
                                contentDescription = "Quick Save State",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        if (!game.isBuiltInTest && !isPaused && !isEditingTouchInGame) {
            if (Ps2NativeBridge.lastError != null || (nativeBooted && elapsedSeconds >= 8L && fps <= 0f)) {
                // Only shown when something actually went wrong, with the failed stage listed.
                EngineStatusCard(
                    title = game.title,
                    discInfo = discInfo,
                    biosName = activeBios?.fileName,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth(0.62f)
                )
            } else if (!nativeBooted) {
                Text(
                    text = "Menyiapkan emulator\u2026",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        if ((showTouchOverlay || isEditingTouchInGame) && !isPaused) {
            VirtualDualShockOverlay(
                settings = settings,
                controllerState = controllerState,
                onButtonChanged = onTouchButtonChanged,
                onStickChanged = onTouchStickChanged,
                onPauseClick = { isPaused = true },
                isEditMode = isEditingTouchInGame,
                onDragGroup = { group, dx, dy ->
                    onUpdateSettings { s ->
                        when (group) {
                            "dpad" -> s.copy(dpadOffsetX = s.dpadOffsetX + dx, dpadOffsetY = s.dpadOffsetY + dy)
                            "face" -> s.copy(faceOffsetX = s.faceOffsetX + dx, faceOffsetY = s.faceOffsetY + dy)
                            "lstick" -> s.copy(leftStickOffsetX = s.leftStickOffsetX + dx, leftStickOffsetY = s.leftStickOffsetY + dy)
                            "rstick" -> s.copy(rightStickOffsetX = s.rightStickOffsetX + dx, rightStickOffsetY = s.rightStickOffsetY + dy)
                            else -> s
                        }
                    }
                }
            )
        }

        if (isEditingTouchInGame) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF0F172A).copy(alpha = 0.94f),
                border = BorderStroke(1.dp, Color(0xFF3B82F6))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Seret D-Pad, Analog, atau Tombol Aksi",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                        OutlinedButton(onClick = onResetTouchLayout) {
                            Text("Reset", color = Color.White)
                        }
                        Button(
                            onClick = {
                                isEditingTouchInGame = false
                                isPaused = true
                            }
                        ) {
                            Text("Selesai")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ukuran ${(settings.touchScale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                            Slider(
                                value = settings.touchScale,
                                onValueChange = { v -> onUpdateSettings { it.copy(touchScale = v) } },
                                valueRange = 0.75f..1.35f
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Transparansi ${(settings.touchOpacity * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                            Slider(
                                value = settings.touchOpacity,
                                onValueChange = { v -> onUpdateSettings { it.copy(touchOpacity = v) } },
                                valueRange = 0.25f..1.0f
                            )
                        }
                    }
                }
            }
        }

        if (isPaused) {
            PauseMenu(
                gameTitle = game.title,
                page = pausePage,
                onPageChange = { pausePage = it },
                settings = settings,
                saveStates = saveStates,
                forceShowTouch = forceShowTouch,
                onForceShowTouch = { forceShowTouch = it },
                onResume = { isPaused = false; pausePage = PausePage.MAIN },
                onSaveSlot = { doSaveState(it) },
                onLoadSlot = { doLoadState(it) },
                onExit = { onExitSession(elapsedSeconds, activeBackend.shortTag, activeScale) },
                onUpdateSettings = onUpdateSettings,
                onEditTouch = { isPaused = false; isEditingTouchInGame = true; pausePage = PausePage.MAIN },
                onResetTouch = onResetTouchLayout
            )
        }

        toastFeedback?.let { msg ->
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 68.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF1E293B).copy(alpha = 0.94f)
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

    }
}

@Composable
private fun MenuRow(text: String, subtitle: String? = null, tag: String? = null, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium)
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MenuDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    )
}

@Composable
private fun SettingLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp)
    )
}

/** Compact pause menu in the spirit of PPSSPP: a short list, sub-pages for slots and settings. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PauseMenu(
    gameTitle: String,
    page: PausePage,
    onPageChange: (PausePage) -> Unit,
    settings: EmulatorSettings,
    saveStates: List<SaveStateEntity>,
    forceShowTouch: Boolean,
    onForceShowTouch: (Boolean) -> Unit,
    onResume: () -> Unit,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onExit: () -> Unit,
    onUpdateSettings: ((EmulatorSettings) -> EmulatorSettings) -> Unit,
    onEditTouch: () -> Unit,
    onResetTouch: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(enabled = false) {}
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth(0.82f),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
            // A translucent copy of the surface colour no longer maps to onSurface, which left the text dark.
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                val title = when (page) {
                    PausePage.MAIN -> gameTitle
                    PausePage.SAVE -> "Simpan State"
                    PausePage.LOAD -> "Muat State"
                    PausePage.SETTINGS -> "Pengaturan"
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp)
                )
                MenuDivider()

                when (page) {
                    PausePage.MAIN -> {
                        MenuRow("Lanjutkan", tag = "resume_game_button", onClick = onResume)
                        MenuRow("Simpan State") { onPageChange(PausePage.SAVE) }
                        MenuRow("Muat State") { onPageChange(PausePage.LOAD) }
                        MenuRow("Pengaturan") { onPageChange(PausePage.SETTINGS) }
                        MenuDivider()
                        MenuRow("Keluar Game", tag = "exit_game_button", onClick = onExit)
                    }

                    PausePage.SAVE, PausePage.LOAD -> {
                        for (slot in 1..3) {
                            val existing = saveStates.firstOrNull { it.slotIndex == slot }
                            MenuRow(
                                text = "Slot $slot",
                                subtitle = if (existing != null) formatTimestamp(existing.timestampMillis) else "Kosong"
                            ) { if (page == PausePage.SAVE) onSaveSlot(slot) else onLoadSlot(slot) }
                        }
                        MenuDivider()
                        MenuRow("Kembali") { onPageChange(PausePage.MAIN) }
                    }

                    PausePage.SETTINGS -> {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SettingLabel("Renderer")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GraphicsBackend.entries.forEach { b ->
                                    FilterChip(
                                        selected = settings.graphicsBackend == b,
                                        onClick = { onUpdateSettings { it.copy(graphicsBackend = b) } },
                                        label = { Text(b.label) }
                                    )
                                }
                            }
                            SettingLabel("Resolusi")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1.0f, 1.5f, 2.0f, 3.0f).forEach { scale ->
                                    FilterChip(
                                        selected = settings.resolutionScale == scale,
                                        onClick = { onUpdateSettings { it.copy(resolutionScale = scale) } },
                                        label = { Text("${scale}x") }
                                    )
                                }
                            }
                            SettingLabel("Rasio layar")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AspectRatioMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = settings.aspectRatio == mode,
                                        onClick = { onUpdateSettings { it.copy(aspectRatio = mode) } },
                                        label = { Text(mode.label) }
                                    )
                                }
                            }
                            SettingLabel("Kecepatan fast-forward")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2, 3, 4).forEach { speed ->
                                    FilterChip(
                                        selected = settings.fastForwardSpeed == speed,
                                        onClick = { onUpdateSettings { it.copy(fastForwardSpeed = speed) } },
                                        label = { Text("${speed}x") }
                                    )
                                }
                            }
                            SettingLabel("EE cycle rate")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(50, 75, 100, 130).forEach { rate ->
                                    FilterChip(
                                        selected = settings.eeCycleRate == rate,
                                        onClick = { onUpdateSettings { it.copy(eeCycleRate = rate) } },
                                        label = { Text("$rate%") }
                                    )
                                }
                            }

                            SettingLabel("Kontrol layar")
                            Text(
                                text = "Transparansi ${(settings.touchOpacity * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Slider(
                                value = settings.touchOpacity,
                                onValueChange = { v -> onUpdateSettings { it.copy(touchOpacity = v) } },
                                valueRange = 0.25f..1.0f
                            )
                            Text(
                                text = "Ukuran ${(settings.touchScale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Slider(
                                value = settings.touchScale,
                                onValueChange = { v -> onUpdateSettings { it.copy(touchScale = v) } },
                                valueRange = 0.75f..1.35f
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onEditTouch) { Text("Atur posisi tombol") }
                                OutlinedButton(onClick = onResetTouch) { Text("Reset") }
                            }
                            SettingToggleRow(
                                title = "Tampilkan FPS",
                                subtitle = "FPS, frame time, renderer, kecepatan",
                                checked = settings.showPerformanceHud
                            ) { onUpdateSettings { s -> s.copy(showPerformanceHud = it) } }
                            SettingToggleRow(
                                title = "Getar sentuh",
                                subtitle = "Getaran halus saat tombol ditekan",
                                checked = settings.touchHapticEnabled
                            ) { onUpdateSettings { s -> s.copy(touchHapticEnabled = it) } }
                            SettingToggleRow(
                                title = "Selalu tampilkan tombol layar",
                                subtitle = "Meski gamepad fisik terhubung",
                                checked = forceShowTouch
                            ) { onForceShowTouch(it) }
                        }
                        MenuDivider()
                        MenuRow("Kembali") { onPageChange(PausePage.MAIN) }
                    }
                }
            }
        }
    }
}
