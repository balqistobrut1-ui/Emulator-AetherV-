package com.androsx2.demo;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.view.Surface;

import java.io.File;
import java.lang.ref.WeakReference;

/**
 * JNI contract expected by the AndroSX2Core PCSX2 Android port.
 * Load libSDL2.so and libemucore.so before calling any native method.
 */
public final class NativeApp {
    private static WeakReference<Context> contextReference;
    private static boolean initialized;

    private NativeApp() {}

    public static synchronized boolean initializeOnce(Context context) {
        if (initialized) return true;
        try {
            Context appContext = context.getApplicationContext();
            contextReference = new WeakReference<>(appContext);
            SDLControllerManager.nativeSetupJNI();
            SDLControllerManager.initialize();
            SDLControllerManager.pollInputDevices();
            File dataDirectory = appContext.getFilesDir();
            initialize(dataDirectory.getAbsolutePath(), Build.VERSION.SDK_INT);
            initialized = true;
            return true;
        } catch (Throwable error) {
            initialized = false;
            return false;
        }
    }

    public static boolean isInitialized() {
        return initialized;
    }

    public static Context getContext() {
        return contextReference != null ? contextReference.get() : null;
    }

    /** Called from PCSX2's FileSystem::OpenFDFileContent JNI path. */
    public static int openContentUri(String uriString) {
        Context context = getContext();
        if (context == null || uriString == null) return -1;
        ContentResolver resolver = context.getContentResolver();
        try (ParcelFileDescriptor descriptor =
                     resolver.openFileDescriptor(Uri.parse(uriString), "r")) {
            return descriptor != null ? descriptor.detachFd() : -1;
        } catch (Exception ignored) {
            return -1;
        }
    }

    public static native void initialize(String dataPath, int apiVersion);
    public static native boolean runVMThread(String discUri);
    public static native String getGameSerial();
    public static native float getFPS();

    public static native void setPadButton(int key, int range, boolean pressed);
    public static native void resetKeyStatus();

    public static native void setDefaultRenderer(int renderer);
    public static native void setAspectRatio(int type);
    public static native void speedhackEecyclerate(int value);
    public static native void speedhackEecycleskip(int value);
    public static native void renderUpscalemultiplier(float value);
    public static native void setEnableFastBoot(boolean enabled);
    public static native void setEnableWideScreenPatches(boolean enabled);

    public static native void setEnablePatches(boolean enabled);
    public static native void setEnableCheats(boolean enabled);
    public static native void reloadPatches();

    public static native void setMemoryCardEnabled(int slot, boolean enabled);
    public static native void setMemoryCardPath(int slot, String path);

    public static native void onNativeSurfaceChanged(Surface surface, int width, int height);
    public static native void onNativeSurfaceDestroyed();

    public static native void pause();
    public static native void resume();
    public static native void shutdown();
}
