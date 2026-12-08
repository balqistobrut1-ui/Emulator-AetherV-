package com.example.hardware

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.example.model.CycleSkipMode
import com.example.model.DeviceHardwareProfile
import com.example.model.GraphicsBackend
import com.example.model.HardwareDownloadMode
import com.example.model.PerformanceTier
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object HardwareProfiler {

    suspend fun profileDevice(context: Context): DeviceHardwareProfile = withContext(Dispatchers.Default) {
        val pm = context.packageManager
        val vulkanSupported = pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)
        val vulkanLevel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && vulkanSupported) {
            pm.systemAvailableFeatures
                .firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL }
                ?.version ?: 0
        } else 0
        val vulkanVersionRaw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            pm.systemAvailableFeatures
                .firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION }
                ?.version ?: 0
        } else 0
        val vulkanVersionLabel = decodeVulkanVersion(vulkanVersionRaw, vulkanSupported)

        val (gpuVendor, gpuRenderer) = queryGlRendererInfo()
        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val maxCpuMhz = readMaxCpuFrequencyMhz()
        val is64Bit = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availableRamMb = memInfo.availMem / (1024L * 1024L)

        val thermalCode = readThermalStatus(context)
        val thermalLabel = mapThermalLabel(thermalCode)
        val batteryTempC = readBatteryTempC(context)

        val socName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL)
                .filter { it.isNotBlank() && it != Build.UNKNOWN }
                .joinToString(" ")
                .ifBlank { Build.HARDWARE }
        } else {
            Build.HARDWARE
        }

        val rendererLower = gpuRenderer.lowercase()
        val isSwiftShaderOrEmu = rendererLower.contains("swiftshader") ||
            rendererLower.contains("llvmpipe") ||
            rendererLower.contains("android emulator")

        val isAdreno = rendererLower.contains("adreno")
        val isMali = rendererLower.contains("mali")
        val isXclipse = rendererLower.contains("xclipse")

        val tier = when {
            isSwiftShaderOrEmu || totalRamMb < 4200 || !is64Bit -> PerformanceTier.ENTRY
            totalRamMb >= 7500 && cpuCores >= 8 && (maxCpuMhz == 0 || maxCpuMhz >= 2500) -> PerformanceTier.FLAGSHIP
            else -> PerformanceTier.BALANCED
        }

        val reasons = mutableListOf<String>()
        val recBackend = when {
            !vulkanSupported || isSwiftShaderOrEmu -> {
                reasons += "Driver Vulkan tidak tersedia/terbatas, memakai OpenGL ES 3.2 agar stabil tanpa crash."
                GraphicsBackend.OPENGL_ES
            }
            isAdreno && vulkanVersionRaw >= 0x00401000 -> {
                reasons += "GPU Adreno + Vulkan 1.1+ terdeteksi: backend Vulkan dipilih untuk frame pacing tercepat."
                GraphicsBackend.VULKAN
            }
            isXclipse -> {
                reasons += "GPU Xclipse (RDNA) optimal dengan Vulkan untuk mengurangi CPU overhead."
                GraphicsBackend.VULKAN
            }
            isMali && tier == PerformanceTier.ENTRY -> {
                reasons += "GPU Mali kelas hemat: OpenGL ES 3.2 dipilih untuk menghindari bug shader Vulkan lawas."
                GraphicsBackend.OPENGL_ES
            }
            vulkanVersionRaw >= 0x00401000 -> {
                reasons += "Vulkan 1.1+ didukung penuh; dipilih bersama Async Shader agar minim stutter."
                GraphicsBackend.VULKAN
            }
            else -> {
                reasons += "OpenGL ES 3.2 dipilih sebagai backend paling kompatibel untuk GPU ini."
                GraphicsBackend.OPENGL_ES
            }
        }

        val recResScale: Float
        val recEeRate: Int
        val recCycleSkip: CycleSkipMode
        val recMtvu: Boolean
        val recHwDownload: HardwareDownloadMode

        when (tier) {
            PerformanceTier.FLAGSHIP -> {
                recResScale = 2.0f
                recEeRate = 100
                recCycleSkip = CycleSkipMode.OFF
                recMtvu = true
                recHwDownload = HardwareDownloadMode.UNSYNCHRONIZED
                reasons += "RAM ${totalRamMb}MB & ${cpuCores} core siap untuk 2x Native Resolution (720p+) + MTVU aktif."
            }
            PerformanceTier.BALANCED -> {
                recResScale = 1.0f
                recEeRate = 75
                recCycleSkip = CycleSkipMode.NORMAL
                recMtvu = cpuCores >= 6
                recHwDownload = HardwareDownloadMode.UNSYNCHRONIZED
                reasons += "Resolusi 1x Native + EE Cycle 75% menjaga 60 FPS stabil tanpa cepat panas."
            }
            PerformanceTier.ENTRY -> {
                recResScale = 0.75f
                recEeRate = 60
                recCycleSkip = CycleSkipMode.AGGRESSIVE
                recMtvu = cpuCores >= 4
                recHwDownload = HardwareDownloadMode.DISABLED
                reasons += "Mode Anti-Lag Hemat Daya: 0.75x scale & Cycle Skip aktif agar game berat tidak patah-patah."
            }
        }

        DeviceHardwareProfile(
            deviceModel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            socName = socName,
            gpuVendor = gpuVendor,
            gpuRenderer = gpuRenderer,
            vulkanSupported = vulkanSupported,
            vulkanLevel = vulkanLevel,
            vulkanVersionLabel = vulkanVersionLabel,
            cpuCores = cpuCores,
            maxCpuMhz = maxCpuMhz,
            totalRamMb = totalRamMb,
            availableRamMb = availableRamMb,
            is64Bit = is64Bit,
            thermalStatusCode = thermalCode,
            thermalLabel = thermalLabel,
            batteryTempC = batteryTempC,
            recommendedTier = tier,
            recommendedBackend = recBackend,
            recommendedResolutionScale = recResScale,
            recommendedEeCycleRate = recEeRate,
            recommendedCycleSkip = recCycleSkip,
            recommendedMtvu = recMtvu,
            recommendedAsyncShader = true,
            recommendedHwDownload = recHwDownload,
            autoTuneReasons = reasons
        )
    }

    fun readThermalStatus(context: Context): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            return pm.currentThermalStatus
        }
        return 0
    }

    fun mapThermalLabel(code: Int): String = when {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q -> "Normal"
        code <= 0 -> "Dingin / Optimal"
        code == 1 -> "Hangat Ringan"
        code == 2 -> "Hangat (Waspada)"
        code == 3 -> "Panas (Throttling)"
        else -> "Kritis (Turunkan Scale)"
    }

    fun readBatteryTempC(context: Context): Float {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        return tenths / 10f
    }

    private fun decodeVulkanVersion(raw: Int, supported: Boolean): String {
        if (!supported) return "Tidak didukung"
        if (raw == 0) return "1.0+"
        val major = (raw ushr 22) and 0x7F
        val minor = (raw ushr 12) and 0x3FF
        val patch = raw and 0xFFF
        return "$major.$minor.$patch"
    }

    private fun readMaxCpuFrequencyMhz(): Int {
        var maxKhz = 0
        for (i in 0 until 12) {
            val file = File("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")
            if (file.exists()) {
                val khz = runCatching { file.readText().trim().toInt() }.getOrDefault(0)
                if (khz > maxKhz) maxKhz = khz
            }
        }
        return maxKhz / 1000
    }

    private fun queryGlRendererInfo(): Pair<String, String> {
        return runCatching {
            val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
                return@runCatching "Unknown" to "OpenGL ES"
            }
            val attribList = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfig = IntArray(1)
            EGL14.eglChooseConfig(display, attribList, 0, configs, 0, 1, numConfig, 0)
            val config = configs[0] ?: return@runCatching "Unknown" to "OpenGL ES"
            val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            val eglContext = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
            val surfaceAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
            val surface = EGL14.eglCreatePbufferSurface(display, config, surfaceAttribs, 0)
            EGL14.eglMakeCurrent(display, surface, surface, eglContext)

            val vendor = GLES20.glGetString(GLES20.GL_VENDOR) ?: "Unknown"
            val renderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: "OpenGL ES"

            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(display, surface)
            EGL14.eglDestroyContext(display, eglContext)
            EGL14.eglTerminate(display)
            vendor to renderer
        }.getOrElse { "Unknown" to "OpenGL ES" }
    }
}
