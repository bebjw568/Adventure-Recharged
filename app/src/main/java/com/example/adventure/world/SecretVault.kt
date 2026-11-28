package com.example.adventure.world

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.adventure.types.GameState
import com.example.adventure.types.Particle
import com.example.adventure.types.Rect
import com.example.adventure.types.RelicEntity
import com.example.adventure.types.RelicType
import com.example.adventure.types.RoomId
import com.example.adventure.types.Vec2
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Signature Easter Egg Vault for Adventure: Recharged (homage to Warren Robinett's 1980 Secret Room):
 * 1. Hides the microscopic glowing 1-pixel `secret_dot` inside a secluded dead-end alcove of
 *    the Black Castle Catacombs (accessible only via the Arcane Bridge or Lodestone Magnet).
 * 2. Carrying `secret_dot` into the eastern corridor of the Kingdom Glades parts a shimmering
 *    arcane barrier, permanently unlocking the Classic 2600 CRT Filter (persisted in
 *    `adventure_recharged_save_v1`) and opening the Sanctum Gate to the Evil Magician boss fight.
 */
object SecretVault {
    val SECRET_DOT_ROOM: RoomId = RoomId.BLACK_CASTLE_CATACOMBS
    val SECRET_DOT_POS: Vec2 = Vec2(84f, 78f)

    /** Secluded NW dead-end walls inside Black Castle Catacombs sealing off the microscopic dot. */
    val DEADEND_WALLS: List<Rect> = listOf(
        Rect(130f, 36f, 32f, 84f), // Vertical crypt seal on right side of NW corner
        Rect(36f, 120f, 94f, 36f), // Horizontal crypt seal on south side (bridgeable vertically!)
    )

    val BARRIER_ROOM: RoomId = RoomId.KINGDOM_GLADE_NORTH

    /** Shimmering violet-gold arcane barrier in the secluded SE eastern corridor of Emerald Glade. */
    val ARCANE_BARRIER_RECT: Rect = Rect(804f, 412f, 26f, 146f)
    val BARRIER_TRIGGER_RECT: Rect = Rect(736f, 396f, 124f, 168f)

    /** Glowing Sanctum Gate revealed behind the parted arcane barrier. */
    val SANCTUM_GATE_RECT: Rect = Rect(844f, 434f, 74f, 102f)

    data class VaultStepResult(
        val state: GameState,
        val spawnedParticles: List<Particle> = emptyList(),
        val barrierJustParted: Boolean = false,
        val enterSanctumBoss: Boolean = false,
    )

    /** Places the microscopic 1-pixel secret_dot in the Black Castle Catacombs secluded dead-end. */
    fun placeSecretDotInBlackCastle(relics: List<RelicEntity>): List<RelicEntity> {
        val withoutOldDot = relics.filterNot { it.type == RelicType.SECRET_DOT }
        return withoutOldDot + RelicEntity(
            id = "relic_secret_dot",
            type = RelicType.SECRET_DOT,
            roomId = SECRET_DOT_ROOM,
            pos = SECRET_DOT_POS,
            radius = 10f,
        )
    }

    /**
     * Resolves collision with the Black Castle dead-end walls (respecting the Arcane Bridge corridor)
     * and the unparted Kingdom Glades eastern arcane barrier.
     */
    fun resolveVaultCollisions(
        roomId: RoomId,
        candidatePos: Vec2,
        radius: Float,
        bridgeCorridorRect: Rect?,
        barrierParted: Boolean,
    ): Vec2 {
        var pos = candidatePos
        if (roomId == SECRET_DOT_ROOM) {
            val activeWalls = DEADEND_WALLS.filter { wall ->
                val bridged = bridgeCorridorRect != null &&
                    bridgeCorridorRect.contains(candidatePos) &&
                    wall.intersects(bridgeCorridorRect)
                !bridged
            }
            if (activeWalls.isNotEmpty()) {
                pos = RoomGraph.resolveCircleAgainstRects(pos, radius, activeWalls)
            }
        }
        if (roomId == BARRIER_ROOM && !barrierParted) {
            pos = RoomGraph.resolveCircleAgainstRect(pos, radius, ARCANE_BARRIER_RECT)
        }
        return pos
    }

    /** Steps Secret Vault barrier parting and Sanctum Gate entry detection. */
    fun step(state: GameState): VaultStepResult {
        if (state.bossFight != null || state.activeChallengeId != null) {
            return VaultStepResult(state)
        }
        if (state.currentRoomId != BARRIER_ROOM) {
            return VaultStepResult(state)
        }

        val particles = mutableListOf<Particle>()
        var working = state
        var barrierJustParted = false

        val carryingDot = state.hasHeldRelicType(RelicType.SECRET_DOT)
        val dotNearby = state.relics.any {
            it.type == RelicType.SECRET_DOT &&
                it.roomId == BARRIER_ROOM &&
                BARRIER_TRIGGER_RECT.expanded(24f).contains(it.pos)
        }

        // Part the shimmering arcane barrier when carrying (or placing) the 1-pixel secret_dot
        if (!working.secretVaultBarrierParted &&
            (carryingDot || dotNearby) &&
            (BARRIER_TRIGGER_RECT.contains(working.player.pos) ||
                (working.player2 != null && BARRIER_TRIGGER_RECT.contains(working.player2.pos)) ||
                dotNearby)
        ) {
            barrierJustParted = true
            working = working.copy(
                secretVaultBarrierParted = true,
                secretFound = true,
                crtFilterUnlocked = true,
                score = working.score + 1500,
                bannerMessage = "ARCANE BARRIER PARTED! CRT FILTER UNLOCKED · SANCTUM GATE OPEN!",
                bannerTimer = 5.0f,
            )
            spawnVaultBurst(particles, ARCANE_BARRIER_RECT.center, 34, 0xFFB46BFF, 260f)
            spawnVaultBurst(particles, SANCTUM_GATE_RECT.center, 24, 0xFFF6C445, 220f)
        } else if (!working.secretVaultBarrierParted &&
            ARCANE_BARRIER_RECT.expanded(28f).contains(working.player.pos) &&
            working.bannerTimer <= 0.1f
        ) {
            working = working.copy(
                bannerMessage = "A shimmering arcane barrier hums... seek the 1-pixel Secret Dot in Black Castle!",
                bannerTimer = 2.6f,
            )
        }

        // Enter the Evil Magician's Obsidian Sanctum when stepping into the opened Sanctum Gate!
        val enteredGate = working.secretVaultBarrierParted &&
            (SANCTUM_GATE_RECT.contains(working.player.pos) ||
                (working.player2 != null && SANCTUM_GATE_RECT.contains(working.player2.pos)))

        return VaultStepResult(
            state = working,
            spawnedParticles = particles,
            barrierJustParted = barrierJustParted,
            enterSanctumBoss = enteredGate,
        )
    }

    /** Renders the Black Castle dead-end alcove walls and Kingdom Glades arcane barrier / Sanctum Gate. */
    fun DrawScope.drawVaultFeatures(state: GameState, classic2600: Boolean) {
        if (state.bossFight != null || state.activeChallengeId != null) return

        // 1. Secluded dead-end crypt walls in Black Castle Catacombs
        if (state.currentRoomId == SECRET_DOT_ROOM) {
            val corridor = state.bridgeCorridorRect
            for (wall in DEADEND_WALLS) {
                val bridged = corridor != null && wall.intersects(corridor)
                val alpha = if (bridged) 0.32f else 1f
                drawRoundRect(
                    color = Color(0xFF1E1B26).copy(alpha = alpha),
                    topLeft = Offset(wall.x, wall.y),
                    size = Size(wall.width, wall.height),
                    cornerRadius = CornerRadius(if (classic2600) 0f else 5f, if (classic2600) 0f else 5f),
                )
                drawRoundRect(
                    color = Color(0xFF080A0F).copy(alpha = alpha),
                    topLeft = Offset(wall.x, wall.y),
                    size = Size(wall.width, wall.height),
                    cornerRadius = CornerRadius(if (classic2600) 0f else 5f, if (classic2600) 0f else 5f),
                    style = Stroke(width = 3f),
                )
                drawRoundRect(
                    color = Color(0xFF9D6BFF).copy(alpha = alpha * 0.65f),
                    topLeft = Offset(wall.x + 3f, wall.y + 3f),
                    size = Size((wall.width - 6f).coerceAtLeast(2f), (wall.height - 6f).coerceAtLeast(2f)),
                    cornerRadius = CornerRadius(3f, 3f),
                    style = Stroke(width = 1.6f),
                )
            }
        }

        // 2. Shimmering Arcane Barrier & Sanctum Gate in eastern corridor of Kingdom Glade North
        if (state.currentRoomId == BARRIER_ROOM) {
            val anim = state.animTime
            val pulse = 0.6f + 0.4f * sin(anim * 4.5f)
            val gate = SANCTUM_GATE_RECT
            val gateCenter = Offset(gate.center.x, gate.center.y)

            // Sanctum Gate portal arch behind the barrier
            drawRoundRect(
                color = Color(0xFF0A0614),
                topLeft = Offset(gate.x, gate.y),
                size = Size(gate.width, gate.height),
                cornerRadius = CornerRadius(14f, 14f),
            )
            if (state.secretVaultBarrierParted) {
                // Swirling unlocked violet-gold Sanctum Gate portal
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFF6C445).copy(alpha = 0.72f * pulse),
                            Color(0xFFB46BFF).copy(alpha = 0.55f),
                            Color.Transparent,
                        ),
                        center = gateCenter,
                        radius = 52f,
                    ),
                    radius = 52f,
                    center = gateCenter,
                )
                drawCircle(
                    color = Color(0xFFF6C445).copy(alpha = 0.85f),
                    radius = 18f + sin(anim * 6f) * 3f,
                    center = gateCenter,
                    style = Stroke(width = 2.8f),
                )
                drawCircle(
                    color = Color(0xFFB46BFF).copy(alpha = 0.9f),
                    radius = 28f,
                    center = gateCenter,
                    style = Stroke(width = 2.2f),
                )
            }
            drawRoundRect(
                color = if (state.secretVaultBarrierParted) Color(0xFFF6C445) else Color(0xFF7B4AC9),
                topLeft = Offset(gate.x, gate.y),
                size = Size(gate.width, gate.height),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = 3f),
            )

            // Shimmering Arcane Barrier sealing the eastern corridor until Secret Dot is brought
            if (!state.secretVaultBarrierParted) {
                val b = ARCANE_BARRIER_RECT
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFB46BFF).copy(alpha = 0.25f),
                            Color(0xFFE0B3FF).copy(alpha = 0.78f * pulse),
                            Color(0xFFF6C445).copy(alpha = 0.65f * pulse),
                            Color(0xFFB46BFF).copy(alpha = 0.25f),
                        ),
                        startY = b.top,
                        endY = b.bottom,
                    ),
                    topLeft = Offset(b.x, b.y),
                    size = Size(b.width, b.height),
                    cornerRadius = CornerRadius(8f, 8f),
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.85f * pulse),
                    start = Offset(b.center.x, b.top + 8f),
                    end = Offset(b.center.x, b.bottom - 8f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
                drawRoundRect(
                    color = Color(0xFFB46BFF),
                    topLeft = Offset(b.x, b.y),
                    size = Size(b.width, b.height),
                    cornerRadius = CornerRadius(8f, 8f),
                    style = Stroke(width = 2.2f),
                )
            }
        }
    }

    private fun spawnVaultBurst(
        target: MutableList<Particle>,
        origin: Vec2,
        count: Int,
        colorArgb: Long,
        speed: Float,
    ) {
        for (i in 0 until count) {
            val angle = (i.toFloat() / count) * (2f * PI.toFloat()) + Random.nextFloat() * 0.35f
            val spd = speed * (0.5f + Random.nextFloat() * 0.6f)
            val life = 0.35f + Random.nextFloat() * 0.4f
            target.add(
                Particle(
                    pos = origin,
                    vel = Vec2(cos(angle) * spd, sin(angle) * spd),
                    life = life,
                    maxLife = life,
                    size = 3.5f + Random.nextFloat() * 3.5f,
                    colorArgb = colorArgb,
                ),
            )
        }
    }
}
