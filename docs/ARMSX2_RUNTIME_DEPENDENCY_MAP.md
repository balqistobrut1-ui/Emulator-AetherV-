# AetherV / ARMSX2 Runtime Dependency Map

This document extends the pinned runtime audit for ARMSX2 commit
`0a9a34bac53742fb165e7ac195b405614cdca51a`.

## Findings from source-level dependency inspection

### 1. `NativeApp` is not standalone

The upstream Java bridge imports and directly references:

- `com.armsx2.BiosInfo` — JNI return type for BIOS inspection.
- `com.armsx2.EmuState` — VM state enum used by Java-side pause callbacks.
- `com.armsx2.runtime.MainActivityRuntime` — static runtime callbacks and state.
- Android `Context`, `ContentResolver`, `ParcelFileDescriptor`, `Surface`, `Handler`, and vibration/input APIs.
- `ContentChdFiles` — helper for finding sibling CHD files through SAF.

Its static initializer loads `libemucore.so`. A missing binary is recorded as `hasNoNativeBinary`; this does not make the runtime usable.

### 2. Minimum runtime callbacks that must be replaced or adapted

The bridge calls these methods on `MainActivityRuntime`:

- `currentInitDataRoot()`
- `biosFolderPosix()`
- `isVmStopInProgress()`
- `eState.getValue()/setValue()` (Compose state)
- `onVmRunning()`

The first two are initialization policy and can be replaced by an AetherV-owned runtime configuration provider. The stop/state/VM-running callbacks are lifecycle integration and must be replaced with AetherV-owned state callbacks; importing the upstream Activity runtime would drag in a large UI/activity dependency graph.

`NativeApp.vmSetPaused(boolean)` posts to the Android main looper, rejects stale callbacks during shutdown, updates the upstream state holder, and calls `onVmRunning()` after resume. AetherV must preserve the main-thread dispatch and stale-callback guard, but should publish to its own ViewModel/state holder.

### 3. Native-to-Java SAF and filesystem callbacks

The Java bridge exposes callbacks used by native code:

- `findSiblingChds(uriString)` — resolves sibling CHD files with `ContentChdFiles`.
- `openContentUri(uriString)` — opens a SAF URI with `ContentResolver.openFileDescriptor`, then returns `detachFd()` so native owns the descriptor.
- `createDirectoryPath(path)` and `createFilePath(path)` — Java filesystem fallbacks for Android storage behavior.

This is important for AetherV: the current library stores game selections as persisted SAF URI strings. That representation can be compatible with the upstream bridge, provided AetherV preserves read permission grants and ports the exact native callback class/method signatures expected by the pinned core. Passing a display name or a fabricated filesystem path is not equivalent.

### 4. Surface contract

`EmulationSurface` is a `SurfaceView` wrapper. It forwards a valid holder surface and dimensions to `NativeApp.onNativeSurfaceChanged`, and forwards destruction to `onNativeSurfaceDestroyed()`. It also pushes display refresh-rate and output-scale information. AetherV can host a `SurfaceView` inside Compose with AndroidView, but must not call surface-destroyed merely because the UI composable recomposed.

### 5. MainActivityRuntime is too broad to port wholesale

The pinned runtime is an Activity and contains game launch orchestration, settings application, input dispatch, overlays, lifecycle, pause/resume, autosave, error reporting, and app-specific UI state. Copying it into AetherV would replace or conflict with AetherV's Compose frontend and introduce a large dependency tree.

Recommended boundary:
- Port/adapt only the native callback contract and small runtime services.
- Keep AetherV's library, SAF permissions, Compose screens, controller overlay, settings persistence, and ViewModel.
- Create an AetherV runtime coordinator that owns one serialized VM lifecycle.
- Keep the upstream package/class names required by JNI if the native binary looks them up by exact JNI symbol. Confirm this from the native source before renaming or relocating the bridge class.

## AetherV-specific gaps confirmed

- Current `Ps2NativeBridge.kt` imports `com.virtualapplications.play.*` and calls Play! APIs.
- Current Gradle config builds target `Play` and packages Play! assets.
- Current `PlayBootPath` rewrites content URIs specifically for Play!'s URI parser. Do not reuse that transformed string for ARMSX2; ARMSX2's `openContentUri` expects a valid Android `content://` URI.
- Current SAF helper already persists read grants, which is useful for ARMSX2, but its game-format allowlist and URI handling must be checked against actual upstream-supported formats.
- AetherV currently has no verified `libemucore.so` packaging or upstream Java runtime classes.

## Safe implementation sequence

1. Inspect pinned native JNI registration/callback lookups and enumerate exact Java class/method signatures required by `libemucore.so`.
2. Port the smallest bridge/support classes under the exact package names required by JNI, replacing references to upstream Activity state with AetherV-owned callbacks.
3. Port the minimal CHD/SAF and filesystem helpers required by native callbacks.
4. Add a dedicated serialized worker for blocking `runVMThread(path)`.
5. Add a SurfaceView host and lifecycle bridge that forwards create/change/destroy correctly.
6. Only then switch the Android build from the Play! target to the complete ARMSX2 Android native target and package all required runtime libraries/assets.
7. Verify the APK contents and perform physical-device boot tests.

Do not add a fake ARMSX2 adapter that returns success without calling a real core. Do not remove the Play! path until the ARMSX2 runtime passes first-boot and lifecycle tests.


## JNI callback contract confirmed in native source

The pinned `platforms/android/app/src/main/cpp/native-lib.cpp` confirms that the bridge class name is part of the native ABI:

`kr/co/iefriends/pcsx2/NativeApp`

During `NativeApp.initialize(...)`, native code caches a global reference to that class and resolves static methods by exact name/signature. The file-helper callbacks are resolved as:

- `openContentUri(Ljava/lang/String;)I`
- `createDirectoryPath(Ljava/lang/String;)Z`
- `createFilePath(Ljava/lang/String;)Z`
- `findSiblingChds(Ljava/lang/String;)[Ljava/lang/String;`

It also resolves callbacks including:

- `vmSetPaused(Z)V`
- `onPadRumble(III)V`
- `playSound(Ljava/lang/String;)V`
- `onAutoTuneCommitted(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V`
- `onAutoTuneDisplayScale(I)V`
- `onEyeToyCameraWanted()V`

The full signature for each callback must be copied from the native `GetStaticMethodID` binding block, not inferred from its Java overload name. The runtime audit should treat the exact package/class path as fixed unless the native source is deliberately patched and rebuilt in lockstep.

**Critical consequence:** simply copying `NativeApp.java` into AetherV is insufficient. If AetherV changes its package name or omits a method that native code resolves, JNI callbacks/file access can fail at initialization or later runtime. AetherV should initially retain a compatibility bridge at the exact upstream package and class name, while routing state changes into AetherV-owned interfaces.
