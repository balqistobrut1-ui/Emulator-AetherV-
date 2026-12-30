import pathlib
import subprocess
import sys
import tempfile
import unittest


class Pcsx2CorePatchScriptTest(unittest.TestCase):
    def test_initializes_sdl_jni_and_loads_pnach_before_vm_execution(self):
        sdl_text = """JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved)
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
        native_text = """JNIEXPORT jboolean JNICALL Java_com_androsx2_demo_NativeApp_runVMThread(JNIEnv *env, jclass clazz, jstring path) {
        if (VMManager::Initialize(boot_params))
        {

            //////
            // VMManager::ReloadPatches(true);
            //////

            VMState _vmState = VMState::Running;
"""
        script = pathlib.Path(__file__).resolve().parents[1] / "scripts" / "patch-pcsx2-core.py"
        with tempfile.TemporaryDirectory() as directory:
            root = pathlib.Path(directory)
            sdl = root / "3rdparty/SDL2/src/core/android/SDL_android.c"
            native = root / "native-lib.cpp"
            sdl.parent.mkdir(parents=True)
            sdl.write_text(sdl_text, encoding="utf-8")
            native.write_text(native_text, encoding="utf-8")

            subprocess.run([sys.executable, str(script), str(root)], check=True)

            patched_sdl = sdl.read_text(encoding="utf-8")
            patched_native = native.read_text(encoding="utf-8")

        self.assertIn("Android_JNI_CreateKey_once();", patched_sdl)
        self.assertIn("Android_JNI_SetEnv(env);", patched_sdl)
        self.assertIn("VMManager::ReloadPatches(true);", patched_native)
        self.assertIn("before execution", patched_native)
        self.assertIn("Java_com_androsx2_demo_NativeApp_reloadPatches", patched_native)


if __name__ == "__main__":
    unittest.main()
