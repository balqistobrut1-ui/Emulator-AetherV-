package com.example

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
        if (viewModel.controllerInput.handleKeyEvent(event)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (viewModel.controllerInput.handleMotionEvent(ev)) {
            return true
        }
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
    val statusBanner by viewModel.statusBannerMessage.collectAsStateWithLifecycle()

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
        when {
            activeGame != null -> {
                PlaySessionScreen(
                    game = activeGame!!,
                    settings = settings,
                    hardwareProfile = hardwareProfile,
                    controllerState = controllerState,
                    connectedGamepads = connectedGamepads,
                    saveStates = activeSaveStates,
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
    }
}
