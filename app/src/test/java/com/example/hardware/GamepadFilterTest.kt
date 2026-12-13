package com.example.hardware

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GamepadFilterTest {
    private val gamepad = 0x00000401 or 0x01000010 or 0x00000201 // gamepad | joystick | dpad

    @Test fun fingerprintSensorIsNotAGamepad() {
        // Reported by the user: "uinput-fpc" showed as "Port 1 - Terhubung & Siap Pakai".
        assertFalse(GamepadFilter.isRealGamepad("uinput-fpc", gamepad, false, 4))
        assertFalse(GamepadFilter.isRealGamepad("uinput-fpc", gamepad, false, 0))
        assertTrue(GamepadFilter.isIgnoredName("uinput-fpc"))
        assertTrue(GamepadFilter.isIgnoredName("goodix_fp"))
    }

    @Test fun realControllersAreAccepted() {
        assertTrue(GamepadFilter.isRealGamepad("Xbox Wireless Controller", gamepad, false, 4))
        assertTrue(GamepadFilter.isRealGamepad("DualSense Wireless Controller", gamepad, false, 4))
        assertTrue(GamepadFilter.isRealGamepad("PowerA Wired Controller", gamepad, false, 4))
        assertTrue(GamepadFilter.isRealGamepad("Generic BT pad", 0x01000010, false, 2))
    }

    @Test fun virtualOrButtonlessOrNonGamepadSourcesAreRejected() {
        assertFalse(GamepadFilter.isRealGamepad("Xbox Wireless Controller", gamepad, true, 4))
        assertFalse(GamepadFilter.isRealGamepad("Some Device", gamepad, false, 0))
        assertFalse(GamepadFilter.isRealGamepad("Some Device", 0x00000101, false, 4)) // keyboard only
    }
}
