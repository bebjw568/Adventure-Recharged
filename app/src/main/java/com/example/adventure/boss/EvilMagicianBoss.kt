package com.example.adventure.boss

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.adventure.render.SpriteAtlas
import com.example.adventure.systems.RelicSystem
import com.example.adventure.types.BatEntity
import com.example.adventure.types.BiomeType
import com.example.adventure.types.BossFightState
import com.example.adventure.types.BossPedestal
import com.example.adventure.types.BossPhase
import com.example.adventure.types.BossProjectile
import com.example.adventure.types.EnemyType
import com.example.adventure.types.GamePhase
import com.example.adventure.types.GameState
import com.example.adventure.types.Particle
import com.example.adventure.types.PlayerState
import com.example.adventure.types.Rect
import com.example.adventure.types.RelicEntity
import com.example.adventure.types.RelicType
import com.example.adventure.types.RoomDefinition
import com.example.adventure.types.RoomId
import com.example.adventure.types.SpectralDragon
import com.example.adventure.types.Vec2
import com.example.adventure.world.RoomGraph
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Three-Phase Secret Final Boss Battle: **The Evil Magician** inside the Obsidian Sanctum.
 * Requires every classic Adventure relic across three distinct phases:
 * - Phase 1 (Arcane Vault): Hold Gold Key -> scare Spectral Yorgle through violet rune shield -> strike with Sword.
 * - Phase 2 (Fractured Labyrinth): Bridge over central chasm + Magnet tractor beam to yank orbiting White Key -> strike!
 * - Phase 3 (Chalice Resonance): Grab dropped Enchanted Chalice -> supercharged Dash reflects dark energy barrage into staff!
 */
object EvilMagicianBoss {
    private val InkOutline = Color(0xFF07050D)
    private val RobePurple = Color(0xFF3E186E)
    private val RobeDeep = Color(0xFF1C0936)
    private val GoldTrim = Color(0xFFF6C445)
    private val RuneViolet = Color(0xFFB46BFF)
    private val NeonCyan = Color(0xFF3CE8FF)

    val CHASM_RECT: Rect = Rect(40f, 268f, 880f, 64f)

    val SANCTUM_PEDESTALS: List<BossPedestal> = listOf(
        BossPedestal(RelicType.GOLD_KEY, Vec2(146f, 452f), "GOLD KEY"),
        BossPedestal(RelicType.SWORD, Vec2(298f, 504f), "SWORD"),
        BossPedestal(RelicType.BRIDGE, Vec2(480f, 520f), "BRIDGE"),
        BossPedestal(RelicType.MAGNET, Vec2(662f, 504f), "MAGNET"),
        BossPedestal(RelicType.WHITE_KEY, Vec2(814f, 452f), "WHITE KEY"),
    )

    /** Dedicated single-screen enclosed Obsidian Sanctum room geometry. */
    val SANCTUM_ROOM: RoomDefinition = RoomDefinition(
        id = RoomId.BLACK_CASTLE_CATACOMBS,
        name = "Obsidian Sanctum",
        biome = BiomeType.BLACK_CASTLE,
        walls = listOf(
            Rect(0f, 0f, RoomGraph.WORLD_WIDTH, RoomGraph.WALL_THICKNESS),
            Rect(0f, RoomGraph.WORLD_HEIGHT - RoomGraph.WALL_THICKNESS, RoomGraph.WORLD_WIDTH, RoomGraph.WALL_THICKNESS),
            Rect(0f, 0f, RoomGraph.WALL_THICKNESS, RoomGraph.WORLD_HEIGHT),
            Rect(RoomGraph.WORLD_WIDTH - RoomGraph.WALL_THICKNESS, 0f, RoomGraph.WALL_THICKNESS, RoomGraph.WORLD_HEIGHT),
        ),
        spawnPoint = Vec2(480f, 430f),
    )

    data class BossStepResult(
        val state: GameState,
        val spawnedParticles: List<Particle> = emptyList(),
        val shieldShattered: Boolean = false,
        val bossHit: Boolean = false,
        val phaseChanged: Boolean = false,
        val barrageReflected: Boolean = false,
        val bossDefeatedNow: Boolean = false,
        val playerDamaged: Boolean = false,
    )

    /** Initializes a clean 3-phase Evil Magician encounter in the Obsidian Sanctum. */
    fun createBossEncounterState(baseState: GameState, coopEnabled: Boolean = baseState.coopEnabled): GameState {
        val p1Spawn = if (coopEnabled) Vec2(436f, 430f) else Vec2(480f, 430f)
        val p2State = if (coopEnabled) {
            PlayerState(pos = Vec2(524f, 430f), facing = Vec2.UP, hp = 5, maxHp = 5)
        } else {
            null
        }
        val sanctumRelics = SANCTUM_PEDESTALS.map { ped ->
            RelicEntity(
                id = "boss_${ped.relicType.name.lowercase()}",
                type = ped.relicType,
                roomId = SANCTUM_ROOM.id,
                pos = ped.pos,
            )
        }
        val initialBoss = BossFightState(
            active = true,
            phase = BossPhase.PHASE_1_ARCANE_VAULT,
            bossPos = Vec2(480f, 148f),
            bossHp = 9,
            bossMaxHp = 9,
            shieldActive = true,
            shieldBrokenTimer = 0f,
            attackTimer = 2.4f,
            pedestals = SANCTUM_PEDESTALS,
            spectralDragons = listOf(
                SpectralDragon(
                    id = "spec_yorgle",
                    type = EnemyType.YORGLE_DRAGON,
                    pos = Vec2(280f, 290f),
                    facing = Vec2.RIGHT,
                ),
            ),
            phaseBannerTimer = 3.8f,
        )

        return baseState.copy(
            phase = GamePhase.PLAYING,
            isPaused = false,
            currentRoomId = SANCTUM_ROOM.id,
            player = PlayerState(pos = p1Spawn, facing = Vec2.UP, hp = 5, maxHp = 5),
            player2 = p2State,
            relics = sanctumRelics,
            enemies = emptyList(),
            bat = BatEntity(roomId = RoomId.INVISIBLE_MAZE_NE, curiosityTimer = 99f),
            extraBats = emptyList(),
            powerUps = emptyList(),
            decoyCube = null,
            ripples = emptyList(),
            particles = emptyList(),
            bridgeActive = false,
            bridgeCorridorRect = null,
            magnetBeamActive = false,
            dualHoldTimer = 0f,
            sonarIlluminateTimer = 0f,
            heroCapeTrail = List(5) { p1Spawn + Vec2(0f, (it + 1) * 4.5f) },
            player2CapeTrail = if (p2State != null) List(5) { p2State.pos + Vec2(0f, (it + 1) * 4.5f) } else emptyList(),
            batTrail = emptyList(),
            bossFight = initialBoss,
            bossDefeated = false,
            activeChallengeId = null,
            activeChallengeTitle = null,
            activeChallengeParSeconds = null,
            challengeMedalEarned = null,
            sonarPulsesRemaining = null,
            coopEnabled = coopEnabled,
            bannerMessage = "THE EVIL MAGICIAN · PHASE I: ARCANE VAULT",
            bannerTimer = 4.2f,
            crtFilterUnlocked = true,
        )
    }

    /** Resolves Sanctum perimeter + Phase 2 chasm collisions (Bridge overrides chasm!). */
    fun resolveArenaCollision(
        candidatePos: Vec2,
        radius: Float,
        boss: BossFightState,
        bridgeCorridorRect: Rect?,
    ): Vec2 {
        var resolved = RoomGraph.resolveCircleAgainstRects(candidatePos, radius, SANCTUM_ROOM.walls)
        val chasm = boss.chasmRect
        if (chasm != null) {
            val bridged = bridgeCorridorRect != null &&
                bridgeCorridorRect.contains(candidatePos) &&
                chasm.intersects(bridgeCorridorRect)
            if (!bridged) {
                resolved = RoomGraph.resolveCircleAgainstRect(resolved, radius, chasm)
            }
        }
        return Vec2(
            resolved.x.coerceIn(RoomGraph.WALL_THICKNESS + radius, RoomGraph.WORLD_WIDTH - RoomGraph.WALL_THICKNESS - radius),
            resolved.y.coerceIn(RoomGraph.WALL_THICKNESS + radius, RoomGraph.WORLD_HEIGHT - RoomGraph.WALL_THICKNESS - radius),
        )
    }

    /** Steps all three phases of the Evil Magician boss fight at 60 Hz fixed timestep. */
    fun step(state: GameState, dt: Float): BossStepResult {
        val bossOrig = state.bossFight ?: return BossStepResult(state)
        if (!bossOrig.active || bossOrig.phase == BossPhase.DEFEATED) {
            return BossStepResult(state)
        }

        val particles = mutableListOf<Particle>()
        val relics = state.relics.toMutableList()
        var player = state.player
        var bat = state.bat
        var score = state.score
        var bannerMessage = state.bannerMessage
        var bannerTimer = state.bannerTimer

        var shieldShattered = false
        var bossHit = false
        var phaseChanged = false
        var barrageReflected = false
        var bossDefeatedNow = false
        var playerDamaged = false

        var phase = bossOrig.phase
        var bossHp = bossOrig.bossHp
        var shieldActive = bossOrig.shieldActive
        var shieldBrokenTimer = (bossOrig.shieldBrokenTimer - dt).coerceAtLeast(0f)
        val shieldAngle = bossOrig.shieldAngle + dt * (if (phase == BossPhase.PHASE_3_CHALICE_RESONANCE) 2.8f else 1.8f)
        val auraAngle = bossOrig.auraAngle + dt * 2.2f
        val hurtFlashTimer = (bossOrig.hurtFlashTimer - dt).coerceAtLeast(0f)
        var invulnTimer = (bossOrig.invulnTimer - dt).coerceAtLeast(0f)
        var attackTimer = (bossOrig.attackTimer - dt).coerceAtLeast(0f)
        var chargeTimer = (bossOrig.chargeTimer - dt).coerceAtLeast(0f)
        var whiteKeyOrbitAngle = bossOrig.whiteKeyOrbitAngle + dt * 2.4f
        var whiteKeyExtracted = bossOrig.whiteKeyExtracted
        var chaliceDropped = bossOrig.chaliceDropped
        var chaliceDropTimer = (bossOrig.chaliceDropTimer - dt).coerceAtLeast(0f)
        var chasmRect = bossOrig.chasmRect
        val spectralDragons = bossOrig.spectralDragons.toMutableList()
        val projectiles = bossOrig.projectiles.toMutableList()
        var phaseBannerTimer = (bossOrig.phaseBannerTimer - dt).coerceAtLeast(0f)

        // Levitating horizontal drift across northern sanctum
        val driftAmp = when (phase) {
            BossPhase.PHASE_1_ARCANE_VAULT -> 165f
            BossPhase.PHASE_2_FRACTURED_LABYRINTH -> 210f
            else -> 125f
        }
        val bossPos = Vec2(
            x = 480f + sin(state.animTime * 0.95f) * driftAmp,
            y = 142f + sin(state.animTime * 2.3f) * 10f,
        )

        // Re-form violet shield if shieldBrokenTimer expires in Phase 1 or Phase 2
        if (!shieldActive && shieldBrokenTimer <= 0f && phase != BossPhase.PHASE_3_CHALICE_RESONANCE) {
            shieldActive = true
            if (phase == BossPhase.PHASE_2_FRACTURED_LABYRINTH) {
                whiteKeyExtracted = false
            }
            bannerMessage = "The Magician restores his arcane barrier!"
            bannerTimer = 2.0f
            spawnBossBurst(particles, bossPos, 16, 0xFFB46BFF, 180f)
        }

        // ---------------------------------------------------------------------
        // PHASE-SPECIFIC MECHANICS
        // ---------------------------------------------------------------------
        when (phase) {
            BossPhase.PHASE_1_ARCANE_VAULT -> {
                val playerHoldsGoldKey = state.hasHeldRelicType(RelicType.GOLD_KEY)
                // Step Spectral Yorgle: flees the Gold Key directly into the Magician's violet rune barrier!
                for (i in spectralDragons.indices) {
                    val d = spectralDragons[i]
                    val nextPos: Vec2
                    val nextFacing: Vec2
                    var fleeing = false
                    if (playerHoldsGoldKey) {
                        fleeing = true
                        val away = (d.pos - player.pos).let { if (it.length() > 1f) it.normalized() else Vec2.UP }
                        // Gently steer fleeing Yorgle toward the boss shield if player herds him north
                        val toBoss = (bossPos - d.pos).normalized()
                        val blended = (away * 0.65f + toBoss * 0.35f).normalized()
                        nextPos = Vec2(
                            (d.pos.x + blended.x * 235f * dt).coerceIn(64f, 896f),
                            (d.pos.y + blended.y * 235f * dt).coerceIn(64f, 536f),
                        )
                        nextFacing = blended
                    } else {
                        val nextAngle = d.orbitAngle + dt * 1.15f
                        val target = Vec2(480f + cos(nextAngle) * 230f, 320f + sin(nextAngle) * 95f)
                        val dir = (target - d.pos).let { if (it.length() > 1f) it.normalized() else Vec2.RIGHT }
                        nextPos = d.pos + dir * 135f * dt
                        nextFacing = dir
                    }
                    spectralDragons[i] = d.copy(
                        pos = nextPos,
                        facing = nextFacing,
                        orbitAngle = d.orbitAngle + dt * 1.15f,
                        fleeing = fleeing,
                    )

                    // Spectral Yorgle crashing through the Magician's violet rune shield shatters it!
                    if (shieldActive && fleeing && nextPos.distanceTo(bossPos) <= 108f) {
                        shieldActive = false
                        shieldBrokenTimer = 8.5f
                        shieldShattered = true
                        score += 500
                        bannerMessage = "SHIELD SHATTERED! Swap to the Sword & strike the Magician!"
                        bannerTimer = 3.2f
                        spawnBossBurst(particles, bossPos, 32, 0xFFF6C445, 280f)
                        spawnBossBurst(particles, nextPos, 20, 0xFFB46BFF, 220f)
                        // Respawn Yorgle across the arena so player has clean space to slash
                        spectralDragons[i] = spectralDragons[i].copy(pos = Vec2(190f, 350f), fleeing = false)
                    }
                }

                // Magician fires periodic aimed dark bolts
                if (attackTimer <= 0f) {
                    attackTimer = 2.6f
                    val dir = (player.pos - bossPos).normalized()
                    projectiles.add(
                        BossProjectile(
                            id = "p1_${state.frameTick}",
                            pos = bossPos + dir * 36f,
                            vel = dir * 230f,
                        ),
                    )
                }
            }

            BossPhase.PHASE_2_FRACTURED_LABYRINTH -> {
                chasmRect = CHASM_RECT
                // Orbit the White Key around the Magician until yanked free by the Magnet tractor beam!
                val whiteKeyIdx = relics.indexOfFirst { it.type == RelicType.WHITE_KEY }
                if (whiteKeyIdx >= 0 && !whiteKeyExtracted) {
                    val wk = relics[whiteKeyIdx]
                    val orbitPos = Vec2(
                        bossPos.x + cos(whiteKeyOrbitAngle) * 78f,
                        bossPos.y + sin(whiteKeyOrbitAngle) * 56f,
                    )
                    // Check if Magnet tractor beam is actively pulling the White Key!
                    val distToPlayer = wk.pos.distanceTo(player.pos)
                    if (state.magnetBeamActive && distToPlayer <= RelicSystem.MAGNET_CONE_RANGE + 90f) {
                        val pullDir = (player.pos - wk.pos).normalized()
                        val pulledPos = wk.pos + pullDir * 310f * dt
                        relics[whiteKeyIdx] = wk.copy(pos = pulledPos, vel = Vec2.ZERO)
                        // Extracting the White Key far enough out of orbit breaks the invulnerability seal!
                        if (pulledPos.distanceTo(bossPos) >= 125f || pulledPos.distanceTo(player.pos) <= 96f) {
                            whiteKeyExtracted = true
                            shieldActive = false
                            shieldBrokenTimer = 9.5f
                            shieldShattered = true
                            score += 750
                            bannerMessage = "SEAL BROKEN! Cross your Bridge & strike with the Sword!"
                            bannerTimer = 3.4f
                            spawnBossBurst(particles, bossPos, 34, 0xFF3CE8FF, 280f)
                            spawnBossBurst(particles, pulledPos, 18, 0xFFFFFFFF, 200f)
                        }
                    } else {
                        relics[whiteKeyIdx] = wk.copy(pos = orbitPos, vel = Vec2.ZERO)
                    }
                }

                // Periodically fire twin angled violet bolts across the chasm
                if (attackTimer <= 0f) {
                    attackTimer = 2.8f
                    val baseAngle = atan2(player.pos.y - bossPos.y, player.pos.x - bossPos.x)
                    for (offset in listOf(-0.22f, 0.22f)) {
                        val dir = Vec2(cos(baseAngle + offset), sin(baseAngle + offset))
                        projectiles.add(
                            BossProjectile(
                                id = "p2_${state.frameTick}_$offset",
                                pos = bossPos + dir * 36f,
                                vel = dir * 245f,
                            ),
                        )
                    }
                }
            }

            BossPhase.PHASE_3_CHALICE_RESONANCE -> {
                chasmRect = null
                shieldActive = true // Only Dash-Reflected Chalice barrage bolts pierce his final staff barrier!

                // Spectral silhouettes of all three dragons circle the outer arena edges
                for (i in spectralDragons.indices) {
                    val d = spectralDragons[i]
                    val nextAngle = d.orbitAngle + dt * 1.05f
                    val orbitPos = Vec2(
                        480f + cos(nextAngle) * 395f,
                        300f + sin(nextAngle) * 225f,
                    )
                    val tangent = Vec2(-sin(nextAngle), cos(nextAngle)).normalized()
                    spectralDragons[i] = d.copy(pos = orbitPos, facing = tangent, orbitAngle = nextAngle)
                }

                // Drop the Enchanted Chalice during recharge window so player can grab it
                if (!chaliceDropped && chaliceDropTimer <= 0f) {
                    chaliceDropped = true
                    if (relics.none { it.type == RelicType.CHALICE }) {
                        relics.add(
                            RelicEntity(
                                id = "boss_chalice",
                                type = RelicType.CHALICE,
                                roomId = SANCTUM_ROOM.id,
                                pos = Vec2(480f, 368f),
                            ),
                        )
                    }
                    bannerMessage = "CHALICE DROPPED! Grab it & DASH into his barrage to reflect!"
                    bannerTimer = 3.5f
                    spawnBossBurst(particles, Vec2(480f, 368f), 26, 0xFFF6C445, 220f)
                }

                // Charge and unleash 3-orb final dark energy barrage
                if (attackTimer <= 0f) {
                    if (chargeTimer <= 0f) {
                        chargeTimer = 0.75f
                    }
                    attackTimer = 2.75f
                    val baseAngle = atan2(player.pos.y - bossPos.y, player.pos.x - bossPos.x)
                    for (offset in listOf(-0.28f, 0f, 0.28f)) {
                        val dir = Vec2(cos(baseAngle + offset), sin(baseAngle + offset))
                        projectiles.add(
                            BossProjectile(
                                id = "p3_${state.frameTick}_$offset",
                                pos = bossPos + dir * 40f,
                                vel = dir * 260f,
                                radius = 15f,
                            ),
                        )
                    }
                    spawnBossBurst(particles, bossPos, 18, 0xFFB46BFF, 200f)
                }
            }

            BossPhase.DEFEATED -> Unit
        }

        // ---------------------------------------------------------------------
        // SWORD DAMAGE CHECK (Phases 1 & 2 when shield is broken)
        // ---------------------------------------------------------------------
        val swordRelic = state.heldRelic?.takeIf { it.type == RelicType.SWORD }
            ?: state.secondaryHeldRelic?.takeIf { it.type == RelicType.SWORD }
            ?: state.player2HeldRelic?.takeIf { it.type == RelicType.SWORD }

        if (!shieldActive && invulnTimer <= 0f && swordRelic != null && phase != BossPhase.PHASE_3_CHALICE_RESONANCE) {
            if (swordRelic.pos.distanceTo(bossPos) <= 68f) {
                bossHp = (bossHp - 1).coerceAtLeast(0)
                invulnTimer = 0.85f
                bossHit = true
                score += 400
                spawnBossBurst(particles, bossPos, 24, 0xFFFFE58A, 290f)
            }
        }

        // ---------------------------------------------------------------------
        // PROJECTILE MOVEMENT, CHALICE DASH-REFLECTION & BOSS STAFF IMPACT
        // ---------------------------------------------------------------------
        val hasChalice = state.hasHeldRelicType(RelicType.CHALICE)
        val p1Reflecting = (player.dashTimer > 0f || player.parryTimer > 0f || player.parryDashTimer > 0f)
        val p2 = state.player2
        val p2Reflecting = p2 != null && (p2.dashTimer > 0f || p2.parryTimer > 0f)

        val nextProjectiles = mutableListOf<BossProjectile>()
        for (proj in projectiles) {
            val nextPos = proj.pos + proj.vel * dt
            val nextLife = proj.life - dt
            if (nextLife <= 0f || nextPos.x < 24f || nextPos.x > 936f || nextPos.y < 24f || nextPos.y > 576f) {
                continue
            }

            if (proj.reflected) {
                // Reflected rainbow-gold bolt homes into the Evil Magician's staff!
                val toBoss = (bossPos - nextPos).normalized()
                val homedVel = toBoss * 480f
                val moved = nextPos + homedVel * (dt * 0.35f)
                if (moved.distanceTo(bossPos) <= 52f && invulnTimer <= 0f) {
                    bossHp = (bossHp - 1).coerceAtLeast(0)
                    invulnTimer = 0.75f
                    bossHit = true
                    score += 800
                    spawnBossBurst(particles, bossPos, 32, 0xFFF6C445, 320f)
                    spawnBossBurst(particles, bossPos, 20, 0xFF3CE8FF, 260f)
                    continue
                }
                nextProjectiles.add(proj.copy(pos = moved, vel = homedVel, life = nextLife))
            } else {
                // Check Dash-Reflect (especially supercharged with Enchanted Chalice!) or Sword Parry
                val reflectRadius = if (hasChalice) 54f else 42f
                val hitP1 = nextPos.distanceTo(player.pos) <= proj.radius + reflectRadius
                val hitP2 = p2 != null && nextPos.distanceTo(p2.pos) <= proj.radius + reflectRadius

                if ((hitP1 && p1Reflecting && (hasChalice || state.hasHeldRelicType(RelicType.SWORD))) ||
                    (hitP2 && p2Reflecting && (hasChalice || state.hasHeldRelicType(RelicType.SWORD)))
                ) {
                    val toBoss = (bossPos - nextPos).normalized()
                    nextProjectiles.add(
                        proj.copy(
                            pos = nextPos,
                            vel = toBoss * 460f,
                            reflected = true,
                            life = 3.0f,
                        ),
                    )
                    barrageReflected = true
                    score += 250
                    bannerMessage = if (hasChalice) "CHALICE DASH-REFLECT! +250" else "ARCANE BOLT PARRIED! +250"
                    bannerTimer = 1.6f
                    spawnBossBurst(particles, nextPos, 18, 0xFFF6C445, 240f)
                    continue
                }

                // Player damage check when not invulnerable
                if (nextPos.distanceTo(player.pos) <= proj.radius + player.radius && player.invulnTimer <= 0f) {
                    val newHp = (player.hp - 1).coerceAtLeast(1) // Sanctum restores to 1 HP & knocks back or triggers respawn at 0
                    if (player.hp <= 1) {
                        // Gentle Sanctum Second Wind so player can finish the epic boss fight without losing progress, at -300 score
                        player = player.copy(
                            hp = player.maxHp,
                            pos = Vec2(480f, 440f),
                            invulnTimer = 2.0f,
                        )
                        score = (score - 300).coerceAtLeast(0)
                        bannerMessage = "SANCTUM SECOND WIND! Keep fighting!"
                        bannerTimer = 2.2f
                    } else {
                        player = player.copy(hp = newHp, invulnTimer = 1.3f)
                    }
                    playerDamaged = true
                    spawnBossBurst(particles, player.pos, 14, 0xFFFF4D6D, 210f)
                    continue
                }

                nextProjectiles.add(proj.copy(pos = nextPos, life = nextLife))
            }
        }

        // ---------------------------------------------------------------------
        // PHASE TRANSITIONS & VICTORY
        // ---------------------------------------------------------------------
        if (bossHp <= 0) {
            phase = BossPhase.DEFEATED
            bossDefeatedNow = true
            score += 5000
            nextProjectiles.clear()
            spectralDragons.clear()
            spawnBossBurst(particles, bossPos, 56, 0xFFF6C445, 360f)
            spawnBossBurst(particles, bossPos, 44, 0xFFB46BFF, 300f)
            bannerMessage = "EVIL MAGICIAN VANQUISHED! +5000 · SANCTUM CONQUERED!"
            bannerTimer = 6.0f
        } else if (phase == BossPhase.PHASE_1_ARCANE_VAULT && bossHp <= 6) {
            phase = BossPhase.PHASE_2_FRACTURED_LABYRINTH
            phaseChanged = true
            shieldActive = true
            shieldBrokenTimer = 0f
            whiteKeyExtracted = false
            chasmRect = CHASM_RECT
            spectralDragons.clear()
            nextProjectiles.clear()
            phaseBannerTimer = 4.0f
            // Push player south of the newly split chasm safely
            if (player.pos.y < CHASM_RECT.bottom + 24f) {
                player = player.copy(pos = Vec2(480f, 420f), invulnTimer = 1.4f)
            }
            // Release a Black Bat into the Sanctum to harass pedestal relics!
            bat = BatEntity(
                roomId = SANCTUM_ROOM.id,
                pos = Vec2(160f, 220f),
                curiosityTimer = 2.2f,
                roamTimer = 99f,
            )
            bannerMessage = "PHASE II: FRACTURED LABYRINTH! Bridge the chasm & Magnet the White Key!"
            bannerTimer = 4.6f
            spawnBossBurst(particles, Vec2(480f, 300f), 36, 0xFFB46BFF, 300f)
        } else if (phase == BossPhase.PHASE_2_FRACTURED_LABYRINTH && bossHp <= 3) {
            phase = BossPhase.PHASE_3_CHALICE_RESONANCE
            phaseChanged = true
            shieldActive = true
            shieldBrokenTimer = 0f
            chasmRect = null
            chaliceDropped = false
            chaliceDropTimer = 1.0f
            nextProjectiles.clear()
            phaseBannerTimer = 4.0f
            // Dismiss Bat; summon spectral silhouettes of all three dragons circling the arena edges!
            bat = BatEntity(roomId = RoomId.INVISIBLE_MAZE_NE, curiosityTimer = 99f)
            spectralDragons.clear()
            spectralDragons.addAll(
                listOf(
                    SpectralDragon("spec_p3_yorgle", EnemyType.YORGLE_DRAGON, Vec2(875f, 300f), orbitAngle = 0f),
                    SpectralDragon("spec_p3_grundle", EnemyType.GRUNDLE_DRAGON, Vec2(280f, 520f), orbitAngle = (2.0 * PI / 3.0).toFloat()),
                    SpectralDragon("spec_p3_rhindle", EnemyType.RHINDLE_DRAGON, Vec2(280f, 80f), orbitAngle = (4.0 * PI / 3.0).toFloat()),
                ),
            )
            bannerMessage = "PHASE III: CHALICE RESONANCE! Grab the Chalice & Dash-Reflect his barrage!"
            bannerTimer = 4.8f
            spawnBossBurst(particles, bossPos, 40, 0xFFF6C445, 320f)
        }

        val updatedBoss = bossOrig.copy(
            active = phase != BossPhase.DEFEATED,
            phase = phase,
            bossPos = bossPos,
            bossHp = bossHp,
            shieldActive = shieldActive,
            shieldBrokenTimer = shieldBrokenTimer,
            shieldAngle = shieldAngle,
            hurtFlashTimer = if (bossHit) 0.25f else hurtFlashTimer,
            invulnTimer = invulnTimer,
            attackTimer = attackTimer,
            chargeTimer = chargeTimer,
            whiteKeyOrbitAngle = whiteKeyOrbitAngle,
            whiteKeyExtracted = whiteKeyExtracted,
            chaliceDropped = chaliceDropped,
            chaliceDropTimer = chaliceDropTimer,
            chasmRect = chasmRect,
            spectralDragons = spectralDragons,
            projectiles = nextProjectiles,
            phaseBannerTimer = phaseBannerTimer,
            auraAngle = auraAngle,
        )

        val nextPhase = if (bossDefeatedNow) GamePhase.VICTORY else state.phase
        return BossStepResult(
            state = state.copy(
                phase = nextPhase,
                player = player,
                relics = relics,
                bat = bat,
                score = score,
                bannerMessage = bannerMessage,
                bannerTimer = bannerTimer,
                bossFight = updatedBoss,
                bossDefeated = state.bossDefeated || bossDefeatedNow,
            ),
            spawnedParticles = particles,
            shieldShattered = shieldShattered,
            bossHit = bossHit,
            phaseChanged = phaseChanged,
            barrageReflected = barrageReflected,
            bossDefeatedNow = bossDefeatedNow,
            playerDamaged = playerDamaged,
        )
    }

    // =========================================================================
    // PROCEDURAL VECTOR RENDERING: OBSIDIAN SANCTUM + EVIL MAGICIAN
    // =========================================================================

    /** Renders the Obsidian Sanctum violet-rune floor, stone pedestals, Phase 2 chasm, and braziers. */
    fun DrawScope.drawSanctumArenaFloor(state: GameState, boss: BossFightState, classic2600: Boolean) {
        val anim = state.animTime
        // Deep violet-obsidian Sanctum base
        drawRect(color = Color(0xFF0B0714), size = Size(RoomGraph.WORLD_WIDTH, RoomGraph.WORLD_HEIGHT))

        if (!classic2600) {
            // Arcane tiled floor slabs with violet seams
            val tile = 64f
            var y = 36f
            var row = 0
            while (y < RoomGraph.WORLD_HEIGHT - 36f) {
                var x = 36f
                var col = 0
                while (x < RoomGraph.WORLD_WIDTH - 36f) {
                    val shade = if ((row + col) % 2 == 0) Color(0xFF140D22) else Color(0xFF100A1B)
                    drawRect(shade, Offset(x + 2f, y + 2f), Size(tile - 4f, tile - 4f))
                    drawRect(Color(0x28B46BFF), Offset(x + 2f, y + 2f), Size(tile - 4f, tile - 4f), style = Stroke(1f))
                    x += tile
                    col++
                }
                y += tile
                row++
            }

            // Grand central violet-gold Sanctum summoning circle
            val center = Offset(480f, 300f)
            val pulse = 0.55f + 0.35f * sin(anim * 3f)
            drawCircle(RuneViolet.copy(alpha = 0.24f * pulse), 165f, center, style = Stroke(3f))
            drawCircle(GoldTrim.copy(alpha = 0.22f * pulse), 128f, center, style = Stroke(1.8f))
            for (k in 0 until 6) {
                val a1 = boss.auraAngle * 0.25f + k * (PI.toFloat() / 3f)
                val a2 = a1 + (2f * PI.toFloat() / 3f)
                drawLine(
                    color = RuneViolet.copy(alpha = 0.2f),
                    start = Offset(center.x + cos(a1) * 162f, center.y + sin(a1) * 162f),
                    end = Offset(center.x + cos(a2) * 162f, center.y + sin(a2) * 162f),
                    strokeWidth = 2f,
                )
            }

            // 4 Flickering Violet-Gold Sanctum Braziers
            val braziers = listOf(
                Offset(88f, 88f),
                Offset(872f, 88f),
                Offset(88f, 512f),
                Offset(872f, 512f),
            )
            for ((idx, pos) in braziers.withIndex()) {
                val f = 0.8f + 0.2f * sin(anim * 12f + idx * 1.9f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(RuneViolet.copy(alpha = 0.4f * f), Color.Transparent),
                        center = pos,
                        radius = 96f * f,
                    ),
                    radius = 96f * f,
                    center = pos,
                )
                drawCircle(InkOutline, 13f, pos)
                drawCircle(RuneViolet, 7f * f, pos)
                drawCircle(GoldTrim, 3.2f, pos)
            }
        }

        // Stone Relic Pedestals (Sword, Bridge, Magnet, Gold Key, White Key)
        for (ped in boss.pedestals) {
            val c = Offset(ped.pos.x, ped.pos.y)
            drawCircle(InkOutline, 26f, c)
            drawCircle(Color(0xFF231936), 23f, c)
            drawCircle(GoldTrim.copy(alpha = 0.55f), 23f, c, style = Stroke(2.4f))
            drawCircle(RuneViolet.copy(alpha = 0.45f), 15f, c, style = Stroke(1.5f))
        }

        // Phase 2 Fractured Labyrinth Glowing Abyss Chasm
        boss.chasmRect?.let { chasm ->
            val pulse = 0.65f + 0.35f * sin(anim * 5.5f)
            drawRect(Color(0xFF040208), Offset(chasm.x, chasm.y), Size(chasm.width, chasm.height))
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        RuneViolet.copy(alpha = 0.65f * pulse),
                        Color(0xFF150428),
                        RuneViolet.copy(alpha = 0.65f * pulse),
                    ),
                    startY = chasm.top,
                    endY = chasm.bottom,
                ),
                topLeft = Offset(chasm.x, chasm.y),
                size = Size(chasm.width, chasm.height),
            )
            drawLine(RuneViolet, Offset(chasm.left, chasm.top), Offset(chasm.right, chasm.top), 3.2f)
            drawLine(RuneViolet, Offset(chasm.left, chasm.bottom), Offset(chasm.right, chasm.bottom), 3.2f)
        }

        // Outer obsidian sanctum perimeter walls with violet rune trim
        for (wall in SANCTUM_ROOM.walls) {
            drawRect(Color(0xFF1A1228), Offset(wall.x, wall.y), Size(wall.width, wall.height))
            drawRect(InkOutline, Offset(wall.x, wall.y), Size(wall.width, wall.height), style = Stroke(3f))
            drawRect(
                RuneViolet.copy(alpha = 0.72f),
                Offset(wall.x + 3f, wall.y + 3f),
                Size((wall.width - 6f).coerceAtLeast(2f), (wall.height - 6f).coerceAtLeast(2f)),
                style = Stroke(1.8f),
            )
        }
    }

    /** Renders Spectral Dragons, the levitating Evil Magician + shadow-dragon aura + shields, and dark/reflected projectiles. */
    fun DrawScope.drawBossEntities(state: GameState, boss: BossFightState, classic2600: Boolean) {
        val anim = state.animTime

        // 1. Spectral Dragons (Phase 1 fleeing Yorgle; Phase 3 circling trio silhouettes)
        for (spec in boss.spectralDragons) {
            val spectralColor = when (spec.type) {
                EnemyType.YORGLE_DRAGON -> Color(0xFFF6C445)
                EnemyType.GRUNDLE_DRAGON -> Color(0xFF32D583)
                EnemyType.RHINDLE_DRAGON -> Color(0xFFFF4D6D)
            }
            val cx = spec.pos.x
            val cy = spec.pos.y
            val flap = sin(anim * 12f + spec.orbitAngle) * 11f
            val deg = (atan2(spec.facing.y, spec.facing.x) * 180f / PI.toFloat()) + 90f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(spectralColor.copy(alpha = 0.42f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = 44f,
                ),
                radius = 44f,
                center = Offset(cx, cy),
            )
            withTransform({ rotate(deg, Offset(cx, cy)) }) {
                val wings = Path().apply {
                    moveTo(cx, cy - 16f)
                    lineTo(cx - 34f, cy - 6f + flap)
                    lineTo(cx - 18f, cy + 14f)
                    lineTo(cx, cy + 26f)
                    lineTo(cx + 18f, cy + 14f)
                    lineTo(cx + 34f, cy - 6f + flap)
                    close()
                }
                drawPath(wings, spectralColor.copy(alpha = 0.46f))
                drawPath(wings, Color.White.copy(alpha = if (spec.fleeing) 0.95f else 0.7f), style = Stroke(2.4f, join = StrokeJoin.Round))
                drawCircle(Color.White, 3.2f, Offset(cx - 5f, cy - 12f))
                drawCircle(Color.White, 3.2f, Offset(cx + 5f, cy - 12f))
            }
        }

        // 2. Evil Magician (if still alive)
        if (boss.phase != BossPhase.DEFEATED) {
            drawEvilMagicianSprite(boss, anim, classic2600)
        }

        // 3. Arcane Projectiles (dark violet orbs vs reflected rainbow-gold bolts!)
        for (proj in boss.projectiles) {
            val c = Offset(proj.pos.x, proj.pos.y)
            val core = if (proj.reflected) SpriteAtlas.rainbowColor(anim * 1.8f) else RuneViolet
            val rim = if (proj.reflected) Color.White else GoldTrim
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(core.copy(alpha = 0.72f), Color.Transparent),
                    center = c,
                    radius = proj.radius * 2.4f,
                ),
                radius = proj.radius * 2.4f,
                center = c,
            )
            drawCircle(InkOutline, proj.radius + 2f, c)
            drawCircle(core, proj.radius, c)
            drawCircle(rim, proj.radius * 0.55f, c)
        }
    }

    private fun DrawScope.drawEvilMagicianSprite(boss: BossFightState, animTime: Float, classic2600: Boolean) {
        val cx = boss.bossPos.x
        val cy = boss.bossPos.y
        val center = Offset(cx, cy)
        val hurt = boss.hurtFlashTimer > 0f && ((animTime * 28f).toInt() % 2 == 0)
        val hover = sin(animTime * 4.2f) * 5f

        if (classic2600) {
            drawRect(if (hurt) Color.White else RobePurple, Offset(cx - 18f, cy - 26f + hover), Size(36f, 52f))
            drawRect(GoldTrim, Offset(cx - 12f, cy - 16f + hover), Size(24f, 8f))
            drawRect(GoldTrim, Offset(cx + 22f, cy - 28f + hover), Size(6f, 56f))
            if (boss.shieldActive) {
                drawCircle(RuneViolet, 66f, center, style = Stroke(4f))
            }
            return
        }

        // Swirling Shadow-Dragon Aura behind the Evil Magician
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(RuneViolet.copy(alpha = 0.42f), Color(0xFF280B4D).copy(alpha = 0.25f), Color.Transparent),
                center = center,
                radius = 96f,
            ),
            radius = 96f,
            center = center,
        )
        for (w in 0 until 2) {
            val a = boss.auraAngle + w * PI.toFloat()
            val sx = cx + cos(a) * 54f
            val sy = cy + sin(a) * 34f
            val dragonSilhouette = Path().apply {
                moveTo(sx, sy - 14f)
                lineTo(sx - 20f, sy + 2f)
                lineTo(sx - 6f, sy + 12f)
                lineTo(sx + 6f, sy + 12f)
                lineTo(sx + 20f, sy + 2f)
                close()
            }
            drawPath(dragonSilhouette, Color(0xFF1A0733).copy(alpha = 0.72f))
            drawPath(dragonSilhouette, RuneViolet.copy(alpha = 0.65f), style = Stroke(1.8f))
        }

        // Ground shadow below levitating robes
        drawOval(Color(0x80000000), Offset(cx - 28f, cy + 36f), Size(56f, 16f))

        withTransform({ translate(0f, hover) }) {
            // Flowing midnight-purple & gold-trimmed hooded robe
            val robe = Path().apply {
                moveTo(cx, cy - 38f)
                lineTo(cx + 22f, cy - 10f)
                lineTo(cx + 30f, cy + 30f)
                lineTo(cx + 12f, cy + 24f)
                lineTo(cx, cy + 34f)
                lineTo(cx - 12f, cy + 24f)
                lineTo(cx - 30f, cy + 30f)
                lineTo(cx - 22f, cy - 10f)
                close()
            }
            drawPath(
                path = robe,
                brush = Brush.verticalGradient(
                    colors = if (hurt) listOf(Color.White, GoldTrim) else listOf(RobePurple, RobeDeep),
                    startY = cy - 38f,
                    endY = cy + 34f,
                ),
            )
            // Gold-embroidered robe trim & chest sigil
            drawLine(GoldTrim, Offset(cx, cy - 10f), Offset(cx, cy + 28f), 4f, StrokeCap.Round)
            drawLine(GoldTrim, Offset(cx - 14f, cy + 4f), Offset(cx + 14f, cy + 4f), 3f, StrokeCap.Round)
            drawPath(robe, InkOutline, style = Stroke(3.6f, join = StrokeJoin.Round))

            // Deep shadowed hood cavity + blazing gold-violet eyes
            val cowl = Path().apply {
                moveTo(cx, cy - 42f)
                lineTo(cx + 16f, cy - 16f)
                lineTo(cx + 12f, cy - 4f)
                lineTo(cx - 12f, cy - 4f)
                lineTo(cx - 16f, cy - 16f)
                close()
            }
            drawPath(cowl, if (hurt) Color.White else RobePurple)
            drawPath(cowl, GoldTrim, style = Stroke(2.2f, join = StrokeJoin.Round))
            drawPath(cowl, InkOutline, style = Stroke(3.2f, join = StrokeJoin.Round))
            drawCircle(InkOutline, 10.5f, Offset(cx, cy - 14f))
            drawCircle(GoldTrim, 3.2f, Offset(cx - 4.5f, cy - 15f))
            drawCircle(GoldTrim, 3.2f, Offset(cx + 4.5f, cy - 15f))

            // Glowing Arcane Staff held in right hand
            val staffX = cx + 32f
            drawLine(InkOutline, Offset(staffX, cy - 34f), Offset(staffX, cy + 32f), 8.5f, StrokeCap.Round)
            drawLine(GoldTrim, Offset(staffX, cy - 32f), Offset(staffX, cy + 30f), 4.2f, StrokeCap.Round)
            val orbCenter = Offset(staffX, cy - 38f)
            val orbPulse = 10f + sin(animTime * 9f) * 2.5f + if (boss.chargeTimer > 0f) 6f else 0f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, RuneViolet.copy(alpha = 0.85f), Color.Transparent),
                    center = orbCenter,
                    radius = orbPulse * 2.2f,
                ),
                radius = orbPulse * 2.2f,
                center = orbCenter,
            )
            drawCircle(InkOutline, 10.5f, orbCenter)
            drawCircle(if (boss.chargeTimer > 0f) Color.White else RuneViolet, 8.5f, orbCenter)
            drawCircle(GoldTrim, 4f, orbCenter)
        }

        // Rotating Violet Rune Shield Barrier (active until shattered!)
        if (boss.shieldActive) {
            val shieldR = 68f
            val shieldColor = if (boss.phase == BossPhase.PHASE_3_CHALICE_RESONANCE) GoldTrim else RuneViolet
            for (seg in 0 until 4) {
                val startDeg = (boss.shieldAngle * 180f / PI.toFloat()) + seg * 90f
                drawArc(
                    color = shieldColor.copy(alpha = 0.86f),
                    startAngle = startDeg,
                    sweepAngle = 56f,
                    useCenter = false,
                    topLeft = Offset(cx - shieldR, cy - shieldR),
                    size = Size(shieldR * 2f, shieldR * 2f),
                    style = Stroke(width = 6f, cap = StrokeCap.Round),
                )
            }
            drawCircle(shieldColor.copy(alpha = 0.25f), shieldR, center, style = Stroke(2f))
        } else {
            // Vulnerable shattered ring indicator (pulsing cyan target ring!)
            val vulnPulse = 0.55f + 0.45f * sin(animTime * 14f)
            drawCircle(NeonCyan.copy(alpha = vulnPulse), 56f, center, style = Stroke(2.8f))
        }
    }

    private fun spawnBossBurst(
        target: MutableList<Particle>,
        origin: Vec2,
        count: Int,
        colorArgb: Long,
        speed: Float,
    ) {
        for (i in 0 until count) {
            val angle = (i.toFloat() / count) * (2f * PI.toFloat()) + Random.nextFloat() * 0.4f
            val spd = speed * (0.5f + Random.nextFloat() * 0.6f)
            val life = 0.28f + Random.nextFloat() * 0.38f
            target.add(
                Particle(
                    pos = origin,
                    vel = Vec2(cos(angle) * spd, sin(angle) * spd),
                    life = life,
                    maxLife = life,
                    size = 3.5f + Random.nextFloat() * 4f,
                    colorArgb = colorArgb,
                ),
            )
        }
    }
}
