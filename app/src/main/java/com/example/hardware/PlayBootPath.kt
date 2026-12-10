package com.example.hardware

/**
 * Converts AetherV game URIs into the path format Play!'s Framework expects.
 *
 * Upstream `CContentUtils::BuildUriFromPath()` drops the first 9 characters ("content:/")
 * of the stored path and prepends "content://". That only round-trips when the stored path
 * has a SINGLE slash ("content:/authority/..."). Handing it the raw "content://authority/..."
 * produces "content:///authority/..." (empty authority), ContentResolver.openFileDescriptor()
 * fails and the disc never mounts, so the VM boots to nothing.
 */
object PlayBootPath {
    private const val CONTENT_DOUBLE = "content://"
    private const val CONTENT_SINGLE = "content:/"

    fun fromUriString(uriString: String): String {
        val trimmed = uriString.trim()
        return if (trimmed.startsWith(CONTENT_DOUBLE)) {
            CONTENT_SINGLE + trimmed.substring(CONTENT_DOUBLE.length)
        } else {
            trimmed
        }
    }

    /** Inverse of the upstream reconstruction, used by tests to prove the round trip. */
    fun rebuildLikePlay(path: String): String {
        require(path.startsWith(CONTENT_SINGLE)) { "Bukan content path: $path" }
        return CONTENT_DOUBLE + path.substring(9)
    }
}
