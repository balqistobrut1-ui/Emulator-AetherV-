package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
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
    onPauseClick: () -> Unit = {},
    isEditMode: Boolean = false,
    onDragGroup: ((group: String, dx: Float, dy: Float) -> Unit)? = null,
    onDragButton: ((button: Ps2Button, dx: Float, dy: Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val alpha = settings.touchOpacity.coerceIn(0.2f, 1f)
    val scale = settings.touchScale.coerceIn(0.75f, 1.35f)
    fun buttonScale(button: Ps2Button) = (scale * (settings.touchButtonScale[button.name] ?: 1f)).coerceIn(0.5f, 2f)
    fun buttonAlpha(button: Ps2Button) = (alpha * (settings.touchButtonOpacity[button.name] ?: 1f)).coerceIn(0.1f, 1f)
    fun buttonOffset(button: Ps2Button) = IntOffset((settings.touchButtonOffsetX[button.name] ?: 0f).roundToInt(), (settings.touchButtonOffsetY[button.name] ?: 0f).roundToInt())

    Box(modifier = modifier.fillMaxSize()) {
        // Top Shoulder Triggers: L2 / L1 on Left, R1 / R2 on Right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp, vertical = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShoulderTouchButton(
                    button = Ps2Button.L2,
                    isPressed = Ps2Button.L2 in controllerState.pressedButtons,
                    alpha = buttonAlpha(Ps2Button.L2),
                    scale = buttonScale(Ps2Button.L2),
                    offset = buttonOffset(Ps2Button.L2),
                    isEditMode = isEditMode,
                    onButtonChanged = onButtonChanged,
                    onDragButton = onDragButton
                )
                ShoulderTouchButton(
                    button = Ps2Button.L1,
                    isPressed = Ps2Button.L1 in controllerState.pressedButtons,
                    alpha = buttonAlpha(Ps2Button.L1),
                    scale = buttonScale(Ps2Button.L1),
                    offset = buttonOffset(Ps2Button.L1),
                    isEditMode = isEditMode,
                    onButtonChanged = onButtonChanged,
                    onDragButton = onDragButton
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShoulderTouchButton(
                    button = Ps2Button.R1,
                    isPressed = Ps2Button.R1 in controllerState.pressedButtons,
                    alpha = buttonAlpha(Ps2Button.R1),
                    scale = buttonScale(Ps2Button.R1),
                    offset = buttonOffset(Ps2Button.R1),
                    isEditMode = isEditMode,
                    onButtonChanged = onButtonChanged,
                    onDragButton = onDragButton
                )
                ShoulderTouchButton(
                    button = Ps2Button.R2,
                    isPressed = Ps2Button.R2 in controllerState.pressedButtons,
                    alpha = buttonAlpha(Ps2Button.R2),
                    scale = buttonScale(Ps2Button.R2),
                    offset = buttonOffset(Ps2Button.R2),
                    isEditMode = isEditMode,
                    onButtonChanged = onButtonChanged,
                    onDragButton = onDragButton
                )
            }
        }

        // Left D-Pad (landscape ergonomic position)
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 22.dp, bottom = 78.dp)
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
                buttonScale = ::buttonScale,
                buttonAlpha = ::buttonAlpha,
                buttonOffset = ::buttonOffset,
                isEditMode = isEditMode,
                onButtonChanged = onButtonChanged,
                onDragButton = onDragButton
            )
        }

        // Left Analog Stick
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 154.dp, bottom = 14.dp)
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
                .padding(end = 154.dp, bottom = 14.dp)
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

        // Face Buttons (Vector Triangle, Circle, Cross, Square)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 22.dp, bottom = 78.dp)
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
                buttonScale = ::buttonScale,
                buttonAlpha = ::buttonAlpha,
                buttonOffset = ::buttonOffset,
                isEditMode = isEditMode,
                onButtonChanged = onButtonChanged,
                onDragButton = onDragButton
            )
        }

        // Bottom Center: SELECT  [ || ]  START
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CenterSystemTouchButton(
                button = Ps2Button.SELECT,
                isPressed = Ps2Button.SELECT in controllerState.pressedButtons,
                alpha = buttonAlpha(Ps2Button.SELECT),
                scale = buttonScale(Ps2Button.SELECT),
                offset = buttonOffset(Ps2Button.SELECT),
                isEditMode = isEditMode,
                onButtonChanged = onButtonChanged,
                onDragButton = onDragButton
            )
            CenterPauseTouchButton(
                alpha = alpha,
                isEditMode = isEditMode,
                onClick = onPauseClick
            )
            CenterSystemTouchButton(
                button = Ps2Button.START,
                isPressed = Ps2Button.START in controllerState.pressedButtons,
                alpha = buttonAlpha(Ps2Button.START),
                scale = buttonScale(Ps2Button.START),
                offset = buttonOffset(Ps2Button.START),
                isEditMode = isEditMode,
                onButtonChanged = onButtonChanged,
                onDragButton = onDragButton
            )
        }
    }
}

@Composable
private fun DpadCluster(
    pressed: Set<Ps2Button>,
    alpha: Float,
    scale: Float,
    buttonScale: (Ps2Button) -> Float,
    buttonAlpha: (Ps2Button) -> Float,
    buttonOffset: (Ps2Button) -> IntOffset,
    isEditMode: Boolean,
    onButtonChanged: (Ps2Button, Boolean) -> Unit,
    onDragButton: ((Ps2Button, Float, Float) -> Unit)?
) {
    val btnSize = (40 * scale).dp
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        VectorTouchPadButton(
            button = Ps2Button.UP,
            isPressed = Ps2Button.UP in pressed,
            accent = Color.White,
            alpha = buttonAlpha(Ps2Button.UP),
            isEditMode = isEditMode,
            modifier = Modifier.size((40 * buttonScale(Ps2Button.UP)).dp).offset { buttonOffset(Ps2Button.UP) },
            onButtonChanged = onButtonChanged,
            onDragButton = onDragButton
        )
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            VectorTouchPadButton(
                button = Ps2Button.LEFT,
                isPressed = Ps2Button.LEFT in pressed,
                accent = Color.White,
                alpha = buttonAlpha(Ps2Button.LEFT),
                isEditMode = isEditMode,
                modifier = Modifier.size((40 * buttonScale(Ps2Button.LEFT)).dp).offset { buttonOffset(Ps2Button.LEFT) },
                onButtonChanged = onButtonChanged,
            onDragButton = onDragButton
            )
            VectorTouchPadButton(
                button = Ps2Button.RIGHT,
                isPressed = Ps2Button.RIGHT in pressed,
                accent = Color.White,
                alpha = buttonAlpha(Ps2Button.RIGHT),
                isEditMode = isEditMode,
                modifier = Modifier.size((40 * buttonScale(Ps2Button.RIGHT)).dp).offset { buttonOffset(Ps2Button.RIGHT) },
                onButtonChanged = onButtonChanged
            )
        }
        VectorTouchPadButton(
            button = Ps2Button.DOWN,
            isPressed = Ps2Button.DOWN in pressed,
            accent = Color.White,
            alpha = buttonAlpha(Ps2Button.DOWN),
            isEditMode = isEditMode,
            modifier = Modifier.size((40 * buttonScale(Ps2Button.DOWN)).dp).offset { buttonOffset(Ps2Button.DOWN) },
            onButtonChanged = onButtonChanged
        )
    }
}

@Composable
private fun FaceButtonsCluster(
    pressed: Set<Ps2Button>,
    alpha: Float,
    scale: Float,
    buttonScale: (Ps2Button) -> Float,
    buttonAlpha: (Ps2Button) -> Float,
    buttonOffset: (Ps2Button) -> IntOffset,
    isEditMode: Boolean,
    onButtonChanged: (Ps2Button, Boolean) -> Unit,
    onDragButton: ((Ps2Button, Float, Float) -> Unit)?
) {
    val btnSize = (42 * scale).dp
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        VectorTouchPadButton(
            button = Ps2Button.TRIANGLE,
            isPressed = Ps2Button.TRIANGLE in pressed,
            accent = Ps2TriangleGreen,
            alpha = buttonAlpha(Ps2Button.TRIANGLE),
            isEditMode = isEditMode,
            modifier = Modifier.size((42 * buttonScale(Ps2Button.TRIANGLE)).dp).offset { buttonOffset(Ps2Button.TRIANGLE) },
            onButtonChanged = onButtonChanged
        )
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            VectorTouchPadButton(
                button = Ps2Button.SQUARE,
                isPressed = Ps2Button.SQUARE in pressed,
                accent = Ps2SquarePink,
                alpha = buttonAlpha(Ps2Button.SQUARE),
                isEditMode = isEditMode,
                modifier = Modifier.size((42 * buttonScale(Ps2Button.SQUARE)).dp).offset { buttonOffset(Ps2Button.SQUARE) },
                onButtonChanged = onButtonChanged
            )
            VectorTouchPadButton(
                button = Ps2Button.CIRCLE,
                isPressed = Ps2Button.CIRCLE in pressed,
                accent = Ps2CircleRed,
                alpha = buttonAlpha(Ps2Button.CIRCLE),
                isEditMode = isEditMode,
                modifier = Modifier.size((42 * buttonScale(Ps2Button.CIRCLE)).dp).offset { buttonOffset(Ps2Button.CIRCLE) },
                onButtonChanged = onButtonChanged
            )
        }
        VectorTouchPadButton(
            button = Ps2Button.CROSS,
            isPressed = Ps2Button.CROSS in pressed,
            accent = Ps2CrossBlue,
            alpha = buttonAlpha(Ps2Button.CROSS),
            isEditMode = isEditMode,
            modifier = Modifier.size((42 * buttonScale(Ps2Button.CROSS)).dp).offset { buttonOffset(Ps2Button.CROSS) },
            onButtonChanged = onButtonChanged
        )
    }
}

@Composable
private fun VectorTouchPadButton(
    button: Ps2Button,
    isPressed: Boolean,
    accent: Color,
    alpha: Float,
    isEditMode: Boolean,
    modifier: Modifier = Modifier,
    onButtonChanged: (Ps2Button, Boolean) -> Unit,
    onDragButton: ((Ps2Button, Float, Float) -> Unit)? = null
) {
    val bgColor = if (isPressed) {
        accent.copy(alpha = (alpha + 0.25f).coerceAtMost(0.95f))
    } else {
        Color(0xFF10131B).copy(alpha = alpha * 0.80f)
    }
    val glyphColor = if (isPressed) Color.Black else accent.copy(alpha = 0.95f)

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
                } else if (onDragButton != null) {
                    Modifier.pointerInput(button) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onDragButton(button, dragAmount.x, dragAmount.y)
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
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension * 0.25f
            val strokeWidth = (size.minDimension * 0.085f).coerceAtLeast(2.2f)

            when (button) {
                Ps2Button.TRIANGLE -> {
                    val path = Path().apply {
                        moveTo(cx, cy - r)
                        lineTo(cx + r * 0.92f, cy + r * 0.78f)
                        lineTo(cx - r * 0.92f, cy + r * 0.78f)
                        close()
                    }
                    drawPath(
                        path = path,
                        color = glyphColor,
                        style = Stroke(width = strokeWidth, join = StrokeJoin.Round)
                    )
                }
                Ps2Button.CIRCLE -> {
                    drawCircle(
                        color = glyphColor,
                        radius = r * 0.92f,
                        center = Offset(cx, cy),
                        style = Stroke(width = strokeWidth)
                    )
                }
                Ps2Button.CROSS -> {
                    val d = r * 0.82f
                    drawLine(
                        color = glyphColor,
                        start = Offset(cx - d, cy - d),
                        end = Offset(cx + d, cy + d),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = glyphColor,
                        start = Offset(cx + d, cy - d),
                        end = Offset(cx - d, cy + d),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round
                    )
                }
                Ps2Button.SQUARE -> {
                    val side = r * 1.65f
                    drawRoundRect(
                        color = glyphColor,
                        topLeft = Offset(cx - side / 2f, cy - side / 2f),
                        size = Size(side, side),
                        cornerRadius = CornerRadius(strokeWidth * 0.6f, strokeWidth * 0.6f),
                        style = Stroke(width = strokeWidth)
                    )
                }
                Ps2Button.UP -> {
                    val path = Path().apply {
                        moveTo(cx, cy - r * 0.75f)
                        lineTo(cx + r * 0.78f, cy + r * 0.35f)
                        lineTo(cx - r * 0.78f, cy + r * 0.35f)
                        close()
                    }
                    drawPath(path = path, color = glyphColor)
                }
                Ps2Button.DOWN -> {
                    val path = Path().apply {
                        moveTo(cx, cy + r * 0.75f)
                        lineTo(cx + r * 0.78f, cy - r * 0.35f)
                        lineTo(cx - r * 0.78f, cy - r * 0.35f)
                        close()
                    }
                    drawPath(path = path, color = glyphColor)
                }
                Ps2Button.LEFT -> {
                    val path = Path().apply {
                        moveTo(cx - r * 0.75f, cy)
                        lineTo(cx + r * 0.35f, cy - r * 0.78f)
                        lineTo(cx + r * 0.35f, cy + r * 0.78f)
                        close()
                    }
                    drawPath(path = path, color = glyphColor)
                }
                Ps2Button.RIGHT -> {
                    val path = Path().apply {
                        moveTo(cx + r * 0.75f, cy)
                        lineTo(cx - r * 0.35f, cy - r * 0.78f)
                        lineTo(cx - r * 0.35f, cy + r * 0.78f)
                        close()
                    }
                    drawPath(path = path, color = glyphColor)
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun ShoulderTouchButton(
    button: Ps2Button,
    isPressed: Boolean,
    alpha: Float,
    scale: Float,
    offset: IntOffset,
    isEditMode: Boolean,
    onButtonChanged: (Ps2Button, Boolean) -> Unit,
    onDragButton: ((Ps2Button, Float, Float) -> Unit)? = null
) {
    val w = (58 * scale).dp
    val h = (34 * scale).dp
    Surface(
        modifier = Modifier
            .width(w)
            .height(h)
            .offset { offset }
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
                } else if (onDragButton != null) {
                    Modifier.pointerInput(button) { detectDragGestures { change, drag -> change.consume(); onDragButton(button, drag.x, drag.y) } }
                } else Modifier
            ),
        shape = RoundedCornerShape(10.dp),
        color = if (isPressed) Color(0xFF3B82F6).copy(alpha = 0.85f) else Color(0xFF10131B).copy(alpha = alpha * 0.80f),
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
    scale: Float,
    offset: IntOffset,
    isEditMode: Boolean,
    onButtonChanged: (Ps2Button, Boolean) -> Unit,
    onDragButton: ((Ps2Button, Float, Float) -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .offset { offset }
            .width((68 * scale).dp)
            .height((28 * scale).dp)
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
                } else if (onDragButton != null) {
                    Modifier.pointerInput(button) { detectDragGestures { change, drag -> change.consume(); onDragButton(button, drag.x, drag.y) } }
                } else Modifier
            ),
        shape = RoundedCornerShape(999.dp),
        color = if (isPressed) Color(0xFF3B82F6).copy(alpha = 0.85f) else Color(0xFF10131B).copy(alpha = alpha * 0.80f),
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
private fun CenterPauseTouchButton(
    alpha: Float,
    isEditMode: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(42.dp)
            .height(30.dp)
            .testTag("touch_btn_pause")
            .then(
                if (!isEditMode) {
                    Modifier.clickable(onClick = onClick)
                } else Modifier
            ),
        shape = RoundedCornerShape(999.dp),
        color = Color(0xFF1E293B).copy(alpha = (alpha + 0.12f).coerceAtMost(0.95f)),
        border = BorderStroke(1.2.dp, Color.White.copy(alpha = alpha * 0.78f))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val barW = 3.2.dp.toPx()
            val barH = 11.dp.toPx()
            val gap = 4.dp.toPx()
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(cx - gap / 2f - barW, cy - barH / 2f),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(cx + gap / 2f, cy - barH / 2f),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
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
    val outerSize = (82 * scale).dp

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
