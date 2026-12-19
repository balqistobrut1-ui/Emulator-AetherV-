package com.example.hardware

import android.content.Context
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import android.view.Display
import android.view.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.model.AspectRatioMode
import com.example.model.BiosEntity
import com.example.model.GraphicsBackend
import java.io.File
import kr.co.iefriends.pcsx2.NativeApp

/** One verified step of the engine bring-up, shown in the session diagnostics card and in logcat. */
data class EngineStage(val name: String, val ok: Boolean, val detail: String)

/**
 * Adapter between the AetherV UI and the real ARMSX2/PCSX2 ARM64 core (libemucore.so).
 *
 * Lifecycle: prepare() [library, JNI, resources, initialize, BIOS, settings]
 *   -> requestBoot(uri) -> onSurfaceChanged() starts runVMThread() on its own thread
 *   -> setPaused() / sendInput() / shutdown().
 * Every step is recorded in [stages] (and logcat tag AetherV-Engine) so each stage can be
 * verified without running a game.
 */
object Ps2NativeBridge {
    private const val TAG = "AetherV-Engine"

    val isNativeCoreLoaded: Boolean get() = NativeApp.libraryLoaded

    var coreVersion: String by mutableStateOf("")
        private set

    val loadedCoreName: String
        get() = if (NativeApp.libraryLoaded) {
            "libemucore.so (ARMSX2 ${coreVersion.ifBlank { "?" }})"
        } else {
            "libemucore.so TIDAK termuat: ${NativeApp.loadError ?: "tidak diketahui"}"
        }

    var lastError: String? by mutableStateOf(null)
        private set

    var lastStage: String by mutableStateOf("Belum dimulai")
        private set

    val stages = mutableStateListOf<EngineStage>()

    @Volatile private var coreInitialized = false
    @Volatile private var surfaceReady = false
    @Volatile private var pendingUri: String? = null
    private var vmThread: Thread? = null
    private var appContext: Context? = null

    // Input diffing state (only advanced while a VM is actually running).
    private var lastMask = 0
    private var lastAppliedKey = ""
    private val lastAxisRange = IntArray(8)

    private fun record(name: String, ok: Boolean, detail: String) {
        lastStage = name
        // The runtime "renderer" probe is expected to fail until the first frame is presented, so it must not
        // raise the fatal-error card.
        if (!ok && name != "renderer") lastError = detail
        if (ok) Log.i(TAG, "[$name] OK $detail") else Log.e(TAG, "[$name] FAIL $detail")
        val stage = EngineStage(name, ok, detail)
        val idx = stages.indexOfFirst { it.name == name }
        if (idx >= 0) stages[idx] = stage else stages.add(stage)
    }

    private val vmListener = NativeApp.Listener { paused ->
        Log.i(TAG, "core reported vmSetPaused($paused)")
    }

    /**
     * Brings the core to the point where a disc can be booted. Returns false (with [lastError]
     * and a failed stage) if any step fails. Call off the main thread.
     */
    @Synchronized
    fun prepare(
        context: Context,
        bios: BiosEntity?,
        backend: GraphicsBackend,
        resolutionScale: Float,
        aspect: AspectRatioMode,
        eeCycleRatePercent: Int,
        gameId: Long = 0L,
        widescreenPatch: Boolean = false
    ): Boolean {
        stages.clear()
        lastError = null
        appContext = context.applicationContext

        if (!NativeApp.libraryLoaded) {
            record("library", false, "libemucore.so gagal dimuat: ${NativeApp.loadError}")
            return false
        }
        record("library", true, "libemucore.so dimuat (arm64-v8a, ${Build.SUPPORTED_ABIS.firstOrNull()})")

        try {
            NativeApp.attach(context, vmListener)

            // Public /storage/emulated/0/AetherV when "all files access" is granted, else the private folder.
            val dataRoot = AppStorage.currentRoot(context)
            if (AppStorage.activeRoot == null) AppStorage.migrateFromPrivate(context)
            val biosDir = File(dataRoot, "bios").apply { mkdirs() }

            val resCount = syncResources(context, File(dataRoot, "resources"))
            record("resources", resCount > 0, "$resCount file resource disalin ke ${dataRoot.absolutePath}/resources")
            if (resCount <= 0) return false

            if (!coreInitialized) {
                AppStorage.activeRoot = dataRoot
                NativeApp.initialize(dataRoot.absolutePath, biosDir.absolutePath, Build.VERSION.SDK_INT)
                runCatching {
                    org.libsdl.app.SDLControllerManager.nativeSetupJNI()
                    org.libsdl.app.SDLControllerManager.initialize()
                }.onFailure { Log.w(TAG, "SDL controller setup failed (non-fatal): $it") }
                coreInitialized = true
            }
            coreVersion = runCatching { NativeApp.getBuildVersion() }.getOrDefault("")
            record("jni-initialize", true, "NativeApp.initialize OK, core=${coreVersion.ifBlank { "?" }}")

            if (bios == null) {
                record("bios", false, "BIOS PS2 belum dipilih. Pilih file BIOS di tab BIOS & MC.")
                return false
            }
            val biosName = installBios(context, bios, biosDir) ?: return false

            NativeApp.setSetting("Filenames", "BIOS", "string", biosName)
            setupMemoryCards(context, gameId)
            NativeApp.setSetting("EmuCore", "EnableWideScreenPatches", "bool", widescreenPatch.toString())
            NativeApp.setSetting("EmuCore/GS", "Renderer", "int", EngineMapping.rendererFor(backend).toString())
            NativeApp.setSetting("EmuCore/GS", "upscale_multiplier", "float", resolutionScale.coerceIn(1f, 8f).toString())
            NativeApp.setSetting("EmuCore/Speedhacks", "EECycleRate", "int", EngineMapping.eeCycleRate(eeCycleRatePercent).toString())
            NativeApp.commitSettings()
            NativeApp.setAspectRatio(EngineMapping.aspectFor(aspect))
            lastAppliedKey = liveKey(backend, resolutionScale, aspect, eeCycleRatePercent)
            record(
                "settings",
                true,
                "renderer=${EngineMapping.rendererFor(backend)} (${backend.label}) scale=$resolutionScale aspect=${aspect.name}"
            )
            return true
        } catch (t: Throwable) {
            record("prepare-exception", false, "${t.javaClass.simpleName}: ${t.message}")
            Log.e(TAG, "prepare failed", t)
            return false
        }
    }

    /** Copies the BIOS picked in AetherV into the core's BIOS folder and has the core parse it. */
    private fun installBios(context: Context, bios: BiosEntity, biosDir: File): String? {
        val safeName = bios.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(biosDir, safeName)
        try {
            val needsCopy = !target.exists() || target.length() == 0L ||
                (bios.sizeBytes > 0 && target.length() != bios.sizeBytes)
            if (needsCopy) {
                val input = if (bios.uriString.startsWith("content://")) {
                    context.contentResolver.openInputStream(Uri.parse(bios.uriString))
                } else {
                    File(bios.uriString).inputStream()
                } ?: run {
                    record("bios", false, "File BIOS tidak bisa dibuka: ${bios.fileName}")
                    return null
                }
                input.use { src -> target.outputStream().use { dst -> src.copyTo(dst) } }
            }
            // IsBIOSFromFd takes ownership of (closes) the fd, so detach it.
            val fd = ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY).detachFd()
            val info = NativeApp.getBiosInfoFromFd(fd)
            if (info == null) {
                record("bios", false, "Core menolak ${bios.fileName}: bukan BIOS PS2 yang valid (${target.length()} byte).")
                return null
            }
            record("bios", true, "${bios.fileName}: ${info.description} ${info.versionString} region=${info.region} zone=${info.zone}")
            return safeName
        } catch (t: Throwable) {
            record("bios", false, "Gagal memasang BIOS: ${t.javaClass.simpleName}: ${t.message}")
            return null
        }
    }

    /** Mirrors assets/resources into the core's data folder once per app install/update. */
    private fun syncResources(context: Context, dest: File): Int {
        val stamp = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime.toString()
        }.getOrDefault("0")
        val marker = File(dest, ".aetherv_resources_stamp")
        if (dest.isDirectory && marker.isFile && marker.readText() == stamp) {
            return dest.walkTopDown().count { it.isFile } - 1
        }
        var count = 0
        fun copyDir(assetPath: String, out: File) {
            val entries = context.assets.list(assetPath) ?: emptyArray()
            if (entries.isEmpty()) {
                out.parentFile?.mkdirs()
                context.assets.open(assetPath).use { src -> out.outputStream().use { src.copyTo(it) } }
                count++
            } else {
                out.mkdirs()
                for (name in entries) copyDir("$assetPath/$name", File(out, name))
            }
        }
        copyDir("resources", dest)
        marker.writeText(stamp)
        return count
    }

    /** Remember the disc to boot; the VM thread starts once the render surface exists. */
    fun requestBoot(uri: String) {
        pendingUri = uri
        record("disc", true, "ISO dipilih untuk boot: ${Uri.parse(uri).lastPathSegment ?: uri}")
        maybeStartVm()
    }

    fun onSurfaceCreated() {
        if (NativeApp.libraryLoaded && coreInitialized) NativeApp.onNativeSurfaceCreated()
    }

    fun onSurfaceChanged(surface: Surface, width: Int, height: Int) {
        if (!NativeApp.libraryLoaded || !coreInitialized) return
        try {
            appContext?.let { ctx ->
                val hz = ctx.getSystemService(DisplayManager::class.java)
                    ?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate ?: 60f
                NativeApp.setDisplayRefreshRate(hz)
            }
            NativeApp.onNativeSurfaceChanged(surface, width, height)
            surfaceReady = true
            record("surface", true, "Surface ${width}x${height} diteruskan ke GS renderer")
            maybeStartVm()
        } catch (t: Throwable) {
            record("surface", false, "${t.javaClass.simpleName}: ${t.message}")
        }
    }

    fun onSurfaceDestroyed() {
        surfaceReady = false
        if (NativeApp.libraryLoaded && coreInitialized) {
            runCatching { NativeApp.onNativeSurfaceDestroyed() }
        }
    }

    @Synchronized
    private fun maybeStartVm() {
        val uri = pendingUri ?: return
        if (!surfaceReady || vmThread?.isAlive == true) return
        pendingUri = null
        record("vm-thread", true, "Memulai runVMThread (core asli)")
        vmThread = Thread({
            val ok = try {
                NativeApp.runVMThread(uri)
            } catch (t: Throwable) {
                record("vm-exit", false, "runVMThread melempar ${t.javaClass.simpleName}: ${t.message}")
                false
            }
            val bootError = runCatching { NativeApp.getLastBootError() }.getOrNull().orEmpty()
            val bootResult = runCatching { NativeApp.getLastBootResult() }.getOrDefault(-1)
            if (bootError.isNotEmpty()) {
                record("boot", false, "Core gagal boot (result=$bootResult): $bootError")
            } else {
                record("vm-exit", ok, "runVMThread selesai (result=$bootResult)")
            }
        }, "AetherV-VM").also { it.start() }
    }

    private fun vmActive(): Boolean =
        NativeApp.libraryLoaded && coreInitialized && vmThread?.isAlive == true &&
            runCatching { NativeApp.hasActiveVM() }.getOrDefault(false)

    fun setPaused(paused: Boolean) {
        if (!vmActive()) return
        runCatching { if (paused) NativeApp.pause() else NativeApp.resume() }
            .onFailure { record("pause-resume", false, "$it") }
    }

    /**
     * Fast-forward exactly like ARMSX2: push the Turbo scalar, then switch the limiter to Turbo (1);
     * back to the normal frame limiter (0) when off. (setNominalSpeed only caps FPS, it cannot speed up.)
     */
    fun setFastForward(on: Boolean, speed: Int) {
        if (!vmActive()) return
        runCatching {
            if (on) {
                NativeApp.setTurboScalar(speed.coerceIn(2, 10).toFloat())
                NativeApp.speedhackLimitermode(1)
            } else {
                NativeApp.speedhackLimitermode(0)
            }
        }.onFailure { record("fast-forward", false, "$it") }
    }

    private fun liveKey(backend: GraphicsBackend, scale: Float, aspect: AspectRatioMode, eeRate: Int) =
        "${backend.name}|$scale|${aspect.name}|$eeRate"

    /** Applies in-game graphics changes to the running core (renderer, resolution, aspect, EE cycle rate). */
    @Synchronized
    fun applyLive(backend: GraphicsBackend, scale: Float, aspect: AspectRatioMode, eeRatePercent: Int) {
        if (!vmActive()) return
        val key = liveKey(backend, scale, aspect, eeRatePercent)
        if (key == lastAppliedKey) return
        val previous = lastAppliedKey
        lastAppliedKey = key
        try {
            if (previous.substringBefore('|') != backend.name) {
                when (EngineMapping.rendererFor(backend)) {
                    EngineMapping.RENDERER_VULKAN -> NativeApp.renderVulkan()
                    EngineMapping.RENDERER_SOFTWARE -> NativeApp.renderSoftware()
                    else -> NativeApp.renderOpenGL()
                }
            }
            NativeApp.renderUpscalemultiplier(scale.coerceIn(1f, 8f))
            NativeApp.setAspectRatio(EngineMapping.aspectFor(aspect))
            NativeApp.speedhackEecyclerate(EngineMapping.eeCycleRate(eeRatePercent))
            record("settings-live", true, key)
        } catch (t: Throwable) {
            record("settings-live", false, "${t.javaClass.simpleName}: ${t.message}")
        }
    }

    /** Real core save state (the VM image itself), not just a database note. */
    fun saveState(slot: Int): Boolean {
        if (!vmActive()) return false
        return try {
            NativeApp.saveStateToSlot(slot).also { record("save-state", it, "slot $slot -> $it") }
        } catch (t: Throwable) {
            record("save-state", false, "${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    fun loadState(slot: Int): Boolean {
        if (!vmActive()) return false
        return try {
            NativeApp.loadStateFromSlot(slot).also {
                record("load-state", it, "slot $slot -> $it")
                if (it) { lastMask = 0; lastAxisRange.fill(0) }
            }
        } catch (t: Throwable) {
            record("load-state", false, "${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    /**
     * Makes sure Slot 1 has a real memory card (without one games cannot save) and points the core at
     * the cards in <data root>/memcards, which is also where SaveDataImporter drops imported saves.
     */
    private fun setupMemoryCards(context: Context, gameId: Long) {
        val dir = SaveDataImporter.memcardDir(context)
        val defaultSlot1 = SaveDataImporter.cardFileName(1)
        // A card imported from the game's Tuning screen wins over the shared Slot 1 card.
        val gameCard = SaveDataImporter.perGameCardName(gameId)
        val hasGameCard = gameId > 0 && File(dir, gameCard).exists()
        // Folder mode: <data root>/memcards/Mcd001 is a directory, which the core opens as a folder card.
        // Saves dropped into <data root>/saves (BESLES-... folders, .psu) are merged into it before boot.
        val folderMode = !hasGameCard && SaveDropImporter.isFolderModeEnabled(dir)
        if (folderMode) {
            val report = runCatching {
                SaveDropImporter.importAll(AppStorage.savesDir(context), SaveDropImporter.folderCard(dir))
            }.getOrNull()
            // Informational only (ok=true) so a skipped file never raises the fatal-error card.
            record("save-drop", true, report?.summary() ?: "Folder saves tidak bisa dibaca")
        }
        val slot1 = when {
            hasGameCard -> gameCard
            folderMode -> SaveDropImporter.FOLDER_CARD_NAME
            else -> defaultSlot1
        }
        if (!folderMode && !File(dir, slot1).exists()) {
            val created = runCatching { NativeApp.createMemoryCard(slot1, 1, 1) }.getOrDefault(false)
            record("memcard-create", created, "Membuat $slot1 (8 MB) -> $created")
        }
        val slot2 = SaveDataImporter.cardFileName(2)
        val hasSlot2 = File(dir, slot2).exists()
        NativeApp.setSetting("MemoryCards", "Slot1_Enable", "bool", "true")
        NativeApp.setSetting("MemoryCards", "Slot1_Filename", "string", slot1)
        NativeApp.setSetting("MemoryCards", "Slot2_Enable", "bool", hasSlot2.toString())
        NativeApp.setSetting("MemoryCards", "Slot2_Filename", "string", slot2)
        record(
            "memcard",
            true,
            "Slot1=$slot1" + (if (folderMode) " (folder)" else " (${File(dir, slot1).length() / 1024} KB)") +
                if (hasSlot2) ", Slot2=$slot2" else ""
        )
    }

    /** Releases every held input so nothing stays pressed after pause/exit. */
    private fun releaseAll() {
        if (!NativeApp.libraryLoaded || !coreInitialized) return
        runCatching { NativeApp.resetKeyStatus() }
        Ps2Button.entries.forEach { runCatching { NativeApp.setPadButton(EngineMapping.padCode(it), 0, false) } }
        intArrayOf(110, 111, 112, 113, 120, 121, 122, 123).forEach {
            runCatching { NativeApp.setPadButton(it, 0, false) }
        }
        lastMask = 0
        lastAxisRange.fill(0)
    }

    fun sendInput(buttonMask: Int, leftX: Float, leftY: Float, rightX: Float, rightY: Float) {
        if (!vmActive()) {
            lastMask = 0
            lastAxisRange.fill(0)
            return
        }
        try {
            if (buttonMask != lastMask) {
                val changed = buttonMask xor lastMask
                Ps2Button.entries.forEach { button ->
                    val bit = 1 shl button.ordinal
                    if ((changed and bit) != 0) {
                        NativeApp.setPadButton(EngineMapping.padCode(button), 0, (buttonMask and bit) != 0)
                    }
                }
                lastMask = buttonMask
            }
            val ranges = intArrayOf(
                EngineMapping.axisRange(leftY, false), EngineMapping.axisRange(leftX, true),
                EngineMapping.axisRange(leftY, true), EngineMapping.axisRange(leftX, false),
                EngineMapping.axisRange(rightY, false), EngineMapping.axisRange(rightX, true),
                EngineMapping.axisRange(rightY, true), EngineMapping.axisRange(rightX, false)
            )
            val codes = intArrayOf(
                EngineMapping.STICK_L_UP, EngineMapping.STICK_L_RIGHT, EngineMapping.STICK_L_DOWN, EngineMapping.STICK_L_LEFT,
                EngineMapping.STICK_R_UP, EngineMapping.STICK_R_RIGHT, EngineMapping.STICK_R_DOWN, EngineMapping.STICK_R_LEFT
            )
            for (i in ranges.indices) {
                if (ranges[i] != lastAxisRange[i]) {
                    NativeApp.setPadButton(codes[i], ranges[i], ranges[i] > 0)
                    lastAxisRange[i] = ranges[i]
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "sendInput failed", t)
        }
    }

    fun fps(): Float = if (vmActive()) runCatching { NativeApp.getFPS() }.getOrDefault(0f) else 0f

    /** Real emulation speed in percent (100 = full speed); shows whether fast-forward truly speeds up. */
    fun speedPercent(): Float = if (vmActive()) runCatching { NativeApp.getEmuSpeedPercent() }.getOrDefault(0f) else 0f

    fun frameTimeMs(): Float = if (vmActive()) runCatching { NativeApp.getAverageFrameTime() }.getOrDefault(0f) else 0f

    /** Re-evaluates the runtime stages (VM, renderer, audio/SPU2) from live core state. */
    fun pollRuntime() {
        if (!NativeApp.libraryLoaded || !coreInitialized) return
        val active = vmActive()
        if (active && stages.none { it.name == "vm-running" }) {
            record("vm-running", true, "Core melaporkan VM aktif (hasActiveVM)")
        }
        if (active) {
            val frames = runCatching { NativeApp.getPresentedFrameCount() }.getOrDefault(0)
            val hw = runCatching { NativeApp.isHardwareRenderer() }.getOrDefault(false)
            record("renderer", frames > 0, "GS ${if (hw) "hardware" else "software"}, frame dipresentasikan=$frames")
            // SPU2 output is opened by the core when the VM starts (Oboe on Android); the core has
            // no separate status call, so this reflects "VM running", not a measured audio level.
            record("audio-spu2", true, "SPU2 dibuka core bersama VM (output Oboe); tidak ada API status terpisah")
        }
    }

    /** Stops the VM and joins its thread without blocking the caller (UI thread). */
    fun shutdown() {
        pendingUri = null
        surfaceReady = false
        if (!NativeApp.libraryLoaded || !coreInitialized) return
        releaseAll()
        val thread = vmThread
        Thread({
            runCatching { NativeApp.shutdown() }
            runCatching { thread?.join(10_000) }
            Log.i(TAG, "VM shutdown complete")
        }, "AetherV-VM-shutdown").start()
    }
}
