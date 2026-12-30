package com.example.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AppThemeMode(val displayName: String, val subtitle: String) {
    BLACK("Hitam (Obsidian)", "Hitam pekat OLED & kontras tajam"),
    WHITE("Putih (Studio)", "Terang bersih & minimalis"),
    GRAY("Abu-Abu (Graphite)", "Abu-abu industrial khas studio")
}

enum class GraphicsBackend(val label: String, val shortTag: String) {
    AUTO("Otomatis (Sesuai HP)", "AUTO"),
    VULKAN("Vulkan", "VK"),
    OPENGL_ES("OpenGL ES 3.2", "GLES"),
    SOFTWARE("Software Renderer", "SW")
}

enum class AspectRatioMode(val label: String) {
    RATIO_4_3("4:3 (Original PS2)"),
    RATIO_16_9("16:9 (Widescreen)"),
    STRETCH("Layar Penuh (Stretch)")
}

enum class CycleSkipMode(val label: String) {
    OFF("Mati (Akurat)"),
    NORMAL("Ringan (Anti-Lag)"),
    AGGRESSIVE("Agresif (HP Kentang)")
}

enum class HardwareDownloadMode(val label: String) {
    ACCURATE("Akurat (Default)"),
    UNSYNCHRONIZED("Unsynchronized (Cepat)"),
    DISABLED("Matikan (Maksimal FPS)")
}

enum class PerformanceTier(val label: String) {
    ENTRY("Entry / Hemat Daya"),
    BALANCED("Menengah / Seimbang"),
    FLAGSHIP("Flagship / Maksimal")
}

data class DeviceHardwareProfile(
    val deviceModel: String = "",
    val socName: String = "",
    val gpuVendor: String = "Unknown",
    val gpuRenderer: String = "Unknown",
    val vulkanSupported: Boolean = false,
    val vulkanLevel: Int = 0,
    val vulkanVersionLabel: String = "Tidak tersedia",
    val cpuCores: Int = 4,
    val maxCpuMhz: Int = 0,
    val totalRamMb: Long = 0L,
    val availableRamMb: Long = 0L,
    val is64Bit: Boolean = true,
    val thermalStatusCode: Int = 0,
    val thermalLabel: String = "Normal",
    val batteryTempC: Float = 0f,
    val recommendedTier: PerformanceTier = PerformanceTier.BALANCED,
    val recommendedBackend: GraphicsBackend = GraphicsBackend.OPENGL_ES,
    val recommendedResolutionScale: Float = 1.0f,
    val recommendedEeCycleRate: Int = 100,
    val recommendedCycleSkip: CycleSkipMode = CycleSkipMode.OFF,
    val recommendedMtvu: Boolean = true,
    val recommendedAsyncShader: Boolean = true,
    val recommendedHwDownload: HardwareDownloadMode = HardwareDownloadMode.UNSYNCHRONIZED,
    val autoTuneReasons: List<String> = emptyList()
)

data class EmulatorSettings(
    val themeMode: AppThemeMode = AppThemeMode.BLACK,
    val customBackgroundUri: String? = null,
    val useBuiltInBackdrop: Boolean = true,
    val backgroundDimAlpha: Float = 0.55f,
    val backgroundBlurDp: Float = 4f,
    val cardGlassAlpha: Float = 0.84f,
    val graphicsBackend: GraphicsBackend = GraphicsBackend.AUTO,
    val resolutionScale: Float = 1.0f,
    val aspectRatio: AspectRatioMode = AspectRatioMode.RATIO_16_9,
    val eeCycleRate: Int = 100,
    val cycleSkip: CycleSkipMode = CycleSkipMode.OFF,
    val mtvuEnabled: Boolean = true,
    val asyncShaderCompilation: Boolean = true,
    val hwDownloadMode: HardwareDownloadMode = HardwareDownloadMode.UNSYNCHRONIZED,
    val frameLimiterEnabled: Boolean = true,
    val targetFps: Int = 60,
    val thermalGuardEnabled: Boolean = true,
    val widescreenPatch: Boolean = true,
    val fps60Patch: Boolean = false,
    val anisotropicLevel: Int = 2,
    val showPerformanceHud: Boolean = true,
    val touchOpacity: Float = 0.72f,
    val touchScale: Float = 1.0f,
    val touchHapticEnabled: Boolean = true,
    val autoHideTouchOnGamepad: Boolean = true,
    val fastForwardSpeed: Int = 2,
    val dpadOffsetX: Float = 0f,
    val dpadOffsetY: Float = 0f,
    val faceOffsetX: Float = 0f,
    val faceOffsetY: Float = 0f,
    val leftStickOffsetX: Float = 0f,
    val leftStickOffsetY: Float = 0f,
    val rightStickOffsetX: Float = 0f,
    val rightStickOffsetY: Float = 0f,
    val touchButtonScale: Map<String, Float> = emptyMap(),
    val touchButtonOpacity: Map<String, Float> = emptyMap(),
    val touchButtonOffsetX: Map<String, Float> = emptyMap(),
    val touchButtonOffsetY: Map<String, Float> = emptyMap(),
    val lastAutoTunedAtMillis: Long = 0L
)

@Entity(tableName = "games")
data class GameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val serial: String,
    val format: String,
    val uriString: String,
    val coverUriString: String? = null,
    val sizeBytes: Long,
    val region: String = "NTSC-U",
    val lastPlayedMillis: Long = 0L,
    val playTimeSeconds: Long = 0L,
    val isBuiltInTest: Boolean = false,
    val customBackendOverride: String? = null,
    val customResolutionScale: Float? = null,
    val customEeCycleRate: Int? = null,
    val customCycleSkip: String? = null,
    val customWidescreen: Boolean? = null,
    val custom60FpsPatch: Boolean? = null,
    val customMtvu: Boolean? = null
)

@Entity(tableName = "bios_files")
data class BiosEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fileName: String,
    val uriString: String,
    val sizeBytes: Long,
    val region: String,
    val fingerprint: String,
    val isActive: Boolean = false,
    val addedMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "save_states")
data class SaveStateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gameId: Long,
    val slotIndex: Int,
    val label: String,
    val backendUsed: String,
    val resolutionScale: Float,
    val timestampMillis: Long,
    val memoryFootprintMb: Int = 34,
    val note: String = ""
)

@Entity(tableName = "memory_cards")
data class MemoryCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val slotNumber: Int,
    val name: String,
    val capacityMb: Int = 8,
    val usedKb: Int = 64,
    val totalKb: Int = 8192,
    val formattedMillis: Long = System.currentTimeMillis(),
    val isMounted: Boolean = true,
    val imagePath: String? = null,
    @ColumnInfo(defaultValue = "0")
    val imageSizeBytes: Long = 0L,
    @ColumnInfo(defaultValue = "'Belum ada image kartu'")
    val imageFormat: String = "Belum ada image kartu"
)


@Entity(tableName = "downloaded_game_saves")
data class DownloadedGameSaveEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gameId: Long? = null,
    val gameSerial: String = "",
    val displayName: String,
    val originalFileName: String,
    val uriString: String,
    val extension: String,
    val detectedFormat: String,
    val sizeBytes: Long,
    val sha256: String,
    val completionLabel: String = "Progress tidak diketahui",
    val importedAtMillis: Long = System.currentTimeMillis(),
    val isCompatible: Boolean = false,
    val compatibilityNote: String = "Belum diverifikasi oleh core"
)
