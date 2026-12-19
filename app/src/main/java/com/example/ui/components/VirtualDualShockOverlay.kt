package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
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

private val EditAccent = Color(0xFF3B82F6)
private val PadFill = Color(0xFF10131B)

/**
 * PPSSPP-style on-screen DualShock 2:
 *  - D-pad bottom-left, face buttons (triangle/circle/cross/square) bottom-right
 *  - left/right analog beside them at the bottom
 *  - L2/L1 top-left, R1/R2 top-right, SELECT / pause / START bottom-center
 * Everything is translucent (settings.touchOpacity) and sized by settings.touchScale.
 */
@Composable
fun VirtualDualShockOverlay(
    settings: EmulatorSettings,
    controllerState: ControllerState,
    onButtonChanged: (Ps2Button, Boolean) -> Unit,
    onStickChanged: (isLeft: Boolean, x: Float, y: Float) -> Unit,
    onPauseClick: () -> Unit = {},
    isEditMode: Boolean = false,
    onDragGroup: ((group: String, dx: Float, dy: Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val alpha = settings.touchOpacity.coerceIn(0.2f, 1f)
    val scale = settings.touchScale.coerceIn(0.75f, 1.35f)
    val pressed = controllerState.pressedButtons

    // Stable callbacks so long-lived pointerInput blocks never call a stale lambda.
    val currentOnButton by rememberUpdatedState(onButtonChanged)
    val currentOnStick by rememberUpdatedState(onStickChanged)
    val buttonCb = remember { { b: Ps2Button, p: Boolean -> currentOnButton(b, p) } }
    val stickCb = remember { { left: Boolean, x: Float, y: Float -> currentOnStick(left, x, y) } }

    // If the overlay leaves composition (pause menu, etc.) nothing may stay "held".
    DisposableEffect(Unit) {
        onDispose {
            Ps2Button.entries.forEach { buttonCb(it, false) }
            stickCb(true, 0f, 0f)
            stickCb(false, 0f, 0f)
        }
    }

    fun dragModifier(group: String): Modifier =
        if (isEditMode && onDragGroup != null) {
            Modifier.pointerInput("drag_$group") {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragGroup(group, dragAmount.x, dragAmount.y)
                }
            }
        } else Modifier

    Box(modifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        // Top shoulders: L2 L1 (left) ... R1 R2 (right). Kept below the top HUD/quick-action row.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(start = 12.dp, end = 12.dp, top = 44.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShoulderTouchButton(Ps2Button.L2, Ps2Button.L2 in pressed, alpha, scale, isEditMode, buttonCb)
                ShoulderTouchButton(Ps2Button.L1, Ps2Button.L1 in pressed, alpha, scale, isEditMode, buttonCb)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShoulderTouchButton(Ps2Button.R1, Ps2Button.R1 in pressed, alpha, scale, isEditMode, buttonCb)
                ShoulderTouchButton(Ps2Button.R2, Ps2Button.R2 in pressed, alpha, scale, isEditMode, buttonCb)
            }
        }

        // D-pad (bottom-left)
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, bottom = 84.dp)
                .offset { IntOffset(settings.dpadOffsetX.roundToInt(), settings.dpadOffsetY.roundToInt()) }
                .then(dragModifier("dpad"))
        ) {
            DpadPad(pressed, alpha, scale, isEditMode, buttonCb)
        }

        // Left analog (bottom, right of the D-pad)
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 152.dp, bottom = 10.dp)
                .offset { IntOffset(settings.leftStickOffsetX.roundToInt(), settings.leftStickOffsetY.roundToInt()) }
                .then(dragModifier("lstick"))
        ) {
            AnalogStickPad(
                isLeft = true,
                stickX = controllerState.leftStickX,
                stickY = controllerState.leftStickY,
                alpha = alpha,
                scale = scale,
                isEditMode = isEditMode,
                onStickChanged = stickCb
            )
        }

        // Right analog (bottom, left of the face buttons)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 152.dp, bottom = 10.dp)
                .offset { IntOffset(settings.rightStickOffsetX.roundToInt(), settings.rightStickOffsetY.roundToInt()) }
                .then(dragModifier("rstick"))
        ) {
            AnalogStickPad(
                isLeft = false,
                stickX = controllerState.rightStickX,
                stickY = controllerState.rightStickY,
                alpha = alpha,
                scale = scale,
                isEditMode = isEditMode,
                onStickChanged = stickCb
            )
        }

        // Face buttons (bottom-right)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 84.dp)
                .offset { IntOffset(settings.faceOffsetX.roundToInt(), settings.faceOffsetY.roundToInt()) }
                .then(dragModifier("face"))
        ) {
            FaceButtonsCluster(pressed, alpha, scale, isEditMode, buttonCb)
        }

        // Bottom center: SELECT [ || ] START
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CenterSystemTouchButton(Ps2Button.SELECT, Ps2Button.SELECT in pressed, alpha, isEditMode, buttonCb)
            CenterPauseTouchButton(alpha, isEditMode, onPauseClick)
            CenterSystemTouchButton(Ps2Button.START, Ps2Button.START in pressed, alpha, isEditMode, buttonCb)
        }
    }
}

/** Press-and-hold: down -> pressed, all fingers up (or cancellation) -> released. */
private fun Modifier.holdButton(
    button: Ps2Button,
    enabled: Boolean,
    onButtonChanged: (Ps2Button, Boolean) -> Unit
): Modifier = if (!enabled) this else pointerInput(button) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        onButtonChanged(button, true)
        try {
            do {
                val event = awaitPointerEvent()
            } while (event.changes.any { it.pressed })
        } finally {
            onButtonChanged(button, false)
        }
    }
}

@Composable
private fun DpadPad(
    pressed: Set<Ps2Button>,
    alpha: Float,
    scale: Float,
    isEditMode: Boolean,
    onButtonChanged: (Ps2Button, Boolean) -> Unit
) {
    val boxSize = (128 * scale).dp
    Box(
        modifier = Modifier
            .size(boxSize)
            .testTag("touch_dpad")
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput("dpad") {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var active: Set<Ps2Button> = emptySet()
                            fun apply(pos: Offset) {
                                val next = dpadDirections(pos.x, pos.y, size.width.toFloat(), size.height.toFloat())
                                (active - next).forEach { onButtonChanged(it, false) }
                                (next - active).forEach { onButtonChanged(it, true) }
                                active = next
                            }
                            try {
                                apply(down.position)
                                do {
                                    val event = awaitPointerEvent()
                                    val pointer = event.changes.firstOrNull { it.id == down.id }
                                    if (pointer != null && pointer.pressed) apply(pointer.position)
                                } while (event.changes.any { it.id == down.id && it.pressed })
                            } finally {
                                active.forEach { onButtonChanged(it, false) }
                            }
                        }
                    }
                } else Modifier
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = size.minDimension
            val c = s / 2f
            val a = s * 0.17f
            val plus = Path().apply {
                moveTo(c - a, 0f); lineTo(c + a, 0f); lineTo(c + a, c - a)
                lineTo(s, c - a); lineTo(s, c + a); lineTo(c + a, c + a)
                lineTo(c + a, s); lineTo(c - a, s); lineTo(c - a, c + a)
                lineTo(0f, c + a); lineTo(0f, c - a); lineTo(c - a, c - a)
                close()
            }
            drawPath(plus, PadFill.copy(alpha = alpha * 0.55f))
            drawPath(
                plus,
                if (isEditMode) EditAccent else Color.White.copy(alpha = alpha * 0.6f),
                style = Stroke(width = 2.5f, join = StrokeJoin.Round)
            )
            val arm = Color.White.copy(alpha = (alpha + 0.2f).coerceAtMost(0.85f))
            if (Ps2Button.UP in pressed) drawRect(arm, Offset(c - a, 0f), Size(2 * a, c - a))
            if (Ps2Button.DOWN in pressed) drawRect(arm, Offset(c - a, c + a), Size(2 * a, c - a))
            if (Ps2Button.LEFT in pressed) drawRect(arm, Offset(0f, c - a), Size(c - a, 2 * a))
            if (Ps2Button.RIGHT in pressed) drawRect(arm, Offset(c + a, c - a), Size(c - a, 2 * a))

            fun glyph(btn: Ps2Button, cx: Float, cy: Float) {
                val r = a * 0.55f
                val path = Path().apply {
                    when (btn) {
                        Ps2Button.UP -> { moveTo(cx, cy - r); lineTo(cx + r, cy + r * 0.7f); lineTo(cx - r, cy + r * 0.7f) }
                        Ps2Button.DOWN -> { moveTo(cx, cy + r); lineTo(cx + r, cy - r * 0.7f); lineTo(cx - r, cy - r * 0.7f) }
                        Ps2Button.LEFT -> { moveTo(cx - r, cy); lineTo(cx + r * 0.7f, cy - r); lineTo(cx + r * 0.7f, cy + r) }
                        else -> { moveTo(cx + r, cy); lineTo(cx - r * 0.7f, cy - r); lineTo(cx - r * 0.7f, cy + r) }
                    }
                    close()
                }
                drawPath(path, if (btn in pressed) Color.Black else Color.White.copy(alpha = 0.9f))
            }
            glyph(Ps2Button.UP, c, (c - a) / 2f)
            glyph(Ps2Button.DOWN, c, c + a + (c - a) / 2f)
            glyph(Ps2Button.LEFT, (c - a) / 2f, c)
            glyph(Ps2Button.RIGHT, c + a + (c - a) / 2f, c)
        }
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
    val clusterSize = (136 * scale).dp
    val btnSize = (48 * scale).dp
    Box(modifier = Modifier.size(clusterSize)) {
        FaceButton(Ps2Button.TRIANGLE, Ps2Button.TRIANGLE in pressed, Ps2TriangleGreen, alpha, isEditMode, Modifier.align(Alignment.TopCenter).size(btnSize), onButtonChanged)
        FaceButton(Ps2Button.CROSS, Ps2Button.CROSS in pressed, Ps2CrossBlue, alpha, isEditMode, Modifier.align(Alignment.BottomCenter).size(btnSize), onButtonChanged)
        FaceButton(Ps2Button.SQUARE, Ps2Button.SQUARE in pressed, Ps2SquarePink, alpha, isEditMode, Modifier.align(Alignment.CenterStart).size(btnSize), onButtonChanged)
        FaceButton(Ps2Button.CIRCLE, Ps2Button.CIRCLE in pressed, Ps2CircleRed, alpha, isEditMode, Modifier.align(Alignment.CenterEnd).size(btnSize), onButtonChanged)
    }
}

@Composable
private fun FaceButton(
    button: Ps2Button,
    isPressed: Boolean,
    accent: Color,
    alpha: Float,
    isEditMode: Boolean,
    modifier: Modifier,
    onButtonChanged: (Ps2Button, Boolean) -> Unit
) {
    val glyphColor = if (isPressed) Color.Black else accent.copy(alpha = 0.95f)
    Surface(
        modifier = modifier
            .testTag("touch_btn_${button.name.lowercase()}")
            .holdButton(button, !isEditMode, onButtonChanged),
        shape = CircleShape,
        color = if (isPressed) accent.copy(alpha = (alpha + 0.25f).coerceAtMost(0.95f)) else PadFill.copy(alpha = alpha * 0.55f),
        border = BorderStroke(
            width = if (isEditMode) 2.dp else 1.5.dp,
            color = if (isPressed || isEditMode) accent else Color.White.copy(alpha = alpha * 0.6f)
        )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) { drawFaceGlyph(button, glyphColor) }
    }
}

private fun DrawScope.drawFaceGlyph(button: Ps2Button, color: Color) {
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
            drawPath(path, color, style = Stroke(width = strokeWidth, join = StrokeJoin.Round))
        }
        Ps2Button.CIRCLE -> drawCircle(color, r * 0.92f, Offset(cx, cy), style = Stroke(width = strokeWidth))
        Ps2Button.CROSS -> {
            val d = r * 0.82f
            drawLine(color, Offset(cx - d, cy - d), Offset(cx + d, cy + d), strokeWidth, StrokeCap.Round)
            drawLine(color, Offset(cx + d, cy - d), Offset(cx - d, cy + d), strokeWidth, StrokeCap.Round)
        }
        Ps2Button.SQUARE -> {
            val side = r * 1.65f
            drawRoundRect(
                color = color,
                topLeft = Offset(cx - side / 2f, cy - side / 2f),
                size = Size(side, side),
                cornerRadius = CornerRadius(strokeWidth * 0.6f, strokeWidth * 0.6f),
                style = Stroke(width = strokeWidth)
            )
        }
        else -> Unit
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
    Surface(
        modifier = Modifier
            .width((66 * scale).dp)
            .height((40 * scale).dp)
            .testTag("touch_btn_${button.name.lowercase()}")
            .holdButton(button, !isEditMode, onButtonChanged),
        shape = RoundedCornerShape(14.dp),
        color = if (isPressed) EditAccent.copy(alpha = 0.85f) else PadFill.copy(alpha = alpha * 0.55f),
        border = BorderStroke(1.5.dp, if (isEditMode) EditAccent else Color.White.copy(alpha = alpha * 0.6f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text = button.label, style = MaterialTheme.typography.labelLarge, color = Color.White)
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
            .width(68.dp)
            .height(30.dp)
            .testTag("touch_btn_${button.name.lowercase()}")
            .holdButton(button, !isEditMode, onButtonChanged),
        shape = RoundedCornerShape(999.dp),
        color = if (isPressed) EditAccent.copy(alpha = 0.85f) else PadFill.copy(alpha = alpha * 0.55f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = alpha * 0.55f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text = button.label, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
    }
}

@Composable
private fun CenterPauseTouchButton(alpha: Float, isEditMode: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .width(42.dp)
            .height(30.dp)
            .testTag("touch_btn_pause")
            .then(if (!isEditMode) Modifier.clickable(onClick = onClick) else Modifier),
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
            drawRoundRect(Color.White, Offset(cx - gap / 2f - barW, cy - barH / 2f), Size(barW, barH), CornerRadius(barW / 2f, barW / 2f))
            drawRoundRect(Color.White, Offset(cx + gap / 2f, cy - barH / 2f), Size(barW, barH), CornerRadius(barW / 2f, barW / 2f))
        }
    }
}

@Composable
private fun AnalogStickPad(
    isLeft: Boolean,
    stickX: Float,
    stickY: Float,
    alpha: Float,
    scale: Float,
    isEditMode: Boolean,
    onStickChanged: (Boolean, Float, Float) -> Unit
) {
    val outerSize = (104 * scale).dp
    Box(
        modifier = Modifier
            .size(outerSize)
            .testTag(if (isLeft) "touch_stick_left" else "touch_stick_right")
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput(isLeft) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val center = Offset(size.width / 2f, size.height / 2f)
                            // Same travel as the drawn knob so what you see is what the game gets.
                            val maxTravel = (size.width / 2f) * 0.55f
                            fun update(pos: Offset) {
                                val dx = pos.x - center.x
                                val dy = pos.y - center.y
                                val dist = hypot(dx, dy)
                                val k = if (dist > maxTravel) maxTravel / dist else 1f
                                onStickChanged(
                                    isLeft,
                                    ((dx * k) / maxTravel).coerceIn(-1f, 1f),
                                    ((dy * k) / maxTravel).coerceIn(-1f, 1f)
                                )
                            }
                            try {
                                update(down.position)
                                do {
                                    val event = awaitPointerEvent()
                                    val pointer = event.changes.firstOrNull { it.id == down.id }
                                    if (pointer != null && pointer.pressed) update(pointer.position)
                                } while (event.changes.any { it.id == down.id && it.pressed })
                            } finally {
                                onStickChanged(isLeft, 0f, 0f)
                            }
                        }
                    }
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(PadFill.copy(alpha = alpha * 0.45f), radius, center)
            drawCircle(
                color = if (isEditMode) EditAccent else Color.White.copy(alpha = alpha * 0.55f),
                radius = radius,
                center = center,
                style = Stroke(width = if (isEditMode) 3f else 2f)
            )
            val travel = radius * 0.55f
            val knob = Offset(center.x + stickX * travel, center.y + stickY * travel)
            drawCircle(Color(0xFFCBD5E1).copy(alpha = (alpha + 0.15f).coerceAtMost(0.95f)), radius * 0.38f, knob)
            drawCircle(Color(0xFF1E293B).copy(alpha = 0.85f), radius * 0.22f, knob)
        }
    }
}
