package com.example.adventure.engine

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.example.adventure.types.Vec2
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ThumbstickUiState(
    val active: Boolean = false,
    val pointerId: Long? = null,
    val originX: Float = 0f,
    val originY: Float = 0f,
    val knobOffsetX: Float = 0f,
    val knobOffsetY: Float = 0f,
    val maxRadius: Float = 96f,
)

/**
 * Unified input layer supporting:
 * - Desktop / hardware keyboards (WASD / Arrow Keys, Space = Dash, E/J = Use/Parry, Q/K = Drop/Toss)
 * - Mobile & foldable multi-touch with isolated Pointer IDs for the floating virtual thumbstick
 *   and ergonomic right-side circular action buttons.
 */
class InputManager {
    private val pressedKeys = mutableSetOf<Key>()

    @Volatile
    var coopEnabled: Boolean = false

    @Volatile
    private var touchMoveVector: Vec2 = Vec2.ZERO

    @Volatile
    private var dashQueued: Boolean = false

    @Volatile
    private var useQueued: Boolean = false

    @Volatile
    private var dropQueued: Boolean = false

    @Volatile
    private var p2DashQueued: Boolean = false

    @Volatile
    private var p2UseQueued: Boolean = false

    @Volatile
    private var p2DropQueued: Boolean = false

    @Volatile
    private var p2UseHeld: Boolean = false

    private val _thumbstickState = MutableStateFlow(ThumbstickUiState())
    val thumbstickState: StateFlow<ThumbstickUiState> = _thumbstickState.asStateFlow()

    private val _dashPressed = MutableStateFlow(false)
    val dashPressed: StateFlow<Boolean> = _dashPressed.asStateFlow()

    private val _usePressed = MutableStateFlow(false)
    val usePressed: StateFlow<Boolean> = _usePressed.asStateFlow()

    private val _dropPressed = MutableStateFlow(false)
    val dropPressed: StateFlow<Boolean> = _dropPressed.asStateFlow()

    fun handleKeyEvent(event: KeyEvent): Boolean {
        val k = event.key
        val isDown = event.type == KeyEventType.KeyDown
        val isUp = event.type == KeyEventType.KeyUp

        when (k) {
            Key.W, Key.DirectionUp,
            Key.S, Key.DirectionDown,
            Key.A, Key.DirectionLeft,
            Key.D, Key.DirectionRight,
            -> {
                if (isDown) pressedKeys.add(k)
                if (isUp) pressedKeys.remove(k)
                return true
            }

            Key.Spacebar -> {
                if (isDown && !pressedKeys.contains(k)) {
                    dashQueued = true
                }
                if (isDown) {
                    pressedKeys.add(k)
                    _dashPressed.value = true
                } else if (isUp) {
                    pressedKeys.remove(k)
                    _dashPressed.value = false
                }
                return true
            }

            Key.E, Key.J -> {
                if (isDown && !pressedKeys.contains(k)) {
                    useQueued = true
                }
                if (isDown) {
                    pressedKeys.add(k)
                    _usePressed.value = true
                } else if (isUp) {
                    pressedKeys.remove(k)
                    _usePressed.value = false
                }
                return true
            }

            Key.Q, Key.K -> {
                if (isDown && !pressedKeys.contains(k)) {
                    dropQueued = true
                }
                if (isDown) {
                    pressedKeys.add(k)
                    _dropPressed.value = true
                } else if (isUp) {
                    pressedKeys.remove(k)
                    _dropPressed.value = false
                }
                return true
            }

            // Player 2 Local Co-op actions: Shift = Dash, Enter = Use/Parry, Backspace = Drop/Toss
            Key.ShiftLeft, Key.ShiftRight -> {
                if (isDown && !pressedKeys.contains(k)) {
                    p2DashQueued = true
                }
                if (isDown) pressedKeys.add(k) else if (isUp) pressedKeys.remove(k)
                return coopEnabled
            }

            Key.Enter, Key.NumPadEnter -> {
                if (isDown && !pressedKeys.contains(k)) {
                    p2UseQueued = true
                }
                if (isDown) {
                    pressedKeys.add(k)
                    p2UseHeld = true
                } else if (isUp) {
                    pressedKeys.remove(k)
                    p2UseHeld = false
                }
                return coopEnabled
            }

            Key.Backspace -> {
                if (isDown && !pressedKeys.contains(k)) {
                    p2DropQueued = true
                }
                if (isDown) pressedKeys.add(k) else if (isUp) pressedKeys.remove(k)
                return coopEnabled
            }

            else -> return false
        }
    }

    fun onThumbstickDown(pointerId: Long, x: Float, y: Float, maxRadius: Float) {
        if (_thumbstickState.value.active) return
        _thumbstickState.value = ThumbstickUiState(
            active = true,
            pointerId = pointerId,
            originX = x,
            originY = y,
            knobOffsetX = 0f,
            knobOffsetY = 0f,
            maxRadius = maxRadius,
        )
        touchMoveVector = Vec2.ZERO
    }

    fun onThumbstickMove(pointerId: Long, x: Float, y: Float) {
        val current = _thumbstickState.value
        if (!current.active || current.pointerId != pointerId) return

        val rawDx = x - current.originX
        val rawDy = y - current.originY
        val dist = kotlin.math.hypot(rawDx, rawDy)
        val clampedDist = dist.coerceAtMost(current.maxRadius)

        val dirX = if (dist > 0.001f) rawDx / dist else 0f
        val dirY = if (dist > 0.001f) rawDy / dist else 0f

        val knobX = dirX * clampedDist
        val knobY = dirY * clampedDist

        _thumbstickState.value = current.copy(
            knobOffsetX = knobX,
            knobOffsetY = knobY,
        )

        val normalizedMagnitude = (clampedDist / current.maxRadius).coerceIn(0f, 1f)
        // Small analog deadzone for crisp control
        touchMoveVector = if (normalizedMagnitude > 0.12f) {
            val scaledMag = ((normalizedMagnitude - 0.12f) / 0.88f).coerceIn(0f, 1f)
            Vec2(dirX * scaledMag, dirY * scaledMag)
        } else {
            Vec2.ZERO
        }
    }

    fun onThumbstickUp(pointerId: Long) {
        val current = _thumbstickState.value
        if (!current.active || current.pointerId != pointerId) return
        _thumbstickState.value = ThumbstickUiState(maxRadius = current.maxRadius)
        touchMoveVector = Vec2.ZERO
    }

    fun triggerDash(pressed: Boolean) {
        if (pressed && !_dashPressed.value) {
            dashQueued = true
        }
        _dashPressed.value = pressed
    }

    fun triggerUse(pressed: Boolean) {
        if (pressed && !_usePressed.value) {
            useQueued = true
        }
        _usePressed.value = pressed
    }

    fun triggerDrop(pressed: Boolean) {
        if (pressed && !_dropPressed.value) {
            dropQueued = true
        }
        _dropPressed.value = pressed
    }

    /** Returns Player 1 360-degree analog movement vector in [-1, 1] magnitude. */
    fun readMovementVector(): Vec2 {
        val touch = touchMoveVector
        if (touch.length() > 0.01f) return touch

        var kx = 0f
        var ky = 0f
        if (Key.A in pressedKeys || (!coopEnabled && Key.DirectionLeft in pressedKeys)) kx -= 1f
        if (Key.D in pressedKeys || (!coopEnabled && Key.DirectionRight in pressedKeys)) kx += 1f
        if (Key.W in pressedKeys || (!coopEnabled && Key.DirectionUp in pressedKeys)) ky -= 1f
        if (Key.S in pressedKeys || (!coopEnabled && Key.DirectionDown in pressedKeys)) ky += 1f

        val keyVec = Vec2(kx, ky)
        return if (keyVec.length() > 1f) keyVec.normalized() else keyVec
    }

    /** Returns Player 2 movement vector (Arrow Keys) when 2P Local Co-op is enabled. */
    fun readPlayer2MovementVector(): Vec2 {
        if (!coopEnabled) return Vec2.ZERO
        var kx = 0f
        var ky = 0f
        if (Key.DirectionLeft in pressedKeys) kx -= 1f
        if (Key.DirectionRight in pressedKeys) kx += 1f
        if (Key.DirectionUp in pressedKeys) ky -= 1f
        if (Key.DirectionDown in pressedKeys) ky += 1f
        val keyVec = Vec2(kx, ky)
        return if (keyVec.length() > 1f) keyVec.normalized() else keyVec
    }

    fun isUseHeld(): Boolean = _usePressed.value

    fun isP2UseHeld(): Boolean = coopEnabled && p2UseHeld

    fun consumeDash(): Boolean {
        val queued = dashQueued
        dashQueued = false
        return queued
    }

    fun consumeUse(): Boolean {
        val queued = useQueued
        useQueued = false
        return queued
    }

    fun consumeDrop(): Boolean {
        val queued = dropQueued
        dropQueued = false
        return queued
    }

    fun consumeP2Dash(): Boolean {
        val queued = p2DashQueued
        p2DashQueued = false
        return queued
    }

    fun consumeP2Use(): Boolean {
        val queued = p2UseQueued
        p2UseQueued = false
        return queued
    }

    fun consumeP2Drop(): Boolean {
        val queued = p2DropQueued
        p2DropQueued = false
        return queued
    }

    fun reset() {
        pressedKeys.clear()
        touchMoveVector = Vec2.ZERO
        dashQueued = false
        useQueued = false
        dropQueued = false
        p2DashQueued = false
        p2UseQueued = false
        p2DropQueued = false
        p2UseHeld = false
        _thumbstickState.value = ThumbstickUiState()
        _dashPressed.value = false
        _usePressed.value = false
        _dropPressed.value = false
    }
}
