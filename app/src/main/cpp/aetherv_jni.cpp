#include <jni.h>
#include <android/native_window_jni.h>
#include <android/log.h>

#define LOG_TAG "AetherVNative"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// This library is only the AetherV JNI placeholder. It is NOT a PS2 emulator.
// Do not report successful BIOS/disc loading or synthetic frame rates until the
// ARM64 PCSX2/ARMSX2 core is linked and its VM lifecycle is implemented.

static ANativeWindow* g_window = nullptr;

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_example_hardware_Ps2NativeBridge_nativeInit(
        JNIEnv*, jobject,
        jint, jfloat, jint, jint, jboolean, jboolean) {
    LOGE("PS2 core unavailable: ARMSX2/PCSX2 engine has not been integrated.");
    return JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_example_hardware_Ps2NativeBridge_nativeSetSurface(
        JNIEnv* env, jobject, jobject surface) {
    if (g_window != nullptr) {
        ANativeWindow_release(g_window);
        g_window = nullptr;
    }
    if (surface != nullptr) {
        g_window = ANativeWindow_fromSurface(env, surface);
    }
}

JNIEXPORT jboolean JNICALL
Java_com_example_hardware_Ps2NativeBridge_nativeLoadBiosFd(
        JNIEnv*, jobject, jint) {
    LOGE("BIOS load rejected: no PS2 core is linked.");
    return JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_hardware_Ps2NativeBridge_nativeBootDiscFd(
        JNIEnv*, jobject, jint, jboolean) {
    LOGE("Disc boot rejected: no PS2 core is linked.");
    return JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_example_hardware_Ps2NativeBridge_nativeSendInput(
        JNIEnv*, jobject, jint, jfloat, jfloat, jfloat, jfloat) {
    // Input forwarding will be implemented against the core's Pad subsystem.
}

JNIEXPORT jfloat JNICALL
Java_com_example_hardware_Ps2NativeBridge_nativeStepFrame(
        JNIEnv*, jobject, jint) {
    // Zero means no emulation frame was executed. Never return fabricated 60 FPS.
    return 0.0f;
}

JNIEXPORT void JNICALL
Java_com_example_hardware_Ps2NativeBridge_nativeStop(JNIEnv*, jobject) {
    if (g_window != nullptr) {
        ANativeWindow_release(g_window);
        g_window = nullptr;
    }
}

}
