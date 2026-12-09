#include <jni.h>
#include <android/native_window_jni.h>
#include <android/log.h>

#define LOG_TAG "AetherVNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

static ANativeWindow* g_window = nullptr;

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_example_hardware_Ps2NativeBridge_nativeInit(
        JNIEnv*, jobject,
        jint backendCode,
        jfloat resolutionScale,
        jint eeCycleRate,
        jint cycleSkipMode,
        jboolean mtvuEnabled,
        jboolean asyncShader) {
    LOGI("nativeInit requested backend=%d scale=%.2f ee=%d skip=%d mtvu=%d async=%d",
         backendCode, resolutionScale, eeCycleRate, cycleSkipMode, mtvuEnabled, asyncShader);
    LOGI("PS2 core is not linked yet; refusing to report a successful initialization");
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
        JNIEnv*, jobject, jint biosFd) {
    LOGI("External BIOS request fd=%d ignored: Play! uses built-in HLE BIOS", biosFd);
    return JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_hardware_Ps2NativeBridge_nativeBootDiscFd(
        JNIEnv*, jobject, jint discFd, jboolean isChd) {
    LOGI("Disc boot refused fd=%d isChd=%d: no PS2 execution core is linked", discFd, isChd);
    return JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_example_hardware_Ps2NativeBridge_nativeSendInput(
        JNIEnv*, jobject,
        jint, jfloat, jfloat, jfloat, jfloat) {
    // Input is intentionally ignored until a real emulator core is connected.
}

JNIEXPORT jfloat JNICALL
Java_com_example_hardware_Ps2NativeBridge_nativeStepFrame(
        JNIEnv*, jobject, jint) {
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
