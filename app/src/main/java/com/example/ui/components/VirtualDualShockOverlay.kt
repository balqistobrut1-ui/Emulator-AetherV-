package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hardware.ControllerState
import com.example.hardware.Ps2Button
import com.example.model.EmulatorSettings
import com.example.ui.theme.Ps2CircleRed
import com.example.ui.theme.Ps2CrossBlue
import com.example.ui.theme.Ps2SquarePink
import com.example.ui.theme.Ps2TriangleGreen
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun VirtualDualShockOverlay(
    settings: EmulatorSettings,
    controllerState: ControllerState,
    onButtonChanged: (Ps2Button, Boolean) -> Unit,
    onStickChanged: (isLeft: Boolean, x: Float, y: Float) -> Unit,
    isEditMode: Boolean = false,
    onDragGroup: ((group: String, dx: Float, dy: Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val alpha = settings.touchOpacity.coerceIn(0.2f, 1f)
    val scale = settings.touchScale.coerceIn(0.75f, 1.35f)

    Box(modifier = modifier.fillMaxSize()) {
        // Top Shoulder Triggers: L2 / L1 on Left, R1 / R2 on Right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 56.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShoulderTouchButton(
                    button = Ps2Button.L2,
                    isPressed = Ps2Button.L2 in controllerState.pressedButtons,
                    alpha = alpha,
                    scale = scale,
                    isEditMode = isEditMode,
                    onButtonChanged = onButtonChanged
                )
                ShoulderTouchButton(
                    button = Ps2Button.L1,
                    isPressed = Ps2Button.L1 in controllerState.pressedButtons,
                    alpha = alpha,
                    scale = scale,
                    isEditMode = isEditMode,
                    onButtonChanged = onButtonChanged
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShoulderTouchButton(
                    button = Ps2Button.R1,
                    isPressed = Ps2Button.R1 in controllerState.pressedButtons,
                    alpha = alpha,
                    scale = scale,
                    isEditMode = isEditMode,
                    onButtonChanged = onButtonChanged
                )
                ShoulderTouchButton(
                    button = Ps2Button.R2,
                    isPressed = Ps2Button.R2 in controllerState.pressedButtons,
                    alpha = alpha,
                    scale = scale,
                    isEditMode = isEditMode,
                    onButtonChanged = onButtonChanged
                )
            }
        }

        // Left D-Pad
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, bottom = 128.dp)
                .offset { IntOffset(settings.dpadOffsetX.roundToInt(), settings.dpadOffsetY.roundToInt()) }
                .then(
                    if (isEditMode && onDragGroup != null) {
                        Modifier.pointerInput("drag_dpad") {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                onDragGroup("dpad", dragAmount.x, dragAmount.y)
                            }
                        }
                    } else Modifier
                )
        ) {
            DpadCluster(
                pressed = controllerState.pressedButtons,
                alpha = alpha,
                scale = scale,
                isEditMode = isEditMode,
                onButtonChanged = onButtonChanged
            )
        }

        // Left Analog Stick
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 104.dp, bottom = 24.dp)
                .offset { IntOffset(settings.leftStickOffsetX.roundToInt(), settings.leftStickOffsetY.roundToInt()) }
                .then(
                    if (isEditMode && onDragGroup != null) {
                        Modifier.pointerInput("drag_lstick") {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                onDragGroup("lstick", dragAmount.x, dragAmount.y)
                            }
                        }
                    } else Modifier
                )
        ) {
            AnalogStickPad(
                label = "L3",
                stickX = controllerState.leftStickX,
                stickY = controllerState.leftStickY,
                alpha = alpha,
                scale = scale,
                isEditMode = isEditMode,
                onStickChanged = { x, y -> onStickChanged(true, x, y) }
            )
        }

        // Right Analog Stick
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 104.dp, bottom = 24.dp)
                .offset { IntOffset(settings.rightStickOffsetX.roundToInt(), settings.rightStickOffsetY.roundToInt()) }
                .then(
                    if (isEditMode && onDragGroup != null) {
                        Modifier.pointerInput("drag_rstick") {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                onDragGroup("rstick", dragAmount.x, dragAmount.y)
                            }
                        }
                    } else Modifier
                )
        ) {
            AnalogStickPad(
                label = "R3",
                stickX = controllerState.rightStickX,
                stickY = controllerState.rightStickY,
                alpha = alpha,
                scale = scale,
                isEditMode = isEditMode,
                onStickChanged = { x, y -> onStickChanged(false, x, y) }
            )
        }

        // Face Buttons (Triangle, Circle, Cross, Square)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 128.dp)
                .offset { IntOffset(settings.faceOffsetX.roundToInt(), settings.faceOffsetY.roundToInt()) }
                .then(
                    if (isEditMode && onDragGroup != null) {
                        Modifier.pointerInput("drag_face") {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                onDragGroup("face", dragAmount.x, dragAmount.y)
                            }
                        }
                    } else Modifier
                )
        ) {
            FaceButtonsCluster(
                pressed = controllerState.pressedButtons,
                alpha = alpha,
                scale = scale,
                isEditMode = isEditMode,
                onButtonChanged = onButtonChanged
            )
        }

        // Bottom Center Select & Start
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            CenterSystemTouchButton(
                button = Ps2Button.SELECT,
                isPressed = Ps2Button.SELECT in controllerState.pressedButtons,
                alpha = alpha,
                isEditMode = isEditMode,
                onButtonChanged = onButtonChanged
            )
            CenterSystemTouchButton(
                button = Ps2Button.START,
                isPressed = Ps2Button.START in controllerState.pressedButtons,
                alpha = alpha,
                isEditMode = isEditMode,
                onButtonChanged = onButtonChanged
            )
        }
    }
}

@Composable
private fun DpadCluster(
    pressed: Set<Ps2Button>,
    alpha: Float,
    scale: Float,
    isEditMode: Boolean,
    onButtonChanged: (Ps2Button, Boolean) -> Unit
) {
    val btnSize = (44 * scale).dp
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        TouchPadButton(
            label = "▲",
            button = Ps2Button.UP,
            isPressed = Ps2Button.UP in pressed,
            accent = Color.White,
            alpha = alpha,
            isEditMode = isEditMode,
            modifier = Modifier.size(btnSize),
            onButtonChanged = onButtonChanged
        )
        Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
            TouchPadButton(
                label = "◀",
                button = Ps2Button.LEFT,
                isPressed = Ps2Button.LEFT in pressed,
                accent = Color.White,
                alpha = alpha,
                isEditMode = isEditMode,
                modifier = Modifier.size(btnSize),
                onButtonChanged = onButtonChanged
            )
            TouchPadButton(
                label = "▶",
                button = Ps2Button.RIGHT,
                isPressed = Ps2Button.RIGHT in pressed,
                accent = Color.White,
                alpha = alpha,
                isEditMode = isEditMode,
                modifier = Modifier.size(btnSize),
                onButtonChanged = onButtonChanged
            )
        }
        TouchPadButton(
            label = "▼",
            button = Ps2Button.DOWN,
            isPressed = Ps2Button.DOWN in pressed,
            accent = Color.White,
            alpha = alpha,
            isEditMode = isEditMode,
            modifier = Modifier.size(btnSize),
            onButtonChanged = onButtonChanged
        )
    }
}

@Composable
private fun FaceButtonsCluster(
    pressed: Set<Ps2Button>,
    alpha: Float,
    scale: Float,
    isEditMode: Boolean,
    onButtonChanged: (Ps2Button, Boolean) -> Unit
) {
    val btnSize = (46 * scale).dp
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        TouchPadButton(
            label = "△",
            button = Ps2Button.TRIANGLE,
            isPressed = Ps2Button.TRIANGLE in pressed,
            accent = Ps2TriangleGreen,
            alpha = alpha,
            isEditMode = isEditMode,
            modifier = Modifier.size(btnSize),
            onButtonChanged = onButtonChanged
        )
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            TouchPadButton(
                label = "□",
                button = Ps2Button.SQUARE,
                isPressed = Ps2Button.SQUARE in pressed,
                accent = Ps2SquarePink,
                alpha = alpha,
                isEditMode = isEditMode,
                modifier = Modifier.size(btnSize),
                onButtonChanged = onButtonChanged
            )
            TouchPadButton(
                label = "○",
                button = Ps2Button.CIRCLE,
                isPressed = Ps2Button.CIRCLE in pressed,
                accent = Ps2CircleRed,
                alpha = alpha,
                isEditMode = isEditMode,
                modifier = Modifier.size(btnSize),
                onButtonChanged = onButtonChanged
            )
        }
        TouchPadButton(
            label = "×",
            button = Ps2Button.CROSS,
            isPressed = Ps2Button.CROSS in pressed,
            accent = Ps2CrossBlue,
            alpha = alpha,
            isEditMode = isEditMode,
            modifier = Modifier.size(btnSize),
            onButtonChanged = onButtonChanged
        )
    }
}

@Composable
private fun TouchPadButton(
    label: String,
    button: Ps2Button,
    isPressed: Boolean,
    accent: Color,
    alpha: Float,
    isEditMode: Boolean,
    modifier: Modifier = Modifier,
    onButtonChanged: (Ps2Button, Boolean) -> Unit
) {
    val bgColor = if (isPressed) {
        accent.copy(alpha = (alpha + 0.25f).coerceAtMost(0.95f))
    } else {
        Color(0xFF10131B).copy(alpha = alpha * 0.78f)
    }

    Surface(
        modifier = modifier
            .testTag("touch_btn_${button.name.lowercase()}")
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput(button) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onButtonChanged(button, true)
                            do {
                                val event = awaitPointerEvent()
                            } while (event.changes.any { it.pressed })
                            onButtonChanged(button, false)
                        }
                    }
                } else Modifier
            ),
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(
            width = if (isEditMode) 2.dp else 1.5.dp,
            color = if (isPressed || isEditMode) accent else Color.White.copy(alpha = alpha * 0.65f)
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = if (isPressed) Color.Black else accent.copy(alpha = 0.95f),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ShoulderTouchButton(
    button: Ps2Button,
    isPressed: Boolean,
    alpha: Float,
    scale: Float,
    isEditMode: Boolean,
    onButtonChanged: (Ps2Button, Boolean) -> Unit
) {
    val w = (64 * scale).dp
    val h = (38 * scale).dp
    Surface(
        modifier = Modifier
            .width(w)
            .height(h)
            .testTag("touch_btn_${button.name.lowercase()}")
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput(button) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onButtonChanged(button, true)
                            do {
                                val event = awaitPointerEvent()
                            } while (event.changes.any { it.pressed })
                            onButtonChanged(button, false)
                        }
                    }
                } else Modifier
            ),
        shape = RoundedCornerShape(12.dp),
        color = if (isPressed) Color(0xFF3B82F6).copy(alpha = 0.85f) else Color(0xFF10131B).copy(alpha = alpha * 0.78f),
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = alpha * 0.65f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = button.label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )
        }
    }
}

@Composable
private fun CenterSystemTouchButton(
    button: Ps2Button,
    isPressed: Boolean,
    alpha: Float,
    isEditMode: Boolean,
    onButtonChanged: (Ps2Button, Boolean) -> Unit
) {
    Surface(
        modifier = Modifier
            .width(72.dp)
            .height(28.dp)
            .testTag("touch_btn_${button.name.lowercase()}")
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput(button) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onButtonChanged(button, true)
                            do {
                                val event = awaitPointerEvent()
                            } while (event.changes.any { it.pressed })
                            onButtonChanged(button, false)
                        }
                    }
                } else Modifier
            ),
        shape = RoundedCornerShape(999.dp),
        color = if (isPressed) Color(0xFF3B82F6).copy(alpha = 0.85f) else Color(0xFF10131B).copy(alpha = alpha * 0.78f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = alpha * 0.55f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = button.label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )
        }
    }
}

@Composable
private fun AnalogStickPad(
    label: String,
    stickX: Float,
    stickY: Float,
    alpha: Float,
    scale: Float,
    isEditMode: Boolean,
    onStickChanged: (Float, Float) -> Unit
) {
    val outerSize = (92 * scale).dp
    var dragOrigin by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .size(outerSize)
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput(label) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val maxRadius = (size.width / 2f) * 0.72f
                            dragOrigin = center
                            fun updateFromPos(pos: Offset) {
                                val dx = pos.x - center.x
                                val dy = pos.y - center.y
                                val dist = hypot(dx, dy)
                                val clamped = if (dist > maxRadius) maxRadius / dist else 1f
                                onStickChanged(
                                    ((dx * clamped) / maxRadius).coerceIn(-1f, 1f),
                                    ((dy * clamped) / maxRadius).coerceIn(-1f, 1f)
                                )
                            }
                            updateFromPos(down.position)
                            do {
                                val event = awaitPointerEvent()
                                val pointer = event.changes.firstOrNull { it.id == down.id }
                                if (pointer != null && pointer.pressed) {
                                    updateFromPos(pointer.position)
                                }
                            } while (event.changes.any { it.id == down.id && it.pressed })
                            onStickChanged(0f, 0f)
                        }
                    }
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = Color(0xFF0E1118).copy(alpha = alpha * 0.65f),
                radius = radius,
                center = center
            )
            drawCircle(
                color = if (isEditMode) Color(0xFF3B82F6) else Color.White.copy(alpha = alpha * 0.55f),
                radius = radius,
                center = center,
                style = Stroke(width = if (isEditMode) 3f else 2f)
            )
            val travel = radius * 0.48f
            val knobCenter = Offset(
                center.x + stickX * travel,
                center.y + stickY * travel
            )
            drawCircle(
                color = Color(0xFFCBD5E1).copy(alpha = (alpha + 0.15f).coerceAtMost(0.95f)),
                radius = radius * 0.42f,
                center = knobCenter
            )
            drawCircle(
                color = Color(0xFF1E293B),
                radius = radius * 0.25f,
                center = knobCenter
            )
        }
    }
}
