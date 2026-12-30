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

### Downloadable PS2 game-completion saves
- User intent: a catalog/import manager for downloaded completed-game saves (for example 100% completion, story cleared, or unlocks), not a general-purpose memory-card management screen.
- File extensions vary by source and container. Examples to investigate include `.bin`, `.ps2`, `.max`, `.cbs`, and `.psu`; an extension alone must never be treated as proof of the file format.
- Import should use Android Storage Access Framework and preserve the original downloaded file.
- Detect format from file signatures and internal structure where possible; show unsupported or ambiguous files as such instead of silently importing them.
- Identify the target game using embedded metadata and/or serials such as SLUS, SLES, SCUS, and SCES. Allow manual game association when metadata is absent, with a compatibility warning.
- Organize entries by game and show completion labels (100%, story complete, unlocks, etc.) only when supplied by trustworthy metadata or the source filename; do not invent progress claims.
- Keep source formats distinct. Convert only formats for which a verified converter exists; otherwise explain the required compatible import path.
- Before applying a downloaded save, back up the user's existing game data and verify the target game/region where possible.
- Emulator save states are separate from game-completion saves and must not be presented as interchangeable.
- The current Room `SaveStateEntity` represents emulator save states, not downloadable completed-game saves. The current `MemoryCardEntity` stores UI metadata only, and the native bridge exposes no real memory-card/save import API. Applying imported saves to a running game therefore depends on integrating a real PS2 core and its save/memory-card API.

### Native core and cheats
- `Ps2NativeBridge.kt` declares only init, surface, BIOS/disc, input, frame-step, and stop JNI methods. There is no cheat/patch API.
- `aetherv_jni.cpp` is currently a placeholder: `nativeBootDiscFd` only checks the descriptor, `nativeSendInput` is empty, and `nativeStepFrame` returns a fixed 60.0 value.
- The JNI source explicitly leaves a comment to connect a Play!/PCSX2 core. No bundled native core library appears in the tracked repository tree.
- Therefore a working CodeBreaker-style cheat runtime cannot be honestly implemented until a real PS2 core is integrated and its patch/cheat interface is identified. A UI-only cheat list would not apply cheats to a running game.

## Implementation sequence

0. Design and implement the downloadable game-completion save catalog/import flow: SAF file import, signature-based format detection, per-game serial matching, source-format preservation, verified conversion only, backup/restore, and safe application through the real core save backend. Do not turn this into a general memory-card management UI.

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
