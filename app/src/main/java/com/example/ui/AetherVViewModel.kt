package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AetherVDatabase
import com.example.data.AetherVRepository
import com.example.data.DownloadedSaveInspector
import com.example.data.DownloadedSaveArchiveImporter
import com.example.data.MemoryCardImageManager
import com.example.data.MemoryCardSaveImporter
import com.example.data.SafStorageHelper
import com.example.data.SettingsDataStore
import com.example.hardware.ControllerInputManager
import com.example.hardware.HardwareProfiler
import com.example.model.AppThemeMode
import com.example.model.BiosEntity
import com.example.model.DeviceHardwareProfile
import com.example.model.DownloadedGameSaveEntity
import com.example.model.EmulatorSettings
import com.example.model.GameEntity
import com.example.model.MemoryCardEntity
import com.example.model.SaveStateEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class MainTab {
    LIBRARY,
    SYSTEM,
    CONTROLLER,
    SETTINGS
}

class AetherVViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AetherVDatabase.getInstance(application)
    private val settingsStore = SettingsDataStore(application)
    private val repository = AetherVRepository(database, settingsStore)

    val controllerInput = ControllerInputManager(application)

    val settings: StateFlow<EmulatorSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, EmulatorSettings())

    val games: StateFlow<List<GameEntity>> = repository.allGames
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val biosList: StateFlow<List<BiosEntity>> = repository.allBios
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memoryCards: StateFlow<List<MemoryCardEntity>> = repository.allMemoryCards
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadedGameSaves: StateFlow<List<DownloadedGameSaveEntity>> = repository.downloadedGameSaves
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _hardwareProfile = MutableStateFlow(DeviceHardwareProfile())
    val hardwareProfile: StateFlow<DeviceHardwareProfile> = _hardwareProfile.asStateFlow()

    private val _selectedTab = MutableStateFlow(MainTab.LIBRARY)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _activeGame = MutableStateFlow<GameEntity?>(null)
    val activeGame: StateFlow<GameEntity?> = _activeGame.asStateFlow()

    private val _editingGameSettings = MutableStateFlow<GameEntity?>(null)
    val editingGameSettings: StateFlow<GameEntity?> = _editingGameSettings.asStateFlow()

    private val _isTouchEditorOpen = MutableStateFlow(false)
    val isTouchEditorOpen: StateFlow<Boolean> = _isTouchEditorOpen.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeGameSaveStates: StateFlow<List<SaveStateEntity>> = _activeGame
        .flatMapLatest { game ->
            if (game == null) flowOf(emptyList()) else repository.observeSaveStates(game.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureSeedData()
            refreshHardwareProfile(applyIfFirstTime = true)
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun clearStatusMessage() {
        _statusBannerMessage.value = null
    }

    fun showStatusMessage(msg: String) {
        _statusBannerMessage.value = msg
    }

    fun refreshHardwareProfile(applyIfFirstTime: Boolean = false) {
        viewModelScope.launch {
            val profile = HardwareProfiler.profileDevice(getApplication())
            _hardwareProfile.value = profile
            if (applyIfFirstTime && settings.value.lastAutoTunedAtMillis == 0L) {
                settingsStore.applyAutoTune(profile)
            }
        }
    }

    fun runAutoOptimize() {
        viewModelScope.launch {
            val profile = HardwareProfiler.profileDevice(getApplication())
            _hardwareProfile.value = profile
            settingsStore.applyAutoTune(profile)
            _statusBannerMessage.value =
                "Auto-Optimize aktif: ${profile.recommendedBackend.label}, ${profile.recommendedResolutionScale}x, EE ${profile.recommendedEeCycleRate}%"
        }
    }

    fun updateSettings(transform: (EmulatorSettings) -> EmulatorSettings) {
        viewModelScope.launch {
            settingsStore.updateSettings(transform)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        updateSettings { it.copy(themeMode = mode) }
    }

    fun setCustomBackgroundImage(uri: Uri) {
        viewModelScope.launch {
            val savedUri = SafStorageHelper.copyPickedImageToInternal(
                getApplication(),
                uri,
                "custom_wallpaper_${System.currentTimeMillis()}"
            )
            if (savedUri != null) {
                settingsStore.updateSettings {
                    it.copy(customBackgroundUri = savedUri, useBuiltInBackdrop = false)
                }
                _statusBannerMessage.value = "Wallpaper kustom berhasil dipasang!"
            } else {
                _statusBannerMessage.value = "Gagal membaca gambar yang dipilih."
            }
        }
    }

    fun clearCustomBackground(useBuiltIn: Boolean) {
        updateSettings {
            it.copy(customBackgroundUri = null, useBuiltInBackdrop = useBuiltIn)
        }
    }

    fun setGameCoverImage(game: GameEntity, uri: Uri) {
        viewModelScope.launch {
            val savedUri = SafStorageHelper.copyPickedImageToInternal(
                getApplication(),
                uri,
                "cover_${game.id}_${System.currentTimeMillis()}"
            )
            if (savedUri != null) {
                repository.updateGame(game.copy(coverUriString = savedUri))
                _statusBannerMessage.value = "Cover ${game.title} diperbarui!"
            }
        }
    }

    fun importGameFile(uri: Uri) {
        viewModelScope.launch {
            val game = SafStorageHelper.inspectSingleGameUri(getApplication(), uri)
            if (game != null) {
                repository.upsertGameIfNew(game)
                _statusBannerMessage.value = "Game ditambahkan: ${game.title} (${game.format})"
            } else {
                _statusBannerMessage.value = "Format tidak didukung. Pilih file .iso, .chd, .cso, .bin, atau .elf"
            }
        }
    }

    fun scanGameFolder(treeUri: Uri) {
        viewModelScope.launch {
            val found = SafStorageHelper.scanFolderForGames(getApplication(), treeUri)
            found.forEach { repository.upsertGameIfNew(it) }
            _statusBannerMessage.value = if (found.isEmpty()) {
                "Tidak ada file ISO/CHD/CSO/ELF di folder tersebut."
            } else {
                "Scan selesai: ${found.size} game PS2 ditemukan."
            }
        }
    }

    fun deleteGame(game: GameEntity) {
        viewModelScope.launch {
            repository.deleteGame(game.id)
        }
    }

    fun openPerGameSettings(game: GameEntity) {
        _editingGameSettings.value = game
    }

    fun closePerGameSettings() {
        _editingGameSettings.value = null
    }

    fun savePerGameSettings(updated: GameEntity) {
        viewModelScope.launch {
            repository.updateGame(updated)
            _editingGameSettings.value = updated
            if (_activeGame.value?.id == updated.id) {
                _activeGame.value = updated
            }
            _statusBannerMessage.value = "Profil performa ${updated.title} disimpan."
        }
    }

    fun launchGame(game: GameEntity) {
        _activeGame.value = game
    }

    fun exitGameSession(elapsedSeconds: Long, backendLabel: String, scale: Float) {
        val current = _activeGame.value
        _activeGame.value = null
        controllerInput.clearAllInputs()
        if (current != null) {
            viewModelScope.launch {
                repository.markGamePlayed(current.id, elapsedSeconds.coerceAtLeast(1L))
                repository.saveStateSlot(
                    gameId = current.id,
                    slotIndex = 0,
                    backendUsed = backendLabel,
                    resolutionScale = scale,
                    note = "Auto-Save saat keluar"
                )
            }
        }
    }

    fun saveState(slotIndex: Int, backendLabel: String, scale: Float) {
        val game = _activeGame.value ?: return
        viewModelScope.launch {
            repository.saveStateSlot(
                gameId = game.id,
                slotIndex = slotIndex,
                backendUsed = backendLabel,
                resolutionScale = scale,
                note = "Manual Save (${backendLabel} ${scale}x)"
            )
            _statusBannerMessage.value = "State tersimpan di Slot $slotIndex"
        }
    }

    fun loadState(slotIndex: Int, onLoaded: (SaveStateEntity?) -> Unit) {
        val game = _activeGame.value ?: return
        viewModelScope.launch {
            val state = repository.getSaveStateSlot(game.id, slotIndex)
            onLoaded(state)
        }
    }

    fun importDownloadedGameSave(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                SafStorageHelper.takePersistableReadPermission(getApplication(), uri)
            }
            val context = getApplication<Application>()
            val firstInspection = DownloadedSaveInspector.inspect(context, uri)
            if (firstInspection == null) {
                _statusBannerMessage.value = "File save tidak bisa dibaca atau kosong."
                return@launch
            }

            val candidateUris = if (firstInspection.detectedFormat.startsWith("ZIP", ignoreCase = true)) {
                runCatching { DownloadedSaveArchiveImporter.extractZip(context, uri) }
                    .getOrElse {
                        _statusBannerMessage.value = "ZIP gagal diekstrak: ${it.message ?: "arsip rusak"}"
                        return@launch
                    }
            } else {
                listOf(uri)
            }
            if (candidateUris.isEmpty()) {
                _statusBannerMessage.value = "Arsip tidak berisi file save yang didukung."
                return@launch
            }

            var imported = 0
            var duplicates = 0
            candidateUris.forEach { candidateUri ->
                val inspected = DownloadedSaveInspector.inspect(context, candidateUri) ?: return@forEach
                if (repository.findDownloadedGameSaveByHash(inspected.sha256) != null) {
                    duplicates++
                    return@forEach
                }
                val matchedGame = games.value.firstOrNull {
                    inspected.gameSerial.isNotBlank() && it.serial.equals(inspected.gameSerial, ignoreCase = true)
                } ?: _activeGame.value?.takeIf { inspected.gameSerial.isBlank() }
                val save = inspected.copy(
                    gameId = matchedGame?.id,
                    gameSerial = inspected.gameSerial.ifBlank { matchedGame?.serial.orEmpty() },
                    compatibilityNote = if (matchedGame != null && inspected.gameSerial.isBlank()) {
                        "Serial tidak ada; diasosiasikan ke game yang sedang dibuka: ${matchedGame.title}. Format belum diterapkan ke core."
                    } else if (matchedGame != null) {
                        "Serial cocok dengan ${matchedGame.title}. Format belum diterapkan ke core."
                    } else inspected.compatibilityNote
                )
                repository.addDownloadedGameSave(save)
                imported++
            }
            _statusBannerMessage.value = when {
                imported > 0 -> "Berhasil impor $imported file save" + if (duplicates > 0) " • $duplicates duplikat dilewati" else ""
                duplicates > 0 -> "Semua file save sudah ada di katalog."
                else -> "Tidak ada file save valid yang ditemukan."
            }
        }
    }

    fun deleteDownloadedGameSave(id: Long) {
        viewModelScope.launch { repository.deleteDownloadedGameSave(id) }
    }

    fun importBiosFile(uri: Uri) {
        viewModelScope.launch {
            val bios = SafStorageHelper.inspectBiosUri(getApplication(), uri)
            if (bios != null) {
                repository.addBiosAndActivate(bios)
                _statusBannerMessage.value = "BIOS aktif: ${bios.fileName} (${bios.region})"
            } else {
                _statusBannerMessage.value = "Gagal membaca file BIOS."
            }
        }
    }

    fun activateBios(bios: BiosEntity) {
        viewModelScope.launch {
            repository.activateBios(bios.id)
        }
    }

    fun deleteBios(bios: BiosEntity) {
        viewModelScope.launch {
            repository.deleteBios(bios.id)
        }
    }

    fun importMemoryCardImage(card: MemoryCardEntity, uri: Uri) {
        viewModelScope.launch {
            runCatching { SafStorageHelper.takePersistableReadPermission(getApplication(), uri) }
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    MemoryCardImageManager.importImage(getApplication(), uri, card)
                }
            }
            result.onSuccess { imported ->
                repository.updateMemoryCardImage(imported.card)
                _statusBannerMessage.value =
                    "Image kartu ${imported.format} tersimpan (${imported.sizeBytes / (1024 * 1024)} MB). Runtime PS2 belum terhubung, jadi game belum membaca kartu ini."
            }.onFailure { error ->
                _statusBannerMessage.value = "Impor memory card gagal: ${error.message ?: "format tidak valid"}"
            }
        }
    }

    fun importSavePackageIntoMemoryCard(card: MemoryCardEntity, uri: Uri) {
        viewModelScope.launch {
            val result = runCatching {
                MemoryCardSaveImporter.importSave(getApplication(), card, uri)
            }
            result.onSuccess { imported ->
                _statusBannerMessage.value =
                    "Save ${imported.format} berhasil dimasukkan ke folder ${imported.saveDirectory} (${imported.fileCount} file). Backup: ${imported.backupName}"
            }.onFailure { error ->
                _statusBannerMessage.value = "Impor paket save gagal: ${error.message ?: "format tidak valid"}"
            }
        }
    }

    fun formatMemoryCard(card: MemoryCardEntity) {
        viewModelScope.launch {
            val result = runCatching {
                MemoryCardSaveImporter.formatCard(getApplication(), card)
            }
            result.onSuccess { formatted ->
                repository.updateMemoryCardImage(formatted)
                _statusBannerMessage.value =
                    "Memory Card Slot ${card.slotNumber} berhasil diformat menjadi image PS2 8 MB."
            }.onFailure { error ->
                _statusBannerMessage.value =
                    "Format memory card gagal: ${error.message ?: "kesalahan tidak diketahui"}"
            }
        }
    }

    fun toggleMemoryCardMount(card: MemoryCardEntity) {
        viewModelScope.launch {
            repository.toggleMemoryCardMount(card)
        }
    }

    fun openTouchEditor() {
        _isTouchEditorOpen.value = true
    }

    fun closeTouchEditor() {
        _isTouchEditorOpen.value = false
    }

    fun resetTouchOffsets() {
        updateSettings {
            it.copy(
                dpadOffsetX = 0f,
                dpadOffsetY = 0f,
                faceOffsetX = 0f,
                faceOffsetY = 0f,
                leftStickOffsetX = 0f,
                leftStickOffsetY = 0f,
                rightStickOffsetX = 0f,
                rightStickOffsetY = 0f,
                touchOpacity = 0.72f,
                touchScale = 1.0f,
                touchButtonScale = emptyMap(),
                touchButtonOpacity = emptyMap(),
                touchButtonOffsetX = emptyMap(),
                touchButtonOffsetY = emptyMap()
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        controllerInput.release()
    }
}
