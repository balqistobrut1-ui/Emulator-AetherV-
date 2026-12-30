package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.view.SurfaceHolder
import android.view.SurfaceView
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
import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.material3.Switch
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
import com.example.hardware.ConnectedGamepadInfo
import com.example.hardware.ControllerState
import com.example.hardware.HardwareProfiler
import com.example.hardware.Ps2Button
import com.example.hardware.Ps2DiscInfo
import com.example.hardware.Ps2DiscReader
import com.example.hardware.Ps2NativeBridge
import com.example.data.PnachCheatFileManager
import com.example.model.AspectRatioMode
import com.example.model.BiosEntity
import com.example.model.CycleSkipMode
import com.example.model.DeviceHardwareProfile
import com.example.model.DownloadedGameSaveEntity
import com.example.model.EmulatorSettings
import com.example.model.GameEntity
import com.example.model.MemoryCardEntity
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private enum class PauseTab(val title: String) {
    CONTROLS("Tombol & Touch"),
    GRAPHICS("Grafis & Anti-Lag"),
    STATES("Save State"),
    DOWNLOADS("Save Tamat"),
    CHEATS("Cheat / CodeBreaker")
}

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
    downloadedGameSaves: List<DownloadedGameSaveEntity>,
    memoryCards: List<MemoryCardEntity>,
    onImportSavePackageToCard: (MemoryCardEntity, Uri) -> Unit,
    onImportDownloadedGameSave: (Uri) -> Unit,
    onDeleteDownloadedGameSave: (Long) -> Unit,
    onTouchButtonChanged: (Ps2Button, Boolean) -> Unit,
    onTouchStickChanged: (Boolean, Float, Float) -> Unit,
    onSaveState: (slot: Int, backendLabel: String, scale: Float) -> Unit,
    onLoadState: (slot: Int, onResult: (SaveStateEntity?) -> Unit) -> Unit,
    onUpdateSettings: ((EmulatorSettings) -> EmulatorSettings) -> Unit,
    onResetTouchLayout: () -> Unit,
    onExitSession: (elapsedSeconds: Long, backendLabel: String, scale: Float) -> Unit
) {
    val context = LocalContext.current
    var isPaused by remember { mutableStateOf(false) }
    var isEditingTouchInGame by remember { mutableStateOf(false) }
    var selectedPauseTab by remember { mutableStateOf(PauseTab.CONTROLS) }
    var isFastForward by remember { mutableStateOf(false) }
    var forceShowTouch by remember { mutableStateOf(false) }
    var toastFeedback by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()
    var storedCheat by remember(game.id) { mutableStateOf<PnachCheatFileManager.StoredCheatFile?>(null) }
    var cheatError by remember(game.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(game.id, game.serial) {
        storedCheat = runCatching { PnachCheatFileManager.load(context, game.serial) }.getOrNull()
    }
    val cheatFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                runCatching { PnachCheatFileManager.importFile(context, game.serial, uri) }
                    .onSuccess {
                        storedCheat = it
                        cheatError = null
                        toastFeedback = "File cheat " + it.fileName + " berhasil divalidasi."
                    }
                    .onFailure { cheatError = it.message ?: "File cheat gagal dibaca." }
            }
        }
    }
    val saveFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportDownloadedGameSave(uri)
    }

    var discInfo by remember(game.id) { mutableStateOf<Ps2DiscInfo?>(null) }
    var nativeBooted by remember(game.id) { mutableStateOf(false) }
    var nativeSurfaceReady by remember(game.id) { mutableStateOf(false) }
    var nativeBootAttempted by remember(game.id) { mutableStateOf(false) }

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
        if (isEditingTouchInGame) {
            isEditingTouchInGame = false
            isPaused = true
        } else {
            isPaused = !isPaused
        }
    }

    // Inspect real ISO9660 / SYSTEM.CNF / ELF header and boot Native Core if bundled
    LaunchedEffect(game.id, activeBios?.id, nativeSurfaceReady) {
        val inspectedDisc = Ps2DiscReader.inspectIso(context, game.uriString)
        discInfo = inspectedDisc
        val cheatForBoot = runCatching {
            PnachCheatFileManager.loadForCrc(context, game.serial, inspectedDisc.elfCrc)
        }.getOrNull()
        storedCheat = runCatching {
            PnachCheatFileManager.load(context, game.serial)
        }.getOrNull() ?: cheatForBoot
        if (Ps2NativeBridge.isNativeCoreLoaded && !game.isBuiltInTest && nativeSurfaceReady && !nativeBootAttempted) {
            nativeBootAttempted = true
            val eeRate = game.customEeCycleRate ?: settings.eeCycleRate
            val skipMode = game.customCycleSkip?.let { runCatching { CycleSkipMode.valueOf(it) }.getOrNull() } ?: settings.cycleSkip
            val mtvu = game.customMtvu ?: settings.mtvuEnabled
            val coreInitialized = Ps2NativeBridge.nativeInit(
                context = context,
                backendCode = activeBackend.ordinal,
                resolutionScale = activeScale,
                eeCycleRate = eeRate,
                cycleSkipMode = skipMode.ordinal,
                mtvuEnabled = mtvu,
                asyncShader = settings.asyncShaderCompilation
            )
            if (coreInitialized) {
                Ps2NativeBridge.nativeSetAspectRatio(settings.aspectRatio.ordinal)
                Ps2NativeBridge.nativeSetWidescreenPatches(settings.widescreenPatch)
                val cardsConfigured = (1..2).all { slot ->
                    val card = memoryCards.firstOrNull {
                        it.slotNumber == slot && it.isMounted && !it.imagePath.isNullOrBlank()
                    }
                    if (card != null) {
                        Ps2NativeBridge.nativeSetMemoryCardImage(slot, card.imagePath!!)
                    } else {
                        Ps2NativeBridge.nativeDisableMemoryCard(slot)
                    }
                }
                val biosLoaded = activeBios?.let { bios ->
                    Ps2NativeBridge.nativeInstallBios(context, bios.uriString, bios.fileName)
                } ?: false
                val cheatsConfigured = cheatForBoot?.let {
                    Ps2NativeBridge.nativeLoadCheatFile(it.absolutePath)
                } ?: true
                nativeBooted = cardsConfigured && biosLoaded && cheatsConfigured &&
                    Ps2NativeBridge.nativeBootDiscUri(game.uriString)
            } else {
                nativeBooted = false
            }
        }
    }

    LaunchedEffect(isPaused, isEditingTouchInGame, nativeBooted, nativeSurfaceReady) {
        if (nativeBooted && Ps2NativeBridge.isNativeCoreLoaded) {
            if (isPaused || isEditingTouchInGame || !nativeSurfaceReady) {
                Ps2NativeBridge.nativePause()
            } else {
                Ps2NativeBridge.nativeResume()
            }
        }
    }

    DisposableEffect(game.id) {
        onDispose {
            if (Ps2NativeBridge.isNativeCoreLoaded) {
                Ps2NativeBridge.nativeStop()
            }
        }
    }

    LaunchedEffect(isPaused, isEditingTouchInGame, isFastForward, settings.fastForwardSpeed, nativeBooted) {
        var lastFrameNs = 0L
        var framesInWindow = 0
        var windowStartNs = System.nanoTime()
        val sessionStartMs = System.currentTimeMillis()

        while (isActive) {
            withFrameNanos { nowNs ->
                if (lastFrameNs != 0L && !isPaused && !isEditingTouchInGame) {
                    val dtSec = ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
                    val speedMul = if (isFastForward) settings.fastForwardSpeed.toFloat() else 1f
                    simPhase += dtSec * 1.4f * speedMul

                    if (nativeBooted && Ps2NativeBridge.isNativeCoreLoaded) {
                        var mask = 0
                        controllerState.pressedButtons.forEach { btn -> mask = mask or (1 shl btn.ordinal) }
                        Ps2NativeBridge.nativeSendInput(
                            mask,
                            controllerState.leftStickX,
                            controllerState.leftStickY,
                            controllerState.rightStickX,
                            controllerState.rightStickY
                        )
                        val coreFps = Ps2NativeBridge.nativeStepFrame(speedMul.toInt().coerceAtLeast(1))
                        if (coreFps > 0f) fps = coreFps
                    }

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
            AndroidView(
                    factory = { ctx ->
                        SurfaceView(ctx).apply {
                            holder.addCallback(object : SurfaceHolder.Callback {
                                override fun surfaceCreated(holder: SurfaceHolder) {
                                    Ps2NativeBridge.nativeSetSurface(holder.surface, holder.surfaceFrame.width(), holder.surfaceFrame.height())
                                }
                                override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                                    Ps2NativeBridge.nativeSetSurface(holder.surface, width, height)
                                    nativeSurfaceReady = width > 0 && height > 0
                                }
                                override fun surfaceDestroyed(holder: SurfaceHolder) {
                                    Ps2NativeBridge.nativeSetSurface(null)
                                    nativeSurfaceReady = false
                                }
                            })
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            if (!nativeBooted || !Ps2NativeBridge.isNativeCoreLoaded) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w / 2f + shipOffsetX * w * 0.35f
                    val cy = h / 2f + shipOffsetY * h * 0.35f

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

                    val radius = size.minDimension * 0.18f * (1f + if (Ps2Button.R1 in controllerState.pressedButtons) 0.18f else 0f)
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

                // Real ISO/ELF & Core Status Diagnostic Card when launching an external ISO without native .so core
                if (!game.isBuiltInTest && !isPaused && !isEditingTouchInGame) {
                    val info = discInfo
                    Surface(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.56f),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0B0F19).copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, Color(0xFF3B82F6).copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = game.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = if (info == null) {
                                    "Membaca struktur ISO9660 & ELF..."
                                } else if (info.errorMessage != null) {
                                    "Info Disc: ${info.errorMessage}"
                                } else {
                                    "Volume: ${info.volumeId} • BOOT2: ${info.bootExecutable} • ELF Entry: ${info.elfEntryAddress} (${info.videoMode})"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF93C5FD)
                            )
                            Text(
                                text = "BIOS: " + (activeBios?.let { "${it.fileName} (${it.region})" } ?: "Belum dipilih (wajib untuk boot)"),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFE2E8F0)
                            )
                            Text(
                                text = if (!Ps2NativeBridge.isNativeCoreLoaded) {
                                    "Core belum tersedia. Bangun PCSX2 ARM64 melalui workflow Build PCSX2 Android Core, lalu pasang libSDL2.so dan libemucore.so ke jniLibs/arm64-v8a."
                                } else {
                                    "Core PCSX2 terpasang, tetapi VM belum berhasil boot. Periksa BIOS, format disc, dan log native."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFFBBF24)
                            )
                        }
                    }
                }
            }

            Text(
                text = "${game.title} • ${activeBackend.label} • ${activeScale}x",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 52.dp)
            )
        }

        // Top Live Performance HUD & Quick Action Bar
        if (!isEditingTouchInGame) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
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
                            onClick = {
                                onSaveState(1, activeBackend.shortTag, activeScale)
                                toastFeedback = "Quick Save ke Slot 1 berhasil!"
                            },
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
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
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
            }
        }

        toastFeedback?.let { msg ->
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp),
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

        if (isPaused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.80f))
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .fillMaxHeight(0.90f),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(game.title, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "${activeBackend.label} • ${activeScale}x • ${HardwareProfiler.mapThermalLabel(thermalStatus)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { isPaused = false },
                                    modifier = Modifier.testTag("resume_game_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Lanjutkan")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onExitSession(elapsedSeconds, activeBackend.shortTag, activeScale)
                                    },
                                    modifier = Modifier.testTag("exit_game_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Keluar Game")
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PauseTab.entries.forEach { tab ->
                                FilterChip(
                                    selected = selectedPauseTab == tab,
                                    onClick = { selectedPauseTab = tab },
                                    label = { Text(tab.title) }
                                )
                            }
                        }

                        when (selectedPauseTab) {
                            PauseTab.CONTROLS -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            isPaused = false
                                            isEditingTouchInGame = true
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Geser Posisi Tombol")
                                    }
                                    OutlinedButton(
                                        onClick = onResetTouchLayout,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Reset")
                                    }
                                }

                                Text(
                                    text = "Transparansi Tombol: ${(settings.touchOpacity * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Slider(
                                    value = settings.touchOpacity,
                                    onValueChange = { v -> onUpdateSettings { it.copy(touchOpacity = v) } },
                                    valueRange = 0.25f..1.0f
                                )

                                Text(
                                    text = "Ukuran Tombol: ${(settings.touchScale * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Slider(
                                    value = settings.touchScale,
                                    onValueChange = { v -> onUpdateSettings { it.copy(touchScale = v) } },
                                    valueRange = 0.75f..1.35f
                                )

                                SettingToggleRow(
                                    title = "Getar Sentuh (Haptic Feedback)",
                                    subtitle = "Aktifkan getaran halus saat tombol ditekan",
                                    checked = settings.touchHapticEnabled
                                ) { onUpdateSettings { s -> s.copy(touchHapticEnabled = it) } }

                                SettingToggleRow(
                                    title = "Tampilkan Tombol Layar",
                                    subtitle = "Paksa tampilkan kontrol sentuh meski ada gamepad fisik",
                                    checked = forceShowTouch
                                ) { forceShowTouch = it }
                            }

                            PauseTab.GRAPHICS -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Renderer GPU", style = MaterialTheme.typography.titleMedium)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GraphicsBackend.entries.forEach { b ->
                                        FilterChip(
                                            selected = settings.graphicsBackend == b,
                                            onClick = { onUpdateSettings { it.copy(graphicsBackend = b) } },
                                            label = { Text(b.label) }
                                        )
                                    }
                                }

                                Text("Skala Resolusi", style = MaterialTheme.typography.titleMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0.75f, 1.0f, 1.5f, 2.0f, 3.0f).forEach { scale ->
                                        FilterChip(
                                            selected = settings.resolutionScale == scale,
                                            onClick = { onUpdateSettings { it.copy(resolutionScale = scale) } },
                                            label = { Text("${scale}x") }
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

                                Text("EE Cycle Rate & Cycle Skip", style = MaterialTheme.typography.titleMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(50, 75, 100, 130).forEach { rate ->
                                        FilterChip(
                                            selected = settings.eeCycleRate == rate,
                                            onClick = { onUpdateSettings { it.copy(eeCycleRate = rate) } },
                                            label = { Text("EE $rate%") }
                                        )
                                    }
                                    CycleSkipMode.entries.forEach { skip ->
                                        FilterChip(
                                            selected = settings.cycleSkip == skip,
                                            onClick = { onUpdateSettings { it.copy(cycleSkip = skip) } },
                                            label = { Text(skip.label) }
                                        )
                                    }
                                }

                                SettingToggleRow(
                                    title = "Fast Forward (${settings.fastForwardSpeed}x)",
                                    subtitle = "Percepat game & cutscene",
                                    checked = isFastForward
                                ) { isFastForward = it }

                                SettingToggleRow(
                                    title = "Tampilkan Live FPS HUD",
                                    subtitle = "Tampilkan FPS, renderer, dan thermal guard di layar",
                                    checked = settings.showPerformanceHud
                                ) { onUpdateSettings { s -> s.copy(showPerformanceHud = it) } }
                            }

                            PauseTab.CHEATS -> {
                                Text("Cheat / CodeBreaker", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Impor file PCSX2 .pnach untuk game ini. AetherV memvalidasi dan menyimpan daftar patch per serial game.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = { cheatFilePicker.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Impor File Cheat (.pnach)") }
                                cheatError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                                storedCheat?.let { cheat ->
                                    Text(cheat.fileName + " • " + cheat.parsed.patches.size + " patch", style = MaterialTheme.typography.titleSmall)
                                    cheat.parsed.gameTitle?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                    cheat.parsed.patches.forEachIndexed { index, patch ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    (index + 1).toString() + ". " + (patch.group?.let { "[$it] • " } ?: "") +
                                                        patch.cpu + (if (patch.format == "dpatch") " • DPATCH" else " • 0x" + patch.address.toString(16).uppercase()),
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                                Text(
                                                    patch.format + " • " + patch.value + " • mode " + patch.place +
                                                        " • baris " + patch.sourceLine,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Switch(
                                                checked = patch.enabled,
                                                onCheckedChange = { enabled ->
                                                    coroutineScope.launch {
                                                        runCatching {
                                                            PnachCheatFileManager.setPatchEnabled(
                                                                context, game.serial, discInfo?.elfCrc.orEmpty(), index, enabled
                                                            )
                                                        }.onSuccess {
                                                            storedCheat = it
                                                            cheatError = if (nativeBooted && !Ps2NativeBridge.nativeReloadPatches()) {
                                                                "Cheat tersimpan, tetapi core gagal memuat ulang patch. Perubahan akan dicoba lagi saat game dibuka ulang."
                                                            } else {
                                                                null
                                                            }
                                                        }.onFailure {
                                                            cheatError = it.message ?: "Perubahan patch gagal disimpan."
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                } ?: Text("Belum ada file cheat untuk " + game.serial + ".", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "File sudah dapat diimpor, divalidasi, dan disimpan. Eksekusi patch saat game berjalan masih menunggu integrasi core PCSX2.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            PauseTab.DOWNLOADS -> {
                                Text("Save Data Tamat", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Impor file save hasil download. AetherV akan membaca ekstensi, signature, ukuran, hash, dan serial game jika tersedia.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = { saveFilePicker.launch(arrayOf("*/*")) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Import File Save")
                                }
                                val gameSaves = downloadedGameSaves.filter {
                                    (it.gameId != null && it.gameId == game.id) ||
                                        (it.gameSerial.isNotBlank() && it.gameSerial.equals(game.serial, ignoreCase = true))
                                }
                                if (gameSaves.isEmpty()) {
                                    Text("Belum ada save tamat untuk game ini.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    gameSaves.forEach { save ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(save.displayName, style = MaterialTheme.typography.titleSmall)
                                                    Text(
                                                        "${save.originalFileName} • ${save.detectedFormat} • ${save.sizeBytes / 1024} KB",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        save.completionLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.secondary
                                                    )
                                                    Text(
                                                        save.compatibilityNote,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                IconButton(onClick = { onDeleteDownloadedGameSave(save.id) }) {
                                                    Icon(Icons.Rounded.Delete, contentDescription = "Hapus dari katalog")
                                                }
                                            }
                                            Column(
                                                modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                                            ) {
                                                val installable = save.extension.lowercase() in setOf("psu", "max", "cbs", "sps", "xps", "psv")
                                                val targetCards = memoryCards.filter { it.imagePath != null && it.isMounted }
                                                if (installable && targetCards.isNotEmpty()) {
                                                    Text("Pasang ke memory card:", style = MaterialTheme.typography.labelMedium)
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        targetCards.forEach { card ->
                                                            OutlinedButton(
                                                                onClick = {
                                                                    onImportSavePackageToCard(card, Uri.parse(save.uriString))
                                                                }
                                                            ) {
                                                                Text("Slot ${card.slotNumber}")
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    Text(
                                                        text = if (!installable) {
                                                            "File ini bukan paket save yang dapat dipasang langsung."
                                                        } else {
                                                            "Belum ada image memory card aktif. Impor image kartu dari menu Sistem."
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Text(
                                    "Save dapat dimasukkan ke image memory card virtual. Game baru dapat membacanya setelah runtime PS2 AetherV terhubung ke slot kartu.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }

                            PauseTab.STATES -> {
                                Text("Save & Load State (Instan)", style = MaterialTheme.typography.titleMedium)
                                for (slot in 1..3) {
                                    val existing = saveStates.firstOrNull { it.slotIndex == slot }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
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
    }
}
