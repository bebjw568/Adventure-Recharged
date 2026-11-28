package com.example.adventure.modes

import com.example.adventure.types.BatEntity
import com.example.adventure.types.ChallengeCategory
import com.example.adventure.types.ChallengeMedal
import com.example.adventure.types.ChallengeWinKind
import com.example.adventure.types.EnemyEntity
import com.example.adventure.types.EnemyState
import com.example.adventure.types.EnemyType
import com.example.adventure.types.GameState
import com.example.adventure.types.GateLockColor
import com.example.adventure.types.PowerUpEntity
import com.example.adventure.types.PowerUpType
import com.example.adventure.types.RelicEntity
import com.example.adventure.types.RelicType
import com.example.adventure.types.RoomId
import com.example.adventure.types.Vec2
import com.example.adventure.world.SeedRandomizer

data class ChallengeMission(
    val id: String,
    val title: String,
    val category: ChallengeCategory,
    val description: String,
    val loadoutLabel: String,
    val parSeconds: Float,
    val winKind: ChallengeWinKind,
    val startRoomId: RoomId = RoomId.GOLDEN_CASTLE_COURTYARD,
    val startPos: Vec2 = Vec2(480f, 350f),
    val startingHeldRelicId: String? = null,
    val startingSecondaryRelicId: String? = null,
    val startDualHoldSeconds: Float = 0f,
    val sonarPulseLimit: Int? = null,
    val targetRelicType: RelicType? = null,
    val requiredDragonKills: Int = 0,
    val targetRoomId: RoomId? = null,
    val unlockedGates: Set<GateLockColor> = emptySet(),
    val buildRelics: () -> List<RelicEntity>,
    val buildEnemies: () -> List<EnemyEntity>,
    val buildBat: () -> BatEntity = { BatEntity(roomId = RoomId.INVISIBLE_MAZE_NE, curiosityTimer = 99f) },
    val buildExtraBats: () -> List<BatEntity> = { emptyList() },
    val buildPowerUps: () -> List<PowerUpEntity> = { emptyList() },
) {
    val goldSeconds: Float get() = parSeconds
    val silverSeconds: Float get() = parSeconds * 1.35f
    val bronzeSeconds: Float get() = parSeconds * 1.85f

    fun medalForTime(elapsedSeconds: Float): ChallengeMedal = when {
        elapsedSeconds <= goldSeconds -> ChallengeMedal.GOLD
        elapsedSeconds <= silverSeconds -> ChallengeMedal.SILVER
        else -> ChallengeMedal.BRONZE
    }
}

/**
 * 12 handcrafted Recharged Challenge Missions grouped across Speed-Heist, Stealth & Bait,
 * Labyrinth Logic, and Dragon Gauntlet with Par Times, Bronze/Silver/Gold medals,
 * locked loadouts, and custom win conditions.
 */
object ChallengeData {

    val missions: List<ChallengeMission> = listOf(
        // 1. Courtyard Duel (Signature)
        ChallengeMission(
            id = "courtyard_duel",
            title = "Courtyard Duel",
            category = ChallengeCategory.DRAGON_GAUNTLET,
            description = "Slay Yorgle & Grundle inside the Golden Castle using only the Crystal Sword.",
            loadoutLabel = "Sword Only",
            parSeconds = 30f,
            winKind = ChallengeWinKind.SLAY_NAMED_DRAGONS_IN_ROOM,
            startRoomId = RoomId.GOLDEN_CASTLE_COURTYARD,
            startPos = Vec2(480f, 430f),
            startingHeldRelicId = "ch_sword",
            targetRoomId = RoomId.GOLDEN_CASTLE_COURTYARD,
            buildRelics = {
                listOf(RelicEntity("ch_sword", RelicType.SWORD, RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(480f, 400f)))
            },
            buildEnemies = {
                listOf(
                    EnemyEntity("enemy_yorgle", EnemyType.YORGLE_DRAGON, RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(280f, 220f), hp = 2, maxHp = 2),
                    EnemyEntity("enemy_grundle", EnemyType.GRUNDLE_DRAGON, RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(680f, 220f), hp = 2, maxHp = 2),
                )
            },
        ),

        // 2. Blind Catacombs (Signature)
        ChallengeMission(
            id = "blind_catacombs",
            title = "Blind Catacombs",
            category = ChallengeCategory.LABYRINTH_LOGIC,
            description = "Navigate the Invisible Maze with only 3 Sonar Pulses to retrieve the Obsidian Key.",
            loadoutLabel = "3 Sonar Pulses",
            parSeconds = 55f,
            winKind = ChallengeWinKind.RETRIEVE_RELIC_TO_HAND,
            startRoomId = RoomId.INVISIBLE_MAZE_NW,
            startPos = Vec2(120f, 300f),
            sonarPulseLimit = 3,
            targetRelicType = RelicType.BLACK_KEY,
            buildRelics = {
                listOf(RelicEntity("ch_black_key", RelicType.BLACK_KEY, RoomId.INVISIBLE_MAZE_SE, Vec2(480f, 294f)))
            },
            buildEnemies = { emptyList() },
        ),

        // 3. Yorgle Herder (Signature)
        ChallengeMission(
            id = "yorgle_herder",
            title = "Yorgle Herder",
            category = ChallengeCategory.STEALTH_BAIT,
            description = "Use the Golden Key's aura to scare Yorgle into the White Castle Courtyard!",
            loadoutLabel = "Gold Key Only",
            parSeconds = 45f,
            winKind = ChallengeWinKind.HERD_YORGLE_TO_WHITE_CASTLE,
            startRoomId = RoomId.GOLDEN_CASTLE_COURTYARD,
            startPos = Vec2(640f, 320f),
            startingHeldRelicId = "ch_gold_key",
            buildRelics = {
                listOf(RelicEntity("ch_gold_key", RelicType.GOLD_KEY, RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(640f, 320f)))
            },
            buildEnemies = {
                listOf(
                    EnemyEntity("enemy_yorgle", EnemyType.YORGLE_DRAGON, RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(350f, 300f), hp = 2, maxHp = 2),
                )
            },
        ),

        // 4. Bat Heist (Signature)
        ChallengeMission(
            id = "bat_heist",
            title = "Bat Heist",
            category = ChallengeCategory.SPEED_HEIST,
            description = "Dash & project the Magnet tractor beam to yank the Chalice from 3 Bats playing hot-potato!",
            loadoutLabel = "Dash + Magnet",
            parSeconds = 65f,
            winKind = ChallengeWinKind.RETRIEVE_RELIC_TO_HAND,
            startRoomId = RoomId.KINGDOM_GLADE_NORTH,
            startPos = Vec2(480f, 320f),
            startingHeldRelicId = "ch_magnet",
            startDualHoldSeconds = 120f, // Allows holding Magnet while snatching Chalice!
            targetRelicType = RelicType.CHALICE,
            buildRelics = {
                listOf(
                    RelicEntity("ch_magnet", RelicType.MAGNET, RoomId.KINGDOM_GLADE_NORTH, Vec2(480f, 300f)),
                    RelicEntity("ch_chalice", RelicType.CHALICE, RoomId.KINGDOM_GLADE_NORTH, Vec2(680f, 210f)),
                )
            },
            buildEnemies = { emptyList() },
            buildBat = {
                BatEntity(
                    roomId = RoomId.KINGDOM_GLADE_NORTH,
                    pos = Vec2(680f, 210f),
                    heldRelicId = "ch_chalice",
                    curiosityTimer = 2.0f,
                )
            },
            buildExtraBats = {
                listOf(
                    BatEntity(roomId = RoomId.KINGDOM_GLADE_NORTH, pos = Vec2(240f, 200f), curiosityTimer = 1.2f),
                    BatEntity(roomId = RoomId.KINGDOM_GLADE_NORTH, pos = Vec2(480f, 150f), curiosityTimer = 2.6f),
                )
            },
        ),

        // 5. Wall-Walker (Signature)
        ChallengeMission(
            id = "wall_walker",
            title = "Wall-Walker",
            category = ChallengeCategory.LABYRINTH_LOGIC,
            description = "Cross the 5-wall labyrinth with only the Arcane Bridge while evading Rhindle to seize the Ivory Key.",
            loadoutLabel = "Bridge Only",
            parSeconds = 50f,
            winKind = ChallengeWinKind.RETRIEVE_RELIC_TO_HAND,
            startRoomId = RoomId.INVISIBLE_MAZE_NW,
            startPos = Vec2(120f, 300f),
            startingHeldRelicId = "ch_bridge",
            startDualHoldSeconds = 120f,
            targetRelicType = RelicType.WHITE_KEY,
            buildRelics = {
                listOf(
                    RelicEntity("ch_bridge", RelicType.BRIDGE, RoomId.INVISIBLE_MAZE_NW, Vec2(120f, 300f)),
                    RelicEntity("ch_white_key", RelicType.WHITE_KEY, RoomId.INVISIBLE_MAZE_SE, Vec2(480f, 294f)),
                )
            },
            buildEnemies = {
                listOf(
                    EnemyEntity("enemy_rhindle", EnemyType.RHINDLE_DRAGON, RoomId.INVISIBLE_MAZE_SE, Vec2(360f, 240f), hp = 3, maxHp = 3),
                )
            },
        ),

        // 6. Dual-Wield Fury (Signature)
        ChallengeMission(
            id = "dual_wield_fury",
            title = "Dual-Wield Fury",
            category = ChallengeCategory.DRAGON_GAUNTLET,
            description = "Wield Sword + Dual-Hold to slay 2 dragons and escort the Enchanted Chalice home!",
            loadoutLabel = "Sword + Dual-Hold",
            parSeconds = 75f,
            winKind = ChallengeWinKind.SLAY_COUNT_AND_DELIVER_CHALICE,
            startRoomId = RoomId.GOLDEN_CASTLE_COURTYARD,
            startPos = Vec2(480f, 360f),
            startingHeldRelicId = "ch_sword",
            startDualHoldSeconds = 90f,
            requiredDragonKills = 2,
            unlockedGates = setOf(GateLockColor.GOLD),
            buildRelics = {
                listOf(
                    RelicEntity("ch_sword", RelicType.SWORD, RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(480f, 340f)),
                    RelicEntity("ch_chalice", RelicType.CHALICE, RoomId.KINGDOM_GLADE_SOUTH, Vec2(480f, 300f)),
                )
            },
            buildEnemies = {
                listOf(
                    EnemyEntity("enemy_yorgle", EnemyType.YORGLE_DRAGON, RoomId.KINGDOM_GLADE_NORTH, Vec2(480f, 260f), hp = 2, maxHp = 2),
                    EnemyEntity("enemy_grundle", EnemyType.GRUNDLE_DRAGON, RoomId.KINGDOM_GLADE_SOUTH, Vec2(350f, 260f), hp = 2, maxHp = 2),
                    EnemyEntity("enemy_rhindle", EnemyType.RHINDLE_DRAGON, RoomId.WHITE_CASTLE_COURTYARD, Vec2(480f, 280f), hp = 3, maxHp = 3),
                )
            },
        ),

        // 7. Gatekeeper's Gambit (Signature)
        ChallengeMission(
            id = "gatekeepers_gambit",
            title = "Gatekeeper's Gambit",
            category = ChallengeCategory.STEALTH_BAIT,
            description = "Pull the Golden Key past the locked Black Castle gate with Magnet + Bridge without waking Rhindle!",
            loadoutLabel = "Magnet + Bridge",
            parSeconds = 70f,
            winKind = ChallengeWinKind.PULL_KEY_WITHOUT_WAKING_RHINDLE,
            startRoomId = RoomId.BLACK_CASTLE_COURTYARD,
            startPos = Vec2(480f, 320f),
            startingHeldRelicId = "ch_magnet",
            startingSecondaryRelicId = "ch_bridge",
            startDualHoldSeconds = 120f,
            targetRelicType = RelicType.GOLD_KEY,
            buildRelics = {
                listOf(
                    RelicEntity("ch_magnet", RelicType.MAGNET, RoomId.BLACK_CASTLE_COURTYARD, Vec2(480f, 300f)),
                    RelicEntity("ch_bridge", RelicType.BRIDGE, RoomId.BLACK_CASTLE_COURTYARD, Vec2(450f, 320f)),
                    // Placed right behind the locked Black Gate threshold so Magnet pulls it cleanly through!
                    RelicEntity("ch_gold_key", RelicType.GOLD_KEY, RoomId.BLACK_CASTLE_COURTYARD, Vec2(480f, 66f)),
                )
            },
            buildEnemies = {
                listOf(
                    EnemyEntity("enemy_rhindle", EnemyType.RHINDLE_DRAGON, RoomId.BLACK_CASTLE_COURTYARD, Vec2(760f, 260f), hp = 3, maxHp = 3),
                )
            },
        ),

        // 8. Crown of the Kingdom (Signature)
        ChallengeMission(
            id = "crown_of_the_kingdom",
            title = "Crown of the Kingdom",
            category = ChallengeCategory.SPEED_HEIST,
            description = "Full-kit high-speed Level 3 gauntlet: conquer the deterministic Crown seed and return the Chalice!",
            loadoutLabel = "Full Kit · Seeded L3",
            parSeconds = 150f,
            winKind = ChallengeWinKind.DELIVER_CHALICE_TO_SANCTUARY,
            startRoomId = RoomId.GOLDEN_CASTLE_COURTYARD,
            startPos = Vec2(480f, 350f),
            buildRelics = { SeedRandomizer.generateSolvableWorld("CROWN-L3").relics },
            buildEnemies = { SeedRandomizer.generateSolvableWorld("CROWN-L3").enemies },
            buildPowerUps = {
                listOf(
                    PowerUpEntity("ch_pu_dual", PowerUpType.DUAL_HOLD, RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(310f, 340f)),
                    PowerUpEntity("ch_pu_sonar", PowerUpType.SONAR_PULSE, RoomId.INVISIBLE_MAZE_NW, Vec2(480f, 300f)),
                )
            },
        ),

        // 9. Emerald Sprint (Speed-Heist)
        ChallengeMission(
            id = "emerald_sprint",
            title = "Emerald Sprint",
            category = ChallengeCategory.SPEED_HEIST,
            description = "Race south into Emerald Glade, grab the Chalice, and dash back into Golden Sanctuary.",
            loadoutLabel = "Dash + Open Gate",
            parSeconds = 40f,
            winKind = ChallengeWinKind.DELIVER_CHALICE_TO_SANCTUARY,
            startRoomId = RoomId.GOLDEN_CASTLE_COURTYARD,
            startPos = Vec2(480f, 380f),
            unlockedGates = setOf(GateLockColor.GOLD),
            buildRelics = {
                listOf(
                    RelicEntity("ch_chalice", RelicType.CHALICE, RoomId.KINGDOM_GLADE_NORTH, Vec2(480f, 496f)),
                )
            },
            buildEnemies = {
                listOf(
                    EnemyEntity("enemy_yorgle", EnemyType.YORGLE_DRAGON, RoomId.KINGDOM_GLADE_NORTH, Vec2(690f, 286f), hp = 2, maxHp = 2),
                )
            },
        ),

        // 10. Decoy Waltz (Stealth & Bait)
        ChallengeMission(
            id = "decoy_waltz",
            title = "Decoy Waltz",
            category = ChallengeCategory.STEALTH_BAIT,
            description = "Deploy a Holographic Decoy Cube to distract Grundle & Rhindle and claim the Lodestone Magnet!",
            loadoutLabel = "Decoy + Ivory Key",
            parSeconds = 50f,
            winKind = ChallengeWinKind.RETRIEVE_RELIC_TO_HAND,
            startRoomId = RoomId.WHITE_CASTLE_COURTYARD,
            startPos = Vec2(480f, 430f),
            startingHeldRelicId = "ch_white_key",
            startDualHoldSeconds = 90f,
            targetRelicType = RelicType.MAGNET,
            buildRelics = {
                listOf(
                    RelicEntity("ch_white_key", RelicType.WHITE_KEY, RoomId.WHITE_CASTLE_COURTYARD, Vec2(480f, 410f)),
                    RelicEntity("ch_magnet", RelicType.MAGNET, RoomId.WHITE_CASTLE_HALL, Vec2(480f, 230f)),
                )
            },
            buildEnemies = {
                listOf(
                    EnemyEntity("enemy_grundle", EnemyType.GRUNDLE_DRAGON, RoomId.WHITE_CASTLE_COURTYARD, Vec2(320f, 240f), hp = 2, maxHp = 2),
                    EnemyEntity("enemy_rhindle", EnemyType.RHINDLE_DRAGON, RoomId.WHITE_CASTLE_HALL, Vec2(480f, 310f), hp = 3, maxHp = 3),
                )
            },
            buildPowerUps = {
                listOf(
                    PowerUpEntity("ch_pu_decoy1", PowerUpType.DECOY_CUBE, RoomId.WHITE_CASTLE_COURTYARD, Vec2(610f, 340f)),
                    PowerUpEntity("ch_pu_decoy2", PowerUpType.DECOY_CUBE, RoomId.WHITE_CASTLE_HALL, Vec2(350f, 430f)),
                )
            },
        ),

        // 11. Non-Euclidean Relay (Labyrinth Logic)
        ChallengeMission(
            id = "non_euclidean_relay",
            title = "Non-Euclidean Relay",
            category = ChallengeCategory.LABYRINTH_LOGIC,
            description = "Chart all 4 Veiled Labyrinth rooms and uncover Warren's Creator's Secret Dot!",
            loadoutLabel = "Sonar Overdrive",
            parSeconds = 60f,
            winKind = ChallengeWinKind.VISIT_MAZE_AND_FIND_SECRET,
            startRoomId = RoomId.INVISIBLE_MAZE_SW,
            startPos = Vec2(480f, 320f),
            buildRelics = {
                listOf(
                    RelicEntity("ch_secret_dot", RelicType.SECRET_DOT, RoomId.INVISIBLE_MAZE_NW, Vec2(786f, 118f), radius = 12f),
                    RelicEntity("ch_bridge", RelicType.BRIDGE, RoomId.INVISIBLE_MAZE_SW, Vec2(340f, 290f)),
                )
            },
            buildEnemies = { emptyList() },
            buildPowerUps = {
                listOf(
                    PowerUpEntity("ch_pu_sonar1", PowerUpType.SONAR_PULSE, RoomId.INVISIBLE_MAZE_SW, Vec2(560f, 320f)),
                    PowerUpEntity("ch_pu_sonar2", PowerUpType.SONAR_PULSE, RoomId.INVISIBLE_MAZE_NE, Vec2(480f, 295f)),
                )
            },
        ),

        // 12. Tri-Dragon Reckoning (Dragon Gauntlet)
        ChallengeMission(
            id = "tri_dragon_reckoning",
            title = "Tri-Dragon Reckoning",
            category = ChallengeCategory.DRAGON_GAUNTLET,
            description = "Hunt down and slay Yorgle, Grundle, and Rhindle across the kingdom with the Crystal Sword.",
            loadoutLabel = "Crystal Sword",
            parSeconds = 80f,
            winKind = ChallengeWinKind.SLAY_ALL_DRAGONS,
            startRoomId = RoomId.GOLDEN_CASTLE_COURTYARD,
            startPos = Vec2(480f, 360f),
            startingHeldRelicId = "ch_sword",
            unlockedGates = setOf(GateLockColor.GOLD, GateLockColor.WHITE, GateLockColor.BLACK),
            buildRelics = {
                listOf(
                    RelicEntity("ch_sword", RelicType.SWORD, RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(480f, 340f)),
                )
            },
            buildEnemies = {
                listOf(
                    EnemyEntity("enemy_yorgle", EnemyType.YORGLE_DRAGON, RoomId.KINGDOM_GLADE_NORTH, Vec2(620f, 286f), hp = 2, maxHp = 2),
                    EnemyEntity("enemy_grundle", EnemyType.GRUNDLE_DRAGON, RoomId.WHITE_CASTLE_COURTYARD, Vec2(320f, 296f), hp = 2, maxHp = 2),
                    EnemyEntity("enemy_rhindle", EnemyType.RHINDLE_DRAGON, RoomId.BLACK_CASTLE_COURTYARD, Vec2(480f, 300f), hp = 3, maxHp = 3),
                )
            },
        ),
    )

    fun getById(id: String?): ChallengeMission? = missions.firstOrNull { it.id == id }

    /** Evaluates whether a running Challenge Mission has satisfied its custom win condition. */
    fun isMissionComplete(mission: ChallengeMission, state: GameState): Boolean = when (mission.winKind) {
        ChallengeWinKind.SLAY_NAMED_DRAGONS_IN_ROOM ->
            state.enemies.isNotEmpty() && state.enemies.all { it.state == EnemyState.DEFEATED }

        ChallengeWinKind.RETRIEVE_RELIC_TO_HAND -> {
            val targetType = mission.targetRelicType
            targetType != null && state.hasHeldRelicType(targetType)
        }

        ChallengeWinKind.HERD_YORGLE_TO_WHITE_CASTLE -> {
            val yorgle = state.enemies.firstOrNull { it.type == EnemyType.YORGLE_DRAGON }
            yorgle != null && (yorgle.roomId == RoomId.WHITE_CASTLE_COURTYARD || yorgle.roomId == RoomId.WHITE_CASTLE_HALL)
        }

        ChallengeWinKind.DELIVER_CHALICE_TO_SANCTUARY -> {
            val chalice = state.relics.firstOrNull { it.type == RelicType.CHALICE }
            state.currentRoomId == RoomId.GOLDEN_CASTLE_INTERIOR &&
                chalice != null &&
                chalice.roomId == RoomId.GOLDEN_CASTLE_INTERIOR
        }

        ChallengeWinKind.SLAY_COUNT_AND_DELIVER_CHALICE -> {
            val slain = state.enemies.count { it.state == EnemyState.DEFEATED }
            val chalice = state.relics.firstOrNull { it.type == RelicType.CHALICE }
            slain >= mission.requiredDragonKills &&
                state.currentRoomId == RoomId.GOLDEN_CASTLE_INTERIOR &&
                chalice != null &&
                chalice.roomId == RoomId.GOLDEN_CASTLE_INTERIOR
        }

        ChallengeWinKind.PULL_KEY_WITHOUT_WAKING_RHINDLE -> {
            val targetType = mission.targetRelicType ?: RelicType.GOLD_KEY
            !state.rhindleAwakened && state.hasHeldRelicType(targetType)
        }

        ChallengeWinKind.VISIT_MAZE_AND_FIND_SECRET -> {
            val mazeRooms = setOf(
                RoomId.INVISIBLE_MAZE_NW,
                RoomId.INVISIBLE_MAZE_NE,
                RoomId.INVISIBLE_MAZE_SW,
                RoomId.INVISIBLE_MAZE_SE,
            )
            state.secretFound && state.roomsVisited.containsAll(mazeRooms)
        }

        ChallengeWinKind.SLAY_ALL_DRAGONS ->
            state.enemies.isNotEmpty() && state.enemies.all { it.state == EnemyState.DEFEATED }
    }
}
