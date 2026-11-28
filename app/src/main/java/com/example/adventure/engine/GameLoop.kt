package com.example.adventure.engine

import android.content.Context
import androidx.lifecycle.ViewModel
import com.example.adventure.audio.SynthEngine
import com.example.adventure.boss.EvilMagicianBoss
import com.example.adventure.modes.ChallengeData
import com.example.adventure.modes.ModeManager
import com.example.adventure.systems.BatAI
import com.example.adventure.systems.DragonAI
import com.example.adventure.systems.RelicSystem
import com.example.adventure.types.ArcadeSubMode
import com.example.adventure.types.BatEntity
import com.example.adventure.types.DashGhost
import com.example.adventure.types.EnemyState
import com.example.adventure.types.EnemyType
import com.example.adventure.types.FpsMode
import com.example.adventure.types.GamePhase
import com.example.adventure.types.GameState
import com.example.adventure.types.GateLockColor
import com.example.adventure.types.Particle
import com.example.adventure.types.PlayerState
import com.example.adventure.types.RelicType
import com.example.adventure.types.RoomId
import com.example.adventure.types.RoomTransition
import com.example.adventure.types.SaveData
import com.example.adventure.types.SonarRipple
import com.example.adventure.types.TransitionDirection
import com.example.adventure.types.Vec2
import com.example.adventure.world.RoomGraph
import com.example.adventure.world.SecretVault
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Fixed-timestep (60 Hz logic) game engine and state holder for Adventure: Recharged.
 * Coordinates player movement/transitions with RelicSystem, DragonAI, BatAI, ModeManager,
 * arcade juice (60ms hit-stop, screen shake, cape/bat trails), SynthEngine audio,
 * and persistent progress (`adventure_recharged_save_v1`).
 */
class GameViewModel : ViewModel() {
    companion object {
        const val FIXED_DT = 1f / 60f
        private const val MAX_FRAME_DT = 0.05f

        private const val MOVE_SPEED = 248f
        private const val DASH_SPEED = 640f
        private const val DASH_DURATION = 0.16f
        private const val BASE_DASH_COOLDOWN = 0.85f
        private const val DASH_INVULN = 0.24f
        private const val PARRY_DURATION = 0.24f
        private const val SONAR_COOLDOWN = 0.65f
        private const val FOOTSTEP_DISTANCE = 48f
        private const val TRANSITION_SPEED = 4.5f
        private const val DRAGON_KILL_HITSTOP_SEC = 0.06f // 60ms hit-stop on dragon kills
    }

    val inputManager = InputManager()
    val synthEngine = SynthEngine()

    private var appContext: Context? = null

    private val _state = MutableStateFlow(createInitialState(GamePhase.TITLE, FpsMode.FPS_60))
    val state: StateFlow<GameState> = _state.asStateFlow()

    private var accumulator = 0f
    private var fpsSampleTimer = 0f
    private var fpsFrameCounter = 0

    fun attachContext(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        val loaded = ModeManager.loadSave(appContext)
        _state.value = _state.value.copy(
            saveData = loaded,
            crtFilterUnlocked = _state.value.crtFilterUnlocked || loaded.crtFilterUnlocked,
        )
    }

    private fun createInitialState(
        phase: GamePhase,
        fpsMode: FpsMode,
        crtUnlocked: Boolean = false,
        crtEnabled: Boolean = false,
        audioVolume: Float = 1.0f,
        saveData: SaveData = SaveData(),
    ): GameState {
        val startRoom = RoomGraph.getRoom(RoomId.GOLDEN_CASTLE_COURTYARD)
        return GameState(
            phase = phase,
            currentRoomId = startRoom.id,
            player = PlayerState(
                pos = startRoom.spawnPoint,
                facing = Vec2.UP,
            ),
            relics = RoomGraph.createInitialRelics(),
            enemies = RoomGraph.createInitialEnemies(),
            bat = BatEntity(
                roomId = RoomId.KINGDOM_GLADE_SOUTH,
                pos = Vec2(480f, 180f),
                curiosityTimer = 2.0f,
                roamTimer = 2.8f,
                roamTargetRoom = RoomId.KINGDOM_GLADE_NORTH,
            ),
            powerUps = RoomGraph.createInitialPowerUps(),
            unlockedGates = emptySet(),
            roomsVisited = setOf(startRoom.id),
            fpsMode = fpsMode,
            measuredFps = fpsMode.targetFps,
            bannerMessage = if (phase == GamePhase.PLAYING) "Find the Golden Key & restore the Enchanted Chalice!" else null,
            bannerTimer = if (phase == GamePhase.PLAYING) 4.0f else 0f,
            heroCapeTrail = List(5) { startRoom.spawnPoint + Vec2(0f, (it + 1) * 4.5f) },
            crtFilterUnlocked = crtUnlocked || saveData.crtFilterUnlocked,
            crtFilterEnabled = crtEnabled,
            audioVolume = audioVolume,
            saveData = saveData,
        )
    }

    fun notifyUserGesture() {
        synthEngine.ensureStarted()
        synthEngine.setVolume(_state.value.audioVolume)
    }

    fun startNewArcadeRun() {
        val cur = _state.value
        when {
            cur.bossFight != null || cur.bossDefeated -> startSecretBossFight(cur.coopEnabled)
            cur.activeChallengeId != null -> startChallengeMission(cur.activeChallengeId, cur.coopEnabled)
            else -> startArcadeMode(cur.arcadeSubMode, cur.activeSeedCode, cur.coopEnabled)
        }
    }

    fun startSecretBossFight(coopEnabled: Boolean = false) {
        notifyUserGesture()
        inputManager.reset()
        inputManager.coopEnabled = coopEnabled
        accumulator = 0f
        val cur = _state.value
        val updatedSave = ModeManager.recordVaultUnlock(appContext, cur.saveData)
        val bossState = EvilMagicianBoss.createBossEncounterState(
            baseState = cur.copy(
                score = 0,
                elapsedSeconds = 0f,
                saveData = updatedSave,
            ),
            coopEnabled = coopEnabled,
        )
        _state.value = bossState
        synthEngine.setBossMusicActive(true)
        synthEngine.setMusicActive(true)
        synthEngine.playBossShatter()
    }

    fun startArcadeMode(
        subMode: ArcadeSubMode,
        customSeed: String = "",
        coopEnabled: Boolean = false,
    ) {
        notifyUserGesture()
        inputManager.reset()
        inputManager.coopEnabled = coopEnabled
        accumulator = 0f
        _state.value = ModeManager.createArcadeState(
            subMode = subMode,
            customSeed = customSeed,
            coopEnabled = coopEnabled,
            baseState = _state.value,
        )
        synthEngine.setBossMusicActive(false)
        synthEngine.setMusicActive(true)
    }

    fun startChallengeMission(
        missionId: String,
        coopEnabled: Boolean = false,
    ) {
        val mission = ChallengeData.getById(missionId) ?: return
        notifyUserGesture()
        inputManager.reset()
        inputManager.coopEnabled = coopEnabled
        accumulator = 0f
        _state.value = ModeManager.createChallengeState(
            mission = mission,
            coopEnabled = coopEnabled,
            baseState = _state.value,
        )
        synthEngine.setBossMusicActive(false)
        synthEngine.setMusicActive(true)
    }

    fun returnToTitle() {
        inputManager.reset()
        inputManager.coopEnabled = false
        accumulator = 0f
        val cur = _state.value
        _state.value = createInitialState(
            phase = GamePhase.TITLE,
            fpsMode = cur.fpsMode,
            crtUnlocked = cur.crtFilterUnlocked,
            crtEnabled = cur.crtFilterEnabled,
            audioVolume = cur.audioVolume,
            saveData = cur.saveData,
        ).copy(
            arcadeSubMode = cur.arcadeSubMode,
            activeSeedCode = cur.activeSeedCode,
            coopEnabled = cur.coopEnabled,
        )
        synthEngine.setBossMusicActive(false)
        synthEngine.setMusicActive(false)
    }

    fun toggleFpsMode() {
        notifyUserGesture()
        val next = if (_state.value.fpsMode == FpsMode.FPS_60) FpsMode.FPS_120 else FpsMode.FPS_60
        _state.value = _state.value.copy(fpsMode = next)
    }

    fun togglePause() {
        notifyUserGesture()
        val cur = _state.value
        if (cur.phase != GamePhase.PLAYING) return
        val nextPaused = !cur.isPaused
        if (nextPaused) inputManager.reset()
        _state.value = cur.copy(isPaused = nextPaused)
        synthEngine.setMusicActive(!nextPaused)
    }

    fun setAppForeground(inForeground: Boolean) {
        val cur = _state.value
        synthEngine.setMusicActive(inForeground && cur.phase == GamePhase.PLAYING && !cur.isPaused)
    }

    /** Cycles audio level cleanly: 100% -> 50% -> Muted (0%) -> 100%. */
    fun cycleAudioVolume() {
        notifyUserGesture()
        val cur = _state.value.audioVolume
        val next = when {
            cur > 0.75f -> 0.5f
            cur > 0.1f -> 0.0f
            else -> 1.0f
        }
        synthEngine.setVolume(next)
        _state.value = _state.value.copy(audioVolume = next)
    }

    /** Toggles Classic 2600 CRT Filter mode (unlocked on victory/secret or via pause menu dev toggle). */
    fun toggleCrtFilter(devOverride: Boolean = false) {
        val cur = _state.value
        if (!cur.crtFilterUnlocked && !devOverride) return
        val nextUnlocked = cur.crtFilterUnlocked || devOverride
        val nextSave = if (nextUnlocked && !cur.saveData.crtFilterUnlocked) {
            ModeManager.saveProgress(appContext, cur.saveData.copy(crtFilterUnlocked = true))
        } else {
            cur.saveData
        }
        _state.value = cur.copy(
            crtFilterUnlocked = nextUnlocked,
            crtFilterEnabled = !cur.crtFilterEnabled,
            saveData = nextSave,
        )
    }

    override fun onCleared() {
        super.onCleared()
        synthEngine.release()
    }

    /**
     * Advances the fixed-timestep 60 Hz logic accumulator using the real render frame delta.
     */
    fun onAnimationFrame(rawDeltaSeconds: Float) {
        val clampedDt = rawDeltaSeconds.coerceIn(0f, MAX_FRAME_DT)

        // Track real measured render FPS every 0.45s
        fpsSampleTimer += clampedDt
        fpsFrameCounter++
        var updatedMeasuredFps = _state.value.measuredFps
        if (fpsSampleTimer >= 0.45f) {
            updatedMeasuredFps = (fpsFrameCounter / fpsSampleTimer).toInt().coerceIn(1, 240)
            fpsSampleTimer = 0f
            fpsFrameCounter = 0
        }

        val current = _state.value
        if (current.phase != GamePhase.PLAYING || current.isPaused) {
            _state.value = current.copy(
                animTime = current.animTime + clampedDt,
                measuredFps = updatedMeasuredFps,
                particles = if (current.isPaused) current.particles else stepParticles(current.particles, clampedDt),
                frameTick = current.frameTick + 1L,
            )
            return
        }

        // 60ms Hit-Stop freeze frames on dragon kills for punchy arcade feel
        if (current.hitStopTimer > 0f) {
            val nextHitStop = (current.hitStopTimer - clampedDt).coerceAtLeast(0f)
            val nextShake = (current.screenShakeTimer - clampedDt).coerceAtLeast(0f)
            _state.value = current.copy(
                hitStopTimer = nextHitStop,
                screenShakeTimer = nextShake,
                animTime = current.animTime + clampedDt * 0.25f,
                measuredFps = updatedMeasuredFps,
                frameTick = current.frameTick + 1L,
            )
            return
        }

        accumulator += clampedDt
        var simState = current
        var steps = 0
        while (accumulator >= FIXED_DT && steps < 4) {
            simState = stepFixedSimulation(simState, FIXED_DT)
            accumulator -= FIXED_DT
            steps++
            if (simState.hitStopTimer > 0f) break
        }

        _state.value = simState.copy(
            measuredFps = updatedMeasuredFps,
            frameTick = simState.frameTick + 1L,
        )
    }

    private fun stepFixedSimulation(state: GameState, dt: Float): GameState {
        var room = RoomGraph.getRoom(state.currentRoomId)
        var player = state.player
        val ripples = state.ripples.toMutableList()
        val particles = state.particles.toMutableList()
        var transition = state.transition
        var score = state.score
        val roomsVisited = state.roomsVisited.toMutableSet()
        var bannerMessage = state.bannerMessage
        var bannerTimer = (state.bannerTimer - dt).coerceAtLeast(0f)
        if (bannerTimer <= 0f) bannerMessage = null
        var sonarCooldown = (state.sonarCooldown - dt).coerceAtLeast(0f)
        var hitStopTimer = state.hitStopTimer
        var screenShakeTimer = (state.screenShakeTimer - dt).coerceAtLeast(0f)
        var screenShakeIntensity = if (screenShakeTimer > 0f) state.screenShakeIntensity else 0f

        if (transition.progress < 1f || transition.flashAlpha > 0f) {
            transition = transition.copy(
                progress = (transition.progress + dt * TRANSITION_SPEED).coerceAtMost(1f),
                flashAlpha = (transition.flashAlpha - dt * 3.2f).coerceAtLeast(0f),
            )
        }

        val moveInput = inputManager.readMovementVector()
        val dashTriggered = inputManager.consumeDash()
        val useTriggered = inputManager.consumeUse()
        val useHeld = inputManager.isUseHeld()
        val dropTriggered = inputManager.consumeDrop()

        var dashCooldown = (player.dashCooldown - dt).coerceAtLeast(0f)
        var dashTimer = (player.dashTimer - dt).coerceAtLeast(0f)
        var invulnTimer = (player.invulnTimer - dt).coerceAtLeast(0f)
        var parryTimer = (player.parryTimer - dt).coerceAtLeast(0f)

        var facing = if (moveInput.length() > 0.1f) moveInput.normalized() else player.facing
        val dashGhosts = player.dashGhosts
            .mapNotNull { g ->
                val nextAlpha = g.alpha - dt * 4.5f
                if (nextAlpha > 0.02f) g.copy(alpha = nextAlpha) else null
            }
            .toMutableList()

        // Dash activation with i-frames (Chalice cuts Dash cooldown by 40%)
        if (dashTriggered && dashCooldown <= 0f) {
            notifyUserGesture()
            val dashDir = if (moveInput.length() > 0.1f) moveInput.normalized() else facing
            facing = dashDir
            dashTimer = DASH_DURATION
            dashCooldown = RelicSystem.effectiveDashCooldown(BASE_DASH_COOLDOWN, state)
            invulnTimer = maxOf(invulnTimer, DASH_INVULN)
            val burstColor = if (state.hasHeldRelicType(RelicType.CHALICE)) 0xFFF6C445 else 0xFF3CE8FF
            spawnBurst(particles, player.pos, count = 12, colorArgb = burstColor, speed = 195f)
            synthEngine.playSwordSlash()
        }

        // Base Use tap emits Sonar Pulse / Parry arc (respecting Challenge Sonar Pulse limits!)
        var sonarPulsesRemaining = state.sonarPulsesRemaining
        if (useTriggered) {
            notifyUserGesture()
            parryTimer = maxOf(parryTimer, PARRY_DURATION)
            if (state.hasHeldRelicType(RelicType.SWORD)) {
                synthEngine.playSwordSlash()
            }
            if (sonarCooldown <= 0f && !state.hasHeldRelicType(RelicType.MAGNET)) {
                val canEmitSonar = sonarPulsesRemaining == null || sonarPulsesRemaining > 0
                if (canEmitSonar) {
                    sonarCooldown = SONAR_COOLDOWN
                    if (sonarPulsesRemaining != null) {
                        sonarPulsesRemaining = (sonarPulsesRemaining - 1).coerceAtLeast(0)
                    }
                    ripples.add(
                        SonarRipple(
                            origin = player.pos,
                            roomId = room.id,
                            radius = 18f,
                            maxRadius = if (room.isInvisibleMaze) 460f else 280f,
                            alpha = 1f,
                            isSonarPulse = true,
                        ),
                    )
                    spawnBurst(particles, player.pos, count = 10, colorArgb = 0xFF3CE8FF, speed = 180f)
                } else {
                    bannerMessage = "No Sonar Pulses left! Navigate by footsteps!"
                    bannerTimer = 1.6f
                }
            }
        }

        val velocity = when {
            player.parryDashTimer > 0f -> {
                dashGhosts.add(DashGhost(pos = player.pos, facing = player.parryDashDir, alpha = 0.72f))
                player.parryDashDir * RelicSystem.SWORD_PARRY_DASH_SPEED
            }
            dashTimer > 0f -> {
                dashGhosts.add(DashGhost(pos = player.pos, facing = facing, alpha = 0.65f))
                facing * DASH_SPEED
            }
            else -> {
                val targetVel = moveInput * MOVE_SPEED
                Vec2(
                    x = player.vel.x + (targetVel.x - player.vel.x) * 0.34f,
                    y = player.vel.y + (targetVel.y - player.vel.y) * 0.34f,
                )
            }
        }

        val activeBoss = state.bossFight
        val isBossArena = activeBoss != null && activeBoss.active
        val bridgeCorridor = RelicSystem.computeBridgeCorridor(state, room.id)

        val candidatePos = player.pos + velocity * dt
        var nextPos: Vec2
        var nextRoomId = room.id

        if (isBossArena) {
            nextPos = EvilMagicianBoss.resolveArenaCollision(
                candidatePos = candidatePos,
                radius = player.radius,
                boss = activeBoss!!,
                bridgeCorridorRect = bridgeCorridor,
            )
        } else {
            val collision = RoomGraph.resolveRoomCollisions(
                room = room,
                candidatePos = candidatePos,
                radius = player.radius,
                unlockedGates = state.unlockedGates,
                bridgeActive = false,
                bridgeCorridorRect = bridgeCorridor,
            )
            nextPos = SecretVault.resolveVaultCollisions(
                roomId = room.id,
                candidatePos = collision.resolvedPosition,
                radius = player.radius,
                bridgeCorridorRect = bridgeCorridor,
                barrierParted = state.secretVaultBarrierParted,
            )

            val touchedGate = collision.touchedLockedGate
            if (touchedGate != null && bannerTimer <= 0.1f) {
                val hasMatching = RelicSystem.keyMatchesGate(state.heldRelic?.type, touchedGate) ||
                    RelicSystem.keyMatchesGate(state.secondaryHeldRelic?.type, touchedGate)
                if (!hasMatching) {
                    val needed = when (touchedGate) {
                        GateLockColor.GOLD -> "Golden Key"
                        GateLockColor.WHITE -> "Ivory Key"
                        GateLockColor.BLACK -> "Obsidian Key"
                    }
                    bannerMessage = "Locked! Requires the $needed"
                    bannerTimer = 1.8f
                }
            }

            if (collision.enteredUnlockedGateTarget != null) {
                nextRoomId = collision.enteredUnlockedGateTarget
                val destRoom = RoomGraph.getRoom(nextRoomId)
                nextPos = destRoom.spawnPoint
                transition = RoomTransition(
                    direction = TransitionDirection.GATE_ENTER,
                    progress = 0f,
                    flashAlpha = 0.45f,
                )
            } else {
                val edgeTransition = RoomGraph.checkEdgeTransition(room, nextPos, player.radius)
                if (edgeTransition != null) {
                    nextRoomId = edgeTransition.destinationRoomId
                    nextPos = edgeTransition.wrappedPosition
                    transition = RoomTransition(
                        direction = edgeTransition.direction,
                        progress = 0f,
                        flashAlpha = 0.28f,
                    )
                }
            }
        }

        val movedDist = nextPos.distanceTo(player.pos)
        var stepAccumulator = player.stepAccumulator + movedDist
        if (stepAccumulator >= FOOTSTEP_DISTANCE) {
            stepAccumulator -= FOOTSTEP_DISTANCE
            if (!isBossArena && room.isInvisibleMaze) {
                ripples.add(
                    SonarRipple(
                        origin = nextPos,
                        roomId = room.id,
                        radius = 12f,
                        maxRadius = 165f,
                        alpha = 0.85f,
                        isSonarPulse = false,
                    ),
                )
            }
        }

        var heroCapeTrail = state.heroCapeTrail
        var syncedPlayer2 = state.player2
        var syncedPlayer2Cape = state.player2CapeTrail
        var syncedRelics = state.relics
        if (nextRoomId != room.id) {
            room = RoomGraph.getRoom(nextRoomId)
            if (roomsVisited.add(nextRoomId)) {
                score += 100
                bannerMessage = "Discovered ${room.name} (+100)"
                bannerTimer = 2.4f
            }
            if (room.isInvisibleMaze) {
                ripples.add(
                    SonarRipple(
                        origin = nextPos,
                        roomId = room.id,
                        radius = 16f,
                        maxRadius = 210f,
                        alpha = 0.95f,
                        isSonarPulse = false,
                    ),
                )
            }
            dashGhosts.clear()
            heroCapeTrail = List(5) { nextPos - facing * ((it + 1) * 4.5f) }
            // Keep P2 Knight & P2's held relic traveling alongside P1 in 2P Local Co-op
            if (syncedPlayer2 != null) {
                val offsetX = if (nextPos.x > RoomGraph.WORLD_WIDTH * 0.5f) -46f else 46f
                val p2WarpPos = Vec2(
                    (nextPos.x + offsetX).coerceIn(72f, RoomGraph.WORLD_WIDTH - 72f),
                    nextPos.y.coerceIn(72f, RoomGraph.WORLD_HEIGHT - 72f),
                )
                syncedPlayer2 = syncedPlayer2.copy(pos = p2WarpPos, vel = Vec2.ZERO, dashGhosts = emptyList())
                syncedPlayer2Cape = List(5) { p2WarpPos - syncedPlayer2.facing * ((it + 1) * 4.5f) }
                val p2RelicId = syncedPlayer2.heldItemId
                if (p2RelicId != null) {
                    syncedRelics = syncedRelics.map { r ->
                        if (r.id == p2RelicId) r.copy(roomId = room.id, pos = p2WarpPos + syncedPlayer2.facing * 28f) else r
                    }
                }
            }
        } else {
            heroCapeTrail = stepCapeTrail(nextPos, facing, heroCapeTrail)
        }

        val movedPlayer = player.copy(
            pos = nextPos,
            vel = velocity,
            facing = facing,
            dashCooldown = dashCooldown,
            dashTimer = dashTimer,
            invulnTimer = invulnTimer,
            parryTimer = parryTimer,
            stepAccumulator = stepAccumulator,
            dashGhosts = dashGhosts,
        )

        var workingState = state.copy(
            currentRoomId = room.id,
            player = movedPlayer,
            player2 = syncedPlayer2,
            player2CapeTrail = syncedPlayer2Cape,
            relics = syncedRelics,
            transition = transition,
            score = score,
            roomsVisited = roomsVisited,
            bannerMessage = bannerMessage,
            bannerTimer = bannerTimer,
            sonarCooldown = sonarCooldown,
            sonarPulsesRemaining = sonarPulsesRemaining,
            elapsedSeconds = state.elapsedSeconds + dt,
            animTime = state.animTime + dt,
            heroCapeTrail = heroCapeTrail,
        )

        // Snapshot pre-system markers for audio & arcade juice hooks
        val prevUnlockedCount = workingState.unlockedGates.size
        val prevBridgeActive = workingState.bridgeActive
        val prevParryDashTimer = workingState.player.parryDashTimer
        val prevEnemyStates = workingState.enemies.associate { it.id to it.state }
        val prevPlayerHp = workingState.player.hp
        val prevBatRoom = workingState.bat.roomId
        val prevBatChime = workingState.bat.chimeTimer
        val prevBatStun = workingState.bat.stunTimer
        val prevBatHeld = workingState.bat.heldRelicId

        // 1. Modular RelicSystem (untouched core logic)
        val relicResult = RelicSystem.step(
            state = workingState,
            dt = dt,
            usePressedEdge = useTriggered,
            useHeld = useHeld,
            dropPressedEdge = dropTriggered,
            moveInput = moveInput,
        )
        workingState = relicResult.state
        particles.addAll(relicResult.spawnedParticles)
        ripples.addAll(relicResult.spawnedRipples)

        // 2. Modular Global DragonAI (skipped inside Evil Magician's Obsidian Sanctum)
        if (!isBossArena) {
            val endlessSpeedScale = if (workingState.arcadeSubMode == ArcadeSubMode.ENDLESS_KINGDOM && workingState.endlessTier > 1) {
                (1f + (workingState.endlessTier - 1) * 0.14f).coerceAtMost(1.95f)
            } else {
                1f
            }
            val dragonResult = DragonAI.step(workingState, dt * endlessSpeedScale)
            workingState = dragonResult.state
            particles.addAll(dragonResult.spawnedParticles)
        }

        // 3. Modular Global BatAI (untouched core logic — also steals pedestal relics in Boss Phase 2!)
        val batResult = BatAI.step(workingState, dt)
        workingState = batResult.state
        particles.addAll(batResult.spawnedParticles)
        ripples.addAll(batResult.spawnedRipples)

        if (workingState.extraBats.isNotEmpty()) {
            val (extraState, extraParticles, extraRipples) = ModeManager.stepExtraBats(workingState, dt)
            workingState = extraState
            particles.addAll(extraParticles)
            ripples.addAll(extraRipples)
        }

        // 4. 2-Player Local Co-op (Player 2 Cyan Knight + Relay Item Pass)
        if (workingState.player2 != null) {
            val p2Move = inputManager.readPlayer2MovementVector()
            val p2Dash = inputManager.consumeP2Dash()
            val p2Use = inputManager.consumeP2Use()
            val p2Drop = inputManager.consumeP2Drop()
            val coopResult = ModeManager.stepPlayerTwoAndRelay(
                state = workingState,
                dt = dt,
                moveInput = p2Move,
                dashTriggered = p2Dash,
                useTriggered = p2Use,
                dropTriggered = p2Drop,
            )
            workingState = coopResult.state
            if (isBossArena && workingState.player2 != null && workingState.bossFight != null) {
                val p2 = workingState.player2!!
                val clampedP2Pos = EvilMagicianBoss.resolveArenaCollision(
                    candidatePos = p2.pos,
                    radius = p2.radius,
                    boss = workingState.bossFight!!,
                    bridgeCorridorRect = workingState.bridgeCorridorRect,
                )
                workingState = workingState.copy(player2 = p2.copy(pos = clampedP2Pos))
            }
            particles.addAll(coopResult.spawnedParticles)
            if (coopResult.relayTriggered) {
                synthEngine.playKeyUnlockChime()
            }
            if (coopResult.gateUnlockedByP2) {
                synthEngine.playKeyUnlockChime()
                screenShakeTimer = maxOf(screenShakeTimer, 0.16f)
                screenShakeIntensity = maxOf(screenShakeIntensity, 5f)
            }
            if (coopResult.dragonSlainByP2) {
                hitStopTimer = DRAGON_KILL_HITSTOP_SEC
                screenShakeTimer = 0.25f
                screenShakeIntensity = 10f
                synthEngine.playDragonRoar()
            }
        }

        // 4B. Secret Final Boss (Evil Magician 3-Phase Encounter) OR Easter Egg Secret Vault
        var crtUnlocked = workingState.crtFilterUnlocked || workingState.secretFound
        var saveData = workingState.saveData

        if (workingState.bossFight != null && workingState.bossFight!!.active) {
            val bossResult = EvilMagicianBoss.step(workingState, dt)
            workingState = bossResult.state
            particles.addAll(bossResult.spawnedParticles)
            if (bossResult.shieldShattered) {
                synthEngine.playBossShatter()
                hitStopTimer = maxOf(hitStopTimer, 0.045f)
                screenShakeTimer = maxOf(screenShakeTimer, 0.26f)
                screenShakeIntensity = maxOf(screenShakeIntensity, 10f)
            }
            if (bossResult.barrageReflected) {
                synthEngine.playReflectBolt()
                screenShakeTimer = maxOf(screenShakeTimer, 0.14f)
                screenShakeIntensity = maxOf(screenShakeIntensity, 6f)
            }
            if (bossResult.bossHit) {
                synthEngine.playParryClang()
                hitStopTimer = DRAGON_KILL_HITSTOP_SEC
                screenShakeTimer = maxOf(screenShakeTimer, 0.22f)
                screenShakeIntensity = maxOf(screenShakeIntensity, 9.5f)
            }
            if (bossResult.phaseChanged) {
                synthEngine.playBossShatter()
                screenShakeTimer = maxOf(screenShakeTimer, 0.32f)
                screenShakeIntensity = maxOf(screenShakeIntensity, 12f)
            }
            if (bossResult.playerDamaged) {
                synthEngine.playDragonRoar()
                screenShakeTimer = maxOf(screenShakeTimer, 0.22f)
                screenShakeIntensity = maxOf(screenShakeIntensity, 9f)
            }
            if (bossResult.bossDefeatedNow) {
                crtUnlocked = true
                hitStopTimer = 0.08f
                screenShakeTimer = 0.4f
                screenShakeIntensity = 14f
                saveData = ModeManager.recordBossVictory(appContext, saveData, workingState.score)
                workingState = workingState.copy(saveData = saveData)
                synthEngine.setBossMusicActive(false)
                synthEngine.setMusicActive(false)
                synthEngine.playChaliceFanfare()
            }
        } else {
            val vaultResult = SecretVault.step(workingState)
            workingState = vaultResult.state
            particles.addAll(vaultResult.spawnedParticles)
            if (vaultResult.barrierJustParted) {
                crtUnlocked = true
                saveData = ModeManager.recordVaultUnlock(appContext, saveData)
                workingState = workingState.copy(saveData = saveData)
                synthEngine.playBossShatter()
                synthEngine.playKeyUnlockChime()
                screenShakeTimer = maxOf(screenShakeTimer, 0.28f)
                screenShakeIntensity = maxOf(screenShakeIntensity, 10f)
            }
            if (vaultResult.enterSanctumBoss) {
                crtUnlocked = true
                saveData = ModeManager.recordVaultUnlock(appContext, saveData)
                workingState = EvilMagicianBoss.createBossEncounterState(
                    baseState = workingState.copy(saveData = saveData),
                    coopEnabled = workingState.coopEnabled,
                )
                synthEngine.setBossMusicActive(true)
                synthEngine.setMusicActive(true)
                synthEngine.playBossShatter()
                screenShakeTimer = maxOf(screenShakeTimer, 0.28f)
                screenShakeIntensity = maxOf(screenShakeIntensity, 9f)
            }
        }

        // --- ARCADE JUICE & PROCEDURAL SYNTH AUDIO TRIGGERS ---
        if (workingState.unlockedGates.size > prevUnlockedCount) {
            synthEngine.playKeyUnlockChime()
            screenShakeTimer = maxOf(screenShakeTimer, 0.16f)
            screenShakeIntensity = maxOf(screenShakeIntensity, 5f)
        }
        if (workingState.bridgeActive && !prevBridgeActive) {
            synthEngine.playBridgeShimmer()
        }
        if (workingState.magnetBeamActive) {
            synthEngine.playMagnetHum()
        }
        if (workingState.player.parryDashTimer > prevParryDashTimer) {
            synthEngine.playParryClang()
            screenShakeTimer = maxOf(screenShakeTimer, 0.14f)
            screenShakeIntensity = maxOf(screenShakeIntensity, 5.5f)
        }

        // Detect Dragon kills (60ms hit-stop!), Windup/Chomp roars, Parry repels, & Rhindle stealth
        var dragonsSlainInRun = workingState.dragonsSlainInRun
        var rhindleAwakened = workingState.rhindleAwakened
        for (enemy in workingState.enemies) {
            val prevState = prevEnemyStates[enemy.id]
            if (prevState != EnemyState.DEFEATED && enemy.state == EnemyState.DEFEATED) {
                dragonsSlainInRun++
                hitStopTimer = DRAGON_KILL_HITSTOP_SEC
                screenShakeTimer = 0.25f
                screenShakeIntensity = 10f
                synthEngine.playDragonRoar()
                spawnBurst(particles, enemy.pos, count = 24, colorArgb = 0xFFFFE58A, speed = 320f)
            } else if (enemy.roomId == workingState.currentRoomId) {
                if (enemy.type == EnemyType.RHINDLE_DRAGON &&
                    (enemy.state == EnemyState.CHASE || enemy.state == EnemyState.WINDUP || enemy.state == EnemyState.CHOMP)
                ) {
                    rhindleAwakened = true
                }
                if (prevState != EnemyState.WINDUP && enemy.state == EnemyState.WINDUP) {
                    synthEngine.playDragonRoar()
                }
                if (prevState != EnemyState.STUNNED && enemy.state == EnemyState.STUNNED) {
                    synthEngine.playParryClang()
                    screenShakeTimer = maxOf(screenShakeTimer, 0.16f)
                    screenShakeIntensity = maxOf(screenShakeIntensity, 7f)
                }
            }
        }
        workingState = workingState.copy(
            dragonsSlainInRun = dragonsSlainInRun,
            rhindleAwakened = rhindleAwakened,
        )

        if (workingState.player.hp < prevPlayerHp) {
            screenShakeTimer = maxOf(screenShakeTimer, 0.22f)
            screenShakeIntensity = maxOf(screenShakeIntensity, 9f)
            synthEngine.playDragonRoar()
        }

        // Bat entry chime, relic steal screech, or Parry Dash swat clang
        if (workingState.bat.stunTimer > prevBatStun + 0.5f) {
            synthEngine.playParryClang()
            screenShakeTimer = maxOf(screenShakeTimer, 0.18f)
            screenShakeIntensity = maxOf(screenShakeIntensity, 7.5f)
        } else if (workingState.bat.chimeTimer > prevBatChime ||
            (workingState.bat.roomId == workingState.currentRoomId && workingState.bat.heldRelicId != prevBatHeld)
        ) {
            synthEngine.playBatScreech()
        }

        // Update curved motion-trail ribbon for Black Bat
        val updatedBatTrail = if (workingState.bat.roomId != prevBatRoom) {
            listOf(workingState.bat.pos)
        } else {
            (workingState.batTrail + workingState.bat.pos).takeLast(11)
        }

        // Dynamic Synth-Percussion Layer: active whenever a living dragon, Bat, or Evil Magician occupies current room!
        val threatInCurrentRoom = (workingState.bossFight?.active == true) ||
            workingState.bat.roomId == workingState.currentRoomId ||
            workingState.extraBats.any { it.roomId == workingState.currentRoomId } ||
            workingState.enemies.any { it.roomId == workingState.currentRoomId && it.state != EnemyState.DEFEATED }
        synthEngine.setCombatThreatPresent(threatInCurrentRoom)

        crtUnlocked = crtUnlocked || workingState.crtFilterUnlocked || workingState.secretFound

        // 5. Evaluate Challenge Mission Victory OR Arcade / Endless Kingdom Victory (skipped during Boss Battle)
        if (workingState.bossFight == null && !workingState.bossDefeated) {
            val activeChallenge = ChallengeData.getById(workingState.activeChallengeId)
            if (activeChallenge != null) {
            if (ChallengeData.isMissionComplete(activeChallenge, workingState)) {
                val medal = activeChallenge.medalForTime(workingState.elapsedSeconds)
                val bonus = 1000 + medal.rank * 500
                crtUnlocked = true
                saveData = ModeManager.recordChallengeCompletion(
                    context = appContext,
                    current = saveData,
                    missionId = activeChallenge.id,
                    elapsedSeconds = workingState.elapsedSeconds,
                    medal = medal,
                    unlockedCrt = crtUnlocked,
                )
                workingState = workingState.copy(
                    phase = GamePhase.VICTORY,
                    score = workingState.score + bonus,
                    challengeMedalEarned = medal,
                    bannerMessage = "${activeChallenge.title.uppercase()} COMPLETE · ${medal.displayName.uppercase()} MEDAL!",
                    bannerTimer = 5.0f,
                    saveData = saveData,
                )
                synthEngine.setMusicActive(false)
                synthEngine.playChaliceFanfare()
                spawnBurst(particles, workingState.player.pos, count = 42, colorArgb = 0xFFF6C445, speed = 300f)
            }
        } else {
            val currentRoomDef = RoomGraph.getRoom(workingState.currentRoomId)
            val chalice = workingState.relics.firstOrNull { it.type == RelicType.CHALICE }
            if (currentRoomDef.isSanctuaryGoal && chalice != null && chalice.roomId == RoomId.GOLDEN_CASTLE_INTERIOR) {
                crtUnlocked = true
                if (workingState.arcadeSubMode == ArcadeSubMode.ENDLESS_KINGDOM) {
                    val advanced = ModeManager.advanceEndlessTier(workingState)
                    saveData = ModeManager.recordArcadeRun(
                        context = appContext,
                        current = saveData,
                        subMode = ArcadeSubMode.ENDLESS_KINGDOM,
                        score = advanced.score,
                        seedCode = advanced.activeSeedCode,
                        endlessTier = advanced.endlessTier,
                        unlockedCrt = true,
                    )
                    workingState = advanced.copy(saveData = saveData)
                    synthEngine.playChaliceFanfare()
                    spawnBurst(particles, workingState.player.pos, count = 40, colorArgb = 0xFFF6C445, speed = 290f)
                } else {
                    val finalScore = workingState.score + 2000
                    saveData = ModeManager.recordArcadeRun(
                        context = appContext,
                        current = saveData,
                        subMode = workingState.arcadeSubMode,
                        score = finalScore,
                        seedCode = workingState.activeSeedCode,
                        endlessTier = workingState.endlessTier,
                        unlockedCrt = true,
                    )
                    workingState = workingState.copy(
                        phase = GamePhase.VICTORY,
                        score = finalScore,
                        bannerMessage = "ENCHANTED CHALICE RESTORED! +2000 · CRT MODE UNLOCKED!",
                        bannerTimer = 5.0f,
                        saveData = saveData,
                    )
                    synthEngine.setMusicActive(false)
                    synthEngine.playChaliceFanfare()
                    spawnBurst(particles, workingState.player.pos, count = 42, colorArgb = 0xFFF6C445, speed = 300f)
                    spawnBurst(particles, Vec2(480f, 210f), count = 34, colorArgb = 0xFF3CE8FF, speed = 260f)
                }
            } else if (workingState.secretFound && !saveData.crtFilterUnlocked) {
                saveData = ModeManager.saveProgress(appContext, saveData.copy(crtFilterUnlocked = true))
            }
        }
        }

        val updatedRipples = ripples.mapNotNull { ripple ->
            val expandRate = if (ripple.isSonarPulse) 360f else 190f
            val nextRadius = ripple.radius + expandRate * dt
            val progress = (nextRadius / ripple.maxRadius).coerceIn(0f, 1f)
            val nextAlpha = (1f - progress) * if (ripple.isSonarPulse) 0.95f else 0.78f
            if (nextRadius < ripple.maxRadius && nextAlpha > 0.02f) {
                ripple.copy(radius = nextRadius, alpha = nextAlpha)
            } else {
                null
            }
        }

        val updatedParticles = stepParticles(particles, dt)

        return workingState.copy(
            ripples = updatedRipples,
            particles = updatedParticles,
            batTrail = updatedBatTrail,
            hitStopTimer = hitStopTimer,
            screenShakeTimer = screenShakeTimer,
            screenShakeIntensity = screenShakeIntensity,
            crtFilterUnlocked = crtUnlocked,
            saveData = saveData,
        )
    }

    private fun stepCapeTrail(heroPos: Vec2, facing: Vec2, currentTrail: List<Vec2>): List<Vec2> {
        val anchor = heroPos - facing.normalized() * 7f
        val segmentLen = 5.2f
        val nodes = if (currentTrail.size == 5) currentTrail.toMutableList() else MutableList(5) { anchor }
        var prev = anchor
        for (i in nodes.indices) {
            val delta = nodes[i] - prev
            val dist = delta.length()
            val target = if (dist > 0.01f) {
                prev + delta.normalized() * segmentLen
            } else {
                prev - facing.normalized() * segmentLen
            }
            // Spring-damped trailing cloth inertia
            nodes[i] = Vec2(
                x = nodes[i].x + (target.x - nodes[i].x) * 0.45f,
                y = nodes[i].y + (target.y - nodes[i].y) * 0.45f,
            )
            prev = nodes[i]
        }
        return nodes
    }

    private fun stepParticles(particles: List<Particle>, dt: Float): List<Particle> =
        particles.mapNotNull { p ->
            val nextLife = p.life - dt
            if (nextLife > 0f) {
                p.copy(
                    pos = p.pos + p.vel * dt,
                    vel = p.vel * 0.92f,
                    life = nextLife,
                )
            } else {
                null
            }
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
