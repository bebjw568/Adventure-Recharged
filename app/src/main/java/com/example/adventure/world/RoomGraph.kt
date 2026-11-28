package com.example.adventure.world

import com.example.adventure.types.BiomeType
import com.example.adventure.types.EnemyEntity
import com.example.adventure.types.EnemyType
import com.example.adventure.types.GateLockColor
import com.example.adventure.types.Rect
import com.example.adventure.types.RelicEntity
import com.example.adventure.types.RelicType
import com.example.adventure.types.RoomDefinition
import com.example.adventure.types.RoomId
import com.example.adventure.types.RoomNeighbors
import com.example.adventure.types.TransitionDirection
import com.example.adventure.types.Vec2
import kotlin.math.abs
import kotlin.math.hypot

object RoomGraph {
    const val WORLD_WIDTH = 960f
    const val WORLD_HEIGHT = 600f
    const val WALL_THICKNESS = 36f

    private const val HORIZONTAL_DOOR_LEFT = 390f
    private const val HORIZONTAL_DOOR_RIGHT = 570f
    private const val VERTICAL_DOOR_TOP = 220f
    private const val VERTICAL_DOOR_BOTTOM = 380f

    private val STANDARD_GATE_RECT = Rect(400f, 44f, 160f, 64f)

    data class EdgeTransitionResult(
        val destinationRoomId: RoomId,
        val wrappedPosition: Vec2,
        val direction: TransitionDirection,
    )

    data class CollisionResult(
        val resolvedPosition: Vec2,
        val touchedLockedGate: GateLockColor? = null,
        val enteredUnlockedGateTarget: RoomId? = null,
    )

    private fun buildPerimeterWalls(
        openNorth: Boolean,
        openSouth: Boolean,
        openEast: Boolean,
        openWest: Boolean,
        hasNorthCastleGate: Boolean = false,
    ): List<Rect> {
        val walls = mutableListOf<Rect>()

        // North wall or Castle Gate battlements
        if (hasNorthCastleGate) {
            walls.add(Rect(0f, 0f, 290f, WALL_THICKNESS))
            walls.add(Rect(670f, 0f, WORLD_WIDTH - 670f, WALL_THICKNESS))
            // Left and right flanking castle towers
            walls.add(Rect(290f, 0f, 110f, 108f))
            walls.add(Rect(560f, 0f, 110f, 108f))
            // Gate arch lintel
            walls.add(Rect(400f, 0f, 160f, 44f))
        } else if (openNorth) {
            walls.add(Rect(0f, 0f, HORIZONTAL_DOOR_LEFT, WALL_THICKNESS))
            walls.add(Rect(HORIZONTAL_DOOR_RIGHT, 0f, WORLD_WIDTH - HORIZONTAL_DOOR_RIGHT, WALL_THICKNESS))
        } else {
            walls.add(Rect(0f, 0f, WORLD_WIDTH, WALL_THICKNESS))
        }

        // South wall
        if (openSouth) {
            walls.add(Rect(0f, WORLD_HEIGHT - WALL_THICKNESS, HORIZONTAL_DOOR_LEFT, WALL_THICKNESS))
            walls.add(
                Rect(
                    HORIZONTAL_DOOR_RIGHT,
                    WORLD_HEIGHT - WALL_THICKNESS,
                    WORLD_WIDTH - HORIZONTAL_DOOR_RIGHT,
                    WALL_THICKNESS,
                ),
            )
        } else {
            walls.add(Rect(0f, WORLD_HEIGHT - WALL_THICKNESS, WORLD_WIDTH, WALL_THICKNESS))
        }

        // West wall
        if (openWest) {
            walls.add(Rect(0f, 0f, WALL_THICKNESS, VERTICAL_DOOR_TOP))
            walls.add(Rect(0f, VERTICAL_DOOR_BOTTOM, WALL_THICKNESS, WORLD_HEIGHT - VERTICAL_DOOR_BOTTOM))
        } else {
            walls.add(Rect(0f, 0f, WALL_THICKNESS, WORLD_HEIGHT))
        }

        // East wall
        if (openEast) {
            walls.add(Rect(WORLD_WIDTH - WALL_THICKNESS, 0f, WALL_THICKNESS, VERTICAL_DOOR_TOP))
            walls.add(
                Rect(
                    WORLD_WIDTH - WALL_THICKNESS,
                    VERTICAL_DOOR_BOTTOM,
                    WALL_THICKNESS,
                    WORLD_HEIGHT - VERTICAL_DOOR_BOTTOM,
                ),
            )
        } else {
            walls.add(Rect(WORLD_WIDTH - WALL_THICKNESS, 0f, WALL_THICKNESS, WORLD_HEIGHT))
        }

        return walls
    }

    val rooms: Map<RoomId, RoomDefinition> = listOf(
        // 1. Golden Castle Courtyard (Starting Screen)
        RoomDefinition(
            id = RoomId.GOLDEN_CASTLE_COURTYARD,
            name = "Golden Castle Courtyard",
            biome = BiomeType.GOLDEN_CASTLE,
            walls = buildPerimeterWalls(
                openNorth = false,
                openSouth = true,
                openEast = true,
                openWest = true,
                hasNorthCastleGate = true,
            ) + listOf(
                // Decorative courtyard sandstone pillars
                Rect(164f, 150f, 44f, 44f),
                Rect(752f, 150f, 44f, 44f),
                Rect(164f, 412f, 44f, 44f),
                Rect(752f, 412f, 44f, 44f),
            ),
            gateRect = STANDARD_GATE_RECT,
            gateLockColor = GateLockColor.GOLD,
            gateTargetRoom = RoomId.GOLDEN_CASTLE_INTERIOR,
            neighbors = RoomNeighbors(
                south = RoomId.KINGDOM_GLADE_NORTH,
                west = RoomId.WHITE_CASTLE_COURTYARD,
                east = RoomId.INVISIBLE_MAZE_NW,
            ),
            spawnPoint = Vec2(480f, 345f),
        ),

        // 2. Golden Castle Interior (Chalice Return Sanctuary)
        RoomDefinition(
            id = RoomId.GOLDEN_CASTLE_INTERIOR,
            name = "Golden Sanctuary",
            biome = BiomeType.GOLDEN_CASTLE,
            walls = buildPerimeterWalls(
                openNorth = false,
                openSouth = true,
                openEast = false,
                openWest = false,
            ) + listOf(
                // Sanctuary nave alcoves
                Rect(110f, 120f, 70f, 220f),
                Rect(780f, 120f, 70f, 220f),
                Rect(290f, 390f, 74f, 48f),
                Rect(596f, 390f, 74f, 48f),
            ),
            gateExitTargetRoom = RoomId.GOLDEN_CASTLE_COURTYARD,
            neighbors = RoomNeighbors(
                south = RoomId.GOLDEN_CASTLE_COURTYARD,
            ),
            spawnPoint = Vec2(480f, 496f),
            isSanctuaryGoal = true,
        ),

        // 3. White Castle Courtyard
        RoomDefinition(
            id = RoomId.WHITE_CASTLE_COURTYARD,
            name = "White Castle Courtyard",
            biome = BiomeType.WHITE_CASTLE,
            walls = buildPerimeterWalls(
                openNorth = false,
                openSouth = true,
                openEast = true,
                openWest = false,
                hasNorthCastleGate = true,
            ) + listOf(
                // Marble terrace walls
                Rect(120f, 180f, 130f, 36f),
                Rect(120f, 392f, 130f, 36f),
                Rect(710f, 180f, 110f, 36f),
                Rect(710f, 392f, 110f, 36f),
            ),
            gateRect = STANDARD_GATE_RECT,
            gateLockColor = GateLockColor.WHITE,
            gateTargetRoom = RoomId.WHITE_CASTLE_HALL,
            neighbors = RoomNeighbors(
                east = RoomId.GOLDEN_CASTLE_COURTYARD,
                south = RoomId.KINGDOM_GLADE_SOUTH,
            ),
            spawnPoint = Vec2(480f, 340f),
        ),

        // 4. White Castle Hall
        RoomDefinition(
            id = RoomId.WHITE_CASTLE_HALL,
            name = "White Castle Hall",
            biome = BiomeType.WHITE_CASTLE,
            walls = buildPerimeterWalls(
                openNorth = false,
                openSouth = true,
                openEast = false,
                openWest = false,
            ) + listOf(
                // Crystalline colonnade
                Rect(210f, 150f, 48f, 140f),
                Rect(702f, 150f, 48f, 140f),
                Rect(210f, 370f, 120f, 40f),
                Rect(630f, 370f, 120f, 40f),
            ),
            gateExitTargetRoom = RoomId.WHITE_CASTLE_COURTYARD,
            neighbors = RoomNeighbors(
                south = RoomId.WHITE_CASTLE_COURTYARD,
            ),
            spawnPoint = Vec2(480f, 496f),
        ),

        // 5. Black Castle Courtyard
        RoomDefinition(
            id = RoomId.BLACK_CASTLE_COURTYARD,
            name = "Black Castle Courtyard",
            biome = BiomeType.BLACK_CASTLE,
            walls = buildPerimeterWalls(
                openNorth = false,
                openSouth = false,
                openEast = true,
                openWest = false,
                hasNorthCastleGate = true,
            ) + listOf(
                // Volcanic basalt obelisks
                Rect(150f, 200f, 64f, 190f),
                Rect(310f, 430f, 340f, 36f),
                Rect(710f, 160f, 48f, 92f),
                Rect(710f, 370f, 48f, 92f),
            ),
            gateRect = STANDARD_GATE_RECT,
            gateLockColor = GateLockColor.BLACK,
            gateTargetRoom = RoomId.BLACK_CASTLE_CATACOMBS,
            neighbors = RoomNeighbors(
                east = RoomId.KINGDOM_GLADE_SOUTH,
            ),
            spawnPoint = Vec2(480f, 340f),
        ),

        // 6. Black Castle Catacombs (Chalice Vault)
        RoomDefinition(
            id = RoomId.BLACK_CASTLE_CATACOMBS,
            name = "Black Castle Catacombs",
            biome = BiomeType.BLACK_CASTLE,
            walls = buildPerimeterWalls(
                openNorth = false,
                openSouth = true,
                openEast = false,
                openWest = false,
            ) + listOf(
                // Crypt ribs creating a central boss arena
                Rect(130f, 120f, 160f, 36f),
                Rect(670f, 120f, 160f, 36f),
                Rect(130f, 280f, 130f, 36f),
                Rect(700f, 280f, 130f, 36f),
                Rect(220f, 430f, 140f, 36f),
                Rect(600f, 430f, 140f, 36f),
            ),
            gateExitTargetRoom = RoomId.BLACK_CASTLE_COURTYARD,
            neighbors = RoomNeighbors(
                south = RoomId.BLACK_CASTLE_COURTYARD,
            ),
            spawnPoint = Vec2(480f, 496f),
        ),

        // 7. Kingdom Glade North (Connecting Glade 1)
        RoomDefinition(
            id = RoomId.KINGDOM_GLADE_NORTH,
            name = "Emerald Glade",
            biome = BiomeType.GLADES,
            walls = buildPerimeterWalls(
                openNorth = true,
                openSouth = false,
                openEast = true,
                openWest = true,
            ) + listOf(
                // Ancient mossy stone hedges
                Rect(210f, 148f, 140f, 36f),
                Rect(610f, 148f, 140f, 36f),
                Rect(310f, 390f, 340f, 38f),
            ),
            neighbors = RoomNeighbors(
                north = RoomId.GOLDEN_CASTLE_COURTYARD,
                west = RoomId.KINGDOM_GLADE_SOUTH,
                east = RoomId.INVISIBLE_MAZE_SW,
            ),
            spawnPoint = Vec2(480f, 280f),
        ),

        // 8. Kingdom Glade South (Connecting Glade 2)
        RoomDefinition(
            id = RoomId.KINGDOM_GLADE_SOUTH,
            name = "Whispering Crossroads",
            biome = BiomeType.GLADES,
            walls = buildPerimeterWalls(
                openNorth = true,
                openSouth = false,
                openEast = true,
                openWest = true,
            ) + listOf(
                // Crossroads monoliths
                Rect(240f, 160f, 80f, 80f),
                Rect(640f, 160f, 80f, 80f),
                Rect(400f, 410f, 160f, 44f),
            ),
            neighbors = RoomNeighbors(
                north = RoomId.WHITE_CASTLE_COURTYARD,
                east = RoomId.KINGDOM_GLADE_NORTH,
                west = RoomId.BLACK_CASTLE_COURTYARD,
            ),
            spawnPoint = Vec2(480f, 300f),
        ),

        // 9. Invisible Maze NW (Room 1 of 4 — Non-Euclidean North wrap to SE)
        RoomDefinition(
            id = RoomId.INVISIBLE_MAZE_NW,
            name = "Veiled Labyrinth I",
            biome = BiomeType.INVISIBLE_MAZE,
            walls = buildPerimeterWalls(
                openNorth = true,
                openSouth = true,
                openEast = true,
                openWest = true,
            ) + listOf(
                // Hidden maze baffles with generous >=84px corridors
                Rect(160f, 130f, 180f, 32f),
                Rect(160f, 380f, 32f, 110f),
                Rect(340f, 230f, 280f, 32f),
                Rect(620f, 110f, 32f, 152f),
                Rect(620f, 380f, 180f, 32f),
            ),
            neighbors = RoomNeighbors(
                west = RoomId.GOLDEN_CASTLE_COURTYARD,
                east = RoomId.INVISIBLE_MAZE_NE,
                south = RoomId.INVISIBLE_MAZE_SW,
                north = RoomId.INVISIBLE_MAZE_SE, // Non-Euclidean torus loop
            ),
            isInvisibleMaze = true,
        ),

        // 10. Invisible Maze NE (Room 2 of 4 — Non-Euclidean East/North folds)
        RoomDefinition(
            id = RoomId.INVISIBLE_MAZE_NE,
            name = "Veiled Labyrinth II",
            biome = BiomeType.INVISIBLE_MAZE,
            walls = buildPerimeterWalls(
                openNorth = true,
                openSouth = true,
                openEast = true,
                openWest = true,
            ) + listOf(
                Rect(190f, 150f, 32f, 260f),
                Rect(350f, 150f, 260f, 32f),
                Rect(350f, 418f, 260f, 32f),
                Rect(738f, 150f, 32f, 260f),
            ),
            neighbors = RoomNeighbors(
                west = RoomId.INVISIBLE_MAZE_NW,
                south = RoomId.INVISIBLE_MAZE_SE,
                north = RoomId.INVISIBLE_MAZE_SW, // Non-Euclidean fold
                east = RoomId.INVISIBLE_MAZE_NW,  // Non-Euclidean loop
            ),
            isInvisibleMaze = true,
        ),

        // 11. Invisible Maze SW (Room 3 of 4 — Connects back to Glade North)
        RoomDefinition(
            id = RoomId.INVISIBLE_MAZE_SW,
            name = "Veiled Labyrinth III",
            biome = BiomeType.INVISIBLE_MAZE,
            walls = buildPerimeterWalls(
                openNorth = true,
                openSouth = true,
                openEast = true,
                openWest = true,
            ) + listOf(
                Rect(210f, 130f, 32f, 160f),
                Rect(210f, 380f, 220f, 32f),
                Rect(540f, 180f, 210f, 32f),
                Rect(718f, 180f, 32f, 220f),
                Rect(440f, 280f, 140f, 32f),
            ),
            neighbors = RoomNeighbors(
                west = RoomId.KINGDOM_GLADE_NORTH,
                north = RoomId.INVISIBLE_MAZE_NW,
                east = RoomId.INVISIBLE_MAZE_SE,
                south = RoomId.INVISIBLE_MAZE_NE, // Non-Euclidean torus loop
            ),
            isInvisibleMaze = true,
        ),

        // 12. Invisible Maze SE (Room 4 of 4 — Holds the Ivory White Key)
        RoomDefinition(
            id = RoomId.INVISIBLE_MAZE_SE,
            name = "Veiled Labyrinth IV",
            biome = BiomeType.INVISIBLE_MAZE,
            walls = buildPerimeterWalls(
                openNorth = true,
                openSouth = true,
                openEast = true,
                openWest = true,
            ) + listOf(
                // Spiral sanctuary protecting the White Key
                Rect(240f, 150f, 480f, 32f),
                Rect(240f, 418f, 170f, 32f),
                Rect(550f, 418f, 170f, 32f),
                Rect(240f, 150f, 32f, 120f),
                Rect(688f, 150f, 32f, 268f),
            ),
            neighbors = RoomNeighbors(
                west = RoomId.INVISIBLE_MAZE_SW,
                north = RoomId.INVISIBLE_MAZE_NE,
                south = RoomId.INVISIBLE_MAZE_NW, // Non-Euclidean torus loop
                east = RoomId.INVISIBLE_MAZE_SW,  // Non-Euclidean loop
            ),
            isInvisibleMaze = true,
        ),
    ).associateBy { it.id }

    /** O(1) room lookup by RoomId. */
    fun getRoom(roomId: RoomId): RoomDefinition =
        rooms[roomId] ?: error("Missing room definition for $roomId")

    fun createInitialRelics(): List<RelicEntity> = listOf(
        RelicEntity(
            id = "relic_gold_key",
            type = RelicType.GOLD_KEY,
            roomId = RoomId.GOLDEN_CASTLE_COURTYARD,
            pos = Vec2(656f, 292f),
        ),
        RelicEntity(
            id = "relic_sword",
            type = RelicType.SWORD,
            roomId = RoomId.GOLDEN_CASTLE_INTERIOR,
            pos = Vec2(480f, 210f),
        ),
        RelicEntity(
            id = "relic_bridge",
            type = RelicType.BRIDGE,
            roomId = RoomId.KINGDOM_GLADE_NORTH,
            pos = Vec2(480f, 496f),
        ),
        RelicEntity(
            id = "relic_white_key",
            type = RelicType.WHITE_KEY,
            roomId = RoomId.INVISIBLE_MAZE_SE,
            pos = Vec2(480f, 294f),
        ),
        RelicEntity(
            id = "relic_black_key",
            type = RelicType.BLACK_KEY,
            roomId = RoomId.WHITE_CASTLE_HALL,
            pos = Vec2(356f, 236f),
        ),
        RelicEntity(
            id = "relic_magnet",
            type = RelicType.MAGNET,
            roomId = RoomId.WHITE_CASTLE_HALL,
            pos = Vec2(604f, 236f),
        ),
        RelicEntity(
            id = "relic_chalice",
            type = RelicType.CHALICE,
            roomId = RoomId.BLACK_CASTLE_CATACOMBS,
            pos = Vec2(480f, 190f),
        ),
        RelicEntity(
            id = "relic_secret_dot",
            type = RelicType.SECRET_DOT,
            roomId = RoomId.INVISIBLE_MAZE_NW,
            pos = Vec2(786f, 118f),
            radius = 12f,
        ),
    )

    fun createInitialEnemies(): List<EnemyEntity> = listOf(
        EnemyEntity(
            id = "enemy_yorgle",
            type = EnemyType.YORGLE_DRAGON,
            roomId = RoomId.KINGDOM_GLADE_NORTH,
            pos = Vec2(690f, 286f),
            hp = 2,
            maxHp = 2,
            patrolOrigin = Vec2(690f, 286f),
            spawnRoomId = RoomId.KINGDOM_GLADE_NORTH,
            spawnPos = Vec2(690f, 286f),
        ),
        EnemyEntity(
            id = "enemy_grundle",
            type = EnemyType.GRUNDLE_DRAGON,
            roomId = RoomId.WHITE_CASTLE_COURTYARD,
            pos = Vec2(320f, 296f),
            hp = 2,
            maxHp = 2,
            patrolOrigin = Vec2(320f, 296f),
            spawnRoomId = RoomId.WHITE_CASTLE_COURTYARD,
            spawnPos = Vec2(320f, 296f),
        ),
        EnemyEntity(
            id = "enemy_rhindle",
            type = EnemyType.RHINDLE_DRAGON,
            roomId = RoomId.BLACK_CASTLE_CATACOMBS,
            pos = Vec2(480f, 306f),
            hp = 3,
            maxHp = 3,
            patrolOrigin = Vec2(480f, 306f),
            spawnRoomId = RoomId.BLACK_CASTLE_CATACOMBS,
            spawnPos = Vec2(480f, 306f),
        ),
    )

    fun createInitialPowerUps(): List<com.example.adventure.types.PowerUpEntity> = listOf(
        com.example.adventure.types.PowerUpEntity(
            id = "powerup_alcove_dual_hold",
            type = com.example.adventure.types.PowerUpType.DUAL_HOLD,
            roomId = RoomId.KINGDOM_GLADE_SOUTH,
            pos = Vec2(480f, 175f),
        ),
        com.example.adventure.types.PowerUpEntity(
            id = "powerup_alcove_sonar",
            type = com.example.adventure.types.PowerUpType.SONAR_PULSE,
            roomId = RoomId.INVISIBLE_MAZE_NE,
            pos = Vec2(480f, 295f),
        ),
        com.example.adventure.types.PowerUpEntity(
            id = "powerup_alcove_decoy",
            type = com.example.adventure.types.PowerUpType.DECOY_CUBE,
            roomId = RoomId.BLACK_CASTLE_COURTYARD,
            pos = Vec2(280f, 310f),
        ),
    )

    /** Returns all directly connected neighbor rooms (optionally including castle gates). */
    fun getConnectedRooms(
        roomId: RoomId,
        unlockedGates: Set<GateLockColor>? = null,
    ): List<RoomId> {
        val room = getRoom(roomId)
        val result = mutableListOf<RoomId>()
        room.neighbors.north?.let { result.add(it) }
        room.neighbors.south?.let { result.add(it) }
        room.neighbors.east?.let { result.add(it) }
        room.neighbors.west?.let { result.add(it) }
        room.gateTargetRoom?.let { target ->
            val lock = room.gateLockColor
            if (unlockedGates == null || lock == null || lock in unlockedGates) {
                if (target !in result) result.add(target)
            }
        }
        room.gateExitTargetRoom?.let { exitTarget ->
            if (exitTarget !in result) result.add(exitTarget)
        }
        return result
    }

    /** Precomputed O(1) shortest room-hop distance across all 12 rooms. */
    private val roomDistanceMatrix: Map<Pair<RoomId, RoomId>, Int> by lazy {
        val distMap = mutableMapOf<Pair<RoomId, RoomId>, Int>()
        for (start in RoomId.entries) {
            val visited = mutableMapOf(start to 0)
            val queue = ArrayDeque<RoomId>()
            queue.add(start)
            while (queue.isNotEmpty()) {
                val curr = queue.removeFirst()
                val d = visited[curr] ?: 0
                distMap[start to curr] = d
                for (next in getConnectedRooms(curr, unlockedGates = null)) {
                    if (next !in visited) {
                        visited[next] = d + 1
                        queue.add(next)
                    }
                }
            }
        }
        distMap
    }

    fun roomDistance(from: RoomId, to: RoomId): Int =
        roomDistanceMatrix[from to to] ?: 99

    /** BFS next-hop room from [from] toward [target], respecting locked castle gates when provided. */
    fun nextRoomToward(
        from: RoomId,
        target: RoomId,
        unlockedGates: Set<GateLockColor>? = null,
    ): RoomId? {
        if (from == target) return null
        val visited = mutableSetOf(from)
        val firstStep = mutableMapOf<RoomId, RoomId>()
        val queue = ArrayDeque<RoomId>()
        for (neighbor in getConnectedRooms(from, unlockedGates)) {
            if (neighbor == target) return neighbor
            if (visited.add(neighbor)) {
                firstStep[neighbor] = neighbor
                queue.add(neighbor)
            }
        }
        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            val hop = firstStep[curr] ?: continue
            for (neighbor in getConnectedRooms(curr, unlockedGates)) {
                if (neighbor == target) return hop
                if (visited.add(neighbor)) {
                    firstStep[neighbor] = hop
                    queue.add(neighbor)
                }
            }
        }
        return null
    }

    /** Returns the doorway/gate target position inside [from] leading directly to [neighbor]. */
    fun doorwayPositionTo(from: RoomId, neighbor: RoomId): Vec2 {
        val room = getRoom(from)
        return when {
            room.gateTargetRoom == neighbor -> Vec2(480f, 76f)
            room.gateExitTargetRoom == neighbor -> Vec2(480f, WORLD_HEIGHT - 14f)
            room.neighbors.north == neighbor -> Vec2(480f, 14f)
            room.neighbors.south == neighbor -> Vec2(480f, WORLD_HEIGHT - 14f)
            room.neighbors.east == neighbor -> Vec2(WORLD_WIDTH - 14f, 300f)
            room.neighbors.west == neighbor -> Vec2(14f, 300f)
            else -> Vec2(480f, 300f)
        }
    }

    /** Computes the entry position inside [dest] when arriving from [from]. */
    fun arrivalPosition(from: RoomId, dest: RoomId): Vec2 {
        val fromRoom = getRoom(from)
        val destRoom = getRoom(dest)
        return when {
            fromRoom.gateTargetRoom == dest -> destRoom.spawnPoint
            fromRoom.gateExitTargetRoom == dest -> Vec2(480f, 156f)
            fromRoom.neighbors.north == dest -> Vec2(480f, WORLD_HEIGHT - WALL_THICKNESS - 30f)
            fromRoom.neighbors.south == dest -> Vec2(480f, WALL_THICKNESS + 30f)
            fromRoom.neighbors.east == dest -> Vec2(WALL_THICKNESS + 30f, 300f)
            fromRoom.neighbors.west == dest -> Vec2(WORLD_WIDTH - WALL_THICKNESS - 30f, 300f)
            else -> destRoom.spawnPoint
        }
    }

    /**
     * O(1) screen-edge transition check wrapping the player cleanly to the opposite edge
     * of the destination room (or cleanly outside the castle gate when leaving an interior).
     */
    fun checkEdgeTransition(
        room: RoomDefinition,
        pos: Vec2,
        radius: Float,
    ): EdgeTransitionResult? {
        val edgeBuffer = radius + 6f

        // Leaving a castle interior through its southern exit places the player outside its gate.
        if (room.gateExitTargetRoom != null && pos.y > WORLD_HEIGHT - edgeBuffer * 0.4f) {
            return EdgeTransitionResult(
                destinationRoomId = room.gateExitTargetRoom,
                wrappedPosition = Vec2(480f, 152f),
                direction = TransitionDirection.GATE_EXIT,
            )
        }

        // North edge wrap -> South doorway of north neighbor
        if (pos.y < edgeBuffer * 0.4f && room.neighbors.north != null) {
            return EdgeTransitionResult(
                destinationRoomId = room.neighbors.north,
                wrappedPosition = Vec2(
                    x = pos.x.coerceIn(HORIZONTAL_DOOR_LEFT + radius + 8f, HORIZONTAL_DOOR_RIGHT - radius - 8f),
                    y = WORLD_HEIGHT - WALL_THICKNESS - radius - 8f,
                ),
                direction = TransitionDirection.NORTH,
            )
        }

        // South edge wrap -> North doorway of south neighbor
        if (pos.y > WORLD_HEIGHT - edgeBuffer * 0.4f && room.neighbors.south != null) {
            return EdgeTransitionResult(
                destinationRoomId = room.neighbors.south,
                wrappedPosition = Vec2(
                    x = pos.x.coerceIn(HORIZONTAL_DOOR_LEFT + radius + 8f, HORIZONTAL_DOOR_RIGHT - radius - 8f),
                    y = WALL_THICKNESS + radius + 8f,
                ),
                direction = TransitionDirection.SOUTH,
            )
        }

        // East edge wrap -> West doorway of east neighbor
        if (pos.x > WORLD_WIDTH - edgeBuffer * 0.4f && room.neighbors.east != null) {
            return EdgeTransitionResult(
                destinationRoomId = room.neighbors.east,
                wrappedPosition = Vec2(
                    x = WALL_THICKNESS + radius + 8f,
                    y = pos.y.coerceIn(VERTICAL_DOOR_TOP + radius + 8f, VERTICAL_DOOR_BOTTOM - radius - 8f),
                ),
                direction = TransitionDirection.EAST,
            )
        }

        // West edge wrap -> East doorway of west neighbor
        if (pos.x < edgeBuffer * 0.4f && room.neighbors.west != null) {
            return EdgeTransitionResult(
                destinationRoomId = room.neighbors.west,
                wrappedPosition = Vec2(
                    x = WORLD_WIDTH - WALL_THICKNESS - radius - 8f,
                    y = pos.y.coerceIn(VERTICAL_DOOR_TOP + radius + 8f, VERTICAL_DOOR_BOTTOM - radius - 8f),
                ),
                direction = TransitionDirection.WEST,
            )
        }

        return null
    }

    /**
     * Resolves AABB circle-vs-rect collisions against walls and castle gates.
     * Supports smooth wall-sliding and the Arcane Bridge vertical collision-override corridor
     * (lets player walk through solid interior/maze walls, never locked castle gates).
     */
    fun resolveRoomCollisions(
        room: RoomDefinition,
        candidatePos: Vec2,
        radius: Float,
        unlockedGates: Set<GateLockColor>,
        bridgeActive: Boolean,
        bridgeCorridorRect: Rect? = null,
    ): CollisionResult {
        var resolved = candidatePos
        var touchedLockedGate: GateLockColor? = null
        var enteredUnlockedGateTarget: RoomId? = null

        val inBridgeCorridor = bridgeCorridorRect != null &&
            bridgeCorridorRect.contains(candidatePos)

        val activeObstacles = if (bridgeActive || inBridgeCorridor) {
            // Arcane Bridge creates a vertical passage through solid interior/maze walls
            // while keeping outer room boundaries and castle towers solid.
            room.walls.filter { wall ->
                val isPerimeter = wall.left <= 1f || wall.top <= 1f ||
                    wall.right >= WORLD_WIDTH - 1f || wall.bottom >= WORLD_HEIGHT - 1f
                if (isPerimeter) {
                    true
                } else if (bridgeActive) {
                    false
                } else {
                    // Only bypass walls intersecting the bridge corridor when inside the corridor
                    bridgeCorridorRect == null || !wall.intersects(bridgeCorridorRect)
                }
            }
        } else {
            room.walls
        }

        resolved = resolveCircleAgainstRects(resolved, radius, activeObstacles)

        // Check gate collision or gate entry (locked gates are NEVER bypassed by Bridge!)
        val gateRect = room.gateRect
        val gateColor = room.gateLockColor
        val gateTarget = room.gateTargetRoom
        if (gateRect != null && gateColor != null) {
            val isUnlocked = gateColor in unlockedGates
            if (isUnlocked) {
                val entryZone = Rect(gateRect.x + 12f, gateRect.y, gateRect.width - 24f, gateRect.height - 6f)
                if (entryZone.contains(resolved) && gateTarget != null) {
                    enteredUnlockedGateTarget = gateTarget
                }
            } else {
                // Proximity check for automatic key unlock
                val unlockSensor = gateRect.expanded(radius + 20f)
                if (unlockSensor.contains(resolved)) {
                    touchedLockedGate = gateColor
                }
                resolved = resolveCircleAgainstRect(resolved, radius, gateRect)
            }
        }

        // Clamp within world bounds when there is no open neighbor on that side
        val minX = if (room.neighbors.west != null) -radius else WALL_THICKNESS + radius
        val maxX = if (room.neighbors.east != null) WORLD_WIDTH + radius else WORLD_WIDTH - WALL_THICKNESS - radius
        val minY = if (room.neighbors.north != null) -radius else WALL_THICKNESS + radius
        val maxY = if (room.neighbors.south != null || room.gateExitTargetRoom != null) {
            WORLD_HEIGHT + radius
        } else {
            WORLD_HEIGHT - WALL_THICKNESS - radius
        }

        resolved = Vec2(
            x = resolved.x.coerceIn(minX, maxX),
            y = resolved.y.coerceIn(minY, maxY),
        )

        return CollisionResult(
            resolvedPosition = resolved,
            touchedLockedGate = touchedLockedGate,
            enteredUnlockedGateTarget = enteredUnlockedGateTarget,
        )
    }

    fun resolveCircleAgainstRects(pos: Vec2, radius: Float, rects: List<Rect>): Vec2 {
        var current = pos
        // Two passes ensure corner intersections resolve cleanly without jitter.
        repeat(2) {
            for (rect in rects) {
                current = resolveCircleAgainstRect(current, radius, rect)
            }
        }
        return current
    }

    fun resolveCircleAgainstRect(pos: Vec2, radius: Float, rect: Rect): Vec2 {
        val closestX = pos.x.coerceIn(rect.left, rect.right)
        val closestY = pos.y.coerceIn(rect.top, rect.bottom)
        val dx = pos.x - closestX
        val dy = pos.y - closestY
        val distSq = dx * dx + dy * dy

        if (distSq >= radius * radius) return pos

        if (distSq > 0.0001f) {
            val dist = hypot(dx, dy)
            val overlap = radius - dist
            return Vec2(
                x = pos.x + (dx / dist) * overlap,
                y = pos.y + (dy / dist) * overlap,
            )
        }

        // Circle center is inside the rect: push out along shallowest AABB axis.
        val pushLeft = abs(pos.x - rect.left)
        val pushRight = abs(rect.right - pos.x)
        val pushTop = abs(pos.y - rect.top)
        val pushBottom = abs(rect.bottom - pos.y)

        val minPush = minOf(pushLeft, pushRight, pushTop, pushBottom)
        return when (minPush) {
            pushLeft -> Vec2(rect.left - radius, pos.y)
            pushRight -> Vec2(rect.right + radius, pos.y)
            pushTop -> Vec2(pos.x, rect.top - radius)
            else -> Vec2(pos.x, rect.bottom + radius)
        }
    }
}
