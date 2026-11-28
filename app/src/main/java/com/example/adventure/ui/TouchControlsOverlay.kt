package com.example.adventure.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.adventure.engine.InputManager
import com.example.adventure.types.GameState
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoldenCrown
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.MazeViolet
import com.example.ui.theme.ObsidianCard

/**
 * Multi-touch mobile & foldable control layer with isolated Pointer IDs:
 * - Left zone: floating virtual analog thumbstick (tracks its own pointer ID)
 * - Right zone: ergonomic circular action buttons (Dash, Use/Parry/Sonar, Drop/Toss)
 * - Center seam stays completely clear for foldable screens.
 */
@Composable
fun TouchControlsOverlay(
    inputManager: InputManager,
    state: GameState,
    modifier: Modifier = Modifier,
) {
    val thumbstick by inputManager.thumbstickState.collectAsStateWithLifecycle()
    val dashPressed by inputManager.dashPressed.collectAsStateWithLifecycle()
    val usePressed by inputManager.usePressed.collectAsStateWithLifecycle()
    val dropPressed by inputManager.dropPressed.collectAsStateWithLifecycle()

    val density = LocalDensity.current
    val maxStickRadiusPx = with(density) { 54.dp.toPx() }
    val idleAnchorPaddingPx = with(density) { 86.dp.toPx() }

    Row(modifier = modifier.fillMaxSize()) {
        // LEFT TOUCH ZONE: Floating Virtual Thumbstick with isolated pointer tracking
        Box(
            modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight()
                .pointerInput(maxStickRadiusPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val activeId = down.id
                        inputManager.onThumbstickDown(
                            pointerId = activeId.value,
                            x = down.position.x,
                            y = down.position.y,
                            maxRadius = maxStickRadiusPx,
                        )

                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val tracked = event.changes.firstOrNull { it.id == activeId }
                                if (tracked == null || !tracked.pressed) {
                                    break
                                }
                                inputManager.onThumbstickMove(
                                    pointerId = activeId.value,
                                    x = tracked.position.x,
                                    y = tracked.position.y,
                                )
                            }
                        } finally {
                            inputManager.onThumbstickUp(activeId.value)
                        }
                    }
                }
                .testTag("virtual_thumbstick_zone"),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseCenter = if (thumbstick.active) {
                    Offset(thumbstick.originX, thumbstick.originY)
                } else {
                    Offset(idleAnchorPaddingPx, size.height - idleAnchorPaddingPx)
                }
                val knobCenter = if (thumbstick.active) {
                    Offset(
                        thumbstick.originX + thumbstick.knobOffsetX,
                        thumbstick.originY + thumbstick.knobOffsetY,
                    )
                } else {
                    baseCenter
                }

                val outerAlpha = if (thumbstick.active) 0.55f else 0.24f
                val fillAlpha = if (thumbstick.active) 0.20f else 0.10f

                // Outer translucent thumbstick base ring
                drawCircle(
                    color = ObsidianCard.copy(alpha = fillAlpha + 0.25f),
                    radius = maxStickRadiusPx,
                    center = baseCenter,
                )
                drawCircle(
                    color = ElectricCyan.copy(alpha = outerAlpha),
                    radius = maxStickRadiusPx,
                    center = baseCenter,
                    style = Stroke(width = 3f),
                )

                // Cardinal guide dots
                val dotOffset = maxStickRadiusPx * 0.72f
                val dotColor = Color.White.copy(alpha = outerAlpha * 0.65f)
                drawCircle(dotColor, 3f, Offset(baseCenter.x, baseCenter.y - dotOffset))
                drawCircle(dotColor, 3f, Offset(baseCenter.x, baseCenter.y + dotOffset))
                drawCircle(dotColor, 3f, Offset(baseCenter.x - dotOffset, baseCenter.y))
                drawCircle(dotColor, 3f, Offset(baseCenter.x + dotOffset, baseCenter.y))

                // Inner tactile analog knob
                val knobRadius = maxStickRadiusPx * 0.42f
                drawCircle(
                    color = if (thumbstick.active) GoldenCrown.copy(alpha = 0.88f) else Color(0x66A2B0C8),
                    radius = knobRadius,
                    center = knobCenter,
                )
                drawCircle(
                    color = Color.White.copy(alpha = if (thumbstick.active) 0.85f else 0.3f),
                    radius = knobRadius,
                    center = knobCenter,
                    style = Stroke(width = 2.5f),
                )
            }
        }

        // CENTER CREASE-SAFE CLEAR ZONE (keeps vertical hinge completely clear)
        Spacer(modifier = Modifier.weight(0.10f))

        // RIGHT TOUCH ZONE: Ergonomic Circular Action Buttons (Dash, Use/Parry, Drop/Toss)
        Box(
            modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight()
                .padding(end = 18.dp, bottom = 18.dp),
        ) {
            val dashReadyFraction = (1f - (state.player.dashCooldown / 0.85f)).coerceIn(0f, 1f)
            val sonarReadyFraction = (1f - (state.sonarCooldown / 0.65f)).coerceIn(0f, 1f)

            Column(
                modifier = Modifier.align(Alignment.BottomEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Upper row: DROP / TOSS button offset ergonomically for thumb arc
                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ErgonomicActionButton(
                        label = stringResource(R.string.action_drop),
                        icon = Icons.AutoMirrored.Filled.CallMade,
                        contentDescriptionText = stringResource(R.string.cd_drop_button),
                        accentColor = MazeViolet,
                        pressed = dropPressed,
                        readyFraction = 1f,
                        size = 60.dp,
                        onPressChange = { inputManager.triggerDrop(it) },
                        modifier = Modifier.testTag("drop_button"),
                    )
                    Spacer(modifier = Modifier.width(24.dp))
                }

                // Lower row: DASH + USE/PARRY primary thumb buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    ErgonomicActionButton(
                        label = stringResource(R.string.action_dash),
                        icon = Icons.Filled.Bolt,
                        contentDescriptionText = stringResource(R.string.cd_dash_button),
                        accentColor = ElectricCyan,
                        pressed = dashPressed,
                        readyFraction = dashReadyFraction,
                        size = 68.dp,
                        onPressChange = { inputManager.triggerDash(it) },
                        modifier = Modifier.testTag("dash_button"),
                    )

                    ErgonomicActionButton(
                        label = stringResource(R.string.action_use),
                        icon = Icons.Filled.Radar,
                        contentDescriptionText = stringResource(R.string.cd_use_button),
                        accentColor = GoldenCrown,
                        pressed = usePressed,
                        readyFraction = sonarReadyFraction,
                        size = 76.dp,
                        onPressChange = { inputManager.triggerUse(it) },
                        modifier = Modifier.testTag("use_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun ErgonomicActionButton(
    label: String,
    icon: ImageVector,
    contentDescriptionText: String,
    accentColor: Color,
    pressed: Boolean,
    readyFraction: Float,
    size: Dp,
    onPressChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = contentDescriptionText }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onPressChange(true)
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        onPressChange(false)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fillAlpha = if (pressed) 0.42f else 0.24f
            drawCircle(
                color = ObsidianCard.copy(alpha = 0.80f),
                radius = this.size.minDimension * 0.5f,
            )
            drawCircle(
                color = accentColor.copy(alpha = fillAlpha),
                radius = this.size.minDimension * 0.46f,
            )

            // Cooldown radial progress ring
            val strokeW = 4.5f
            val inset = strokeW * 0.8f
            drawCircle(
                color = accentColor.copy(alpha = 0.22f),
                radius = this.size.minDimension * 0.5f - inset,
                style = Stroke(width = strokeW),
            )
            drawArc(
                color = if (readyFraction >= 0.99f) accentColor else accentColor.copy(alpha = 0.7f),
                startAngle = -90f,
                sweepAngle = 360f * readyFraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - inset * 2f, this.size.height - inset * 2f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (pressed) Color.White else accentColor,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = HudTextPrimary,
            )
        }
    }
}
