package com.armsx2

/**
 * BIOS info as parsed by emucore's IsBIOSFromFd. Constructed from native code via JNI; the
 * constructor signature (I,I,Ljava/lang/String;,Ljava/lang/String;) must match native-lib.cpp.
 * Region: 0 Japan, 1 USA, 2 Europe, 4 Asia, 6 China, 8 T10K, 9 Test, 10 Free.
 * `version` packs major in the high byte and minor in the low byte (v2.30 -> 0x0230).
 */
class BiosInfo(
    @JvmField val version: Int,
    @JvmField val region: Int,
    @JvmField val description: String,
    @JvmField val zone: String,
) {
    val versionString: String get() = "v%d.%02d".format((version shr 8) and 0xFF, version and 0xFF)
}
