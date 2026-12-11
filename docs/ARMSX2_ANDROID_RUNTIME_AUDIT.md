# ARMSX2 Android Runtime Audit

Pinned upstream source:
- Repository: https://github.com/ARMSX2/ARMSX2
- Commit: `0a9a34bac53742fb165e7ac195b405614cdca51a`
- Android package containing the native bridge: `kr.co.iefriends.pcsx2`
- Native shared library loaded by upstream: `libemucore.so`

## Confirmed upstream entry points

The pinned `platforms/android/app/src/main/java/kr/co/iefriends/pcsx2/NativeApp.java` declares these native entry points:

- `initialize(String path, String biosFolder, int apiVer)`
- `runVMThread(String path)` — returns only when the VM session exits; it must run on a dedicated worker thread.
- `pause()`, `resume()`, `shutdown()`, `hasActiveVM()`
- `onNativeSurfaceCreated()`, `onNativeSurfaceChanged(Surface, int, int)`, `onNativeSurfaceDestroyed()`
- `setSetting(section, key, type, value)`, `commitSettings()`
- `renderOpenGL()`, `renderVulkan()`, `renderAuto()`, `renderSoftware()`
- `getLastBootError()`, `getLastBootResult()`
- Save-state, memory-card, input, audio, performance and game-metadata methods are also exposed.

The class static initializer calls `System.loadLibrary("emucore")`. The upstream Android CMake target is named `emucore`; it is not the existing AetherV `libPlay.so`.

## Runtime initialization contract

Upstream `NativeApp.initializeOnce(Context)` is not just a wrapper around the native initializer. It:
1. Stores an application context reference.
2. Resolves an app-owned external-files/data directory.
3. Reads the data root pinned by `MainActivityRuntime.currentInitDataRoot()`.
4. Resolves the configured BIOS folder through `MainActivityRuntime.biosFolderPosix()`.
5. Calls native `initialize(dataPath, biosFolder, SDK_INT)`.
6. Applies pending host overrides.

The upstream `MainActivityRuntime` owns additional lifecycle and boot policy. It configures settings before calling `runVMThread(path)`, handles boot errors, manages pause/resume/background state, and calls `shutdown()`. The emulation call blocks until the VM exits.

The upstream `EmulationSurface` forwards surface changes to `onNativeSurfaceChanged(surface, width, height)` and destruction to `onNativeSurfaceDestroyed()`. AetherV must preserve this distinction.

## Integration implications for AetherV

- Do not replace the existing Play! JNI symbols with guessed ARMSX2 symbols. The package/class names and method signatures differ.
- Do not call `runVMThread()` on the Android main/UI thread.
- Do not assume `NativeApp.initializeOnce()` can be copied alone. Its runtime dependencies on `MainActivityRuntime`, BIOS/data-root policy, and other `com.armsx2.*` classes must be accounted for.
- Do not copy upstream `MainActivity` wholesale. Keep AetherV's Compose frontend, but port or adapt the minimal runtime services that the native core actually requires.
- Preserve surface create/change/destroy semantics and serialize VM lifecycle transitions.
- AetherV's SAF URI handling must be audited against the upstream path/FD handling before game paths are passed to `runVMThread()`.
- Package `libemucore.so` and every required Android runtime dependency for `arm64-v8a`. A successful native-core CMake probe alone does not prove the APK contains a loadable runtime.
- Keep BIOS user-supplied. Do not bundle copyrighted BIOS files.

## Next implementation gates

1. Inventory the upstream runtime dependencies referenced by `MainActivityRuntime`, `EmulationSurface`, and `NativeApp`.
2. Compare those dependencies with AetherV's current Gradle dependencies, manifest, storage model and lifecycle.
3. Define an AetherV-owned engine interface with initialize, boot, surface, input, pause/resume, shutdown and error reporting.
4. Implement the adapter only after the required upstream runtime classes and native libraries can be packaged without importing the upstream Activity/UI.
5. Build the complete AetherV APK, inspect its packaged `lib/arm64-v8a` contents, then test initialization and game boot on a physical device.

## Current verified status

This audit confirms the upstream JNI/runtime contract. It does not claim that AetherV has linked `libemucore.so`, packaged the full runtime, or booted a PS2 game through ARMSX2.
