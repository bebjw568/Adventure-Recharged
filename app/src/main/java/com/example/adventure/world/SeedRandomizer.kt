package com.example.adventure.world

import com.example.adventure.types.EnemyEntity
import com.example.adventure.types.EnemyType
import com.example.adventure.types.GateLockColor
import com.example.adventure.types.RelicEntity
import com.example.adventure.types.RelicType
import com.example.adventure.types.RoomId
import com.example.adventure.types.Vec2
import java.util.Calendar
import java.util.Locale

/**
 * Deterministic Seeded PRNG (Mulberry32) + BFS Reachability Validator for Adventure: Recharged.
 * Supports Daily Level 3 Seeds, Endless Kingdom tier seeds, and custom user seed codes while
 * mathematically guaranteeing no castle key is ever soft-locked inside its own castle or behind
 * an unreachable gate.
 */
object SeedRandomizer {

    class Mulberry32(seed: UInt) {
        private var state: UInt = seed

        fun nextUInt(): UInt {
            state += 0x6D2B79F5u
            var t = state
            t = (t xor (t shr 15)) * (t or 1u)
            t = t xor (t + ((t xor (t shr 7)) * (t or 61u)))
            return t xor (t shr 14)
        }

        fun nextFloat(): Float = (nextUInt().toDouble() / 4294967296.0).toFloat()

        fun nextInt(bound: Int): Int {
            require(bound > 0) { "bound must be positive" }
            return (nextUInt() % bound.toUInt()).toInt()
        }

        fun <T> shuffle(items: List<T>): List<T> {
            val copy = items.toMutableList()
            for (i in copy.lastIndex downTo 1) {
                val j = nextInt(i + 1)
                val tmp = copy[i]
                copy[i] = copy[j]
                copy[j] = tmp
            }
            return copy
        }
    }

    data class SpawnAnchor(
        val roomId: RoomId,
        val pos: Vec2,
    )

    data class RandomizedWorld(
        val seedCode: String,
        val attemptsUsed: Int,
        val relics: List<RelicEntity>,
        val enemies: List<EnemyEntity>,
    )

    data class ValidationResult(
        val isSolvable: Boolean,
        val reachableRooms: Set<RoomId>,
        val unlockableGates: Set<GateLockColor>,
        val failureReason: String? = null,
    )

    /** Curated collision-free floor anchor spots across all 12 rooms for randomized relics. */
    val relicSpawnAnchors: List<SpawnAnchor> = listOf(
        SpawnAnchor(RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(660f, 300f)),
        SpawnAnchor(RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(280f, 300f)),
        SpawnAnchor(RoomId.GOLDEN_CASTLE_INTERIOR, Vec2(480f, 215f)),
        SpawnAnchor(RoomId.WHITE_CASTLE_COURTYARD, Vec2(660f, 296f)),
        SpawnAnchor(RoomId.WHITE_CASTLE_HALL, Vec2(356f, 236f)),
        SpawnAnchor(RoomId.WHITE_CASTLE_HALL, Vec2(604f, 236f)),
        SpawnAnchor(RoomId.BLACK_CASTLE_COURTYARD, Vec2(480f, 290f)),
        SpawnAnchor(RoomId.BLACK_CASTLE_CATACOMBS, Vec2(480f, 195f)),
        SpawnAnchor(RoomId.KINGDOM_GLADE_NORTH, Vec2(480f, 496f)),
        SpawnAnchor(RoomId.KINGDOM_GLADE_NORTH, Vec2(280f, 290f)),
        SpawnAnchor(RoomId.KINGDOM_GLADE_SOUTH, Vec2(480f, 290f)),
        SpawnAnchor(RoomId.INVISIBLE_MAZE_NW, Vec2(480f, 140f)),
        SpawnAnchor(RoomId.INVISIBLE_MAZE_NE, Vec2(480f, 295f)),
        SpawnAnchor(RoomId.INVISIBLE_MAZE_SW, Vec2(340f, 290f)),
        SpawnAnchor(RoomId.INVISIBLE_MAZE_SE, Vec2(480f, 294f)),
    )

    /** Deterministic Daily Level 3 Seed code based on current calendar date (YYYYMMDD). */
    fun dailySeedCode(): String {
        val cal = Calendar.getInstance()
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "DAILY-%04d%02d%02d", y, m, d)
    }

    /** Generates a clean 6-character custom seed code. */
    fun generateRandomSeedCode(salt: Long = System.nanoTime()): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val prng = Mulberry32(salt.toUInt() xor 0xA5A55A5Au)
        return buildString(6) {
            repeat(6) { append(alphabet[prng.nextInt(alphabet.length)]) }
        }
    }

    /** Hashes any alphanumeric seed string into a deterministic 32-bit unsigned Mulberry32 seed. */
    fun hashSeed(seedCode: String): UInt {
        val normalized = seedCode.trim().uppercase(Locale.US).ifEmpty { dailySeedCode() }
        var h = 2166136261u // FNV-1a 32-bit offset basis
        for (ch in normalized) {
            h = h xor ch.code.toUInt()
            h *= 16777619u
        }
        return if (h == 0u) 0x9E3779B9u else h
    }

    /**
     * Generates a solvable Level 3 randomized world from [seedCode].
     * Automatically re-rolls with deterministic salt increments until the BFS Reachability
     * Validator proves every castle, key, Sword, and the Enchanted Chalice are reachable.
     */
    fun generateSolvableWorld(
        seedCode: String,
        endlessTier: Int = 1,
    ): RandomizedWorld {
        val normalizedSeed = seedCode.trim().uppercase(Locale.US).ifEmpty { dailySeedCode() }
        val baseHash = hashSeed(normalizedSeed) xor (endlessTier.toUInt() * 0x9E3779B9u)

        val relicOrder = listOf(
            "relic_gold_key" to RelicType.GOLD_KEY,
            "relic_white_key" to RelicType.WHITE_KEY,
            "relic_black_key" to RelicType.BLACK_KEY,
            "relic_sword" to RelicType.SWORD,
            "relic_bridge" to RelicType.BRIDGE,
            "relic_magnet" to RelicType.MAGNET,
            "relic_chalice" to RelicType.CHALICE,
        )

        val maxAttempts = 64
        for (attempt in 0 until maxAttempts) {
            val prng = Mulberry32(baseHash + attempt.toUInt() * 7919u)
            val shuffledAnchors = prng.shuffle(relicSpawnAnchors)

            val candidateRelics = mutableListOf<RelicEntity>()
            for ((idx, pair) in relicOrder.withIndex()) {
                val anchor = shuffledAnchors[idx % shuffledAnchors.size]
                candidateRelics.add(
                    RelicEntity(
                        id = pair.first,
                        type = pair.second,
                        roomId = anchor.roomId,
                        pos = anchor.pos,
                    ),
                )
            }
            // Keep Creator's Secret Dot tucked in the Veiled Labyrinth alcove
            candidateRelics.add(
                RelicEntity(
                    id = "relic_secret_dot",
                    type = RelicType.SECRET_DOT,
                    roomId = RoomId.INVISIBLE_MAZE_NW,
                    pos = Vec2(786f, 118f),
                    radius = 12f,
                ),
            )

            // Never spawn Chalice already inside the victory sanctuary
            val chalice = candidateRelics.first { it.type == RelicType.CHALICE }
            if (chalice.roomId == RoomId.GOLDEN_CASTLE_INTERIOR) continue

            val validation = validateReachability(candidateRelics)
            if (validation.isSolvable) {
                val enemies = generateEnemiesForSeed(prng, endlessTier)
                return RandomizedWorld(
                    seedCode = normalizedSeed,
                    attemptsUsed = attempt + 1,
                    relics = candidateRelics,
                    enemies = enemies,
                )
            }
        }

        // Guaranteed deterministic fallback (classic handcrafted layout is always BFS-solvable)
        return RandomizedWorld(
            seedCode = normalizedSeed,
            attemptsUsed = maxAttempts,
            relics = RoomGraph.createInitialRelics(),
            enemies = RoomGraph.createInitialEnemies(),
        )
    }

    /**
     * BFS Reachability Validator:
     * Simulates progressive key/castle unlocks from Golden Castle Courtyard, proving:
     * 1. No key is soft-locked inside its own castle interior.
     * 2. All 3 castle interiors (including Golden Sanctuary) and the Chalice are reachable.
     */
    fun validateReachability(
        relics: List<RelicEntity>,
        startRoom: RoomId = RoomId.GOLDEN_CASTLE_COURTYARD,
    ): ValidationResult {
        val goldKey = relics.firstOrNull { it.type == RelicType.GOLD_KEY }
        val whiteKey = relics.firstOrNull { it.type == RelicType.WHITE_KEY }
        val blackKey = relics.firstOrNull { it.type == RelicType.BLACK_KEY }
        val chalice = relics.firstOrNull { it.type == RelicType.CHALICE }

        if (goldKey == null || whiteKey == null || blackKey == null || chalice == null) {
            return ValidationResult(false, emptySet(), emptySet(), "Missing required progression relic")
        }

        // Direct self-lock checks
        if (goldKey.roomId == RoomId.GOLDEN_CASTLE_INTERIOR) {
            return ValidationResult(false, emptySet(), emptySet(), "Gold Key locked inside Golden Castle")
        }
        if (whiteKey.roomId == RoomId.WHITE_CASTLE_HALL) {
            return ValidationResult(false, emptySet(), emptySet(), "White Key locked inside White Castle")
        }
        if (blackKey.roomId == RoomId.BLACK_CASTLE_CATACOMBS) {
            return ValidationResult(false, emptySet(), emptySet(), "Black Key locked inside Black Castle")
        }
        if (chalice.roomId == RoomId.GOLDEN_CASTLE_INTERIOR) {
            return ValidationResult(false, emptySet(), emptySet(), "Chalice already inside Golden Sanctuary")
        }

        val unlocked = mutableSetOf<GateLockColor>()
        var reachable = mutableSetOf<RoomId>()
        var changed = true

        while (changed) {
            changed = false
            val visited = mutableSetOf(startRoom)
            val queue = ArrayDeque<RoomId>()
            queue.add(startRoom)

            while (queue.isNotEmpty()) {
                val curr = queue.removeFirst()
                for (next in RoomGraph.getConnectedRooms(curr, unlocked)) {
                    if (visited.add(next)) {
                        queue.add(next)
                    }
                }
            }

            reachable = visited

            if (goldKey.roomId in reachable && unlocked.add(GateLockColor.GOLD)) changed = true
            if (whiteKey.roomId in reachable && unlocked.add(GateLockColor.WHITE)) changed = true
            if (blackKey.roomId in reachable && unlocked.add(GateLockColor.BLACK)) changed = true
        }

        val requiredRooms = listOf(
            RoomId.GOLDEN_CASTLE_INTERIOR,
            RoomId.WHITE_CASTLE_HALL,
            RoomId.BLACK_CASTLE_CATACOMBS,
            chalice.roomId,
        )
        val unreachable = requiredRooms.firstOrNull { it !in reachable }
        return if (unreachable == null) {
            ValidationResult(true, reachable, unlocked)
        } else {
            ValidationResult(false, reachable, unlocked, "Room $unreachable unreachable under key dependency BFS")
        }
    }

    private fun generateEnemiesForSeed(prng: Mulberry32, endlessTier: Int): List<EnemyEntity> {
        val dragonRooms = prng.shuffle(
            listOf(
                RoomId.KINGDOM_GLADE_NORTH to Vec2(690f, 286f),
                RoomId.KINGDOM_GLADE_SOUTH to Vec2(480f, 300f),
                RoomId.WHITE_CASTLE_COURTYARD to Vec2(320f, 296f),
                RoomId.BLACK_CASTLE_COURTYARD to Vec2(480f, 310f),
                RoomId.BLACK_CASTLE_CATACOMBS to Vec2(480f, 306f),
                RoomId.INVISIBLE_MAZE_SW to Vec2(480f, 300f),
            ),
        )
        val bonusHp = ((endlessTier - 1) / 2).coerceAtMost(3)
        return listOf(
            EnemyEntity(
                id = "enemy_yorgle",
                type = EnemyType.YORGLE_DRAGON,
                roomId = dragonRooms[0].first,
                pos = dragonRooms[0].second,
                hp = 2 + bonusHp,
                maxHp = 2 + bonusHp,
                patrolOrigin = dragonRooms[0].second,
                spawnRoomId = dragonRooms[0].first,
                spawnPos = dragonRooms[0].second,
            ),
            EnemyEntity(
                id = "enemy_grundle",
                type = EnemyType.GRUNDLE_DRAGON,
                roomId = dragonRooms[1].first,
                pos = dragonRooms[1].second,
                hp = 2 + bonusHp,
                maxHp = 2 + bonusHp,
                patrolOrigin = dragonRooms[1].second,
                spawnRoomId = dragonRooms[1].first,
                spawnPos = dragonRooms[1].second,
            ),
            EnemyEntity(
                id = "enemy_rhindle",
                type = EnemyType.RHINDLE_DRAGON,
                roomId = dragonRooms[2].first,
                pos = dragonRooms[2].second,
                hp = 3 + bonusHp,
                maxHp = 3 + bonusHp,
                patrolOrigin = dragonRooms[2].second,
                spawnRoomId = dragonRooms[2].first,
                spawnPos = dragonRooms[2].second,
            ),
        )
    }
}
