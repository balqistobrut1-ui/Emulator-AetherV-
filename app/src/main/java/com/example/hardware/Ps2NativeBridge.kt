package com.example.hardware

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import android.widget.Toast
import com.example.model.GraphicsBackend
import com.virtualapplications.play.InputManager
import com.virtualapplications.play.NativeInterop
import com.virtualapplications.play.SettingsManager
import com.virtualapplications.play.StatsManager
import kotlin.math.roundToInt

/**
 * Jembatan AetherV -> core emulator Play! (libPlay.so).
 *
 * Nama fungsi publik sengaja dipertahankan seperti sebelumnya supaya UI/ViewModel tidak berubah.
 * Catatan perilaku Play!:
 *  - BIOS memakai HLE bawaan, jadi nativeLoadBiosFd() hanya no-op.
 *  - Game dibuka lewat content:// URI (bootUri), bukan file descriptor.
 *  - Emulasi berjalan di thread Play! sendiri; nativeStepFrame() tidak melakukan apa-apa.
 *
 * BUILD DIAGNOSTIK: selama ~90 detik setelah boot, muncul Toast tiap 5 detik berisi status core
 * (vm jalan/jeda, surface, jumlah frame GS, draw call, error terakhir). Juga ditulis ke logcat
 * dengan tag "AetherV-Play".
 */
object Ps2NativeBridge {

    private const val TAG = "AetherV-Play"

    val isNativeCoreLoaded: Boolean
    val loadedCoreName: String

    init {
        var loaded = false
        var name = "Belum terpasang"
        try {
            System.loadLibrary("Play")
            loaded = true
            name = "libPlay.so"
        } catch (t: Throwable) {
            Log.e(TAG, "Gagal memuat libPlay.so", t)
        }
        isNativeCoreLoaded = loaded
        loadedCoreName = name
    }

    @Volatile private var appContext: Context? = null
    @Volatile private var vmReady = false
    @Volatile private var booted = false
    @Volatile private var surfaceReady = false
    @Volatile private var userPaused = false
    @Volatile private var inBackground = false
    @Volatile private var running = false
    @Volatile private var lastError = ""

    private var lastMask = 0
    private val lastAxes = FloatArray(4) { Float.NaN }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var diagRunnable: Runnable? = null
    private var diagCount = 0

    // ID tombol Play! = urutan enum PS2::CControllerInfo::BUTTON (Source/ControllerInfo.h)
    private const val AXIS_LEFT_X = 0
    private const val AXIS_LEFT_Y = 1
    private const val AXIS_RIGHT_X = 2
    private const val AXIS_RIGHT_Y = 3
    private const val FIRST_BUTTON_ID = 4
    private const val LAST_BUTTON_ID = 19

    private fun playButtonId(button: Ps2Button): Int = when (button.name) {
        "UP" -> 4
        "DOWN" -> 5
        "LEFT" -> 6
        "RIGHT" -> 7
        "SELECT" -> 8
        "START" -> 9
        "SQUARE" -> 10
        "TRIANGLE" -> 11
        "CIRCLE" -> 12
        "CROSS" -> 13
        "L1" -> 14
        "L2" -> 15
        "L3" -> 16
        "R1" -> 17
        "R2" -> 18
        "R3" -> 19
        else -> -1
    }

    private fun fail(where: String, t: Throwable) {
        lastError = "$where: ${t.javaClass.simpleName}: ${t.message}"
        Log.e(TAG, lastError, t)
    }

    /** Wajib dipanggil sebelum nativeInit() (butuh filesDir, assets, ContentResolver). */
    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    fun nativeInit(
        backendCode: Int,
        resolutionScale: Float,
        eeCycleRate: Int,
        cycleSkipMode: Int,
        mtvuEnabled: Boolean,
        asyncShader: Boolean
    ): Boolean {
        val ctx = appContext ?: return false
        if (!isNativeCoreLoaded) return false
        stopDiagnostics()
        booted = false
        surfaceReady = false
        userPaused = false
        running = false
        lastMask = 0
        lastAxes.fill(Float.NaN)
        lastError = ""
        return try {
            NativeInterop.setFilesDirPath(ctx.filesDir.absolutePath)
            NativeInterop.setCacheDirPath(ctx.cacheDir.absolutePath)
            NativeInterop.setAssetManager(ctx.assets)
            NativeInterop.setContentResolver(ctx.contentResolver)
            if (!NativeInterop.isVirtualMachineCreated()) {
                NativeInterop.createVirtualMachine()
            }
            // video.gshandler: 0 = OpenGL ES, 1 = Vulkan (Software tidak ada di Play! -> OpenGL ES)
            val useVulkan = GraphicsBackend.entries.getOrNull(backendCode)?.name == "VULKAN"
            SettingsManager.setPreferenceInteger("video.gshandler", if (useVulkan) 1 else 0)
            // Faktor resolusi hanya ada untuk renderer OpenGL (bilangan bulat >= 1).
            SettingsManager.setPreferenceInteger(
                "renderer.opengl.resfactor",
                resolutionScale.roundToInt().coerceIn(1, 8)
            )
            vmReady = true
            Log.i(TAG, "nativeInit ok (vulkan=$useVulkan)")
            true
        } catch (t: Throwable) {
            fail("nativeInit", t)
            false
        }
    }

    /** Play! memakai BIOS HLE bawaan; file BIOS tidak dipakai. */
    @Suppress("UNUSED_PARAMETER")
    fun nativeLoadBiosFd(biosFd: Int): Boolean = true

    /** Dipertahankan demi kompatibilitas API lama. Gunakan bootUri(). */
    @Suppress("UNUSED_PARAMETER")
    fun nativeBootDiscFd(discFd: Int, isChd: Boolean): Boolean = false

    /** Boot ISO/CHD dari content:// URI (SAF). Panggil dari background thread. */
    fun bootUri(uriString: String): Boolean {
        if (!vmReady) return false
        return try {
            NativeInterop.bootDiskImage(uriString)
            booted = true
            Log.i(TAG, "bootDiskImage ok: $uriString")
            mainHandler.post { startDiagnostics() }
            true
        } catch (t: Throwable) {
            fail("bootDiskImage", t)
            false
        }
    }

    fun nativeSetSurface(surface: Surface?) {
        if (!vmReady || !booted) return
        if (surface == null || !surface.isValid) {
            surfaceReady = false
            try {
                NativeInterop.pauseVirtualMachine()
            } catch (t: Throwable) {
                fail("pause(surface hilang)", t)
            }
            running = false
            Log.i(TAG, "surface hilang -> vm dijeda")
            return
        }
        try {
            NativeInterop.setupGsHandler(surface)
            Log.i(TAG, "setupGsHandler ok")
        } catch (t: Throwable) {
            fail("setupGsHandler", t)
        }
        surfaceReady = true
        applyRunState()
    }

    /** true saat menu pause (||) atau mode edit tombol aktif. */
    fun setPaused(paused: Boolean) {
        userPaused = paused
        applyRunState()
    }

    /** true saat Activity tidak aktif (onPause). */
    fun setInBackground(background: Boolean) {
        inBackground = background
        applyRunState()
    }

    private fun applyRunState() {
        if (!vmReady || !booted || !surfaceReady) return
        try {
            if (userPaused || inBackground) {
                NativeInterop.pauseVirtualMachine()
                running = false
                Log.i(TAG, "vm dijeda (userPaused=$userPaused, background=$inBackground)")
            } else {
                NativeInterop.resumeVirtualMachine()
                running = true
                Log.i(TAG, "vm dijalankan")
            }
        } catch (t: Throwable) {
            fail("applyRunState", t)
        }
    }

    fun nativeSendInput(
        buttonMask: Int,
        leftX: Float,
        leftY: Float,
        rightX: Float,
        rightY: Float
    ) {
        if (!vmReady) return
        runCatching {
            val diff = buttonMask xor lastMask
            if (diff != 0) {
                Ps2Button.entries.forEach { btn ->
                    val bit = 1 shl btn.ordinal
                    if (diff and bit != 0) {
                        val id = playButtonId(btn)
                        if (id >= 0) InputManager.setButtonState(id, buttonMask and bit != 0)
                    }
                }
                lastMask = buttonMask
            }
            sendAxis(AXIS_LEFT_X, leftX)
            sendAxis(AXIS_LEFT_Y, leftY)
            sendAxis(AXIS_RIGHT_X, rightX)
            sendAxis(AXIS_RIGHT_Y, rightY)
        }
    }

    private fun sendAxis(index: Int, value: Float) {
        val v = value.coerceIn(-1f, 1f)
        if (lastAxes[index] != v) {
            InputManager.setAxisState(index, v)
            lastAxes[index] = v
        }
    }

    /** Play! menjalankan emulasi di thread sendiri, jadi tidak ada yang perlu di-step. */
    @Suppress("UNUSED_PARAMETER")
    fun nativeStepFrame(fastForwardMultiplier: Int): Float = 0f

    fun nativeStop() {
        stopDiagnostics()
        if (!isNativeCoreLoaded || !vmReady) return
        runCatching {
            // Lepas semua tombol agar tidak ada input yang tersangkut ke game berikutnya.
            for (id in FIRST_BUTTON_ID..LAST_BUTTON_ID) InputManager.setButtonState(id, false)
            for (axis in AXIS_LEFT_X..AXIS_RIGHT_Y) InputManager.setAxisState(axis, 0f)
            NativeInterop.pauseVirtualMachine()
        }
        booted = false
        surfaceReady = false
        userPaused = false
        running = false
        lastMask = 0
        lastAxes.fill(Float.NaN)
    }

    // ---- Diagnostik sementara ----

    private fun startDiagnostics() {
        stopDiagnostics()
        val ctx = appContext ?: return
        diagCount = 0
        try {
            StatsManager.clearStats()
        } catch (t: Throwable) {
            fail("clearStats", t)
        }
        val r = object : Runnable {
            override fun run() {
                diagCount++
                var frames = -1
                var draws = -1
                try {
                    frames = StatsManager.getFrames()
                    draws = StatsManager.getDrawCalls()
                    StatsManager.clearStats()
                } catch (t: Throwable) {
                    fail("stats", t)
                }
                val msg = "Play! | vm=" + (if (running) "jalan" else "jeda") +
                    " surface=" + (if (surfaceReady) "ya" else "tidak") +
                    " frameGS(5dtk)=" + frames + " draw=" + draws +
                    (if (lastError.isNotEmpty()) " ERR=" + lastError else "")
                Log.w(TAG, msg)
                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                if (booted && diagCount < 18) {
                    mainHandler.postDelayed(this, 5000L)
                }
            }
        }
        diagRunnable = r
        mainHandler.postDelayed(r, 5000L)
    }

    private fun stopDiagnostics() {
        diagRunnable?.let { mainHandler.removeCallbacks(it) }
        diagRunnable = null
    }
}
