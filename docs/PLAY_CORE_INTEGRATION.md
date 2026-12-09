# Play! Core Integration Notes

## Current state

AetherV currently builds only `aetherv_ps2` from `aetherv_jni.cpp`. That JNI file is a placeholder and does not execute PS2 instructions. The placeholder now refuses to report a successful boot.

## Upstream Android architecture

The upstream Play! Android target is built from `Source/ui_android/CMakeLists.txt` and links:
- `PlayCore` for EE/IOP/GS emulation.
- `gsh_opengl` and `gsh_vulkan` for Android rendering.
- `ui_shared` for shared UI/runtime support.
- Android `OpenSLES` audio via `SH_OpenSL.cpp`.

Its Android JNI entry points are in `Source/ui_android/NativeInterop.cpp`. The relevant lifecycle is:
1. `createVirtualMachine()`
2. `setupGsHandler(Surface)`
3. `bootDiskImage(String path)` or `loadElf(String path)`
4. `resumeVirtualMachine()` / `pauseVirtualMachine()`
5. `notifyPreferencesChanged()`
6. `pauseVirtualMachine()` before teardown

The native VM creates the Play! sound handler through `CSH_OpenSL::HandlerFactory` when audio output is enabled.

## Integration work still required

1. Vendor Play! at a pinned upstream commit and initialize all nested submodules (Dependencies, Framework, CodeGen, Nuanceur, libchdr, AltKit).
2. Adapt AetherV's CMake configuration to build the upstream Android target and its native dependencies for the selected Android ABIs.
3. Add a Kotlin adapter around Play!'s `com.virtualapplications.play.NativeInterop` API, without replacing AetherV's existing UI.
4. Bridge AetherV's SAF-selected game URI to a Play!-compatible readable path/stream. AetherV currently passes an open file descriptor; Play!'s public Android JNI boot method accepts a String path, so this mismatch must be solved deliberately rather than casting an FD into a path.
5. Map AetherV's controller state to Play!'s `InputManager` API.
6. Verify Surface lifecycle, VM pause/resume, audio output, and cleanup.
7. Build and test on arm64-v8a before declaring the core playable.

## Important compatibility notes

- Play! uses its built-in HLE BIOS. AetherV's external BIOS selection must not be treated as a required Play! BIOS input.
- Do not load both `aetherv_ps2` and `Play` and assume the existing AetherV JNI methods are now backed by Play!. The JNI signatures and lifecycle APIs are different.
- Do not mark a disc as booted until Play!'s VM has actually been created and the boot request has completed without an exception.
- Keep AetherV UI/layout/background unchanged.


## Integration work in AetherV

The Android app now configures Gradle externalNativeBuild to compile the upstream
`Source/ui_android` target named `Play` for `arm64-v8a`. The AetherV Kotlin
bridge forwards SAF content URIs through Play!'s ContentResolver JNI integration,
initializes the Play! VM, attaches its GS handler to AetherV's existing SurfaceView,
and forwards controller buttons/axes through Play!'s InputManager.

This is source integration only. A successful Android NDK build and on-device
boot test are still required before the app can be described as playable.
