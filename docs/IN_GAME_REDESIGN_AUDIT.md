# AetherV In-Game Redesign Audit

Audit target: `main` at `e9cae226fa3f18001fb848712aa27e1f741dec1b`
Working branch: `feature/ingame-cheat-controller-redesign`

## Confirmed findings

### Touch controller
- `VirtualDualShockOverlay.kt` applies one global `touchScale` and one global `touchOpacity` to every control.
- Position editing currently supports only four clusters: D-pad, face buttons, left stick, and right stick.
- Shoulder buttons and the center Select/Start controls do not have independent drag targets.
- `TouchLayoutEditorScreen.kt` exposes position dragging only; it has no control picker, per-control size/opacity controls, or group multi-select.
- The drag callback updates DataStore-backed settings for every drag event. This should be profiled and changed to keep pointer movement local during the gesture, then persist at a controlled cadence or on drag end.
- In-game pause controls also expose global size and opacity sliders, which explains why changing one value affects every control.

### In-game menu
- The pause UI is implemented in `PlaySessionScreen.kt`.
- It currently uses a dark, vertically scrolling Material 3 surface with tabs for controls, graphics, and save states.
- The redesign should retain existing actions and state handling while improving contrast, hierarchy, spacing, and touch target sizes.

### PS2 memory-card save import/export
- The current Room model has a `SaveStateEntity` for emulator save states, which is distinct from ordinary in-game PS2 memory-card saves.
- The current `MemoryCardEntity` stores only UI metadata (slot, name, capacity, used space, mounted flag). It has no backing image URI/path or import/export metadata.
- `Ps2NativeBridge.kt` exposes no memory-card mount, unmount, import, export, or directory-management JNI methods.
- The current native bridge is a placeholder, so a real memory-card manager cannot safely write imported saves into a running emulated card yet.
- Planned Save Data Manager: import/export raw PS2 save folders/files and supported archives; import/export full memory-card images (for example, PS2 memory-card image formats); inspect game serials such as SLES/SLUS/SCES/SCUS/SLES variants; preview save title/region where metadata is available; choose destination virtual card and preserve existing contents; create backups before replacement; reject unknown or mismatched formats instead of silently corrupting a card.
- Treat save folders, individual save packages, compressed archives, and full memory-card images as different import paths. Do not assume every file named with a serial is itself a complete PS2 save.
- Keep emulator save-state files separate from memory-card saves; they are not interchangeable.

### Native core and cheats
- `Ps2NativeBridge.kt` declares only init, surface, BIOS/disc, input, frame-step, and stop JNI methods. There is no cheat/patch API.
- `aetherv_jni.cpp` is currently a placeholder: `nativeBootDiscFd` only checks the descriptor, `nativeSendInput` is empty, and `nativeStepFrame` returns a fixed 60.0 value.
- The JNI source explicitly leaves a comment to connect a Play!/PCSX2 core. No bundled native core library appears in the tracked repository tree.
- Therefore a working CodeBreaker-style cheat runtime cannot be honestly implemented until a real PS2 core is integrated and its patch/cheat interface is identified. A UI-only cheat list would not apply cheats to a running game.

## Implementation sequence

0. Design and implement a real per-game PS2 Save Data Manager. Add SAF-based import/export, format detection, serial matching, virtual memory-card image persistence, backup/restore, and safe merge/replace behavior. Wire mounting and card I/O to the actual native core once integrated; never present metadata-only cards as functional memory cards.

1. Preserve `main`; work only on this feature branch.
2. Implement per-control layout metadata (position, scale, opacity) with migration defaults that preserve existing global settings.
3. Add individual selection and multi-select groups, including X/O/triangle/square, D-pad directions, Start/Select, shoulder buttons, and both analog sticks.
4. Make drag updates responsive by keeping transient gesture state local and persisting after the gesture, avoiding a DataStore write for every pointer delta.
5. Redesign the in-game pause menu with a brighter, higher-contrast layout without removing existing actions.
6. Add a per-game cheat-file manager and import flow only after confirming the supported cheat format and runtime integration point.
7. Build and test through the existing GitHub Actions workflow. Do not claim runtime cheat support until verified against an integrated core.

## Acceptance checks

- Changing one control's scale or opacity does not affect any other control.
- Multi-select changes only the selected controls.
- Position changes are smooth and persist after closing/reopening the editor.
- Existing controller input and pause/resume/save-state actions remain intact.
- Imported cheat files are associated with the correct game and only shown as active when the native core confirms they were applied.
- CI build succeeds; runtime claims require device testing.
