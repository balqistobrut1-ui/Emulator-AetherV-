package com.example.hardware

/**
 * Decides whether an Android input device is a real game controller.
 *
 * Source flags alone are not enough: on many phones the fingerprint sensor ("uinput-fpc",
 * "goodix_fp", ...) is a non-virtual device that advertises gamepad/D-pad sources for its swipe
 * gestures, so it used to show up as a connected "Gamepad" and even injected phantom input.
 * A real controller (Bluetooth/USB) declares its face buttons, so we also require A/B/X/Y keys.
 * Kept free of Android types so it can be unit-tested on the JVM.
 */
object GamepadFilter {
    // Same values as InputDevice.SOURCE_GAMEPAD / SOURCE_JOYSTICK.
    private const val SOURCE_GAMEPAD = 0x00000401
    private const val SOURCE_JOYSTICK = 0x01000010

    private val IGNORED_NAME_HINTS = listOf(
        "fpc", "fingerprint", "goodix", "gpio-keys", "gpio_keys", "uinput-fp"
    )

    /** Devices that must never be treated as a controller (their key events are ignored too). */
    fun isIgnoredName(name: String?): Boolean {
        val n = name?.lowercase() ?: return false
        return IGNORED_NAME_HINTS.any { n.contains(it) }
    }

    /**
     * @param faceButtonCount how many of KEYCODE_BUTTON_A/B/X/Y the device declares
     *        (InputDevice.hasKeys); real controllers have at least A and B.
     */
    fun isRealGamepad(name: String?, sources: Int, isVirtual: Boolean, faceButtonCount: Int): Boolean {
        if (isVirtual || isIgnoredName(name)) return false
        val hasGamepadSource = (sources and SOURCE_GAMEPAD) == SOURCE_GAMEPAD ||
            (sources and SOURCE_JOYSTICK) == SOURCE_JOYSTICK
        return hasGamepadSource && faceButtonCount >= 2
    }
}
