#!/usr/bin/env python3
"""Apply AetherV's Android JNI thread setup fix to the pinned SDL2 source."""
from pathlib import Path
import sys

source = Path(sys.argv[1])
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

if "Android_JNI_CreateKey_once();" in after[:after.index("//    register_methods")]:
    raise SystemExit("SDL JNI thread key is already initialized in JNI_OnLoad")

replacement = needle + """    /* AetherV uses NativeApp directly instead of SDLActivity. */
    Android_JNI_CreateKey_once();
    Android_JNI_SetEnv(env);

"""
after = after.replace(needle, replacement, 1)
source.write_text(before + anchor + after, encoding="utf-8")
