#!/usr/bin/env python3
"""Apply AetherV Android JNI and PNACH startup fixes to the pinned PCSX2 source."""
from pathlib import Path
import sys


def patch_sdl_jni(source: Path) -> None:
    text = source.read_text(encoding="utf-8")
    anchor = "JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved)"
    if anchor not in text:
        raise SystemExit("SDL_android.c JNI_OnLoad definition not found")

    before, after = text.split(anchor, 1)
    needle = """    if ((*mJavaVM)->GetEnv(mJavaVM, (void **)&env, JNI_VERSION_1_4) != JNI_OK) {
        __android_log_print(ANDROID_LOG_ERROR, "SDL", "Failed to get JNI Env");
        return JNI_VERSION_1_4;
    }

"""
    if needle not in after:
        raise SystemExit("Expected SDL JNI_OnLoad initialization block not found")

    onload_body = after.split("//    register_methods", 1)[0]
    if "Android_JNI_CreateKey_once();" in onload_body:
        raise SystemExit("SDL JNI thread key is already initialized in JNI_OnLoad")

    replacement = needle + """    /* AetherV uses NativeApp directly instead of SDLActivity. */
    Android_JNI_CreateKey_once();
    Android_JNI_SetEnv(env);

"""
    source.write_text(before + anchor + after.replace(needle, replacement, 1), encoding="utf-8")


def patch_pnach_startup(source: Path) -> None:
    text = source.read_text(encoding="utf-8")
    needle = """        if (VMManager::Initialize(boot_params))
        {

            //////
            // VMManager::ReloadPatches(true);
            //////

            VMState _vmState = VMState::Running;
"""
    replacement = """        if (VMManager::Initialize(boot_params))
        {
            // Load CRC-matched PNACH patches after VM initialization and before execution.
            VMManager::ReloadPatches(true);

            VMState _vmState = VMState::Running;
"""
    if needle not in text:
        if "VMManager::ReloadPatches(true);" in text:
            raise SystemExit("PNACH reload already appears in native-lib.cpp; review the source before continuing")
        raise SystemExit("Expected PCSX2 VM boot block not found in native-lib.cpp")
    source.write_text(text.replace(needle, replacement, 1), encoding="utf-8")


def main() -> None:
    if len(sys.argv) != 2:
        raise SystemExit("Usage: patch-pcsx2-core.py <AndroSX2Core-root>")
    root = Path(sys.argv[1])
    patch_sdl_jni(root / "3rdparty/SDL2/src/core/android/SDL_android.c")
    patch_pnach_startup(root / "native-lib.cpp")


if __name__ == "__main__":
    main()
