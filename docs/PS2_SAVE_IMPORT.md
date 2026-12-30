# PS2 memory-card save import

The Android app includes the public-domain `mymc` memory-card filesystem modules under
`app/src/main/python`, invoked through Chaquopy.

From System > Memory Cards:
1. Import a validated PS2 memory-card image.
2. Choose **Impor paket save** on that card.
3. Select a `.psu`, `.max`, `.cbs`, `.sps`, `.xps`, or PS2 `.psv` package. You can also import a package from the in-game **Save Tamat** tab and choose one of the mounted memory-card slots.

The importer stages a copy, checks the memory-card filesystem after insertion, and retains
a timestamped backup before replacing the active image. `.xps` SharkPort/X-Port packages are also parsed by the save importer.

The import modifies the virtual card image on disk. The current AetherV native PS2 runtime
is still a stub, so this does not yet make the imported save visible inside a running game.
