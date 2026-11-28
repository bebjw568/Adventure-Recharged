package com.example.adventure.modes

import android.content.Context
import com.example.adventure.systems.BatAI
import com.example.adventure.systems.RelicSystem
import com.example.adventure.types.ArcadeSubMode
import com.example.adventure.types.BatEntity
import com.example.adventure.types.ChallengeMedal
import com.example.adventure.types.DashGhost
import com.example.adventure.types.EnemyEntity
import com.example.adventure.types.EnemyState
import com.example.adventure.types.EnemyType
import com.example.adventure.types.GamePhase
import com.example.adventure.types.GameState
import com.example.adventure.types.GateLockColor
import com.example.adventure.types.Particle
import com.example.adventure.types.PlayerState
import com.example.adventure.types.RelicEntity
import com.example.adventure.types.RelicType
import com.example.adventure.types.RoomId
import com.example.adventure.types.SaveData
import com.example.adventure.types.SonarRipple
import com.example.adventure.types.Vec2
import com.example.adventure.world.RoomGraph
import com.example.adventure.world.SecretVault
import com.example.adventure.world.SeedRandomizer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Manages Arcade Mode variants (Classic L1, Classic L2, Daily/Custom Seed L3, Endless Kingdom),
 * Challenge Mission initialization, 2-Player Local Co-op with Relay Item Pass, extra Bats,
 * and persistent progress stored under `adventure_recharged_save_v1`.
 */
object ModeManager {
    const val PREFS_NAME = "adventure_recharged_prefs"
    const val SAVE_KEY = "adventure_recharged_save_v1"

    private const val P2_MOVE_SPEED = 248f
    private const val P2_DASH_SPEED = 640f
    private const val P2_DASH_DURATION = 0.16f
    private const val P2_BASE_DASH_COOLDOWN = 0.85f
    private const val P2_DASH_INVULN = 0.24f
    private const val P2_TOSS_SPEED = 480f
    private const val RELAY_CATCH_RADIUS = 72f

    private var inMemorySaveFallback: SaveData = SaveData()

    // -------------------------------------------------------------------------
    // PERSISTENCE (`adventure_recharged_save_v1`)
    // -------------------------------------------------------------------------

    fun loadSave(context: Context?): SaveData {
        if (context == null) return inMemorySaveFallback
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(SAVE_KEY, null) ?: return inMemorySaveFallback
        val parsed = deserializeSaveData(raw)
        inMemorySaveFallback = parsed
        return parsed
    }

    fun saveProgress(context: Context?, saveData: SaveData): SaveData {
        inMemorySaveFallback = saveData
        if (context != null) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString(SAVE_KEY, serializeSaveData(saveData)).apply()
        }
        return saveData
    }

    fun recordArcadeRun(
        context: Context?,
        current: SaveData,
        subMode: ArcadeSubMode,
        score: Int,
        seedCode: String,
        endlessTier: Int,
        unlockedCrt: Boolean,
    ): SaveData {
        val updatedScores = current.bestScores.toMutableMap()
        val modeKey = subMode.name
        updatedScores[modeKey] = maxOf(updatedScores[modeKey] ?: 0, score)

        val todaySeed = SeedRandomizer.dailySeedCode()
        val isDaily = subMode == ArcadeSubMode.DAILY_SEED_LEVEL_3 && seedCode == todaySeed
        val nextDailySeed = if (isDaily) todaySeed else current.dailySeedCode
        val nextDailyBest = when {
            isDaily && current.dailySeedCode == todaySeed -> maxOf(current.dailySeedBestScore, score)
            isDaily -> score
            else -> current.dailySeedBestScore
        }

        val updated = current.copy(
            bestScores = updatedScores,
            crtFilterUnlocked = current.crtFilterUnlocked || unlockedCrt,
            endlessHighestTier = maxOf(current.endlessHighestTier, endlessTier),
            dailySeedCode = nextDailySeed,
            dailySeedBestScore = nextDailyBest,
        )
        return saveProgress(context, updated)
    }

    fun recordChallengeCompletion(
        context: Context?,
        current: SaveData,
        missionId: String,
        elapsedSeconds: Float,
        medal: ChallengeMedal,
        unlockedCrt: Boolean,
    ): SaveData {
        val medals = current.challengeMedals.toMutableMap()
        val prevMedal = medals[missionId] ?: ChallengeMedal.NONE
        if (medal.rank > prevMedal.rank) {
            medals[missionId] = medal
        }

        val times = current.challengeBestTimes.toMutableMap()
        val prevTime = times[missionId]
        if (prevTime == null || elapsedSeconds < prevTime) {
            times[missionId] = elapsedSeconds
        }

        val updated = current.copy(
            challengeMedals = medals,
            challengeBestTimes = times,
            crtFilterUnlocked = current.crtFilterUnlocked || unlockedCrt,
        )
        return saveProgress(context, updated)
    }

    fun recordVaultUnlock(context: Context?, current: SaveData): SaveData {
        val updated = current.copy(
            crtFilterUnlocked = true,
            sanctumUnlocked = true,
        )
        return saveProgress(context, updated)
    }

    fun recordBossVictory(context: Context?, current: SaveData, score: Int): SaveData {
        val updatedScores = current.bestScores.toMutableMap()
        updatedScores["EVIL_MAGICIAN_BOSS"] = maxOf(updatedScores["EVIL_MAGICIAN_BOSS"] ?: 0, score)
        val updated = current.copy(
            bestScores = updatedScores,
            crtFilterUnlocked = true,
            sanctumUnlocked = true,
        )
        return saveProgress(context, updated)
    }

    /** Pure-Kotlin deterministic JSON serializer for `adventure_recharged_save_v1`. */
    fun serializeSaveData(data: SaveData): String = buildString {
        append('{')
        append("\"crtFilterUnlocked\":").append(data.crtFilterUnlocked).append(',')
        append("\"sanctumUnlocked\":").append(data.sanctumUnlocked).append(',')
        append("\"endlessHighestTier\":").append(data.endlessHighestTier).append(',')
        append("\"dailySeedCode\":\"").append(escapeJson(data.dailySeedCode)).append("\",")
        append("\"dailySeedBestScore\":").append(data.dailySeedBestScore).append(',')

        append("\"bestScores\":{")
        data.bestScores.entries.forEachIndexed { idx, (k, v) ->
            if (idx > 0) append(',')
            append('"').append(escapeJson(k)).append("\":").append(v)
        }
        append("},")

        append("\"challengeMedals\":{")
        data.challengeMedals.entries.forEachIndexed { idx, (k, v) ->
            if (idx > 0) append(',')
            append('"').append(escapeJson(k)).append("\":\"").append(v.name).append('"')
        }
        append("},")

        append("\"challengeBestTimes\":{")
        data.challengeBestTimes.entries.forEachIndexed { idx, (k, v) ->
            if (idx > 0) append(',')
            append('"').append(escapeJson(k)).append("\":").append("%.2f".format(java.util.Locale.US, v))
        }
        append('}')
        append('}')
    }

    /** Pure-Kotlin resilient JSON deserializer for `adventure_recharged_save_v1`. */
    fun deserializeSaveData(raw: String): SaveData {
        if (raw.isBlank()) return SaveData()
        return runCatching {
            val crtUnlocked = Regex("\"crtFilterUnlocked\"\\s*:\\s*(true|false)")
                .find(raw)?.groupValues?.get(1)?.toBooleanStrictOrNull() ?: false
            val sanctumUnlocked = Regex("\"sanctumUnlocked\"\\s*:\\s*(true|false)")
                .find(raw)?.groupValues?.get(1)?.toBooleanStrictOrNull() ?: false
            val endlessTier = Regex("\"endlessHighestTier\"\\s*:\\s*(\\d+)")
                .find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: 1
            val dailyCode = Regex("\"dailySeedCode\"\\s*:\\s*\"([^\"]*)\"")
                .find(raw)?.groupValues?.get(1) ?: ""
            val dailyBest = Regex("\"dailySeedBestScore\"\\s*:\\s*(\\d+)")
                .find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: 0

            val bestScores = parseIntMap(extractObjectBody(raw, "bestScores"))
            val medalsRaw = parseStringMap(extractObjectBody(raw, "challengeMedals"))
            val medals = medalsRaw.mapNotNull { (k, v) ->
                runCatching { k to ChallengeMedal.valueOf(v) }.getOrNull()
            }.toMap()
            val bestTimes = parseFloatMap(extractObjectBody(raw, "challengeBestTimes"))

            SaveData(
                bestScores = bestScores,
                challengeMedals = medals,
                challengeBestTimes = bestTimes,
                crtFilterUnlocked = crtUnlocked,
                sanctumUnlocked = sanctumUnlocked,
                endlessHighestTier = endlessTier.coerceAtLeast(1),
                dailySeedCode = dailyCode,
                dailySeedBestScore = dailyBest,
            )
        }.getOrDefault(SaveData())
    }

    private fun escapeJson(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun extractObjectBody(json: String, fieldName: String): String {
        val pattern = Regex("\"$fieldName\"\\s*:\\s*\\{([^}]*)\\}")
        return pattern.find(json)?.groupValues?.get(1).orEmpty()
    }

    private fun parseIntMap(body: String): Map<String, Int> {
        if (body.isBlank()) return emptyMap()
        val out = mutableMapOf<String, Int>()
        Regex("\"([^\"]+)\"\\s*:\\s*(-?\\d+)").findAll(body).forEach { m ->
            val v = m.groupValues[2].toIntOrNull()
            if (v != null) out[m.groupValues[1]] = v
        }
        return out
    }

    private fun parseFloatMap(body: String): Map<String, Float> {
        if (body.isBlank()) return emptyMap()
        val out = mutableMapOf<String, Float>()
        Regex("\"([^\"]+)\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)").findAll(body).forEach { m ->
            val v = m.groupValues[2].toFloatOrNull()
            if (v != null) out[m.groupValues[1]] = v
        }
        return out
    }

    private fun parseStringMap(body: String): Map<String, String> {
        if (body.isBlank()) return emptyMap()
        val out = mutableMapOf<String, String>()
        Regex("\"([^\"]+)\"\\s*:\\s*\"([^\"]*)\"").findAll(body).forEach { m ->
            out[m.groupValues[1]] = m.groupValues[2]
        }
        return out
    }

    // -------------------------------------------------------------------------
    // ARCADE MODE & CHALLENGE MISSION BUILDERS
    // -------------------------------------------------------------------------

    fun createArcadeState(
        subMode: ArcadeSubMode,
        customSeed: String = "",
        coopEnabled: Boolean = false,
        baseState: GameState,
    ): GameState {
        val startRoom = RoomGraph.getRoom(RoomId.GOLDEN_CASTLE_COURTYARD)
        val p1Pos = if (coopEnabled) Vec2(436f, 352f) else startRoom.spawnPoint
        val p2State = if (coopEnabled) {
            PlayerState(pos = Vec2(524f, 352f), facing = Vec2.UP)
        } else {
            null
        }

        val seedToUse = when (subMode) {
            ArcadeSubMode.DAILY_SEED_LEVEL_3 -> customSeed.trim().uppercase().ifEmpty { SeedRandomizer.dailySeedCode() }
            ArcadeSubMode.ENDLESS_KINGDOM -> customSeed.trim().uppercase().ifEmpty { SeedRandomizer.generateRandomSeedCode() }
            else -> ""
        }

        val relics: List<RelicEntity>
        val enemies: List<EnemyEntity>
        val unlockedGates: Set<GateLockColor>
        val banner: String

        when (subMode) {
            ArcadeSubMode.CLASSIC_LEVEL_1 -> {
                // Streamlined Atari Level 1: Gold Key & Sword right in Courtyard, Black Key in Glade North, Chalice in Black Catacombs
                relics = listOf(
                    RelicEntity("relic_gold_key", RelicType.GOLD_KEY, RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(655f, 305f)),
                    RelicEntity("relic_sword", RelicType.SWORD, RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(290f, 305f)),
                    RelicEntity("relic_black_key", RelicType.BLACK_KEY, RoomId.KINGDOM_GLADE_NORTH, Vec2(480f, 470f)),
                    RelicEntity("relic_bridge", RelicType.BRIDGE, RoomId.KINGDOM_GLADE_SOUTH, Vec2(480f, 290f)),
                    RelicEntity("relic_chalice", RelicType.CHALICE, RoomId.BLACK_CASTLE_CATACOMBS, Vec2(480f, 195f)),
                    RelicEntity("relic_secret_dot", RelicType.SECRET_DOT, RoomId.INVISIBLE_MAZE_NW, Vec2(786f, 118f), radius = 12f),
                )
                enemies = listOf(
                    EnemyEntity("enemy_yorgle", EnemyType.YORGLE_DRAGON, RoomId.KINGDOM_GLADE_NORTH, Vec2(690f, 286f), hp = 2, maxHp = 2),
                    EnemyEntity("enemy_grundle", EnemyType.GRUNDLE_DRAGON, RoomId.BLACK_CASTLE_COURTYARD, Vec2(480f, 300f), hp = 2, maxHp = 2),
                )
                unlockedGates = setOf(GateLockColor.WHITE)
                banner = if (coopEnabled) "LEVEL 1 CO-OP · Pass relics with Q/Bksp!" else "CLASSIC LEVEL 1 · Retrieve the Chalice from Black Castle!"
            }

            ArcadeSubMode.CLASSIC_LEVEL_2 -> {
                relics = RoomGraph.createInitialRelics()
                enemies = RoomGraph.createInitialEnemies()
                unlockedGates = emptySet()
                banner = if (coopEnabled) "LEVEL 2 CO-OP · Gold & Cyan Knights Unite!" else "CLASSIC LEVEL 2 · Unlock the 3 castles & restore the Chalice!"
            }

            ArcadeSubMode.DAILY_SEED_LEVEL_3 -> {
                val world = SeedRandomizer.generateSolvableWorld(seedToUse, endlessTier = 1)
                relics = world.relics
                enemies = world.enemies
                unlockedGates = emptySet()
                banner = "SEED ${world.seedCode} · Verified Solvable (BFS)!"
            }

            ArcadeSubMode.ENDLESS_KINGDOM -> {
                val world = SeedRandomizer.generateSolvableWorld(seedToUse, endlessTier = 1)
                relics = world.relics
                enemies = world.enemies
                unlockedGates = emptySet()
                banner = "ENDLESS TIER 1 (x1.0) · Deliver the Chalice to escalate!"
            }
        }

        val finalRelics = SecretVault.placeSecretDotInBlackCastle(relics)

        return baseState.copy(
            phase = GamePhase.PLAYING,
            isPaused = false,
            currentRoomId = startRoom.id,
            player = PlayerState(pos = p1Pos, facing = Vec2.UP),
            player2 = p2State,
            relics = finalRelics,
            enemies = enemies,
            bat = BatEntity(
                roomId = RoomId.KINGDOM_GLADE_SOUTH,
                pos = Vec2(480f, 180f),
                curiosityTimer = 2.0f,
                roamTimer = 2.8f,
                roamTargetRoom = RoomId.KINGDOM_GLADE_NORTH,
            ),
            extraBats = emptyList(),
            powerUps = RoomGraph.createInitialPowerUps(),
            decoyCube = null,
            unlockedGates = unlockedGates,
            ripples = emptyList(),
            particles = emptyList(),
            score = 0,
            elapsedSeconds = 0f,
            roomsVisited = setOf(startRoom.id),
            bannerMessage = banner,
            bannerTimer = 4.2f,
            sonarCooldown = 0f,
            bridgeActive = false,
            bridgeCorridorRect = null,
            magnetBeamActive = false,
            dualHoldTimer = 0f,
            sonarIlluminateTimer = 0f,
            continueCount = 0,
            secretFound = false,
            heroCapeTrail = List(5) { p1Pos + Vec2(0f, (it + 1) * 4.5f) },
            player2CapeTrail = if (p2State != null) List(5) { p2State.pos + Vec2(0f, (it + 1) * 4.5f) } else emptyList(),
            batTrail = emptyList(),
            hitStopTimer = 0f,
            screenShakeTimer = 0f,
            arcadeSubMode = subMode,
            activeSeedCode = seedToUse,
            activeChallengeId = null,
            activeChallengeTitle = null,
            activeChallengeParSeconds = null,
            challengeMedalEarned = null,
            sonarPulsesRemaining = null,
            endlessTier = 1,
            coopEnabled = coopEnabled,
            dragonsSlainInRun = 0,
            rhindleAwakened = false,
            secretVaultBarrierParted = false,
            bossFight = null,
            bossDefeated = false,
        )
    }

    /** Advances Endless Kingdom to Tier N+1 with faster dragons, fresh solvable world, and score multiplier! */
    fun advanceEndlessTier(state: GameState): GameState {
        val nextTier = state.endlessTier + 1
        val tierBonus = 2000 * state.endlessTier
        val nextSeed = state.activeSeedCode.ifBlank { SeedRandomizer.generateRandomSeedCode() }
        val world = SeedRandomizer.generateSolvableWorld(nextSeed, endlessTier = nextTier)
        val startRoom = RoomGraph.getRoom(RoomId.GOLDEN_CASTLE_COURTYARD)
        val p1Pos = if (state.coopEnabled) Vec2(436f, 352f) else startRoom.spawnPoint
        val p2Next = state.player2?.copy(
            pos = Vec2(524f, 352f),
            vel = Vec2.ZERO,
            heldItemId = null,
            hp = (state.player2.hp + 1).coerceAtMost(state.player2.maxHp),
        )
        val multLabel = "%.1f".format(java.util.Locale.US, 1f + (nextTier - 1) * 0.25f)

        return state.copy(
            currentRoomId = startRoom.id,
            player = state.player.copy(
                pos = p1Pos,
                vel = Vec2.ZERO,
                heldItemId = null,
                secondaryHeldItemId = null,
                hp = (state.player.hp + 1).coerceAtMost(state.player.maxHp),
                invulnTimer = 1.2f,
            ),
            player2 = p2Next,
            relics = SecretVault.placeSecretDotInBlackCastle(world.relics),
            enemies = world.enemies,
            bat = BatEntity(
                roomId = RoomId.KINGDOM_GLADE_SOUTH,
                pos = Vec2(480f, 180f),
                curiosityTimer = 1.6f,
                roamTimer = 2.4f,
            ),
            extraBats = emptyList(),
            powerUps = RoomGraph.createInitialPowerUps(),
            decoyCube = null,
            unlockedGates = emptySet(),
            ripples = emptyList(),
            score = state.score + tierBonus,
            endlessTier = nextTier,
            bannerMessage = "ENDLESS TIER $nextTier (x$multLabel) · +$tierBonus! Dragons Faster!",
            bannerTimer = 4.6f,
            heroCapeTrail = List(5) { p1Pos + Vec2(0f, (it + 1) * 4.5f) },
            player2CapeTrail = if (p2Next != null) List(5) { p2Next.pos + Vec2(0f, (it + 1) * 4.5f) } else emptyList(),
            crtFilterUnlocked = true,
        )
    }

    fun createChallengeState(
        mission: ChallengeMission,
        coopEnabled: Boolean = false,
        baseState: GameState,
    ): GameState {
        val relics = mission.buildRelics()
        val p1Pos = mission.startPos
        val p2State = if (coopEnabled) {
            PlayerState(pos = Vec2((p1Pos.x + 68f).coerceAtMost(840f), p1Pos.y), facing = Vec2.UP)
        } else {
            null
        }

        return baseState.copy(
            phase = GamePhase.PLAYING,
            isPaused = false,
            currentRoomId = mission.startRoomId,
            player = PlayerState(
                pos = p1Pos,
                facing = Vec2.UP,
                heldItemId = mission.startingHeldRelicId,
                secondaryHeldItemId = mission.startingSecondaryRelicId,
            ),
            player2 = p2State,
            relics = relics,
            enemies = mission.buildEnemies(),
            bat = mission.buildBat(),
            extraBats = mission.buildExtraBats(),
            powerUps = mission.buildPowerUps(),
            decoyCube = null,
            unlockedGates = mission.unlockedGates,
            ripples = emptyList(),
            particles = emptyList(),
            score = 0,
            elapsedSeconds = 0f,
            roomsVisited = setOf(mission.startRoomId),
            bannerMessage = "${mission.title.uppercase()} · Par ${formatTime(mission.parSeconds)}",
            bannerTimer = 4.2f,
            sonarCooldown = 0f,
            bridgeActive = false,
            bridgeCorridorRect = null,
            magnetBeamActive = false,
            dualHoldTimer = mission.startDualHoldSeconds,
            sonarIlluminateTimer = 0f,
            continueCount = 0,
            secretFound = false,
            heroCapeTrail = List(5) { p1Pos + Vec2(0f, (it + 1) * 4.5f) },
            player2CapeTrail = if (p2State != null) List(5) { p2State.pos + Vec2(0f, (it + 1) * 4.5f) } else emptyList(),
            batTrail = emptyList(),
            hitStopTimer = 0f,
            screenShakeTimer = 0f,
            activeChallengeId = mission.id,
            activeChallengeTitle = mission.title,
            activeChallengeParSeconds = mission.parSeconds,
            challengeMedalEarned = null,
            sonarPulsesRemaining = mission.sonarPulseLimit,
            endlessTier = 1,
            coopEnabled = coopEnabled,
            dragonsSlainInRun = 0,
            rhindleAwakened = false,
            secretVaultBarrierParted = false,
            bossFight = null,
            bossDefeated = false,
        )
    }

    // -------------------------------------------------------------------------
    // EXTRA BATS STEP (For 'Bat Heist' 3-Bat Hot Potato)
    // -------------------------------------------------------------------------

    fun stepExtraBats(state: GameState, dt: Float): Triple<GameState, List<Particle>, List<SonarRipple>> {
        if (state.extraBats.isEmpty()) return Triple(state, emptyList(), emptyList())
        var working = state
        val mainBat = working.bat
        val updatedExtras = mutableListOf<BatEntity>()
        val particles = mutableListOf<Particle>()
        val ripples = mutableListOf<SonarRipple>()

        for (extra in state.extraBats) {
            val res = BatAI.step(working.copy(bat = extra), dt)
            updatedExtras.add(res.state.bat)
            working = res.state.copy(bat = mainBat)
            particles.addAll(res.spawnedParticles)
            ripples.addAll(res.spawnedRipples)
        }

        return Triple(working.copy(extraBats = updatedExtras), particles, ripples)
    }

    // -------------------------------------------------------------------------
    // 2-PLAYER LOCAL CO-OP (CYAN KNIGHT) + RELAY ITEM PASS
    // -------------------------------------------------------------------------

    data class CoopStepResult(
        val state: GameState,
        val spawnedParticles: List<Particle>,
        val relayTriggered: Boolean,
        val dragonSlainByP2: Boolean,
        val gateUnlockedByP2: Boolean,
    )

    fun stepPlayerTwoAndRelay(
        state: GameState,
        dt: Float,
        moveInput: Vec2,
        dashTriggered: Boolean,
        useTriggered: Boolean,
        dropTriggered: Boolean,
    ): CoopStepResult {
        val p2Orig = state.player2 ?: return CoopStepResult(state, emptyList(), false, false, false)
        val room = RoomGraph.getRoom(state.currentRoomId)
        val particles = mutableListOf<Particle>()
        val relics = state.relics.toMutableList()
        val enemies = state.enemies.toMutableList()
        val unlockedGates = state.unlockedGates.toMutableSet()
        var player1 = state.player
        var score = state.score
        var bannerMessage = state.bannerMessage
        var bannerTimer = state.bannerTimer
        var relayTriggered = false
        var dragonSlainByP2 = false
        var gateUnlockedByP2 = false

        var dashCooldown = (p2Orig.dashCooldown - dt).coerceAtLeast(0f)
        var dashTimer = (p2Orig.dashTimer - dt).coerceAtLeast(0f)
        var invulnTimer = (p2Orig.invulnTimer - dt).coerceAtLeast(0f)
        var parryTimer = (p2Orig.parryTimer - dt).coerceAtLeast(0f)
        var facing = if (moveInput.length() > 0.1f) moveInput.normalized() else p2Orig.facing
        val dashGhosts = p2Orig.dashGhosts.mapNotNull { g ->
            val a = g.alpha - dt * 4.5f
            if (a > 0.02f) g.copy(alpha = a) else null
        }.toMutableList()

        if (dashTriggered && dashCooldown <= 0f) {
            val dir = if (moveInput.length() > 0.1f) moveInput.normalized() else facing
            facing = dir
            dashTimer = P2_DASH_DURATION
            dashCooldown = RelicSystem.effectiveDashCooldown(P2_BASE_DASH_COOLDOWN, state)
            invulnTimer = maxOf(invulnTimer, P2_DASH_INVULN)
            spawnCoopBurst(particles, p2Orig.pos, 10, 0xFF3CE8FF, 180f)
        }
        if (useTriggered) {
            parryTimer = maxOf(parryTimer, 0.24f)
            spawnCoopBurst(particles, p2Orig.pos, 8, 0xFF5EEFFF, 150f)
        }

        val vel = if (dashTimer > 0f) {
            dashGhosts.add(DashGhost(p2Orig.pos, facing, 0.62f))
            facing * P2_DASH_SPEED
        } else {
            val target = moveInput * P2_MOVE_SPEED
            Vec2(
                p2Orig.vel.x + (target.x - p2Orig.vel.x) * 0.34f,
                p2Orig.vel.y + (target.y - p2Orig.vel.y) * 0.34f,
            )
        }

        val collision = RoomGraph.resolveRoomCollisions(
            room = room,
            candidatePos = p2Orig.pos + vel * dt,
            radius = p2Orig.radius,
            unlockedGates = unlockedGates,
            bridgeActive = false,
            bridgeCorridorRect = state.bridgeCorridorRect,
        )
        val p2Pos = collision.resolvedPosition
        var p2HeldId = p2Orig.heldItemId

        // P2 Drop / Toss Relic (aims gently toward P1 if partner is generally ahead for slick Relay Pass!)
        if (dropTriggered && p2HeldId != null) {
            val idx = relics.indexOfFirst { it.id == p2HeldId }
            if (idx >= 0) {
                var tossDir = if (moveInput.length() > 0.1f) moveInput.normalized() else facing
                val toP1 = player1.pos - p2Pos
                if (toP1.length() in 36f..420f && toP1.normalized().dot(tossDir) > 0.45f) {
                    tossDir = toP1.normalized()
                }
                relics[idx] = relics[idx].copy(
                    pos = p2Pos + tossDir * 28f,
                    vel = tossDir * P2_TOSS_SPEED,
                    pickupCooldown = 0.42f,
                )
            }
            p2HeldId = null
        }

        // P2 Auto-pickup floor relic if hand is empty
        val batHeldIds = (listOfNotNull(state.bat.heldRelicId) + state.extraBats.mapNotNull { it.heldRelicId }).toSet()
        if (p2HeldId == null) {
            for (i in relics.indices) {
                val r = relics[i]
                if (r.roomId != room.id) continue
                if (r.id == player1.heldItemId || r.id == player1.secondaryHeldItemId || r.id in batHeldIds) continue
                val isRelayInFlight = r.vel.length() > 65f
                val catchDist = if (isRelayInFlight) RELAY_CATCH_RADIUS else (p2Orig.radius + r.radius + 6f)
                if (r.pickupCooldown <= 0f || isRelayInFlight) {
                    if (r.pos.distanceTo(p2Pos) <= catchDist) {
                        p2HeldId = r.id
                        relics[i] = r.copy(vel = Vec2.ZERO, pickupCooldown = 0f)
                        if (isRelayInFlight) {
                            relayTriggered = true
                            score += 100
                            bannerMessage = "RELAY ITEM PASS TO P2! +100"
                            bannerTimer = 2.0f
                            spawnCoopBurst(particles, p2Pos, 16, 0xFF3CE8FF, 220f)
                        }
                        break
                    }
                }
            }
        }

        // Relay Catch by P1 from a fast relic tossed by P2!
        if (player1.heldItemId == null) {
            for (i in relics.indices) {
                val r = relics[i]
                if (r.roomId != room.id || r.id == p2HeldId || r.id in batHeldIds) continue
                if (r.vel.length() > 65f && r.pos.distanceTo(player1.pos) <= RELAY_CATCH_RADIUS) {
                    player1 = player1.copy(heldItemId = r.id)
                    relics[i] = r.copy(vel = Vec2.ZERO, pickupCooldown = 0f)
                    relayTriggered = true
                    score += 100
                    bannerMessage = "RELAY ITEM PASS TO P1! +100"
                    bannerTimer = 2.0f
                    spawnCoopBurst(particles, player1.pos, 16, 0xFFF6C445, 220f)
                    break
                }
            }
        }

        // Position P2's held relic along P2 facing vector + check key unlocks & sword strikes
        if (p2HeldId != null) {
            val idx = relics.indexOfFirst { it.id == p2HeldId }
            if (idx >= 0) {
                val r = relics[idx]
                val holdDist = if (r.type == RelicType.SWORD) 36f else 28f
                val heldPos = p2Pos + facing * holdDist
                relics[idx] = r.copy(roomId = room.id, pos = heldPos, vel = Vec2.ZERO)

                // Key unlock check for P2
                val gateRect = room.gateRect
                val gateColor = room.gateLockColor
                if (gateRect != null && gateColor != null && gateColor !in unlockedGates) {
                    if (RelicSystem.keyMatchesGate(r.type, gateColor) && gateRect.expanded(26f).contains(heldPos)) {
                        unlockedGates.add(gateColor)
                        gateUnlockedByP2 = true
                        score += 250
                        bannerMessage = "P2 UNLOCKED ${gateColor.name} GATE! +250"
                        bannerTimer = 2.4f
                        spawnCoopBurst(particles, gateRect.center, 18, 0xFF3CE8FF, 240f)
                    }
                }

                // Sword contact kills dragons for P2
                if (r.type == RelicType.SWORD) {
                    for (eIdx in enemies.indices) {
                        val enemy = enemies[eIdx]
                        if (enemy.roomId != room.id || enemy.state == EnemyState.DEFEATED) continue
                        if (heldPos.distanceTo(enemy.pos) <= enemy.radius + 20f) {
                            enemies[eIdx] = enemy.copy(hp = 0, state = EnemyState.DEFEATED, vel = Vec2.ZERO)
                            dragonSlainByP2 = true
                            score += 500
                            bannerMessage = "P2 SLEW ${enemy.type.displayName.uppercase()}! +500"
                            bannerTimer = 2.6f
                            spawnCoopBurst(particles, enemy.pos, 22, 0xFF3CE8FF, 300f)
                        }
                    }
                }
            }
        }

        val updatedP2 = p2Orig.copy(
            pos = p2Pos,
            vel = vel,
            facing = facing,
            dashCooldown = dashCooldown,
            dashTimer = dashTimer,
            invulnTimer = invulnTimer,
            parryTimer = parryTimer,
            heldItemId = p2HeldId,
            dashGhosts = dashGhosts,
        )

        val updatedP2Trail = stepCoopCapeTrail(p2Pos, facing, state.player2CapeTrail)

        return CoopStepResult(
            state = state.copy(
                player = player1,
                player2 = updatedP2,
                player2CapeTrail = updatedP2Trail,
                relics = relics,
                enemies = enemies,
                unlockedGates = unlockedGates,
                score = score,
                bannerMessage = bannerMessage,
                bannerTimer = bannerTimer,
            ),
            spawnedParticles = particles,
            relayTriggered = relayTriggered,
            dragonSlainByP2 = dragonSlainByP2,
            gateUnlockedByP2 = gateUnlockedByP2,
        )
    }

    private fun stepCoopCapeTrail(heroPos: Vec2, facing: Vec2, currentTrail: List<Vec2>): List<Vec2> {
        val anchor = heroPos - facing.normalized() * 7f
        val segmentLen = 5.2f
        val nodes = if (currentTrail.size == 5) currentTrail.toMutableList() else MutableList(5) { anchor }
        var prev = anchor
        for (i in nodes.indices) {
            val delta = nodes[i] - prev
            val dist = delta.length()
            val target = if (dist > 0.01f) prev + delta.normalized() * segmentLen else prev - facing.normalized() * segmentLen
            nodes[i] = Vec2(
                x = nodes[i].x + (target.x - nodes[i].x) * 0.45f,
                y = nodes[i].y + (target.y - nodes[i].y) * 0.45f,
            )
            prev = nodes[i]
        }
        return nodes
    }

    private fun spawnCoopBurst(
        target: MutableList<Particle>,
        origin: Vec2,
        count: Int,
        colorArgb: Long,
        speed: Float,
    ) {
        for (i in 0 until count) {
            val angle = (i.toFloat() / count) * (2f * PI.toFloat()) + Random.nextFloat() * 0.45f
            val spd = speed * (0.55f + Random.nextFloat() * 0.55f)
            val life = 0.24f + Random.nextFloat() * 0.30f
            target.add(
                Particle(
                    pos = origin,
                    vel = Vec2(cos(angle) * spd, sin(angle) * spd),
                    life = life,
                    maxLife = life,
                    size = 3f + Random.nextFloat() * 3.5f,
                    colorArgb = colorArgb,
                ),
            )
        }
    }

    fun formatTime(seconds: Float): String {
        val mins = (seconds / 60f).toInt()
        val secs = (seconds % 60f).toInt()
        return "%d:%02d".format(java.util.Locale.US, mins, secs)
    }
}
