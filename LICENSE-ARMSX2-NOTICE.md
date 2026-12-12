# ARMSX2 / PCSX2 notice

AetherV's PS2 engine is **ARMSX2** (https://github.com/ARMSX2/ARMSX2), a native ARM64 fork of
**PCSX2**, both licensed under the **GNU GPL v3 or later**. It is pulled in as the git submodule
`third_party/ARMSX2` (pinned commit) and compiled into `libemucore.so`.

`app/src/main/java/kr/co/iefriends/pcsx2/NativeApp.java` and `com/armsx2/BiosInfo.kt` are derived
from ARMSX2's Android JNI layer and keep its class names and native signatures so the compiled core
binds to them. Because the combined APK links GPL code, AetherV must be distributed under terms
compatible with the GPL (source offer for the APK build, including these modifications).
The SDL Java glue (`org.libsdl.app`) is copied from the same submodule at build time (zlib license).
