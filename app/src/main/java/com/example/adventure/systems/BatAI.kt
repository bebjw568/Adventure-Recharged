package com.example.adventure.systems

import com.example.adventure.types.GameState
import com.example.adventure.types.Particle
import com.example.adventure.types.SonarRipple
import com.example.adventure.types.Vec2
import com.example.adventure.world.RoomGraph
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Global roaming Black Bat AI:
 * - Roams across all 12 rooms with a curiosity cooldown timer.
 * - Chimes upon entering the player's room, swoops along a curved quadratic Bezier path,
 *   and swaps its carried relic with the player's held relic (or a nearby floor relic).
 * - Can be swatted away with a Crystal Sword Parry Dash.
 */
object BatAI {
    private const val BAT_ROAM_SPEED = 205f
    private const val BAT_SWOOP_DURATION = 1.05f
    private const val CURIOSITY_RESET_AFTER_SWAP = 6.5f
    private const val CURIOSITY_RESET_AFTER_SWAT = 7.5f
    private const val SWAT_STUN_DURATION = 2.2f

    data class BatStepResult(
        val state: GameState,
        val spawnedParticles: List<Particle> = emptyList(),
        val spawnedRipples: List<SonarRipple> = emptyList(),
    )

    fun step(state: GameState, dt: Float): BatStepResult {
        val particles = mutableListOf<Particle>()
        val ripples = mutableListOf<SonarRipple>()

        var bat = state.bat
        var player = state.player
        val relics = state.relics.toMutableList()
        var bannerMessage = state.bannerMessage
        var bannerTimer = state.bannerTimer
        var score = state.score

        var bRoomId = bat.roomId
        var bPos = bat.pos
        var bVel = bat.vel
        var bFacing = bat.facing
        var bHeldId = bat.heldRelicId
        var bCuriosity = (bat.curiosityTimer - dt).coerceAtLeast(0f)
        var bRoamTimer = (bat.roamTimer - dt).coerceAtLeast(0f)
        var bRoamTarget = bat.roamTargetRoom
        var bSwoopActive = bat.swoopActive
        var bSwoopProgress = bat.swoopProgress
        var bSwoopStart = bat.swoopStart
        var bSwoopControl = bat.swoopControl
        var bSwoopEnd = bat.swoopEnd
        var bStunTimer = (bat.stunTimer - dt).coerceAtLeast(0f)
        var bChimeTimer = (bat.chimeTimer - dt).coerceAtLeast(0f)
        var bRoomCooldown = (bat.roomTransitionCooldown - dt).coerceAtLeast(0f)
        val bWing = bat.wingPhase + dt * 15f

        val inPlayerRoom = bRoomId == state.currentRoomId

        // 1. Check Sword Parry Dash swat-away counterplay!
        if (inPlayerRoom && bStunTimer <= 0f && player.parryDashTimer > 0f) {
            val distToPlayer = bPos.distanceTo(player.pos)
            if (distToPlayer <= 88f) {
                val knockDir = (bPos - player.pos).normalized()
                bStunTimer = SWAT_STUN_DURATION
                bCuriosity = CURIOSITY_RESET_AFTER_SWAT
                bSwoopActive = false
                bVel = knockDir * 360f
                bRoamTarget = RoomGraph.getConnectedRooms(bRoomId, state.unlockedGates).randomOrNull()
                score += 150
                bannerMessage = "Swatted the Black Bat away! (+150)"
                bannerTimer = 2.2f
                spawnBurst(particles, bPos, 18, 0xFF3CE8FF, 230f)
            }
        }

        if (bStunTimer > 0f) {
            // Stunned / swatted away: flutter rapidly toward exit
            bPos += bVel * dt
            bVel *= 0.90f
            bPos = Vec2(
                x = bPos.x.coerceIn(48f, RoomGraph.WORLD_WIDTH - 48f),
                y = bPos.y.coerceIn(48f, RoomGraph.WORLD_HEIGHT - 48f),
            )
        } else if (inPlayerRoom && bCuriosity <= 0f) {
            // 2. Curved Swoop toward player's held relic (or nearest floor relic)
            val targetRelic = player.heldItemId?.let { id -> relics.firstOrNull { it.id == id } }
                ?: relics.firstOrNull { it.roomId == bRoomId && it.id != bHeldId && it.id != player.secondaryHeldItemId }

            if (targetRelic != null) {
                if (!bSwoopActive) {
                    bSwoopActive = true
                    bSwoopProgress = 0f
                    bSwoopStart = bPos
                    bSwoopEnd = targetRelic.pos
                    val mid = (bPos + targetRelic.pos) * 0.5f
                    val perp = Vec2(-(targetRelic.pos.y - bPos.y), targetRelic.pos.x - bPos.x).normalized()
                    val curveSide = if ((state.frameTick % 2L) == 0L) 1f else -1f
                    bSwoopControl = mid + perp * (135f * curveSide)
                } else {
                    // Gently track moving target near end of arc
                    bSwoopEnd = bSwoopEnd + (targetRelic.pos - bSwoopEnd) * 0.14f
                }

                bSwoopProgress = (bSwoopProgress + dt / BAT_SWOOP_DURATION).coerceAtMost(1f)
                val t = bSwoopProgress
                val invT = 1f - t
                val nextPos = Vec2(
                    x = invT * invT * bSwoopStart.x + 2f * invT * t * bSwoopControl.x + t * t * bSwoopEnd.x,
                    y = invT * invT * bSwoopStart.y + 2f * invT * t * bSwoopControl.y + t * t * bSwoopEnd.y,
                )
                val delta = nextPos - bPos
                if (delta.length() > 0.2f) bFacing = delta.normalized()
                bPos = nextPos

                // Swap relic when reaching the target!
                if (bPos.distanceTo(targetRelic.pos) <= 34f || bSwoopProgress >= 1f) {
                    val previousBatRelicId = bHeldId
                    val stolenFromPlayer = targetRelic.id == player.heldItemId

                    bHeldId = targetRelic.id

                    if (stolenFromPlayer) {
                        // Give player whatever the Bat was carrying (if anything)
                        player = player.copy(heldItemId = previousBatRelicId)
                        if (previousBatRelicId != null) {
                            val idx = relics.indexOfFirst { it.id == previousBatRelicId }
                            if (idx >= 0) {
                                relics[idx] = relics[idx].copy(
                                    roomId = bRoomId,
                                    pos = player.pos + player.facing.normalized() * 24f,
                                    vel = Vec2.ZERO,
                                )
                            }
                            val givenName = relics.firstOrNull { it.id == previousBatRelicId }?.type?.displayName ?: "a relic"
                            bannerMessage = "Black Bat swapped your ${targetRelic.type.displayName} for $givenName!"
                        } else {
                            bannerMessage = "Black Bat snatched your ${targetRelic.type.displayName}!"
                        }
                        bannerTimer = 3.0f
                    } else {
                        // Drop Bat's previous relic onto the floor where the stolen floor relic was
                        if (previousBatRelicId != null) {
                            val idx = relics.indexOfFirst { it.id == previousBatRelicId }
                            if (idx >= 0) {
                                relics[idx] = relics[idx].copy(
                                    roomId = bRoomId,
                                    pos = targetRelic.pos,
                                    vel = Vec2.ZERO,
                                    pickupCooldown = 0.4f,
                                )
                            }
                        }
                        bannerMessage = "Black Bat swooped off with the ${targetRelic.type.displayName}!"
                        bannerTimer = 2.6f
                    }

                    spawnBurst(particles, bPos, 16, 0xFF9D6BFF, 190f)
                    bCuriosity = CURIOSITY_RESET_AFTER_SWAP
                    bSwoopActive = false
                    bRoamTimer = 1.2f
                    bRoamTarget = RoomGraph.getConnectedRooms(bRoomId, state.unlockedGates).randomOrNull()
                }
            } else {
                // No relic to swap in this room; pick a new room to explore
                bSwoopActive = false
                bCuriosity = 3.0f
                bRoamTarget = RoomGraph.getConnectedRooms(bRoomId, state.unlockedGates).randomOrNull()
            }
        } else {
            // 3. Global roaming across the 12-room graph (works both on-screen and off-screen!)
            bSwoopActive = false
            val connected = RoomGraph.getConnectedRooms(bRoomId, state.unlockedGates)
            if (bRoamTarget == null || bRoamTarget !in connected || bRoamTimer <= 0f) {
                bRoamTarget = connected.randomOrNull()
                bRoamTimer = 3.0f + Random.nextFloat() * 3.0f
            }

            val destRoom = bRoamTarget
            if (destRoom != null) {
                val doorPos = RoomGraph.doorwayPositionTo(bRoomId, destRoom)
                val toDoor = (doorPos - bPos).normalized()
                // Add curved sinusoidal flutter while flying
                val flutter = Vec2(-toDoor.y, toDoor.x) * (sin(state.animTime * 5.2f) * 52f)
                bVel = toDoor * BAT_ROAM_SPEED + flutter
                bFacing = bVel.normalized()
                bPos += bVel * dt

                if (bRoomCooldown <= 0f && bPos.distanceTo(doorPos) <= 46f) {
                    val fromRoom = bRoomId
                    bRoomId = destRoom
                    bPos = RoomGraph.arrivalPosition(fromRoom, destRoom)
                    bRoomCooldown = 0.7f
                    bRoamTarget = RoomGraph.getConnectedRooms(bRoomId, state.unlockedGates)
                        .filter { it != fromRoom }
                        .randomOrNull()
                        ?: fromRoom
                    bRoamTimer = 3.2f + Random.nextFloat() * 2.5f

                    // Entering the player's room triggers the signature Bat Chime!
                    if (bRoomId == state.currentRoomId) {
                        bChimeTimer = 0.9f
                        ripples.add(
                            SonarRipple(
                                origin = bPos,
                                roomId = bRoomId,
                                radius = 14f,
                                maxRadius = 260f,
                                alpha = 0.95f,
                                isSonarPulse = false,
                            ),
                        )
                        bannerMessage = "♪ The Black Bat chimes overhead!"
                        bannerTimer = 2.0f
                    }
                }
            }
        }

        // Sync Bat's carried relic position & room cleanly across transitions
        if (bHeldId != null) {
            val idx = relics.indexOfFirst { it.id == bHeldId }
            if (idx >= 0) {
                relics[idx] = relics[idx].copy(
                    roomId = bRoomId,
                    pos = bPos + Vec2(0f, 18f),
                    vel = Vec2.ZERO,
                )
            }
        }

        val updatedBat = bat.copy(
            roomId = bRoomId,
            pos = bPos,
            vel = bVel,
            facing = bFacing,
            heldRelicId = bHeldId,
            curiosityTimer = bCuriosity,
            roamTimer = bRoamTimer,
            roamTargetRoom = bRoamTarget,
            swoopActive = bSwoopActive,
            swoopProgress = bSwoopProgress,
            swoopStart = bSwoopStart,
            swoopControl = bSwoopControl,
            swoopEnd = bSwoopEnd,
            stunTimer = bStunTimer,
            chimeTimer = bChimeTimer,
            wingPhase = bWing,
            roomTransitionCooldown = bRoomCooldown,
        )

        return BatStepResult(
            state = state.copy(
                player = player,
                bat = updatedBat,
                relics = relics,
                score = score,
                bannerMessage = bannerMessage,
                bannerTimer = bannerTimer,
            ),
            spawnedParticles = particles,
            spawnedRipples = ripples,
        )
    }

    private fun spawnBurst(
        target: MutableList<Particle>,
        origin: Vec2,
        count: Int,
        colorArgb: Long,
        speed: Float,
    ) {
        for (i in 0 until count) {
            val angle = (i.toFloat() / count) * (2f * PI.toFloat()) + Random.nextFloat() * 0.45f
            val spd = speed * (0.55f + Random.nextFloat() * 0.6f)
            val life = 0.25f + Random.nextFloat() * 0.35f
            target.add(
                Particle(
                    pos = origin,
                    vel = Vec2(cos(angle) * spd, sin(angle) * spd),
                    life = life,
                    maxLife = life,
                    size = 3f + Random.nextFloat() * 4f,
                    colorArgb = colorArgb,
                ),
            )
        }
    }
}
