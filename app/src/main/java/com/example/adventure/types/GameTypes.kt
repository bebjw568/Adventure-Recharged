package com.example.adventure.types

import kotlin.math.hypot

data class Vec2(
    val x: Float = 0f,
    val y: Float = 0f,
) {
    operator fun plus(other: Vec2): Vec2 = Vec2(x + other.x, y + other.y)
    operator fun minus(other: Vec2): Vec2 = Vec2(x - other.x, y - other.y)
    operator fun times(scalar: Float): Vec2 = Vec2(x * scalar, y * scalar)

    fun length(): Float = hypot(x, y)

    fun normalized(): Vec2 {
        val len = length()
        return if (len > 0.0001f) Vec2(x / len, y / len) else ZERO
    }

    fun dot(other: Vec2): Float = x * other.x + y * other.y

    fun distanceTo(other: Vec2): Float = hypot(x - other.x, y - other.y)

    companion object {
        val ZERO = Vec2(0f, 0f)
        val UP = Vec2(0f, -1f)
        val DOWN = Vec2(0f, 1f)
        val LEFT = Vec2(-1f, 0f)
        val RIGHT = Vec2(1f, 0f)
    }
}

data class Rect(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
) {
    val left: Float get() = x
    val top: Float get() = y
    val right: Float get() = x + width
    val bottom: Float get() = y + height
    val center: Vec2 get() = Vec2(x + width * 0.5f, y + height * 0.5f)

    fun intersects(other: Rect): Boolean =
        left < other.right && right > other.left && top < other.bottom && bottom > other.top

    fun contains(point: Vec2): Boolean =
        point.x in left..right && point.y in top..bottom

    fun expanded(margin: Float): Rect =
        Rect(x - margin, y - margin, width + margin * 2f, height + margin * 2f)
}

enum class RoomId {
    GOLDEN_CASTLE_COURTYARD,
    GOLDEN_CASTLE_INTERIOR,
    WHITE_CASTLE_COURTYARD,
    WHITE_CASTLE_HALL,
    BLACK_CASTLE_COURTYARD,
    BLACK_CASTLE_CATACOMBS,
    KINGDOM_GLADE_NORTH,
    KINGDOM_GLADE_SOUTH,
    INVISIBLE_MAZE_NW,
    INVISIBLE_MAZE_NE,
    INVISIBLE_MAZE_SW,
    INVISIBLE_MAZE_SE,
}

enum class BiomeType {
    GOLDEN_CASTLE,
    WHITE_CASTLE,
    BLACK_CASTLE,
    INVISIBLE_MAZE,
    GLADES,
}

enum class GateLockColor {
    GOLD,
    WHITE,
    BLACK,
}

data class RoomNeighbors(
    val north: RoomId? = null,
    val south: RoomId? = null,
    val east: RoomId? = null,
    val west: RoomId? = null,
)

data class RoomDefinition(
    val id: RoomId,
    val name: String,
    val biome: BiomeType,
    val walls: List<Rect>,
    val gateRect: Rect? = null,
    val gateLockColor: GateLockColor? = null,
    val gateTargetRoom: RoomId? = null,
    val gateExitTargetRoom: RoomId? = null,
    val neighbors: RoomNeighbors = RoomNeighbors(),
    val spawnPoint: Vec2 = Vec2(480f, 340f),
    val isInvisibleMaze: Boolean = false,
    val isSanctuaryGoal: Boolean = false,
)

enum class RelicType(val displayName: String) {
    SWORD("Crystal Sword"),
    BRIDGE("Arcane Bridge"),
    MAGNET("Lodestone Magnet"),
    GOLD_KEY("Golden Key"),
    WHITE_KEY("Ivory Key"),
    BLACK_KEY("Obsidian Key"),
    CHALICE("Enchanted Chalice"),
    SECRET_DOT("Creator's Dot"),
}

data class RelicEntity(
    val id: String,
    val type: RelicType,
    val roomId: RoomId,
    val pos: Vec2,
    val vel: Vec2 = Vec2.ZERO,
    val radius: Float = 18f,
    val pickupCooldown: Float = 0f,
    val proximityPulse: Boolean = false,
)

enum class PowerUpType(val displayName: String) {
    DUAL_HOLD("Dual-Hold"),
    SONAR_PULSE("Sonar Overdrive"),
    DECOY_CUBE("Decoy Cube"),
}

data class PowerUpEntity(
    val id: String,
    val type: PowerUpType,
    val roomId: RoomId,
    val pos: Vec2,
    val radius: Float = 16f,
)

data class DecoyCubeEntity(
    val roomId: RoomId,
    val pos: Vec2,
    val remainingTimer: Float,
    val maxDuration: Float = 5.0f,
)

enum class EnemyType(val displayName: String) {
    YORGLE_DRAGON("Yorgle"),
    GRUNDLE_DRAGON("Grundle"),
    RHINDLE_DRAGON("Rhindle"),
}

enum class EnemyState {
    PATROL,
    CHASE,
    WINDUP,
    CHOMP,
    STUNNED,
    DEFEATED,
}

data class EnemyEntity(
    val id: String,
    val type: EnemyType,
    val roomId: RoomId,
    val pos: Vec2,
    val vel: Vec2 = Vec2.ZERO,
    val facing: Vec2 = Vec2.DOWN,
    val radius: Float = 24f,
    val hp: Int = 2,
    val maxHp: Int = 2,
    val state: EnemyState = EnemyState.PATROL,
    val stateTimer: Float = 0f,
    val lungeDir: Vec2 = Vec2.DOWN,
    val lungeCooldown: Float = 0f,
    val alertedTimer: Float = 0f,
    val guardTargetIndex: Int = 0,
    val patrolOrigin: Vec2 = pos,
    val spawnRoomId: RoomId = roomId,
    val spawnPos: Vec2 = pos,
    val wingPhase: Float = 0f,
    val roomTransitionCooldown: Float = 0f,
)

data class BatEntity(
    val roomId: RoomId = RoomId.KINGDOM_GLADE_SOUTH,
    val pos: Vec2 = Vec2(480f, 180f),
    val vel: Vec2 = Vec2.ZERO,
    val facing: Vec2 = Vec2.RIGHT,
    val radius: Float = 20f,
    val heldRelicId: String? = null,
    val curiosityTimer: Float = 2.0f,
    val roamTimer: Float = 3.5f,
    val roamTargetRoom: RoomId? = null,
    val swoopActive: Boolean = false,
    val swoopProgress: Float = 0f,
    val swoopStart: Vec2 = Vec2(480f, 180f),
    val swoopControl: Vec2 = Vec2(480f, 180f),
    val swoopEnd: Vec2 = Vec2(480f, 180f),
    val stunTimer: Float = 0f,
    val chimeTimer: Float = 0f,
    val wingPhase: Float = 0f,
    val roomTransitionCooldown: Float = 0f,
)

data class DashGhost(
    val pos: Vec2,
    val facing: Vec2,
    val alpha: Float,
)

data class PlayerState(
    val pos: Vec2 = Vec2(480f, 340f),
    val vel: Vec2 = Vec2.ZERO,
    val facing: Vec2 = Vec2.UP,
    val radius: Float = 16f,
    val dashCooldown: Float = 0f,
    val dashTimer: Float = 0f,
    val invulnTimer: Float = 0f,
    val parryTimer: Float = 0f,
    val parryDashTimer: Float = 0f,
    val parryDashCooldown: Float = 0f,
    val parryDashDir: Vec2 = Vec2.UP,
    val heldItemId: String? = null,
    val secondaryHeldItemId: String? = null,
    val hp: Int = 5,
    val maxHp: Int = 5,
    val stepAccumulator: Float = 0f,
    val dashGhosts: List<DashGhost> = emptyList(),
)

data class SonarRipple(
    val origin: Vec2,
    val roomId: RoomId,
    val radius: Float,
    val maxRadius: Float,
    val alpha: Float,
    val isSonarPulse: Boolean,
)

data class Particle(
    val pos: Vec2,
    val vel: Vec2,
    val life: Float,
    val maxLife: Float,
    val size: Float,
    val colorArgb: Long,
)

enum class TransitionDirection {
    NONE,
    NORTH,
    SOUTH,
    EAST,
    WEST,
    GATE_ENTER,
    GATE_EXIT,
}

data class RoomTransition(
    val direction: TransitionDirection = TransitionDirection.NONE,
    val progress: Float = 1f,
    val flashAlpha: Float = 0f,
)

enum class GamePhase {
    TITLE,
    PLAYING,
    VICTORY,
    GAME_OVER,
}

enum class FpsMode(val targetFps: Int) {
    FPS_60(60),
    FPS_120(120),
}

enum class ArcadeSubMode(val displayName: String, val subtitle: String) {
    CLASSIC_LEVEL_1("Classic Level 1", "Golden & Black Castles · Beginner Run"),
    CLASSIC_LEVEL_2("Classic Level 2", "All 12 Rooms · Standard Quest"),
    DAILY_SEED_LEVEL_3("Daily Level 3", "Solvable Seeded Randomizer"),
    ENDLESS_KINGDOM("Endless Kingdom", "Escalating Tiers & Score Multipliers"),
}

enum class ChallengeCategory(val displayName: String) {
    SPEED_HEIST("Speed-Heist"),
    STEALTH_BAIT("Stealth & Bait"),
    LABYRINTH_LOGIC("Labyrinth Logic"),
    DRAGON_GAUNTLET("Dragon Gauntlet"),
}

enum class ChallengeMedal(val displayName: String, val rank: Int) {
    NONE("None", 0),
    BRONZE("Bronze", 1),
    SILVER("Silver", 2),
    GOLD("Gold", 3),
}

enum class ChallengeWinKind {
    SLAY_NAMED_DRAGONS_IN_ROOM,
    RETRIEVE_RELIC_TO_HAND,
    HERD_YORGLE_TO_WHITE_CASTLE,
    DELIVER_CHALICE_TO_SANCTUARY,
    SLAY_COUNT_AND_DELIVER_CHALICE,
    PULL_KEY_WITHOUT_WAKING_RHINDLE,
    VISIT_MAZE_AND_FIND_SECRET,
    SLAY_ALL_DRAGONS,
}

enum class BossPhase(val phaseNumber: Int, val title: String, val hint: String) {
    PHASE_1_ARCANE_VAULT(
        1,
        "Phase I · Arcane Vault",
        "Hold Gold Key to scare Spectral Yorgle into the violet shield, then strike with Sword!",
    ),
    PHASE_2_FRACTURED_LABYRINTH(
        2,
        "Phase II · Fractured Labyrinth",
        "Use Bridge over the chasm & hold Magnet (Use) to yank the orbiting White Key, then strike!",
    ),
    PHASE_3_CHALICE_RESONANCE(
        3,
        "Phase III · Chalice Resonance",
        "Grab the dropped Chalice and Dash into the dark energy barrage to reflect it into his staff!",
    ),
    DEFEATED(4, "Sanctum Vanquished", "The Evil Magician is defeated!"),
}

data class BossProjectile(
    val id: String,
    val pos: Vec2,
    val vel: Vec2,
    val radius: Float = 13f,
    val reflected: Boolean = false,
    val life: Float = 5.0f,
)

data class BossPedestal(
    val relicType: RelicType,
    val pos: Vec2,
    val label: String,
)

data class SpectralDragon(
    val id: String,
    val type: EnemyType,
    val pos: Vec2,
    val facing: Vec2 = Vec2.DOWN,
    val orbitAngle: Float = 0f,
    val fleeing: Boolean = false,
)

data class BossFightState(
    val active: Boolean = false,
    val phase: BossPhase = BossPhase.PHASE_1_ARCANE_VAULT,
    val bossPos: Vec2 = Vec2(480f, 150f),
    val bossHp: Int = 9,
    val bossMaxHp: Int = 9,
    val shieldActive: Boolean = true,
    val shieldBrokenTimer: Float = 0f,
    val shieldAngle: Float = 0f,
    val hurtFlashTimer: Float = 0f,
    val invulnTimer: Float = 0f,
    val attackTimer: Float = 2.0f,
    val chargeTimer: Float = 0f,
    val whiteKeyOrbitAngle: Float = 0f,
    val whiteKeyExtracted: Boolean = false,
    val chaliceDropped: Boolean = false,
    val chaliceDropTimer: Float = 1.6f,
    val chasmRect: Rect? = null,
    val pedestals: List<BossPedestal> = emptyList(),
    val spectralDragons: List<SpectralDragon> = emptyList(),
    val projectiles: List<BossProjectile> = emptyList(),
    val phaseBannerTimer: Float = 3.0f,
    val auraAngle: Float = 0f,
)

data class SaveData(
    val bestScores: Map<String, Int> = emptyMap(),
    val challengeMedals: Map<String, ChallengeMedal> = emptyMap(),
    val challengeBestTimes: Map<String, Float> = emptyMap(),
    val crtFilterUnlocked: Boolean = false,
    val sanctumUnlocked: Boolean = false,
    val endlessHighestTier: Int = 1,
    val dailySeedCode: String = "",
    val dailySeedBestScore: Int = 0,
)

data class GameState(
    val phase: GamePhase = GamePhase.TITLE,
    val currentRoomId: RoomId = RoomId.GOLDEN_CASTLE_COURTYARD,
    val player: PlayerState = PlayerState(),
    val player2: PlayerState? = null,
    val relics: List<RelicEntity> = emptyList(),
    val enemies: List<EnemyEntity> = emptyList(),
    val bat: BatEntity = BatEntity(),
    val extraBats: List<BatEntity> = emptyList(),
    val powerUps: List<PowerUpEntity> = emptyList(),
    val decoyCube: DecoyCubeEntity? = null,
    val unlockedGates: Set<GateLockColor> = emptySet(),
    val ripples: List<SonarRipple> = emptyList(),
    val particles: List<Particle> = emptyList(),
    val transition: RoomTransition = RoomTransition(),
    val score: Int = 0,
    val elapsedSeconds: Float = 0f,
    val roomsVisited: Set<RoomId> = setOf(RoomId.GOLDEN_CASTLE_COURTYARD),
    val fpsMode: FpsMode = FpsMode.FPS_60,
    val measuredFps: Int = 60,
    val bannerMessage: String? = null,
    val bannerTimer: Float = 0f,
    val sonarCooldown: Float = 0f,
    val bridgeActive: Boolean = false,
    val bridgeCorridorRect: Rect? = null,
    val magnetBeamActive: Boolean = false,
    val dualHoldTimer: Float = 0f,
    val sonarIlluminateTimer: Float = 0f,
    val continueCount: Int = 0,
    val secretFound: Boolean = false,
    val secretVaultBarrierParted: Boolean = false,
    val bossFight: BossFightState? = null,
    val bossDefeated: Boolean = false,
    val animTime: Float = 0f,
    val frameTick: Long = 0L,
    val heroCapeTrail: List<Vec2> = emptyList(),
    val player2CapeTrail: List<Vec2> = emptyList(),
    val batTrail: List<Vec2> = emptyList(),
    val hitStopTimer: Float = 0f,
    val screenShakeTimer: Float = 0f,
    val screenShakeIntensity: Float = 0f,
    val isPaused: Boolean = false,
    val crtFilterEnabled: Boolean = false,
    val crtFilterUnlocked: Boolean = false,
    val audioVolume: Float = 1.0f,
    val arcadeSubMode: ArcadeSubMode = ArcadeSubMode.CLASSIC_LEVEL_2,
    val activeSeedCode: String = "",
    val activeChallengeId: String? = null,
    val activeChallengeTitle: String? = null,
    val activeChallengeParSeconds: Float? = null,
    val challengeMedalEarned: ChallengeMedal? = null,
    val sonarPulsesRemaining: Int? = null,
    val endlessTier: Int = 1,
    val coopEnabled: Boolean = false,
    val dragonsSlainInRun: Int = 0,
    val rhindleAwakened: Boolean = false,
    val saveData: SaveData = SaveData(),
) {
    val heldRelic: RelicEntity?
        get() = player.heldItemId?.let { id -> relics.firstOrNull { it.id == id } }

    val secondaryHeldRelic: RelicEntity?
        get() = player.secondaryHeldItemId?.let { id -> relics.firstOrNull { it.id == id } }

    val player2HeldRelic: RelicEntity?
        get() = player2?.heldItemId?.let { id -> relics.firstOrNull { it.id == id } }

    fun hasHeldRelicType(type: RelicType): Boolean =
        heldRelic?.type == type || secondaryHeldRelic?.type == type || player2HeldRelic?.type == type
}
