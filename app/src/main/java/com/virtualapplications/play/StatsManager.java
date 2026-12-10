package com.virtualapplications.play;

/** Exposes Play!'s real GS frame counter for the in-game performance HUD. */
public final class StatsManager {
    static {
        System.loadLibrary("Play");
    }

    private StatsManager() {}

    public static native int getFrames();
    public static native int getDrawCalls();
    public static native void clearStats();
    public static native boolean isProfiling();
    public static native String getProfilingInfo();
}
