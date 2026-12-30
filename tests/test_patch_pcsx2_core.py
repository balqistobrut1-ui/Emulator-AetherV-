import pathlib
import subprocess
import sys
import tempfile
import unittest


class Pcsx2CorePatchScriptTest(unittest.TestCase):
    def test_initializes_sdl_jni_thread_key_in_onload(self):
        source_text = """JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved)
{
    JNIEnv *env = NULL;
    mJavaVM = vm;
    if ((*mJavaVM)->GetEnv(mJavaVM, (void **)&env, JNI_VERSION_1_4) != JNI_OK) {
        __android_log_print(ANDROID_LOG_ERROR, "SDL", "Failed to get JNI Env");
        return JNI_VERSION_1_4;
    }

    //    register_methods(env, "com/example/SDLActivity", methods, 1);
    return JNI_VERSION_1_4;
}
"""
        script = pathlib.Path(__file__).resolve().parents[1] / "scripts" / "patch-pcsx2-core.py"
        with tempfile.TemporaryDirectory() as directory:
            source = pathlib.Path(directory) / "SDL_android.c"
            source.write_text(source_text, encoding="utf-8")
            subprocess.run([sys.executable, str(script), str(source)], check=True)
            patched = source.read_text(encoding="utf-8")

        self.assertIn("Android_JNI_CreateKey_once();", patched)
        self.assertIn("Android_JNI_SetEnv(env);", patched)
        self.assertIn("AetherV uses NativeApp directly instead of SDLActivity", patched)


if __name__ == "__main__":
    unittest.main()
