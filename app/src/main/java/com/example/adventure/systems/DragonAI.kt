package com.example.adventure.systems

import com.example.adventure.types.EnemyEntity
import com.example.adventure.types.EnemyState
import com.example.adventure.types.EnemyType
import com.example.adventure.types.GameState
import com.example.adventure.types.Particle
import com.example.adventure.types.PowerUpEntity
import com.example.adventure.types.RelicType
import com.example.adventure.types.RoomId
import com.example.adventure.types.RoomTransition
import com.example.adventure.types.TransitionDirection
import com.example.adventure.types.Vec2
import com.example.adventure.world.RoomGraph
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Global off-screen and on-screen Dragon AI system simulating Yorgle, Grundle, and Rhindle
 * across all 12 rooms every tick with a 3-state attack machine (PATROL/CHASE -> WINDUP -> CHOMP)
 * and the classic 1980 Atari continue respawn mechanic.
 */
object DragonAI {
    const val WINDUP_DURATION = 0.35f
    const val CHOMP_DURATION = 0.26f
    private const val LUNGE_COOLDOWN = 1.15f
    private const val BITE_TRIGGER_RANGE = 112f
    private const val HURT_INVULN = 1.15f

    data class DragonStepResult(
        val state: GameState,
        val spawnedParticles: List<Particle> = emptyList(),
    )

    fun step(state: GameState, dt: Float): DragonStepResult {
        val particles = mutableListOf<Particle>()
        val enemies = state.enemies.toMutableList()
        val powerUps = state.powerUps.toMutableList()
        val relics = state.relics.toMutableList()
        var player = state.player
        var currentRoomId = state.currentRoomId
        var score = state.score
        var bannerMessage = state.bannerMessage
        var bannerTimer = state.bannerTimer
        var transition = state.transition
        var continueCount = state.continueCount

        val playerHasChalice = state.hasHeldRelicType(RelicType.CHALICE)
        val goldKey = relics.firstOrNull { it.type == RelicType.GOLD_KEY }
        val whiteKey = relics.firstOrNull { it.type == RelicType.WHITE_KEY }
        val swordEntity = relics.firstOrNull { it.type == RelicType.SWORD }
        val swordHeld = swordEntity != null &&
            (swordEntity.id == player.heldItemId || swordEntity.id == player.secondaryHeldItemId)
        val swordBladePos = if (swordHeld) RelicSystem.swordBladePosition(state) else null

        var playerBittenThisTick = false

        for (i in enemies.indices) {
            var dragon = enemies[i]
            if (dragon.state == EnemyState.DEFEATED) continue

            val dragonRoom = RoomGraph.getRoom(dragon.roomId)
            val inPlayerRoom = dragon.roomId == currentRoomId
            val baseSpeed = when (dragon.type) {
                EnemyType.YORGLE_DRAGON -> 124f
                EnemyType.GRUNDLE_DRAGON -> 140f
                EnemyType.RHINDLE_DRAGON -> 170f
            }

            var dPos = dragon.pos
            var dVel = dragon.vel
            var dFacing = dragon.facing
            var dState = dragon.state
            var dStateTimer = (dragon.stateTimer - dt).coerceAtLeast(0f)
            var dLungeDir = dragon.lungeDir
            var dLungeCooldown = (dragon.lungeCooldown - dt).coerceAtLeast(0f)
            var dAlertedTimer = (dragon.alertedTimer - dt).coerceAtLeast(0f)
            var dGuardIdx = dragon.guardTargetIndex
            var dRoomId = dragon.roomId
            var dRoomCooldown = (dragon.roomTransitionCooldown - dt).coerceAtLeast(0f)
            val dWing = dragon.wingPhase + dt * (if (dState == EnemyState.CHOMP) 16f else 8f)

            // Check Sword lethality on blade contact (held forward or thrown sword in same room)
            if (inPlayerRoom && swordEntity != null && swordEntity.roomId == dRoomId) {
                val heldBladeHit = swordBladePos != null &&
                    (swordBladePos.distanceTo(dPos) <= dragon.radius + 24f ||
                        (player.parryDashTimer > 0f && player.pos.distanceTo(dPos) <= dragon.radius + 58f))
                val thrownBladeHit = !swordHeld && swordEntity.vel.length() > 75f &&
                    swordEntity.pos.distanceTo(dPos) <= dragon.radius + 24f

                if (heldBladeHit || thrownBladeHit) {
                    // Classic Atari Adventure blade kills dragon and drops a temporary power-up!
                    enemies[i] = dragon.copy(
                        hp = 0,
                        state = EnemyState.DEFEATED,
                        vel = Vec2.ZERO,
                        stateTimer = 0f,
                    )
                    score += 500
                    val drop = RelicSystem.createDragonDropPowerUp(dRoomId, dPos, state.frameTick + i * 31L)
                    powerUps.add(drop)
                    bannerMessage = "${dragon.type.displayName} slain! Dropped ${drop.type.displayName} (+500)"
                    bannerTimer = 3.0f
                    spawnBurst(particles, dPos, 30, 0xFFFF4D6D, 270f)
                    continue
                }
            }

            // Check if Yorgle is terrified by GOLD_KEY in its current room
            val yorgleFleeingKey = dragon.type == EnemyType.YORGLE_DRAGON &&
                goldKey != null &&
                goldKey.roomId == dRoomId

            // Determine local combat target (Decoy Cube attracts dragons first!)
            val decoyInRoom = state.decoyCube?.takeIf { it.roomId == dRoomId }
            val localTargetPos: Vec2? = when {
                yorgleFleeingKey -> null
                decoyInRoom != null -> decoyInRoom.pos
                inPlayerRoom -> player.pos
                else -> null
            }

            // 3-STATE ATTACK MACHINE: PATROL/CHASE -> WINDUP (0.35s bright white jaws) -> CHOMP (forward bite lunge)
            when (dState) {
                EnemyState.STUNNED -> {
                    dVel *= 0.88f
                    if (dStateTimer <= 0f) {
                        dState = EnemyState.CHASE
                    }
                }

                EnemyState.WINDUP -> {
                    // Coil slightly back while jaws glow bright white
                    dVel = dLungeDir * (-24f)
                    dFacing = dLungeDir
                    if (dStateTimer <= 0f) {
                        dState = EnemyState.CHOMP
                        dStateTimer = CHOMP_DURATION
                        dVel = dLungeDir * (baseSpeed * 2.45f)
                        if (inPlayerRoom) {
                            spawnBurst(particles, dPos + dLungeDir * 18f, 10, 0xFFFFFFFF, 160f)
                        }
                    }
                }

                EnemyState.CHOMP -> {
                    dVel = dLungeDir * (baseSpeed * 2.35f)
                    dFacing = dLungeDir
                    if (dStateTimer <= 0f) {
                        dState = EnemyState.CHASE
                        dLungeCooldown = LUNGE_COOLDOWN
                    }
                }

                EnemyState.PATROL, EnemyState.CHASE -> {
                    if (yorgleFleeingKey && goldKey != null) {
                        // Yorgle actively flees any room containing the Golden Key!
                        dState = EnemyState.PATROL
                        val escapeRoom = chooseFleeNeighbor(dRoomId, goldKey.roomId, state.unlockedGates)
                        val goalPos = if (escapeRoom != null) {
                            RoomGraph.doorwayPositionTo(dRoomId, escapeRoom)
                        } else {
                            // Push directly away from Golden Key
                            dPos + (dPos - goldKey.pos).normalized() * 140f
                        }
                        val steer = (goalPos - dPos).normalized()
                        dFacing = steer
                        dVel = steer * (baseSpeed * 1.15f)

                        if (escapeRoom != null && dRoomCooldown <= 0f && dPos.distanceTo(goalPos) <= 44f) {
                            dRoomId = escapeRoom
                            dPos = RoomGraph.arrivalPosition(dragon.roomId, escapeRoom)
                            dRoomCooldown = 0.8f
                            dVel = Vec2.ZERO
                        }
                    } else if (localTargetPos != null) {
                        val distToTarget = dPos.distanceTo(localTargetPos)
                        val shouldAggro = playerHasChalice ||
                            decoyInRoom != null ||
                            dragon.type == EnemyType.RHINDLE_DRAGON ||
                            distToTarget < 340f ||
                            dAlertedTimer > 0f

                        if (shouldAggro) {
                            dState = EnemyState.CHASE
                            if (dragon.type == EnemyType.RHINDLE_DRAGON && inPlayerRoom) {
                                dAlertedTimer = 10.0f // Rhindle relentlessly pursues across room transitions
                            }
                            val toTarget = (localTargetPos - dPos).normalized()
                            dFacing = toTarget
                            dVel = toTarget * baseSpeed

                            if (distToTarget <= BITE_TRIGGER_RANGE && dLungeCooldown <= 0f) {
                                dState = EnemyState.WINDUP
                                dStateTimer = WINDUP_DURATION
                                dLungeDir = toTarget
                                dVel = Vec2.ZERO
                            }
                        } else {
                            dState = EnemyState.PATROL
                            val orbitAngle = state.animTime * 1.15f + i * 2.1f
                            val patrolTarget = dragon.patrolOrigin + Vec2(cos(orbitAngle) * 90f, sin(orbitAngle) * 56f)
                            val dir = (patrolTarget - dPos).normalized()
                            dFacing = dir
                            dVel = dir * (baseSpeed * 0.62f)
                        }
                    } else {
                        // OFF-SCREEN GLOBAL NAVIGATION across the 12-room graph!
                        val desiredRoom = chooseGlobalGoalRoom(
                            dragon = dragon,
                            playerRoom = currentRoomId,
                            playerHasChalice = playerHasChalice,
                            goldKeyRoom = goldKey?.roomId,
                            whiteKeyRoom = whiteKey?.roomId,
                            relics = relics,
                            decoyRoom = state.decoyCube?.roomId,
                        )

                        if (desiredRoom != null && desiredRoom != dRoomId) {
                            dState = EnemyState.CHASE
                            val nextHop = RoomGraph.nextRoomToward(dRoomId, desiredRoom, state.unlockedGates)
                            if (nextHop != null) {
                                val doorPos = RoomGraph.doorwayPositionTo(dRoomId, nextHop)
                                val steer = (doorPos - dPos).normalized()
                                dFacing = steer
                                dVel = steer * (baseSpeed * 0.92f)

                                if (dRoomCooldown <= 0f && dPos.distanceTo(doorPos) <= 44f) {
                                    dRoomId = nextHop
                                    dPos = RoomGraph.arrivalPosition(dragon.roomId, nextHop)
                                    dRoomCooldown = 0.75f
                                    dVel = Vec2.ZERO
                                    if (dRoomId == currentRoomId && playerHasChalice) {
                                        bannerMessage = "${dragon.type.displayName} tracked the Enchanted Chalice!"
                                        bannerTimer = 2.0f
                                    }
                                }
                            } else {
                                // Blocked by a locked gate; patrol room instead
                                dState = EnemyState.PATROL
                                val patrolTarget = Vec2(480f, 300f) + Vec2(cos(state.animTime + i) * 120f, sin(state.animTime + i) * 80f)
                                val dir = (patrolTarget - dPos).normalized()
                                dFacing = dir
                                dVel = dir * (baseSpeed * 0.55f)
                            }
                        } else {
                            // Inside goal room while player is elsewhere: patrol & cycle Grundle's territorial targets
                            dState = EnemyState.PATROL
                            if (dragon.type == EnemyType.GRUNDLE_DRAGON && ((state.frameTick + i * 73) % 360L == 0L)) {
                                dGuardIdx = (dGuardIdx + 1) % 3
                            }
                            val anchor = Vec2(480f, 300f)
                            val patrolTarget = anchor + Vec2(cos(state.animTime * 1.1f + i * 2f) * 140f, sin(state.animTime * 0.9f + i) * 90f)
                            val dir = (patrolTarget - dPos).normalized()
                            dFacing = dir
                            dVel = dir * (baseSpeed * 0.58f)
                        }
                    }
                }

                EnemyState.DEFEATED -> Unit
            }

            // Integrate dragon movement & wall resolution (only when staying in same room)
            if (dRoomId == dragon.roomId) {
                val nextCandidate = dPos + dVel * dt
                val obstacles = if (dragonRoom.gateRect != null && dragonRoom.gateLockColor != null && dragonRoom.gateLockColor !in state.unlockedGates) {
                    dragonRoom.walls + dragonRoom.gateRect
                } else {
                    dragonRoom.walls
                }
                dPos = RoomGraph.resolveCircleAgainstRects(nextCandidate, dragon.radius, obstacles)
                dPos = Vec2(
                    x = dPos.x.coerceIn(28f, RoomGraph.WORLD_WIDTH - 28f),
                    y = dPos.y.coerceIn(28f, RoomGraph.WORLD_HEIGHT - 28f),
                )
            }

            // Check bite / parry contact when in player's room
            if (dRoomId == currentRoomId && dState != EnemyState.STUNNED) {
                val distToPlayer = dPos.distanceTo(player.pos)
                val parryRepel = (player.parryTimer > 0.06f || player.parryDashTimer > 0f) &&
                    distToPlayer <= dragon.radius + player.radius + 42f

                if (parryRepel) {
                    dState = EnemyState.STUNNED
                    dStateTimer = 0.65f
                    dVel = (dPos - player.pos).normalized() * 320f
                    spawnBurst(particles, (dPos + player.pos) * 0.5f, 12, 0xFFF6C445, 190f)
                } else if (!playerBittenThisTick &&
                    player.invulnTimer <= 0f &&
                    distToPlayer <= dragon.radius + player.radius - 2f
                ) {
                    playerBittenThisTick = true
                    val nextHp = (player.hp - 1).coerceAtLeast(0)
                    val pushDir = (player.pos - dPos).normalized()

                    if (nextHp <= 0) {
                        // Iconic 1980 Atari Continue Mechanic:
                        // Respawn at Golden Castle Courtyard, drop items where fallen, resurrect all slain dragons!
                        continueCount += 1

                        // Drop any held relic(s) right where the player fell
                        val dropPos = player.pos
                        for (rIdx in relics.indices) {
                            val r = relics[rIdx]
                            if (r.id == player.heldItemId || r.id == player.secondaryHeldItemId) {
                                relics[rIdx] = r.copy(
                                    roomId = currentRoomId,
                                    pos = dropPos,
                                    vel = Vec2.ZERO,
                                    pickupCooldown = 0.35f,
                                )
                            }
                        }

                        // Resurrect all slain dragons in their current rooms
                        for (eIdx in enemies.indices) {
                            val e = enemies[eIdx]
                            if (e.state == EnemyState.DEFEATED) {
                                enemies[eIdx] = e.copy(
                                    hp = e.maxHp,
                                    state = EnemyState.PATROL,
                                    stateTimer = 0f,
                                    vel = Vec2.ZERO,
                                    lungeCooldown = 1.0f,
                                )
                            }
                        }

                        val startRoom = RoomGraph.getRoom(RoomId.GOLDEN_CASTLE_COURTYARD)
                        currentRoomId = startRoom.id
                        player = player.copy(
                            pos = startRoom.spawnPoint,
                            vel = Vec2.ZERO,
                            facing = Vec2.UP,
                            hp = player.maxHp,
                            invulnTimer = 2.0f,
                            heldItemId = null,
                            secondaryHeldItemId = null,
                            dashTimer = 0f,
                            parryDashTimer = 0f,
                            dashGhosts = emptyList(),
                        )
                        transition = RoomTransition(
                            direction = TransitionDirection.GATE_EXIT,
                            progress = 0f,
                            flashAlpha = 0.72f,
                        )
                        bannerMessage = "Respawned at Golden Castle — Items remain, Dragons awakened!"
                        bannerTimer = 4.0f
                        spawnBurst(particles, startRoom.spawnPoint, 28, 0xFFF6C445, 240f)
                    } else {
                        val knockedPos = RoomGraph.resolveCircleAgainstRects(
                            player.pos + pushDir * 40f,
                            player.radius,
                            dragonRoom.walls,
                        )
                        player = player.copy(
                            pos = knockedPos,
                            hp = nextHp,
                            invulnTimer = HURT_INVULN,
                        )
                        bannerMessage = "${dragon.type.displayName} chomped you! (-1 Heart)"
                        bannerTimer = 2.0f
                        spawnBurst(particles, knockedPos, 18, 0xFFFF4D6D, 220f)
                    }
                }
            }

            enemies[i] = dragon.copy(
                roomId = dRoomId,
                pos = dPos,
                vel = dVel,
                facing = dFacing,
                state = dState,
                stateTimer = dStateTimer,
                lungeDir = dLungeDir,
                lungeCooldown = dLungeCooldown,
                alertedTimer = dAlertedTimer,
                guardTargetIndex = dGuardIdx,
                wingPhase = dWing,
                roomTransitionCooldown = dRoomCooldown,
            )
        }

        return DragonStepResult(
            state = state.copy(
                currentRoomId = currentRoomId,
                player = player,
                relics = relics,
                enemies = enemies,
                powerUps = powerUps,
                score = score,
                bannerMessage = bannerMessage,
                bannerTimer = bannerTimer,
                transition = transition,
                continueCount = continueCount,
            ),
            spawnedParticles = particles,
        )
    }

    private fun chooseGlobalGoalRoom(
        dragon: EnemyEntity,
        playerRoom: RoomId,
        playerHasChalice: Boolean,
        goldKeyRoom: RoomId?,
        whiteKeyRoom: RoomId?,
        relics: List<com.example.adventure.types.RelicEntity>,
        decoyRoom: RoomId?,
    ): RoomId? {
        // Active Decoy Cube pulls dragons from adjacent rooms
        if (decoyRoom != null && RoomGraph.roomDistance(dragon.roomId, decoyRoom) <= 1) {
            return decoyRoom
        }

        // Enchanted Chalice alerts all living dragons to converge toward the player's room!
        // (Yorgle still refuses to enter the room holding the Golden Key.)
        if (playerHasChalice) {
            if (dragon.type == EnemyType.YORGLE_DRAGON && goldKeyRoom == playerRoom) {
                return chooseFleeNeighbor(dragon.roomId, goldKeyRoom, unlockedGates = null)
            }
            return playerRoom
        }

        return when (dragon.type) {
            EnemyType.YORGLE_DRAGON -> {
                // Yorgle avoids rooms containing GOLD_KEY; otherwise patrols Glades / Courtyard
                if (goldKeyRoom == RoomId.KINGDOM_GLADE_NORTH) {
                    RoomId.KINGDOM_GLADE_SOUTH
                } else {
                    RoomId.KINGDOM_GLADE_NORTH
                }
            }

            EnemyType.GRUNDLE_DRAGON -> {
                // Territorial guard patrolling near Magnet, Bridge, and Black Key
                val guardedRelics = listOf(RelicType.MAGNET, RelicType.BRIDGE, RelicType.BLACK_KEY)
                val targetType = guardedRelics[dragon.guardTargetIndex % guardedRelics.size]
                relics.firstOrNull { it.type == targetType }?.roomId ?: RoomId.WHITE_CASTLE_COURTYARD
            }

            EnemyType.RHINDLE_DRAGON -> {
                // Fastest hunter: pursues player across room transitions if alerted, otherwise guards White Key
                if (dragon.alertedTimer > 0f || RoomGraph.roomDistance(dragon.roomId, playerRoom) <= 1) {
                    playerRoom
                } else {
                    whiteKeyRoom ?: RoomId.INVISIBLE_MAZE_SE
                }
            }
        }
    }

    private fun chooseFleeNeighbor(
        currentRoom: RoomId,
        fearedRoom: RoomId,
        unlockedGates: Set<com.example.adventure.types.GateLockColor>?,
    ): RoomId? {
        val neighbors = RoomGraph.getConnectedRooms(currentRoom, unlockedGates)
        return neighbors.maxByOrNull { candidate -> RoomGraph.roomDistance(candidate, fearedRoom) }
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
