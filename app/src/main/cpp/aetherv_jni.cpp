#include <jni.h>
#include <android/native_window_jni.h>
#include <android/log.h>

#define LOG_TAG "AetherVNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

static ANativeWindow* g_window = nullptr;
static bool g_bios_loaded = false;
static bool g_disc_loaded = false;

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
    LOGI("nativeInit backend=%d scale=%.2f ee=%d skip=%d mtvu=%d async=%d",
         backendCode, resolutionScale, eeCycleRate, cycleSkipMode, mtvuEnabled, asyncShader);
    return JNI_TRUE;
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
    g_bios_loaded = (biosFd >= 0);
    LOGI("nativeLoadBiosFd fd=%d", biosFd);
    return g_bios_loaded ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_hardware_Ps2NativeBridge_nativeBootDiscFd(
        JNIEnv*, jobject, jint discFd, jboolean isChd) {
    g_disc_loaded = (discFd >= 0);
    LOGI("nativeBootDiscFd fd=%d isChd=%d", discFd, isChd);
    // Connect Play! / PCSX2 core execution here
    return g_disc_loaded ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_example_hardware_Ps2NativeBridge_nativeSendInput(
        JNIEnv*, jobject,
        jint, jfloat, jfloat, jfloat, jfloat) {
}

JNIEXPORT jfloat JNICALL
Java_com_example_hardware_Ps2NativeBridge_nativeStepFrame(
        JNIEnv*, jobject, jint) {
    return 60.0f;
}

JNIEXPORT void JNICALL
Java_com_example_hardware_Ps2NativeBridge_nativeStop(JNIEnv*, jobject) {
    g_disc_loaded = false;
    g_bios_loaded = false;
}

}
