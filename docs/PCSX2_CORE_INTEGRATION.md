# AetherV native PS2 core integration

## Current runtime boundary

AetherV's `aetherv_ps2` library is still a frontend JNI shell. It does not contain EE/IOP/VU emulation, GS rendering, SPU2 audio, CDVD, or a VM execution loop. The JNI methods deliberately return failure until a real core is linked; a fixed FPS value is not reported as emulation.

The Kotlin boundary currently covers:
- native VM initialization and shutdown
- Android `Surface` handoff
- BIOS and disc file descriptors
- per-slot memory-card image attachment
- controller button/analog input
- PNACH cheat-file loading
- frame timing

The memory-card and PNACH methods currently reject requests in the stub library. They are contracts for the real-core adapter, not claims that a game is already reading cards or applying cheats.

## Candidate core audit

Candidate: `hugo94110/AndroSX2Core`

- Android port based on PCSX2 v1.7.2310.
- Builds `libemucore.so` and `libSDL2.so`.
- AArch64 / `arm64-v8a` only; documented minimum Android API is 26.
- Build instructions specify Android NDK r26.x.
- Uses the LGPL-3.0 derivative license and third-party components retain their own licenses.
- The bundled JNI layer targets `com.androsx2.demo.NativeApp`, so it is not binary-compatible with AetherV's `Ps2NativeBridge`.
- Its `LoadAllPatchesAndStuff(const Pcsx2Config& cfg)` hook is empty in the candidate source. PCSX2's underlying patch manager supports PNACH parsing, but the Android adapter still needs to configure the cheats directory and reload patches after game CRC discovery.
- The candidate's VM loop currently boots from a filesystem path, while AetherV uses Storage Access Framework URIs and file descriptors. A proper adapter must copy or expose content safely without assuming a raw path exists.

## Required integration work

1. Pin and vendor the exact upstream revision, preserve LGPL and all third-party notices, and include corresponding source for distributed binaries.
2. Build the core for `arm64-v8a` with NDK r26.x. Keep the existing x86_64 app ABI separate unless another core is provided.
3. Replace the candidate's Java package assumptions with an AetherV JNI adapter; do not rename AetherV's public Kotlin bridge blindly.
4. Implement a VM lifecycle that accepts SAF-backed disc/BIOS descriptors, owns their lifetime, and shuts down cleanly.
5. Connect Android surface creation, resize, destruction, and renderer thread ownership.
6. Connect touch/gamepad input to PCSX2 PAD input and route audio through the Android audio backend.
7. Mount both configured memory-card images before VM initialization and verify the guest sees slot 1/2.
8. Configure the PNACH directory using the running game's CRC, load patches after CRC discovery, and support reload/enable state.
9. Add real end-to-end tests: boot a known homebrew ELF, render frames, produce audio, read/write a memory-card save, and verify a known cheat changes guest memory.

## Release gate

Do not mark AetherV as a working PS2 emulator until a real game boots and all required runtime paths above are verified on an Android ARM64 device. UI previews and JNI stubs do not satisfy this gate.
