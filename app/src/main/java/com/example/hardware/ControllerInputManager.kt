package com.example.hardware

import android.content.Context
import android.hardware.input.InputManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class Ps2Button(val label: String) {
    UP("Up"),
    DOWN("Down"),
    LEFT("Left"),
    RIGHT("Right"),
    TRIANGLE("Triangle"),
    CIRCLE("Circle"),
    CROSS("Cross"),
    SQUARE("Square"),
    L1("L1"),
    L2("L2"),
    L3("L3"),
    R1("R1"),
    R2("R2"),
    R3("R3"),
    START("START"),
    SELECT("SELECT")
}

data class ConnectedGamepadInfo(
    val id: Int,
    val name: String,
    val descriptor: String
)

data class ControllerState(
    val pressedButtons: Set<Ps2Button> = emptySet(),
    val leftStickX: Float = 0f,
    val leftStickY: Float = 0f,
    val rightStickX: Float = 0f,
    val rightStickY: Float = 0f,
    val l2Trigger: Float = 0f,
    val r2Trigger: Float = 0f,
    val lastEventSource: String = "Touch"
)

class ControllerInputManager(private val context: Context) {

    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager
    private val _controllerState = MutableStateFlow(ControllerState())
    val controllerState: StateFlow<ControllerState> = _controllerState.asStateFlow()

    private val _connectedGamepads = MutableStateFlow<List<ConnectedGamepadInfo>>(emptyList())
    val connectedGamepads: StateFlow<List<ConnectedGamepadInfo>> = _connectedGamepads.asStateFlow()

    private val touchPressed = mutableSetOf<Ps2Button>()
    private val hardwarePressed = mutableSetOf<Ps2Button>()

    private var touchLeftX = 0f
    private var touchLeftY = 0f
    private var touchRightX = 0f
    private var touchRightY = 0f

    private var hwLeftX = 0f
    private var hwLeftY = 0f
    private var hwRightX = 0f
    private var hwRightY = 0f

    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refreshConnectedGamepads()
        override fun onInputDeviceRemoved(deviceId: Int) = refreshConnectedGamepads()
        override fun onInputDeviceChanged(deviceId: Int) = refreshConnectedGamepads()
    }

    init {
        refreshConnectedGamepads()
        inputManager.registerInputDeviceListener(deviceListener, Handler(Looper.getMainLooper()))
    }

    fun release() {
        inputManager.unregisterInputDeviceListener(deviceListener)
    }

    fun refreshConnectedGamepads() {
        val list = InputDevice.getDeviceIds().toList().mapNotNull { id ->
            val dev = InputDevice.getDevice(id) ?: return@mapNotNull null
            // Only genuine controllers: the fingerprint sensor ("uinput-fpc") also advertises gamepad sources.
            if (GamepadFilter.isRealGamepad(dev.name, dev.sources, dev.isVirtual, faceButtonCount(dev))) {
                ConnectedGamepadInfo(
                    id = dev.id,
                    name = dev.name ?: "External Gamepad",
                    descriptor = dev.descriptor
                )
            } else null
        }
        _connectedGamepads.value = list
    }

    private fun faceButtonCount(dev: InputDevice): Int = runCatching {
        dev.hasKeys(
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BUTTON_X,
            KeyEvent.KEYCODE_BUTTON_Y
        ).count { it }
    }.getOrDefault(0)

    fun setTouchButton(button: Ps2Button, pressed: Boolean, hapticEnabled: Boolean) {
        val changed = if (pressed) touchPressed.add(button) else touchPressed.remove(button)
        if (changed && pressed && hapticEnabled) {
            triggerLightHaptic()
        }
        emitCombinedState("Touch")
    }

    fun setTouchStick(isLeft: Boolean, x: Float, y: Float) {
        if (isLeft) {
            touchLeftX = x.coerceIn(-1f, 1f)
            touchLeftY = y.coerceIn(-1f, 1f)
        } else {
            touchRightX = x.coerceIn(-1f, 1f)
            touchRightY = y.coerceIn(-1f, 1f)
        }
        emitCombinedState("Touch")
    }

    fun handleKeyEvent(event: KeyEvent): Boolean {
        val dev = event.device ?: return false
        if (GamepadFilter.isIgnoredName(dev.name)) return false
        val isGamepad = (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (event.source and InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD ||
            (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        if (!isGamepad && dev.isVirtual) return false

        val mapped = when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> Ps2Button.CROSS
            KeyEvent.KEYCODE_BUTTON_B -> Ps2Button.CIRCLE
            KeyEvent.KEYCODE_BUTTON_X -> Ps2Button.SQUARE
            KeyEvent.KEYCODE_BUTTON_Y -> Ps2Button.TRIANGLE
            KeyEvent.KEYCODE_BUTTON_L1 -> Ps2Button.L1
            KeyEvent.KEYCODE_BUTTON_R1 -> Ps2Button.R1
            KeyEvent.KEYCODE_BUTTON_L2 -> Ps2Button.L2
            KeyEvent.KEYCODE_BUTTON_R2 -> Ps2Button.R2
            KeyEvent.KEYCODE_BUTTON_THUMBL -> Ps2Button.L3
            KeyEvent.KEYCODE_BUTTON_THUMBR -> Ps2Button.R3
            KeyEvent.KEYCODE_BUTTON_START -> Ps2Button.START
            KeyEvent.KEYCODE_BUTTON_SELECT -> Ps2Button.SELECT
            KeyEvent.KEYCODE_DPAD_UP -> Ps2Button.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> Ps2Button.DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> Ps2Button.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> Ps2Button.RIGHT
            else -> null
        } ?: return false

        when (event.action) {
            KeyEvent.ACTION_DOWN -> hardwarePressed.add(mapped)
            KeyEvent.ACTION_UP -> hardwarePressed.remove(mapped)
        }
        emitCombinedState(dev.name ?: "Gamepad")
        return true
    }

    fun handleMotionEvent(event: MotionEvent): Boolean {
        if (GamepadFilter.isIgnoredName(event.device?.name)) return false
        if ((event.source and InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK ||
            event.action != MotionEvent.ACTION_MOVE
        ) {
            return false
        }

        hwLeftX = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_X))
        hwLeftY = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_Y))
        hwRightX = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_Z))
        hwRightY = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_RZ))

        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        if (hatX < -0.5f) hardwarePressed.add(Ps2Button.LEFT) else hardwarePressed.remove(Ps2Button.LEFT)
        if (hatX > 0.5f) hardwarePressed.add(Ps2Button.RIGHT) else hardwarePressed.remove(Ps2Button.RIGHT)
        if (hatY < -0.5f) hardwarePressed.add(Ps2Button.UP) else hardwarePressed.remove(Ps2Button.UP)
        if (hatY > 0.5f) hardwarePressed.add(Ps2Button.DOWN) else hardwarePressed.remove(Ps2Button.DOWN)

        val l2 = maxOf(
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE)
        ).coerceIn(0f, 1f)
        val r2 = maxOf(
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_GAS)
        ).coerceIn(0f, 1f)

        if (l2 > 0.25f) hardwarePressed.add(Ps2Button.L2) else hardwarePressed.remove(Ps2Button.L2)
        if (r2 > 0.25f) hardwarePressed.add(Ps2Button.R2) else hardwarePressed.remove(Ps2Button.R2)

        emitCombinedState(event.device?.name ?: "Gamepad", l2, r2)
        return true
    }

    fun clearAllInputs() {
        touchPressed.clear()
        hardwarePressed.clear()
        touchLeftX = 0f
        touchLeftY = 0f
        touchRightX = 0f
        touchRightY = 0f
        hwLeftX = 0f
        hwLeftY = 0f
        hwRightX = 0f
        hwRightY = 0f
        _controllerState.value = ControllerState()
    }

    private fun emitCombinedState(source: String, l2: Float = 0f, r2: Float = 0f) {
        val combined = (touchPressed + hardwarePressed).toSet()
        val lx = if (abs(hwLeftX) > abs(touchLeftX)) hwLeftX else touchLeftX
        val ly = if (abs(hwLeftY) > abs(touchLeftY)) hwLeftY else touchLeftY
        val rx = if (abs(hwRightX) > abs(touchRightX)) hwRightX else touchRightX
        val ry = if (abs(hwRightY) > abs(touchRightY)) hwRightY else touchRightY
        val l2Final = if (Ps2Button.L2 in combined) maxOf(l2, 1f) else l2
        val r2Final = if (Ps2Button.R2 in combined) maxOf(r2, 1f) else r2

        _controllerState.update {
            ControllerState(
                pressedButtons = combined,
                leftStickX = lx,
                leftStickY = ly,
                rightStickX = rx,
                rightStickY = ry,
                l2Trigger = l2Final,
                r2Trigger = r2Final,
                lastEventSource = source
            )
        }
    }

    private fun applyDeadzone(value: Float, deadzone: Float = 0.12f): Float {
        return if (abs(value) < deadzone) 0f else value.coerceIn(-1f, 1f)
    }

    @Suppress("DEPRECATION")
    private fun triggerLightHaptic() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(14L, 70))
            } else {
                vibrator.vibrate(14L)
            }
        }
    }
}
