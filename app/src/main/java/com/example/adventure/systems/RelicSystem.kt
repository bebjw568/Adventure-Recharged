package com.example.adventure.systems

import com.example.adventure.types.DecoyCubeEntity
import com.example.adventure.types.GameState
import com.example.adventure.types.GateLockColor
import com.example.adventure.types.Particle
import com.example.adventure.types.PowerUpEntity
import com.example.adventure.types.PowerUpType
import com.example.adventure.types.Rect
import com.example.adventure.types.RelicEntity
import com.example.adventure.types.RelicType
import com.example.adventure.types.RoomId
import com.example.adventure.types.SonarRipple
import com.example.adventure.types.Vec2
import com.example.adventure.world.RoomGraph
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Modular system managing Adventure: Recharged's single-item carry rule,
 * temporary Dual-Hold / Sonar Pulse / Decoy Cube power-ups, and all classic relic upgrades.
 */
object RelicSystem {
    const val DUAL_HOLD_DURATION = 15.0f
    const val SONAR_ILLUMINATE_DURATION = 6.0f
    const val DECOY_CUBE_DURATION = 5.0f

    const val SWORD_PARRY_DASH_DURATION = 0.18f
    const val SWORD_PARRY_DASH_COOLDOWN = 1.5f
    const val SWORD_PARRY_DASH_SPEED = 560f

    const val MAGNET_CONE_RANGE = 390f
    const val MAGNET_CONE_COS_HALF_ANGLE = 0.78f // ~38.7 deg half-cone
    const val MAGNET_PULL_SPEED = 320f

    const val CHALICE_DASH_COOLDOWN_MULTIPLIER = 0.60f // 40% reduction

    private const val BRIDGE_CORRIDOR_WIDTH = 72f
    private const val BRIDGE_CORRIDOR_HEIGHT = 156f
    private const val TOSS_SPEED = 450f
    private const val TOSS_FRICTION = 0.93f

    data class RelicStepResult(
        val state: GameState,
        val spawnedParticles: List<Particle> = emptyList(),
        val spawnedRipples: List<SonarRipple> = emptyList(),
    )

    /** Returns the glowing vertical collision-override corridor if the Arcane Bridge is in [roomId]. */
    fun computeBridgeCorridor(state: GameState, roomId: RoomId): Rect? {
        val bridge = state.relics.firstOrNull { it.type == RelicType.BRIDGE && it.roomId == roomId }
            ?: return null
        // Bridge creates a vertical passage across walls when carried or placed in this room.
        val center = if (bridge.id == state.player.heldItemId || bridge.id == state.player.secondaryHeldItemId) {
            state.player.pos
        } else {
            bridge.pos
        }
        return Rect(
            x = center.x - BRIDGE_CORRIDOR_WIDTH * 0.5f,
            y = center.y - BRIDGE_CORRIDOR_HEIGHT * 0.5f,
            width = BRIDGE_CORRIDOR_WIDTH,
            height = BRIDGE_CORRIDOR_HEIGHT,
        )
    }

    /** Returns the world position of the Crystal Sword blade tip if held by the player. */
    fun swordBladePosition(state: GameState): Vec2? {
        val sword = state.relics.firstOrNull {
            it.type == RelicType.SWORD &&
                (it.id == state.player.heldItemId || it.id == state.player.secondaryHeldItemId)
        } ?: return null
        return state.player.pos + state.player.facing.normalized() * 34f
    }

    /** Effective Dash cooldown cut by 40% while carrying the Enchanted Chalice. */
    fun effectiveDashCooldown(baseCooldown: Float, state: GameState): Float =
        if (state.hasHeldRelicType(RelicType.CHALICE)) {
            baseCooldown * CHALICE_DASH_COOLDOWN_MULTIPLIER
        } else {
            baseCooldown
        }

    /** Spawns one of the 3 temporary drop power-ups when a dragon is slain. */
    fun createDragonDropPowerUp(roomId: RoomId, pos: Vec2, tickSeed: Long): PowerUpEntity {
        val types = PowerUpType.entries
        val chosen = types[(tickSeed % types.size).toInt().coerceIn(0, types.lastIndex)]
        return PowerUpEntity(
            id = "powerup_drop_${tickSeed}_${Random.nextInt(1000)}",
            type = chosen,
            roomId = roomId,
            pos = pos,
        )
    }

    fun step(
        state: GameState,
        dt: Float,
        usePressedEdge: Boolean,
        useHeld: Boolean,
        dropPressedEdge: Boolean,
        moveInput: Vec2,
    ): RelicStepResult {
        val room = RoomGraph.getRoom(state.currentRoomId)
        var player = state.player
        val relics = state.relics.toMutableList()
        val powerUps = state.powerUps.toMutableList()
        val unlockedGates = state.unlockedGates.toMutableSet()
        val particles = mutableListOf<Particle>()
        val ripples = mutableListOf<SonarRipple>()

        var score = state.score
        var bannerMessage = state.bannerMessage
        var bannerTimer = state.bannerTimer
        var secretFound = state.secretFound
        var dualHoldTimer = (state.dualHoldTimer - dt).coerceAtLeast(0f)
        var sonarIlluminateTimer = (state.sonarIlluminateTimer - dt).coerceAtLeast(0f)
        var decoyCube = state.decoyCube?.let { decoy ->
            val rem = decoy.remainingTimer - dt
            if (rem > 0f) decoy.copy(remainingTimer = rem) else null
        }

        var parryDashTimer = (player.parryDashTimer - dt).coerceAtLeast(0f)
        var parryDashCooldown = (player.parryDashCooldown - dt).coerceAtLeast(0f)
        var parryDashDir = player.parryDashDir

        var heldItemId = player.heldItemId
        var secondaryHeldItemId = player.secondaryHeldItemId

        // If Dual-Hold expired while carrying a second item, cleanly drop the secondary item.
        if (dualHoldTimer <= 0f && secondaryHeldItemId != null) {
            val secIdx = relics.indexOfFirst { it.id == secondaryHeldItemId }
            if (secIdx >= 0) {
                val sec = relics[secIdx]
                val dropOffset = Vec2(-player.facing.y, player.facing.x) * 28f
                relics[secIdx] = sec.copy(
                    roomId = room.id,
                    pos = RoomGraph.resolveCircleAgainstRects(player.pos + dropOffset, sec.radius, room.walls),
                    vel = Vec2.ZERO,
                    pickupCooldown = 0.55f,
                )
            }
            secondaryHeldItemId = null
            bannerMessage = "Dual-Hold expired — secondary relic dropped"
            bannerTimer = 2.0f
        }

        val holdingSword = isHoldingType(relics, heldItemId, secondaryHeldItemId, RelicType.SWORD)
        val holdingMagnet = isHoldingType(relics, heldItemId, secondaryHeldItemId, RelicType.MAGNET)

        // SWORD RECHARGED UPGRADE: Pressing Use triggers a short directional Parry Dash (1.5s cooldown)
        if (usePressedEdge && holdingSword && parryDashCooldown <= 0f) {
            val dashDir = if (moveInput.length() > 0.1f) moveInput.normalized() else player.facing.normalized()
            parryDashDir = dashDir
            parryDashTimer = SWORD_PARRY_DASH_DURATION
            parryDashCooldown = SWORD_PARRY_DASH_COOLDOWN
            player = player.copy(
                facing = dashDir,
                parryTimer = 0.28f,
                invulnTimer = maxOf(player.invulnTimer, 0.22f),
            )
            spawnBurst(particles, player.pos + dashDir * 24f, 14, 0xFF3CE8FF, 220f)
        }

        // MAGNET RECHARGED UPGRADE: Holding Use projects a cyan tractor-beam cone pulling relics through walls & locked gates
        val magnetBeamActive = useHeld && holdingMagnet

        // DROP / TOSS action: launch held item forward along facing with light friction
        if (dropPressedEdge) {
            if (heldItemId != null) {
                val idx = relics.indexOfFirst { it.id == heldItemId }
                if (idx >= 0) {
                    val dropped = relics[idx]
                    val launchDir = player.facing.normalized()
                    relics[idx] = dropped.copy(
                        roomId = room.id,
                        pos = player.pos + launchDir * 24f,
                        vel = launchDir * TOSS_SPEED,
                        pickupCooldown = 0.45f,
                    )
                    spawnBurst(particles, player.pos + launchDir * 22f, 8, 0xFFF6C445, 115f)
                }
                // Promote secondary item into primary hand if dual-holding
                heldItemId = secondaryHeldItemId
                secondaryHeldItemId = null
            } else {
                // Grab closest unheld floor relic within reach
                val nearestIdx = relics.indices
                    .filter { i ->
                        val r = relics[i]
                        r.roomId == room.id &&
                            r.id != state.bat.heldRelicId &&
                            r.pickupCooldown <= 0f &&
                            r.pos.distanceTo(player.pos) <= 68f
                    }
                    .minByOrNull { i -> relics[i].pos.distanceTo(player.pos) }
                if (nearestIdx != null) {
                    val picked = relics[nearestIdx]
                    heldItemId = picked.id
                    if (picked.type == RelicType.SECRET_DOT && !secretFound) {
                        secretFound = true
                        score += 1000
                        bannerMessage = "CREATOR'S SECRET DOT FOUND! +1000"
                        bannerTimer = 3.5f
                        spawnBurst(particles, picked.pos, 26, 0xFFFFE599, 250f)
                    } else {
                        bannerMessage = "Picked up ${picked.type.displayName}"
                        bannerTimer = 2.0f
                        spawnBurst(particles, picked.pos, 8, 0xFFF6C445, 130f)
                    }
                }
            }
        }

        // Collect temporary Power-Up drops in current room
        val powerUpIter = powerUps.iterator()
        while (powerUpIter.hasNext()) {
            val pu = powerUpIter.next()
            if (pu.roomId == room.id && pu.pos.distanceTo(player.pos) <= player.radius + pu.radius + 8f) {
                powerUpIter.remove()
                score += 200
                when (pu.type) {
                    PowerUpType.DUAL_HOLD -> {
                        dualHoldTimer = DUAL_HOLD_DURATION
                        bannerMessage = "DUAL-HOLD ACTIVE (15s) — Carry 2 relics!"
                        bannerTimer = 3.2f
                        spawnBurst(particles, pu.pos, 20, 0xFFF6C445, 210f)
                    }

                    PowerUpType.SONAR_PULSE -> {
                        sonarIlluminateTimer = SONAR_ILLUMINATE_DURATION
                        bannerMessage = "SONAR OVERDRIVE (6s) — Invisible Maze illuminated!"
                        bannerTimer = 3.2f
                        ripples.add(
                            SonarRipple(
                                origin = player.pos,
                                roomId = room.id,
                                radius = 20f,
                                maxRadius = 620f,
                                alpha = 1f,
                                isSonarPulse = true,
                            ),
                        )
                        spawnBurst(particles, pu.pos, 22, 0xFF3CE8FF, 230f)
                    }

                    PowerUpType.DECOY_CUBE -> {
                        val baitPos = RoomGraph.resolveCircleAgainstRects(
                            player.pos + player.facing.normalized() * 44f,
                            18f,
                            room.walls,
                        )
                        decoyCube = DecoyCubeEntity(
                            roomId = room.id,
                            pos = baitPos,
                            remainingTimer = DECOY_CUBE_DURATION,
                        )
                        bannerMessage = "DECOY CUBE DEPLOYED (5s) — Dragons distracted!"
                        bannerTimer = 3.0f
                        spawnBurst(particles, baitPos, 20, 0xFF9D6BFF, 210f)
                    }
                }
            }
        }

        // Update all relics: carry offsets, tossed physics, Magnet tractor beam, gate unlocks, auto-pickup, key proximity pulse
        val batHeldId = state.bat.heldRelicId
        for (i in relics.indices) {
            var relic = relics[i]
            val cooldown = (relic.pickupCooldown - dt).coerceAtLeast(0f)

            if (relic.id == heldItemId) {
                // Primary item held forward along facing angle (Sword tip projects cleanly ahead)
                val forwardDist = if (relic.type == RelicType.SWORD) 30f else 25f
                relic = relic.copy(
                    roomId = room.id,
                    pos = player.pos + player.facing.normalized() * forwardDist,
                    vel = Vec2.ZERO,
                    pickupCooldown = 0f,
                )
            } else if (relic.id == secondaryHeldItemId) {
                // Secondary item orbits neatly at the player's side during Dual-Hold
                val sideVec = Vec2(-player.facing.y, player.facing.x).normalized()
                relic = relic.copy(
                    roomId = room.id,
                    pos = player.pos + sideVec * 26f,
                    vel = Vec2.ZERO,
                    pickupCooldown = 0f,
                )
            } else if (relic.id == batHeldId) {
                // Position synced by BatAI; only tick cooldown
                relic = relic.copy(pickupCooldown = cooldown)
            } else if (relic.roomId == room.id) {
                var rPos = relic.pos
                var rVel = relic.vel
                var pulledByMagnetBeam = false

                // MAGNET CONE: Pull inanimate relics straight toward player even through walls & locked gates!
                if (magnetBeamActive) {
                    val toRelic = rPos - player.pos
                    val dist = toRelic.length()
                    if (dist in 16f..MAGNET_CONE_RANGE) {
                        val dirToRelic = toRelic.normalized()
                        val alignment = dirToRelic.dot(player.facing.normalized())
                        if (alignment >= MAGNET_CONE_COS_HALF_ANGLE) {
                            pulledByMagnetBeam = true
                            val pullDir = (player.pos - rPos).normalized()
                            rPos += pullDir * (MAGNET_PULL_SPEED * dt)
                            rVel = pullDir * 120f
                        }
                    }
                }

                if (!pulledByMagnetBeam) {
                    rPos += rVel * dt
                    rVel *= TOSS_FRICTION
                    if (rVel.length() < 8f) rVel = Vec2.ZERO

                    // Tossed relics bounce softly off room walls & locked gates
                    val wallObstacles = if (room.gateRect != null && room.gateLockColor != null && room.gateLockColor !in unlockedGates) {
                        room.walls + room.gateRect
                    } else {
                        room.walls
                    }
                    val resolvedPos = RoomGraph.resolveCircleAgainstRects(rPos, relic.radius, wallObstacles)
                    if (resolvedPos.distanceTo(rPos) > 0.5f) {
                        rVel *= -0.45f
                        rPos = resolvedPos
                    }
                } else {
                    // Keep magnet-pulled relics inside world bounds while passing freely through walls/gates
                    rPos = Vec2(
                        x = rPos.x.coerceIn(24f, RoomGraph.WORLD_WIDTH - 24f),
                        y = rPos.y.coerceIn(24f, RoomGraph.WORLD_HEIGHT - 24f),
                    )
                }

                // Tossed or magnet-pulled key unlocks matching castle gate on contact
                val gateRect = room.gateRect
                val gateColor = room.gateLockColor
                if (gateRect != null && gateColor != null && gateColor !in unlockedGates) {
                    if (keyMatchesGate(relic.type, gateColor) && gateRect.expanded(relic.radius + 14f).contains(rPos)) {
                        unlockedGates.add(gateColor)
                        score += 300
                        bannerMessage = "${gateColor.name.lowercase().replaceFirstChar { it.uppercase() }} Castle Gate UNLOCKED! +300"
                        bannerTimer = 3.0f
                        spawnBurst(particles, gateRect.center, 24, gateParticleColor(gateColor), 240f)
                    }
                }

                // Auto-pickup when walking over a floor relic with an available hand slot
                val canPickPrimary = heldItemId == null
                val canPickSecondary = !canPickPrimary && dualHoldTimer > 0f && secondaryHeldItemId == null
                if ((canPickPrimary || canPickSecondary) &&
                    cooldown <= 0f &&
                    rPos.distanceTo(player.pos) <= player.radius + relic.radius + 6f
                ) {
                    if (canPickPrimary) {
                        heldItemId = relic.id
                    } else {
                        secondaryHeldItemId = relic.id
                    }
                    if (relic.type == RelicType.SECRET_DOT && !secretFound) {
                        secretFound = true
                        score += 1000
                        bannerMessage = "CREATOR'S SECRET DOT FOUND! +1000"
                        bannerTimer = 3.5f
                        spawnBurst(particles, rPos, 26, 0xFFFFE599, 250f)
                    } else {
                        bannerMessage = "Picked up ${relic.type.displayName}"
                        bannerTimer = 2.0f
                        spawnBurst(particles, rPos, 10, 0xFFF6C445, 130f)
                    }
                }

                relic = relic.copy(pos = rPos, vel = rVel, pickupCooldown = cooldown)
            } else if (cooldown != relic.pickupCooldown) {
                relic = relic.copy(pickupCooldown = cooldown)
            }

            // Key Proximity Pulse: pulses softly when within 2 rooms of its matching castle courtyard
            val proximityPulse = when (relic.type) {
                RelicType.GOLD_KEY -> RoomGraph.roomDistance(relic.roomId, RoomId.GOLDEN_CASTLE_COURTYARD) <= 2
                RelicType.WHITE_KEY -> RoomGraph.roomDistance(relic.roomId, RoomId.WHITE_CASTLE_COURTYARD) <= 2
                RelicType.BLACK_KEY -> RoomGraph.roomDistance(relic.roomId, RoomId.BLACK_CASTLE_COURTYARD) <= 2
                else -> false
            }

            relics[i] = relic.copy(proximityPulse = proximityPulse)
        }

        // Unlock gate if player is touching a locked gate while holding matching key in primary or secondary hand
        val gateRect = room.gateRect
        val gateColor = room.gateLockColor
        if (gateRect != null && gateColor != null && gateColor !in unlockedGates) {
            val unlockZone = gateRect.expanded(player.radius + 22f)
            if (unlockZone.contains(player.pos)) {
                val hasMatchingKey =
                    (heldItemId != null && keyMatchesGate(relics.firstOrNull { it.id == heldItemId }?.type, gateColor)) ||
                        (secondaryHeldItemId != null && keyMatchesGate(relics.firstOrNull { it.id == secondaryHeldItemId }?.type, gateColor))
                if (hasMatchingKey) {
                    unlockedGates.add(gateColor)
                    score += 300
                    bannerMessage = "${gateColor.name.lowercase().replaceFirstChar { it.uppercase() }} Castle Gate UNLOCKED! +300"
                    bannerTimer = 3.0f
                    spawnBurst(particles, gateRect.center, 26, gateParticleColor(gateColor), 250f)
                }
            }
        }

        // Update player fields & recompute bridge corridor for next collision pass
        val updatedPlayer = player.copy(
            heldItemId = heldItemId,
            secondaryHeldItemId = secondaryHeldItemId,
            parryDashTimer = parryDashTimer,
            parryDashCooldown = parryDashCooldown,
            parryDashDir = parryDashDir,
        )

        val preliminaryState = state.copy(
            player = updatedPlayer,
            relics = relics,
            powerUps = powerUps,
            decoyCube = decoyCube,
            unlockedGates = unlockedGates,
            score = score,
            bannerMessage = bannerMessage,
            bannerTimer = bannerTimer,
            dualHoldTimer = dualHoldTimer,
            sonarIlluminateTimer = sonarIlluminateTimer,
            magnetBeamActive = magnetBeamActive,
            secretFound = secretFound,
        )

        val corridor = computeBridgeCorridor(preliminaryState, room.id)

        return RelicStepResult(
            state = preliminaryState.copy(
                bridgeCorridorRect = corridor,
                bridgeActive = corridor != null && corridor.contains(updatedPlayer.pos),
            ),
            spawnedParticles = particles,
            spawnedRipples = ripples,
        )
    }

    fun keyMatchesGate(type: RelicType?, gateColor: GateLockColor): Boolean = when (gateColor) {
        GateLockColor.GOLD -> type == RelicType.GOLD_KEY
        GateLockColor.WHITE -> type == RelicType.WHITE_KEY
        GateLockColor.BLACK -> type == RelicType.BLACK_KEY
    }

    private fun isHoldingType(
        relics: List<RelicEntity>,
        primaryId: String?,
        secondaryId: String?,
        type: RelicType,
    ): Boolean {
        val p = primaryId?.let { id -> relics.firstOrNull { it.id == id }?.type }
        val s = secondaryId?.let { id -> relics.firstOrNull { it.id == id }?.type }
        return p == type || s == type
    }

    private fun gateParticleColor(gateColor: GateLockColor): Long = when (gateColor) {
        GateLockColor.GOLD -> 0xFFF6C445
        GateLockColor.WHITE -> 0xFFE6EDF7
        GateLockColor.BLACK -> 0xFFFF4D6D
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
