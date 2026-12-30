package com.example

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androsx2.demo.NativeApp
import com.androsx2.demo.SDLControllerManager
import com.example.hardware.Ps2NativeBridge
import com.example.ui.AetherVViewModel
import com.example.ui.MainTab
import com.example.ui.components.ThemedBackdropContainer
import com.example.ui.screens.ControllerScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PerGameSettingsScreen
import com.example.ui.screens.PlaySessionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SystemScreen
import com.example.ui.screens.TouchLayoutEditorScreen
import com.example.ui.theme.AetherVTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val viewModel: AetherVViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AetherVAppRoot(viewModel = viewModel)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (Ps2NativeBridge.isNativeCoreLoaded && NativeApp.isInitialized() &&
            SDLControllerManager.isDeviceSDLJoystick(event.deviceId)
        ) {
            when (event.action) {
                KeyEvent.ACTION_DOWN -> SDLControllerManager.onNativePadDown(event.deviceId, event.keyCode)
                KeyEvent.ACTION_UP -> SDLControllerManager.onNativePadUp(event.deviceId, event.keyCode)
            }
        }
        if (viewModel.controllerInput.handleKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        val sdlHandled = Ps2NativeBridge.isNativeCoreLoaded && NativeApp.isInitialized() &&
            SDLControllerManager.isDeviceSDLJoystick(ev.deviceId) &&
            SDLControllerManager.handleJoystickMotionEvent(ev)
        if (viewModel.controllerInput.handleMotionEvent(ev)) return true
        if (sdlHandled) return true
        return super.dispatchGenericMotionEvent(ev)
    }
}

private data class NavItemSpec(
    val tab: MainTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun AetherVAppRoot(viewModel: AetherVViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val games by viewModel.games.collectAsStateWithLifecycle()
    val biosList by viewModel.biosList.collectAsStateWithLifecycle()
    val memoryCards by viewModel.memoryCards.collectAsStateWithLifecycle()
    val hardwareProfile by viewModel.hardwareProfile.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val activeGame by viewModel.activeGame.collectAsStateWithLifecycle()
    val editingGame by viewModel.editingGameSettings.collectAsStateWithLifecycle()
    val isTouchEditorOpen by viewModel.isTouchEditorOpen.collectAsStateWithLifecycle()
    val controllerState by viewModel.controllerInput.controllerState.collectAsStateWithLifecycle()
    val connectedGamepads by viewModel.controllerInput.connectedGamepads.collectAsStateWithLifecycle()
    val activeSaveStates by viewModel.activeGameSaveStates.collectAsStateWithLifecycle()
    val downloadedGameSaves by viewModel.downloadedGameSaves.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBannerMessage.collectAsStateWithLifecycle()

    var showIntro by rememberSaveable { mutableStateOf(true) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    val navItems = remember {
        listOf(
            NavItemSpec(MainTab.LIBRARY, "Library", Icons.Rounded.SportsEsports, Icons.Outlined.SportsEsports, "nav_library"),
            NavItemSpec(MainTab.SYSTEM, "BIOS & MC", Icons.Rounded.DeveloperBoard, Icons.Outlined.DeveloperBoard, "nav_system"),
            NavItemSpec(MainTab.CONTROLLER, "Kontrol", Icons.Rounded.Gamepad, Icons.Outlined.Gamepad, "nav_controller"),
            NavItemSpec(MainTab.SETTINGS, "Pengaturan", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
        )
    }

    AetherVTheme(
        themeMode = settings.themeMode,
        cardGlassAlpha = settings.cardGlassAlpha
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                activeGame != null -> {
                    PlaySessionScreen(
                        game = activeGame!!,
                        activeBios = biosList.firstOrNull { it.isActive },
                        settings = settings,
                        hardwareProfile = hardwareProfile,
                        controllerState = controllerState,
                        connectedGamepads = connectedGamepads,
                        saveStates = activeSaveStates,
                        downloadedGameSaves = downloadedGameSaves,
                        memoryCards = memoryCards,
                        onImportSavePackageToCard = { card, uri -> viewModel.importSavePackageIntoMemoryCard(card, uri) },
                        onImportDownloadedGameSave = { viewModel.importDownloadedGameSave(it) },
                        onDeleteDownloadedGameSave = { viewModel.deleteDownloadedGameSave(it) },
                        onTouchButtonChanged = { btn, pressed ->
                            viewModel.controllerInput.setTouchButton(btn, pressed, settings.touchHapticEnabled)
                        },
                        onTouchStickChanged = { isLeft, x, y ->
                            viewModel.controllerInput.setTouchStick(isLeft, x, y)
                        },
                        onSaveState = { slot, backend, scale ->
                            viewModel.saveState(slot, backend, scale)
                        },
                        onLoadState = { slot, onResult ->
                            viewModel.loadState(slot, onResult)
                        },
                        onUpdateSettings = { viewModel.updateSettings(it) },
                        onResetTouchLayout = { viewModel.resetTouchOffsets() },
                        onExitSession = { elapsed, backend, scale ->
                            viewModel.exitGameSession(elapsed, backend, scale)
                        }
                    )
                }

                isTouchEditorOpen -> {
                    TouchLayoutEditorScreen(
                        settings = settings,
                        onUpdateSettings = { viewModel.updateSettings(it) },
                        onResetLayout = { viewModel.resetTouchOffsets() },
                        onClose = { viewModel.closeTouchEditor() }
                    )
                }

                editingGame != null -> {
                    ThemedBackdropContainer(settings = settings) {
                        PerGameSettingsScreen(
                            game = editingGame!!,
                            onSave = { viewModel.savePerGameSettings(it) },
                            onPickCover = { g, uri -> viewModel.setGameCoverImage(g, uri) },
                            onClose = { viewModel.closePerGameSettings() }
                        )
                    }
                }

                else -> {
                    ThemedBackdropContainer(settings = settings) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val useRail = maxWidth >= 600.dp

                            Scaffold(
                                containerColor = Color.Transparent,
                                contentColor = MaterialTheme.colorScheme.onBackground,
                                contentWindowInsets = WindowInsets.safeDrawing,
                                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                                bottomBar = {
                                    if (!useRail) {
                                        NavigationBar(
                                            containerColor = MaterialTheme.colorScheme.surface.copy(
                                                alpha = settings.cardGlassAlpha.coerceAtLeast(0.88f)
                                            )
                                        ) {
                                            navItems.forEach { item ->
                                                val isSelected = selectedTab == item.tab
                                                NavigationBarItem(
                                                    selected = isSelected,
                                                    onClick = { viewModel.selectTab(item.tab) },
                                                    modifier = Modifier.testTag(item.testTag),
                                                    icon = {
                                                        Icon(
                                                            imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                                            contentDescription = item.label
                                                        )
                                                    },
                                                    label = { Text(item.label) }
                                                )
                                            }
                                        }
                                    }
                                }
                            ) { innerPadding ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    if (useRail) {
                                        NavigationRail(
                                            modifier = Modifier.fillMaxHeight(),
                                            containerColor = MaterialTheme.colorScheme.surface.copy(
                                                alpha = settings.cardGlassAlpha.coerceAtLeast(0.88f)
                                            )
                                        ) {
                                            navItems.forEach { item ->
                                                val isSelected = selectedTab == item.tab
                                                NavigationRailItem(
                                                    selected = isSelected,
                                                    onClick = { viewModel.selectTab(item.tab) },
                                                    modifier = Modifier.testTag(item.testTag),
                                                    icon = {
                                                        Icon(
                                                            imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                                            contentDescription = item.label
                                                        )
                                                    },
                                                    label = { Text(item.label) }
                                                )
                                            }
                                        }
                                    }

                                    when (selectedTab) {
                                        MainTab.LIBRARY -> LibraryScreen(
                                            games = games,
                                            settings = settings,
                                            hardwareProfile = hardwareProfile,
                                            connectedGamepads = connectedGamepads,
                                            onAutoOptimize = { viewModel.runAutoOptimize() },
                                            onImportGameUri = { viewModel.importGameFile(it) },
                                            onScanFolderUri = { viewModel.scanGameFolder(it) },
                                            onLaunchGame = { viewModel.launchGame(it) },
                                            onEditGameSettings = { viewModel.openPerGameSettings(it) },
                                            onDeleteGame = { viewModel.deleteGame(it) },
                                            modifier = Modifier.weight(1f)
                                        )

                                        MainTab.SYSTEM -> SystemScreen(
                                            biosList = biosList,
                                            memoryCards = memoryCards,
                                            hardwareProfile = hardwareProfile,
                                            onImportBiosUri = { viewModel.importBiosFile(it) },
                                            onActivateBios = { viewModel.activateBios(it) },
                                            onDeleteBios = { viewModel.deleteBios(it) },
                                            onFormatMemoryCard = { viewModel.formatMemoryCard(it) },
                                            onImportMemoryCardImage = { card, uri -> viewModel.importMemoryCardImage(card, uri) },
                                            onImportSavePackage = { card, uri -> viewModel.importSavePackageIntoMemoryCard(card, uri) },
                                            onToggleMemoryCardMount = { viewModel.toggleMemoryCardMount(it) },
                                            onRefreshHardware = { viewModel.refreshHardwareProfile(false) },
                                            modifier = Modifier.weight(1f)
                                        )

                                        MainTab.CONTROLLER -> ControllerScreen(
                                            settings = settings,
                                            controllerState = controllerState,
                                            connectedGamepads = connectedGamepads,
                                            onRefreshGamepads = { viewModel.controllerInput.refreshConnectedGamepads() },
                                            onOpenTouchEditor = { viewModel.openTouchEditor() },
                                            onResetTouchLayout = { viewModel.resetTouchOffsets() },
                                            onUpdateSettings = { viewModel.updateSettings(it) },
                                            modifier = Modifier.weight(1f)
                                        )

                                        MainTab.SETTINGS -> SettingsScreen(
                                            settings = settings,
                                            hardwareProfile = hardwareProfile,
                                            onAutoOptimize = { viewModel.runAutoOptimize() },
                                            onSetThemeMode = { viewModel.setThemeMode(it) },
                                            onPickCustomBackground = { viewModel.setCustomBackgroundImage(it) },
                                            onClearCustomBackground = { viewModel.clearCustomBackground(it) },
                                            onUpdateSettings = { viewModel.updateSettings(it) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showIntro,
                exit = fadeOut(animationSpec = tween(420))
            ) {
                AetherVIntroOverlay(
                    onFinished = { showIntro = false }
                )
            }
        }
    }
}

@Composable
private fun AetherVIntroOverlay(onFinished: () -> Unit) {
    val scaleAnim = remember { Animatable(0.82f) }
    val alphaAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        alphaAnim.animateTo(1f, animationSpec = tween(550, easing = FastOutSlowInEasing))
        scaleAnim.animateTo(1f, animationSpec = tween(750, easing = FastOutSlowInEasing))
        delay(1100)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF132242), Color(0xFF06080E)),
                    radius = 1200f
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .scale(scaleAnim.value)
                .alpha(alphaAnim.value)
                .padding(horizontal = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF0C0E14),
                border = BorderStroke(2.dp, Color(0xFF60A5FA).copy(alpha = 0.7f)),
                shadowElevation = 12.dp
            ) {
                Image(
                    painter = painterResource(id = R.drawable.aetherv_app_icon_1796721678911),
                    contentDescription = "Logo AetherV",
                    modifier = Modifier
                        .size(104.dp)
                        .clip(CircleShape)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "AetherV",
                    style = MaterialTheme.typography.displaySmall.copy(letterSpacing = 2.sp),
                    color = Color.White
                )
                Text(
                    text = "PS2 PERFORMANCE LAUNCHER",
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.8.sp),
                    color = Color(0xFF93C5FD)
                )
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    modifier = Modifier
                        .width(200.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = Color(0xFF60A5FA),
                    trackColor = Color(0xFF1E293B)
                )
                Text(
                    text = "Menyiapkan profiler GPU & kontroler...",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFCBD5E1)
                )
            }
        }
    }
}
