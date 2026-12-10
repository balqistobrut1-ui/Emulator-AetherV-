# ARMSX2 / PCSX2 engine migration

## Decision

AetherV will evaluate **ARMSX2 as the Android ARM64 integration layer**, with its PCSX2-derived emulation core, instead of treating upstream desktop PCSX2 as a drop-in Android library.

- PCSX2 is the emulation technology/core lineage: EE, IOP, VU0/VU1, GS, CDVD and SPU2.
- ARMSX2 is the Android/ARM64-oriented fork and provides an Android JNI/frontend layer, Android surface handling, input plumbing and Android-specific renderer/audio integration.
- AetherV remains the frontend. Its Compose UI, library/database, touch controls and settings screens must be preserved.

## Pinned source

- Repository: https://github.com/ARMSX2/ARMSX2
- Pinned commit: `0a9a34bac53742fb165e7ac195b405614cdca51a`
- License: GPL-3.0

The source is added as `third_party/ARMSX2` so the build is reproducible. Do not float this dependency to the moving `master` branch in CI.

## Migration status

This commit only stages and pins the upstream source. It does **not** claim that AetherV is already running ARMSX2, and it intentionally does not replace the currently integrated Play! path yet.

The pinned Android CMake entry point is:

`third_party/ARMSX2/platforms/android/app/src/main/cpp/CMakeLists.txt`

The upstream CMake file currently carries a note that its refactored Android wiring has not yet been compiled against a real Android NDK. Therefore the next gate is a standalone ARM64 NDK configure/build of the pinned core before wiring it into AetherV's app target. Do not delete the existing Play! path until that gate passes.

## Required integration gates

1. Build the pinned ARMSX2 Android native target with the repository's Android NDK and CMake versions.
2. Confirm the produced shared library and all required runtime libraries are packaged for `arm64-v8a`.
3. Add a minimal JNI/Kotlin adapter for initialization, VM boot, surface lifecycle, input, pause/resume and shutdown. Do not copy the entire upstream Activity/runtime stack into AetherV.
4. Adapt AetherV's SAF game URI handling to a stable readable file path or supported file descriptor flow. Never pass an integer FD as if it were a path.
5. Wire real renderer settings (OpenGL/Vulkan) to the native settings layer. A UI toggle alone is not renderer support.
6. Verify BIOS handling, ISO/CHD loading, GS output, SPU2 audio, controller input and clean shutdown on a physical ARM64 device.
7. Only after those checks pass, switch the app from Play! to ARMSX2 and remove the old engine dependency.

## GPU compatibility

Keep renderer selection explicit and report initialization failures to the UI. Test Vulkan and OpenGL independently. Mali support must be established from the actual device/driver path and runtime logs; do not infer it from an Adreno-only custom-driver path.

## Licensing

ARMSX2 is GPL-3.0. Preserve upstream copyright and license files, keep source changes available as required by GPL-3.0, and review distribution obligations before publishing APKs.
