package kr.co.iefriends.pcsx2;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import android.view.Surface;

import com.armsx2.BiosInfo;

import java.io.File;
import java.lang.ref.WeakReference;

/**
 * JNI facade for the real ARMSX2 / PCSX2 ARM64 core (libemucore.so).
 *
 * The class name, package and every native signature below must stay identical to ARMSX2's
 * platforms/android/app/src/main/java/kr/co/iefriends/pcsx2/NativeApp.java: libemucore exports
 * Java_kr_co_iefriends_pcsx2_NativeApp_* symbols and calls back into the static methods further
 * down (vmSetPaused, onPadRumble, playSound, openContentUri, ...) from its own threads.
 * Only the subset AetherV uses is declared; undeclared natives are simply never called.
 *
 * Derived from ARMSX2 (GPL-3.0-or-later), see /LICENSE-ARMSX2-NOTICE.md.
 */
public class NativeApp {
    private static final String TAG = "AetherV-NativeApp";

    /** Non-null when libemucore.so could not be loaded; the message names the linker error. */
    public static volatile String loadError = null;
    public static volatile boolean libraryLoaded = false;

    static {
        try {
            System.loadLibrary("emucore");
            libraryLoaded = true;
            Log.i(TAG, "libemucore.so loaded");
        } catch (Throwable t) {
            loadError = t.getClass().getSimpleName() + ": " + t.getMessage();
            Log.e(TAG, "libemucore.so failed to load: " + loadError);
        }
    }

    // ---------------------------------------------------------------- context / callbacks

    private static WeakReference<Context> sContext;
    private static volatile boolean sRumbleEnabled = true;
    private static volatile Listener sListener;

    public interface Listener {
        void onVmPaused(boolean paused);
    }

    public static void attach(Context context, Listener listener) {
        sContext = new WeakReference<>(context.getApplicationContext());
        sListener = listener;
    }

    public static Context getContext() {
        return sContext != null ? sContext.get() : null;
    }

    // ---------------------------------------------------------------- core lifecycle

    public static native void initialize(String dataRoot, String biosFolder, int apiVer);
    public static native void setSetting(String section, String key, String type, String value);
    public static native void commitSettings();
    public static native String getBuildVersion();

    public static native void onNativeSurfaceCreated();
    public static native void onNativeSurfaceChanged(Surface surface, int w, int h);
    public static native void onNativeSurfaceDestroyed();
    public static native void setDisplayRefreshRate(float hz);

    /** Blocks until the VM stops. Run it on its own thread. Returns false if the boot failed. */
    public static native boolean runVMThread(String path);
    public static native void pause();
    public static native void resume();
    public static native void setOutputPauseSuppressed(boolean suppressed);
    public static native void setAppBackgrounded(boolean backgrounded);
    public static native void shutdown();
    public static native boolean hasActiveVM();

    public static native String getLastBootError();
    public static native int getLastBootResult();

    // ---------------------------------------------------------------- BIOS / disc info

    public static native BiosInfo getBiosInfoFromFd(int fd);
    public static native boolean isPs1BiosFromFd(int fd);
    public static native String getGameTitle(String path);
    public static native String getGameSerial();

    // ---------------------------------------------------------------- input

    /** index = Android KeyEvent code or 110..123 stick axis / 200 analog; range 1..32767 or 0 = full. */
    public static native void setPadButton(int index, int range, boolean pressed);
    public static native void setPadVibration(boolean enabled);
    public static native void resetKeyStatus();

    // ---------------------------------------------------------------- performance / display

    public static native float getFPS();
    public static native float getVPS();
    public static native float getInternalFPS();
    public static native float getEmuSpeedPercent();
    public static native float getAverageFrameTime();
    public static native float getNominalFrameRate();
    public static native boolean isHardwareRenderer();
    public static native int getPresentedFrameCount();
    public static native void setAspectRatio(int type);
    public static native void setNominalSpeed(int percent);
    public static native void speedhackLimitermode(int value);
    public static native void speedhackEecyclerate(int value);
    public static native void speedhackEecycleskip(int value);

    // ---- save states, fast-forward, live graphics, memory cards (same signatures as ARMSX2) ----
    public static native boolean saveStateToSlot(int slot);
    public static native boolean loadStateFromSlot(int slot);
    /** Fast-forward scalar for Turbo mode (speedhackLimitermode(1)); 0.05..10.0. */
    public static native void setTurboScalar(float scalar);
    public static native void renderUpscalemultiplier(float value);
    public static native void renderSoftware();
    public static native void renderOpenGL();
    public static native void renderVulkan();
    public static native boolean createMemoryCard(String name, int type, int fileType);
    public static native boolean isMemoryCard(String name);

    // ---------------------------------------------------------------- callbacks from native code
    // Resolved by name/signature in Java_..._NativeApp_initialize; do not rename or change them.

    public static void vmSetPaused(boolean paused) {
        Listener l = sListener;
        if (l != null) {
            try { l.onVmPaused(paused); } catch (Throwable ignored) { }
        }
    }

    public static void onPadRumble(int pad, int largeMotor, int smallMotor) {
        // Called from the IOP thread with no exception check: nothing may escape.
        // Rumble output is not wired in AetherV yet; the callback just has to exist and be safe.
        if (!sRumbleEnabled) return;
    }

    public static void playSound(String path) { /* achievement sounds: not used by AetherV */ }

    public static void onAutoTuneCommitted(String serial, String section, String key, String value) { }

    public static void onAutoTuneDisplayScale(int value) { }

    public static void onEyeToyCameraWanted() { }

    /** content:// URI -> detached read-only fd, used by the core to open ISOs/BIOS picked via SAF. */
    public static int openContentUri(String uriString) {
        Context context = getContext();
        if (context != null) {
            ContentResolver resolver = context.getContentResolver();
            try {
                ParcelFileDescriptor pfd = resolver.openFileDescriptor(Uri.parse(uriString), "r");
                if (pfd != null) return pfd.detachFd();
            } catch (Exception e) {
                Log.e(TAG, "openContentUri failed: " + e);
            }
        }
        return -1;
    }

    public static String[] findSiblingChds(String uriString) {
        return new String[0];
    }

    public static boolean createDirectoryPath(String path) {
        if (path == null || path.isEmpty()) return false;
        try {
            File dir = new File(path);
            if (dir.isDirectory()) return true;
            dir.mkdirs();
            return dir.isDirectory();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean createFilePath(String path) {
        if (path == null || path.isEmpty()) return false;
        try {
            File file = new File(path);
            if (file.isFile()) return true;
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory()) parent.mkdirs();
            return file.createNewFile() || file.isFile();
        } catch (Throwable t) {
            return false;
        }
    }
}
