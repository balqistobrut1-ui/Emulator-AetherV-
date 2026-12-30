package com.example.hardware

import android.content.Context
import android.net.Uri
import android.os.Build
import android.view.KeyEvent
import android.view.Surface
import com.androsx2.demo.NativeApp
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Adapter for the JNI contract exported by AndroSX2Core's PCSX2 Android port.
 * This deliberately reports the core as unavailable until both upstream native
 * libraries are present; the old AetherV placeholder JNI is not treated as a VM.
 */
object Ps2NativeBridge {
    val isNativeCoreLoaded: Boolean
    val loadedCoreName: String

    private var previousButtonMask = 0

    private val buttonKeyCodes = intArrayOf(
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_BUTTON_Y,
        KeyEvent.KEYCODE_BUTTON_B,
        KeyEvent.KEYCODE_BUTTON_A,
        KeyEvent.KEYCODE_BUTTON_X,
        KeyEvent.KEYCODE_BUTTON_L1,
        KeyEvent.KEYCODE_BUTTON_L2,
        KeyEvent.KEYCODE_BUTTON_THUMBL,
        KeyEvent.KEYCODE_BUTTON_R1,
        KeyEvent.KEYCODE_BUTTON_R2,
        KeyEvent.KEYCODE_BUTTON_THUMBR,
        KeyEvent.KEYCODE_BUTTON_START,
        KeyEvent.KEYCODE_BUTTON_SELECT
    )

    init {
        var loaded = false
        var name = "PCSX2 core belum terpasang"
        try {
            System.loadLibrary("SDL2")
            System.loadLibrary("emucore")
            loaded = true
            name = "PCSX2 ARM64 (AndroSX2Core)"
        } catch (_: UnsatisfiedLinkError) {
            // Missing core libraries must leave the game runtime disabled.
        }
        isNativeCoreLoaded = loaded
        loadedCoreName = name
    }

    fun nativeInit(
        context: Context,
        backendCode: Int,
        resolutionScale: Float,
        eeCycleRate: Int,
        cycleSkipMode: Int,
        mtvuEnabled: Boolean,
        asyncShader: Boolean
    ): Boolean {
        if (!isNativeCoreLoaded || !NativeApp.initializeOnce(context)) return false
        return runCatching {
            val renderer = when (backendCode) {
                1 -> 14 // Vulkan hardware
                2 -> 12 // OpenGL hardware
                else -> 13 // OpenGL software fallback
            }
            NativeApp.setDefaultRenderer(renderer)
            NativeApp.renderUpscalemultiplier(resolutionScale.coerceIn(1.0f, 6.0f))
            NativeApp.speedhackEecyclerate(((eeCycleRate - 100) / 10).coerceIn(-3, 3))
            NativeApp.speedhackEecycleskip(
                when (cycleSkipMode) {
                    1 -> 1
                    2 -> 3
                    else -> 0
                }
            )
            NativeApp.setEnableFastBoot(true)
            NativeApp.setEnablePatches(true)
            NativeApp.resetKeyStatus()
            previousButtonMask = 0
            true
        }.getOrDefault(false)
    }

    fun nativeSetAspectRatio(mode: Int) {
        if (!isNativeCoreLoaded) return
        val coreMode = when (mode) { 0 -> 2; 1 -> 3; else -> 0 }
        runCatching { NativeApp.setAspectRatio(coreMode) }
    }

    fun nativeSetWidescreenPatches(enabled: Boolean) {
        if (isNativeCoreLoaded) runCatching { NativeApp.setEnableWideScreenPatches(enabled) }
    }

    fun nativeSetSurface(surface: Surface?, width: Int = 0, height: Int = 0) {
        if (!isNativeCoreLoaded) return
        runCatching {
            if (surface == null) {
                NativeApp.onNativeSurfaceDestroyed()
            } else {
                NativeApp.onNativeSurfaceChanged(surface, width, height)
            }
        }
    }

    fun nativeInstallBios(context: Context, biosUri: String, originalName: String): Boolean {
        if (!isNativeCoreLoaded) return false
        return runCatching {
            val directory = File(context.filesDir, "bios").apply {
                if (!exists() && !mkdirs()) error("Folder BIOS gagal dibuat.")
            }
            val safeName = originalName.substringAfterLast('/')
                .filter { it.isLetterOrDigit() || it in "._-" }
                .ifBlank { "imported-bios.bin" }
            val staged = File(directory, "$safeName.tmp")
            val target = File(directory, safeName)
            context.contentResolver.openInputStream(Uri.parse(biosUri))?.use { input ->
                staged.outputStream().use { output -> input.copyTo(output) }
            } ?: error("File BIOS tidak dapat dibaca.")
            require(staged.length() in 512L * 1024L..16L * 1024L * 1024L) {
                "Ukuran BIOS tidak valid."
            }
            if (target.exists() && !target.delete()) error("BIOS lama gagal diganti.")
            if (!staged.renameTo(target)) error("BIOS baru gagal dipasang.")
            true
        }.getOrDefault(false)
    }

    /** PCSX2 memory-card slots are zero-based; AetherV's visible slots are 1 and 2. */
    fun nativeSetMemoryCardImage(slotNumber: Int, imagePath: String): Boolean {
        if (!isNativeCoreLoaded || slotNumber !in 1..2) return false
        val image = File(imagePath)
        if (!image.isFile || image.length() < 8L * 1024L * 1024L) return false
        return runCatching {
            val coreSlot = slotNumber - 1
            NativeApp.setMemoryCardPath(coreSlot, image.absolutePath)
            NativeApp.setMemoryCardEnabled(coreSlot, true)
            true
        }.getOrDefault(false)
    }

    fun nativeDisableMemoryCard(slotNumber: Int): Boolean {
        if (!isNativeCoreLoaded || slotNumber !in 1..2) return false
        return runCatching { NativeApp.setMemoryCardEnabled(slotNumber - 1, false); true }.getOrDefault(false)
    }

    /** The manager already copied this file to the core's DataRoot/cheats directory. */
    fun nativeLoadCheatFile(pnachPath: String): Boolean {
        if (!isNativeCoreLoaded || !File(pnachPath).isFile) return false
        return runCatching {
            NativeApp.setEnablePatches(true)
            NativeApp.setEnableCheats(true)
            true
        }.getOrDefault(false)
    }

    suspend fun nativeBootDiscUri(discUri: String): Boolean = withContext(Dispatchers.IO) {
        if (!isNativeCoreLoaded) return@withContext false
        val threadError = AtomicReference<Throwable?>(null)
        val vmThread = Thread({
            try {
                NativeApp.runVMThread(discUri)
            } catch (error: Throwable) {
                threadError.set(error)
            }
        }, "AetherV-PCSX2-VM")
        return@withContext try {
            vmThread.start()
            repeat(120) {
                if (threadError.get() != null) return@withContext false
                val serial = runCatching { NativeApp.getGameSerial() }.getOrNull()
                if (!serial.isNullOrBlank()) return@withContext true
                if (!vmThread.isAlive) return@withContext false
                Thread.sleep(250L)
            }
            NativeApp.shutdown()
            false
        } catch (_: Throwable) {
            false
        }
    }

    fun nativeSendInput(
        buttonMask: Int,
        leftX: Float,
        leftY: Float,
        rightX: Float,
        rightY: Float
    ) {
        if (!isNativeCoreLoaded) return
        val changed = previousButtonMask xor buttonMask
        buttonKeyCodes.forEachIndexed { index, keyCode ->
            val bit = 1 shl index
            if ((changed and bit) != 0) {
                val pressed = (buttonMask and bit) != 0
                runCatching { NativeApp.setPadButton(keyCode, if (pressed) 110 else 0, pressed) }
            }
        }
        previousButtonMask = buttonMask
        // Analog axes are kept in the AetherV controller state until the core exposes axis events.
    }

    fun nativeReloadPatches(): Boolean {
        if (!isNativeCoreLoaded) return false
        return runCatching { NativeApp.reloadPatches(); true }.getOrDefault(false)
    }

    fun nativeStepFrame(fastForwardMultiplier: Int): Float {
        if (!isNativeCoreLoaded) return 0f
        return runCatching { NativeApp.getFPS() }.getOrDefault(0f)
    }

    fun nativePause() {
        if (isNativeCoreLoaded) runCatching { NativeApp.pause() }
    }

    fun nativeResume() {
        if (isNativeCoreLoaded) runCatching { NativeApp.resume() }
    }

    fun nativeStop() {
        if (isNativeCoreLoaded) runCatching { NativeApp.shutdown() }
        previousButtonMask = 0
    }
}
