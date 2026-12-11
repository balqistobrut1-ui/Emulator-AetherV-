# AetherV PS2 feature parity roadmap

## Product target

AetherV should become a capable Android PS2 emulator with the depth of configuration users expect from AetherSX2 and PCSX2, while keeping AetherV's own library, Compose interface, controller editor and per-game settings.

This is a staged engineering target, not a claim that the current build already has these capabilities. The app currently has a Play!-oriented Kotlin/JNI bridge; the ARMSX2 work in the migration branch is a native-core build probe and does not yet mean the Android app is running PCSX2.

## Engine direction

- Use the pinned ARMSX2 Android integration as the first candidate for the PCSX2-derived ARM64 execution core.
- Keep the engine behind an AetherV-owned interface. UI code must not call upstream ARMSX2 classes directly.
- Keep Play! available behind a temporary engine implementation until ARMSX2 passes boot, graphics, audio, input, save-state and shutdown tests.
- Do not copy the whole upstream Activity or replace the Compose frontend. Adapt only the native/runtime boundary that AetherV needs.
- Preserve upstream GPL-3.0 notices and make corresponding source available when distributing derivative builds.

## User-facing feature goals

### Compatibility and game library
- Import disc images through Android Storage Access Framework without losing persisted URI permissions.
- Support the formats supported by the selected upstream engine, verified by tests rather than UI labels alone.
- Show per-game serial/title, cover, region, file format, play time and last-played metadata when available.
- Report actionable boot errors: unreadable image, unsupported format, missing BIOS, invalid disc, renderer initialization failure and core crash.
- Keep a compatibility/status record per game: not tested, boots, playable, minor issues, major issues.

### Graphics
- Expose only renderers actually compiled and available on the device: Vulkan and OpenGL ES.
- Provide internal resolution scale, aspect ratio, widescreen patches, texture filtering, mipmapping, blending accuracy, hardware download/readback options and frame limiter when supported by the engine.
- Add per-game overrides and a reset-to-global-default action.
- Detect Vulkan capability at runtime and fall back only with a visible explanation. Never label a renderer as active when initialization failed.
- Keep conservative defaults for Mali/low-end devices; renderer choice and upscaling must be benchmarked on real hardware.

### Performance
- Add presets such as Safe, Balanced and Fast, but map each preset to documented engine settings.
- Expose EE cycle rate/underclock, cycle skipping and MTVU only if the integrated core supports them.
- Show FPS, frame time, speed percentage, renderer, resolution scale and thermal/performance warnings in an optional overlay.
- Avoid promising full speed for every title. Performance varies by game, device, driver and thermal state.

### Audio
- Add audio synchronization, latency/buffer and time-stretch options only where the core exposes them.
- Verify SPU2 output, pause/resume behavior and clean audio shutdown.
- Avoid claiming audio support based only on a successful native link.

### Controls
- Retain touch overlay layout editor, opacity, scale, haptics and per-game layouts.
- Add complete controller mapping for gamepads, analog axes, triggers, dead zones and vibration where supported.
- Support controller profiles and hotkey combinations without swallowing Android system navigation.

### Saves and system
- Verify in-game memory-card creation, selection, import/export and safe writes.
- Implement save states only through the core's real serialization API. Include slot metadata and compatibility warnings across engine versions.
- Provide BIOS selection and validation according to the core's requirements. Do not bundle copyrighted BIOS files.
- Add per-game configuration and patch management only after the engine API is connected and validated.

## Integration milestones and acceptance gates

1. **Native core build** — build the pinned ARMSX2 target for arm64-v8a in CI; inspect ELF architecture and all required shared-library dependencies.
2. **Android packaging** — package the core and its runtime dependencies into the APK; verify installation and System.loadLibrary on a physical ARM64 device.
3. **Engine adapter** — define AetherV-owned lifecycle calls for initialize, attach/detach Surface, open disc, pause, resume, input, stop and error reporting. JNI signatures must match the actual upstream API.
4. **First boot** — boot a legally obtained test image with a user-supplied compatible BIOS if required; capture logcat and verify GS frames.
5. **Runtime parity** — verify audio, controller input, pause/resume, rotation/activity lifecycle and clean shutdown.
6. **Settings parity** — connect each visible graphics/performance/audio setting to a real engine setting, with read-back or runtime confirmation where possible.
7. **Persistence** — verify memory cards, save states and per-game profiles across app restarts.
8. **Device validation** — test Vulkan and OpenGL ES separately on Adreno and Mali devices, including low-memory and thermal-throttling cases.
9. **Engine cutover** — make ARMSX2 the default only after the above gates pass. Keep a rollback path until release validation is complete.

## Initial device test matrix

- ARM64 Android device with Adreno GPU: Vulkan and OpenGL ES.
- ARM64 Android device with Mali GPU: Vulkan and OpenGL ES.
- Lower-midrange device: safe preset, thermal stability and frame pacing.
- Higher-end device: upscaling, renderer accuracy and performance ceiling.

The Redmi 12 / Helio G88 class should be treated as a compatibility and low-end performance test target, not as proof that demanding PS2 titles will run at full speed.

## Current known gaps

- The current app bridge still imports Play! classes and calls Play! JNI methods.
- The current aetherv_jni.cpp contains placeholder methods that explicitly refuse to boot a disc.
- The app's CMake and Gradle configuration still targets the Play! shared library.
- The ARMSX2 workflow is a standalone native-core probe. It does not yet package the core into AetherV or build a working emulator APK.
- The upstream ARMSX2 Android runtime uses its own Java/JNI integration. The pinned runtime audit is documented in [ARMSX2_ANDROID_RUNTIME_AUDIT.md](ARMSX2_ANDROID_RUNTIME_AUDIT.md). It confirms `NativeApp` loads `libemucore.so`, owns initialization and VM lifecycle entry points, and depends on upstream runtime policy beyond the Java class itself. AetherV must port/adapt that runtime boundary before writing the adapter.

## Definition of done

A feature is complete only when it is connected to the native engine, survives lifecycle transitions, has an error path, and has been exercised on a physical device. A settings switch or a successful CMake build by itself is not feature completion.
