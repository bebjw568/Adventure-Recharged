package com.example

import com.example.adventure.boss.EvilMagicianBoss
import com.example.adventure.engine.GameViewModel
import com.example.adventure.modes.ChallengeData
import com.example.adventure.modes.ModeManager
import com.example.adventure.systems.BatAI
import com.example.adventure.systems.DragonAI
import com.example.adventure.systems.RelicSystem
import com.example.adventure.types.ArcadeSubMode
import com.example.adventure.types.BatEntity
import com.example.adventure.types.BossPhase
import com.example.adventure.types.BossProjectile
import com.example.adventure.types.ChallengeCategory
import com.example.adventure.types.ChallengeMedal
import com.example.adventure.types.EnemyEntity
import com.example.adventure.types.EnemyState
import com.example.adventure.types.EnemyType
import com.example.adventure.types.FpsMode
import com.example.adventure.types.GamePhase
import com.example.adventure.types.GameState
import com.example.adventure.types.GateLockColor
import com.example.adventure.types.PlayerState
import com.example.adventure.types.RelicEntity
import com.example.adventure.types.RelicType
import com.example.adventure.types.RoomId
import com.example.adventure.types.SaveData
import com.example.adventure.types.Vec2
import com.example.adventure.world.RoomGraph
import com.example.adventure.world.SecretVault
import com.example.adventure.world.SeedRandomizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun worldGraphHasAllTwelveInterconnectedRooms() {
        assertEquals(12, RoomGraph.rooms.size)
        val invisibleMazeRooms = RoomGraph.rooms.values.filter { it.isInvisibleMaze }
        assertEquals(4, invisibleMazeRooms.size)

        val mazeNw = RoomGraph.getRoom(RoomId.INVISIBLE_MAZE_NW)
        val transition = RoomGraph.checkEdgeTransition(mazeNw, Vec2(480f, 2f), 16f)
        assertNotNull(transition)
        assertEquals(RoomId.INVISIBLE_MAZE_SE, transition?.destinationRoomId)
    }

    @Test
    fun bridgeCorridorOverridesMazeWallsButNotLockedCastleGates() {
        val mazeNw = RoomGraph.getRoom(RoomId.INVISIBLE_MAZE_NW)
        // Interior baffle wall in NW maze is Rect(340f, 230f, 280f, 32f)
        val bridgeRelic = RelicEntity(
            id = "relic_bridge",
            type = RelicType.BRIDGE,
            roomId = RoomId.INVISIBLE_MAZE_NW,
            pos = Vec2(480f, 246f),
        )
        val state = GameState(
            phase = GamePhase.PLAYING,
            currentRoomId = RoomId.INVISIBLE_MAZE_NW,
            player = PlayerState(pos = Vec2(480f, 246f)),
            relics = listOf(bridgeRelic),
        )
        val corridor = RelicSystem.computeBridgeCorridor(state, RoomId.INVISIBLE_MAZE_NW)
        assertNotNull(corridor)

        val throughMazeWall = RoomGraph.resolveRoomCollisions(
            room = mazeNw,
            candidatePos = Vec2(480f, 246f),
            radius = 16f,
            unlockedGates = emptySet(),
            bridgeActive = false,
            bridgeCorridorRect = corridor,
        )
        assertEquals(246f, throughMazeWall.resolvedPosition.y, 0.5f)

        // Locked Golden Castle gate must still block even if bridge corridor overlaps
        val courtyard = RoomGraph.getRoom(RoomId.GOLDEN_CASTLE_COURTYARD)
        val gateResult = RoomGraph.resolveRoomCollisions(
            room = courtyard,
            candidatePos = Vec2(480f, 90f),
            radius = 16f,
            unlockedGates = emptySet(),
            bridgeActive = false,
            bridgeCorridorRect = corridor,
        )
        assertEquals(GateLockColor.GOLD, gateResult.touchedLockedGate)
        assertTrue(gateResult.resolvedPosition.y >= 108f)
    }

    @Test
    fun relicSystemEnforcesSingleItemRuleAndDualHoldAndChaliceCooldown() {
        val sword = RelicEntity("r_sword", RelicType.SWORD, RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(480f, 340f))
        val chalice = RelicEntity("r_chalice", RelicType.CHALICE, RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(485f, 340f))

        // Without Dual-Hold, walking over two relics picks only one
        val singleState = GameState(
            phase = GamePhase.PLAYING,
            currentRoomId = RoomId.GOLDEN_CASTLE_COURTYARD,
            player = PlayerState(pos = Vec2(480f, 340f)),
            relics = listOf(sword, chalice),
            dualHoldTimer = 0f,
        )
        val singleRes = RelicSystem.step(singleState, 1f / 60f, false, false, false, Vec2.ZERO).state
        assertNotNull(singleRes.player.heldItemId)
        assertNull(singleRes.player.secondaryHeldItemId)

        // With 15s Dual-Hold active, player can carry both relics
        val dualState = singleState.copy(dualHoldTimer = 15f)
        val dualRes = RelicSystem.step(dualState, 1f / 60f, false, false, false, Vec2.ZERO).state
        assertEquals("r_sword", dualRes.player.heldItemId)
        assertEquals("r_chalice", dualRes.player.secondaryHeldItemId)

        // Enchanted Chalice cuts Dash cooldown by 40%
        val reducedCooldown = RelicSystem.effectiveDashCooldown(1.0f, dualRes)
        assertEquals(0.60f, reducedCooldown, 0.001f)
    }

    @Test
    fun dragonAiWindupChompAnd1980ContinueRespawn() {
        val slainYorgle = EnemyEntity(
            id = "enemy_yorgle",
            type = EnemyType.YORGLE_DRAGON,
            roomId = RoomId.KINGDOM_GLADE_NORTH,
            pos = Vec2(500f, 300f),
            hp = 0,
            maxHp = 2,
            state = EnemyState.DEFEATED,
        )
        val bitingRhindle = EnemyEntity(
            id = "enemy_rhindle",
            type = EnemyType.RHINDLE_DRAGON,
            roomId = RoomId.BLACK_CASTLE_CATACOMBS,
            pos = Vec2(480f, 300f),
            hp = 3,
            maxHp = 3,
            state = EnemyState.CHOMP,
            stateTimer = 0.2f,
            lungeDir = Vec2.DOWN,
        )
        val carriedChalice = RelicEntity(
            id = "relic_chalice",
            type = RelicType.CHALICE,
            roomId = RoomId.BLACK_CASTLE_CATACOMBS,
            pos = Vec2(480f, 308f),
        )

        val state = GameState(
            phase = GamePhase.PLAYING,
            currentRoomId = RoomId.BLACK_CASTLE_CATACOMBS,
            player = PlayerState(
                pos = Vec2(480f, 308f),
                hp = 1,
                maxHp = 5,
                heldItemId = carriedChalice.id,
            ),
            relics = listOf(carriedChalice),
            enemies = listOf(slainYorgle, bitingRhindle),
        )

        val afterBite = DragonAI.step(state, 1f / 60f).state
        // Player respawns at Golden Castle Courtyard with full HP
        assertEquals(RoomId.GOLDEN_CASTLE_COURTYARD, afterBite.currentRoomId)
        assertEquals(5, afterBite.player.hp)
        assertNull(afterBite.player.heldItemId)
        // Dropped item stays in Black Castle Catacombs where player fell
        assertEquals(RoomId.BLACK_CASTLE_CATACOMBS, afterBite.relics.first().roomId)
        // Slain Yorgle is resurrected
        val resurrectedYorgle = afterBite.enemies.first { it.id == "enemy_yorgle" }
        assertEquals(EnemyState.PATROL, resurrectedYorgle.state)
        assertEquals(resurrectedYorgle.maxHp, resurrectedYorgle.hp)
    }

    @Test
    fun batAiSwapsRelicAndCanBeSwattedBySwordParryDash() {
        val sword = RelicEntity("r_sword", RelicType.SWORD, RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(500f, 340f))
        val stateWithParry = GameState(
            phase = GamePhase.PLAYING,
            currentRoomId = RoomId.GOLDEN_CASTLE_COURTYARD,
            player = PlayerState(
                pos = Vec2(480f, 340f),
                heldItemId = sword.id,
                parryDashTimer = 0.15f,
            ),
            relics = listOf(sword),
            bat = BatEntity(
                roomId = RoomId.GOLDEN_CASTLE_COURTYARD,
                pos = Vec2(520f, 340f),
                curiosityTimer = 0f,
            ),
        )
        val afterSwat = BatAI.step(stateWithParry, 1f / 60f).state
        assertTrue(afterSwat.bat.stunTimer > 1.5f)
        assertEquals(sword.id, afterSwat.player.heldItemId)
    }

    @Test
    fun seedRandomizerMulberry32IsDeterministicAndBfsValidatorBlocksSoftLocks() {
        val worldA = SeedRandomizer.generateSolvableWorld("CROWN-L3")
        val worldB = SeedRandomizer.generateSolvableWorld("CROWN-L3")
        assertEquals(worldA.relics, worldB.relics)
        assertTrue(SeedRandomizer.validateReachability(worldA.relics).isSolvable)

        // Verify 20 distinct seeds all produce BFS-solvable worlds
        for (i in 1..20) {
            val w = SeedRandomizer.generateSolvableWorld("TEST-SEED-$i", endlessTier = i % 5 + 1)
            assertTrue("Seed $i must be BFS solvable", SeedRandomizer.validateReachability(w.relics).isSolvable)
        }

        // Self-locked Gold Key inside Golden Castle Interior MUST fail BFS validation
        val selfLocked = listOf(
            RelicEntity("k1", RelicType.GOLD_KEY, RoomId.GOLDEN_CASTLE_INTERIOR, Vec2(480f, 200f)),
            RelicEntity("k2", RelicType.WHITE_KEY, RoomId.KINGDOM_GLADE_NORTH, Vec2(480f, 300f)),
            RelicEntity("k3", RelicType.BLACK_KEY, RoomId.KINGDOM_GLADE_SOUTH, Vec2(480f, 300f)),
            RelicEntity("c1", RelicType.CHALICE, RoomId.BLACK_CASTLE_CATACOMBS, Vec2(480f, 200f)),
        )
        assertFalse(SeedRandomizer.validateReachability(selfLocked).isSolvable)

        // Mutual deadlock (White Key inside Black Catacombs, Black Key inside White Hall) MUST fail BFS validation
        val mutualDeadlock = listOf(
            RelicEntity("k1", RelicType.GOLD_KEY, RoomId.GOLDEN_CASTLE_COURTYARD, Vec2(640f, 300f)),
            RelicEntity("k2", RelicType.WHITE_KEY, RoomId.BLACK_CASTLE_CATACOMBS, Vec2(480f, 200f)),
            RelicEntity("k3", RelicType.BLACK_KEY, RoomId.WHITE_CASTLE_HALL, Vec2(480f, 200f)),
            RelicEntity("c1", RelicType.CHALICE, RoomId.BLACK_CASTLE_CATACOMBS, Vec2(480f, 240f)),
        )
        assertFalse(SeedRandomizer.validateReachability(mutualDeadlock).isSolvable)
    }

    @Test
    fun challengeDataContainsAllTwelveMissionsAndAwardsMedals() {
        assertEquals(12, ChallengeData.missions.size)
        val categories = ChallengeData.missions.map { it.category }.toSet()
        assertEquals(ChallengeCategory.entries.toSet(), categories)

        val expectedSignatureIds = listOf(
            "courtyard_duel",
            "blind_catacombs",
            "yorgle_herder",
            "bat_heist",
            "wall_walker",
            "dual_wield_fury",
            "gatekeepers_gambit",
            "crown_of_the_kingdom",
        )
        for (id in expectedSignatureIds) {
            assertNotNull("Signature mission $id missing", ChallengeData.getById(id))
        }

        val duel = ChallengeData.getById("courtyard_duel")!!
        assertEquals(ChallengeMedal.GOLD, duel.medalForTime(28f))
        assertEquals(ChallengeMedal.SILVER, duel.medalForTime(38f))
        assertEquals(ChallengeMedal.BRONZE, duel.medalForTime(52f))
    }

    @Test
    fun endlessKingdomTierAdvanceCoopRelayPassAndSaveSerializationWork() {
        val base = ModeManager.createArcadeState(
            subMode = ArcadeSubMode.ENDLESS_KINGDOM,
            customSeed = "ENDLESS1",
            coopEnabled = true,
            baseState = GameState(),
        )
        assertEquals(1, base.endlessTier)
        assertNotNull(base.player2)

        // Advance Endless Tier -> Tier 2 with +2000 bonus & solvable world
        val tier2 = ModeManager.advanceEndlessTier(base)
        assertEquals(2, tier2.endlessTier)
        assertEquals(2000, tier2.score)
        assertTrue(SeedRandomizer.validateReachability(tier2.relics).isSolvable)

        // Co-op Relay Item Pass: tossed relic flying near P2 snaps into P2's hand + 100 pts
        val tossedKey = RelicEntity(
            id = "relay_key",
            type = RelicType.GOLD_KEY,
            roomId = RoomId.GOLDEN_CASTLE_COURTYARD,
            pos = Vec2(500f, 352f),
            vel = Vec2(280f, 0f),
        )
        val relayState = base.copy(
            player = PlayerState(pos = Vec2(400f, 352f)),
            player2 = PlayerState(pos = Vec2(530f, 352f)),
            relics = listOf(tossedKey),
            score = 0,
        )
        val coopRes = ModeManager.stepPlayerTwoAndRelay(
            state = relayState,
            dt = 1f / 60f,
            moveInput = Vec2.ZERO,
            dashTriggered = false,
            useTriggered = false,
            dropTriggered = false,
        )
        assertTrue(coopRes.relayTriggered)
        assertEquals("relay_key", coopRes.state.player2?.heldItemId)
        assertEquals(100, coopRes.state.score)

        // Persistent SaveData JSON round-trip (`adventure_recharged_save_v1`)
        val original = SaveData(
            bestScores = mapOf("CLASSIC_LEVEL_2" to 4250, "ENDLESS_KINGDOM" to 9800),
            challengeMedals = mapOf("courtyard_duel" to ChallengeMedal.GOLD, "bat_heist" to ChallengeMedal.SILVER),
            challengeBestTimes = mapOf("courtyard_duel" to 21.5f, "bat_heist" to 72.25f),
            crtFilterUnlocked = true,
            endlessHighestTier = 4,
            dailySeedCode = "DAILY-20261123",
            dailySeedBestScore = 5100,
        )
        val json = ModeManager.serializeSaveData(original)
        val restored = ModeManager.deserializeSaveData(json)
        assertEquals(original.crtFilterUnlocked, restored.crtFilterUnlocked)
        assertEquals(original.endlessHighestTier, restored.endlessHighestTier)
        assertEquals(original.dailySeedCode, restored.dailySeedCode)
        assertEquals(original.dailySeedBestScore, restored.dailySeedBestScore)
        assertEquals(original.bestScores, restored.bestScores)
        assertEquals(original.challengeMedals, restored.challengeMedals)
        assertEquals(21.5f, restored.challengeBestTimes["courtyard_duel"] ?: 0f, 0.05f)
    }

    @Test
    fun gameViewModelStartsArcadeRunAndTogglesFpsMode() {
        val vm = GameViewModel()
        assertEquals(GamePhase.TITLE, vm.state.value.phase)
        assertEquals(FpsMode.FPS_60, vm.state.value.fpsMode)

        vm.toggleFpsMode()
        assertEquals(FpsMode.FPS_120, vm.state.value.fpsMode)

        vm.startNewArcadeRun()
        assertEquals(GamePhase.PLAYING, vm.state.value.phase)
        assertEquals(RoomId.GOLDEN_CASTLE_COURTYARD, vm.state.value.currentRoomId)

        vm.inputManager.triggerDash(true)
        vm.onAnimationFrame(1f / 60f)
        assertTrue(vm.state.value.player.dashTimer > 0f)
        assertTrue(vm.state.value.player.invulnTimer > 0f)
        assertEquals(5, vm.state.value.heroCapeTrail.size)

        // Volume cycling: 1.0 -> 0.5 -> 0.0 -> 1.0
        assertEquals(1.0f, vm.state.value.audioVolume, 0.01f)
        vm.cycleAudioVolume()
        assertEquals(0.5f, vm.state.value.audioVolume, 0.01f)
        vm.cycleAudioVolume()
        assertEquals(0.0f, vm.state.value.audioVolume, 0.01f)
        vm.cycleAudioVolume()
        assertEquals(1.0f, vm.state.value.audioVolume, 0.01f)

        // Pause & Classic 2600 CRT dev toggle
        vm.togglePause()
        assertTrue(vm.state.value.isPaused)
        vm.toggleCrtFilter(devOverride = true)
        assertTrue(vm.state.value.crtFilterEnabled)
        assertTrue(vm.state.value.crtFilterUnlocked)
    }

    @Test
    fun secretVaultHidesDotInBlackCastlePartsGladeBarrierAndOpensSanctumGate() {
        val arcadeState = ModeManager.createArcadeState(
            subMode = ArcadeSubMode.CLASSIC_LEVEL_2,
            baseState = GameState(),
        )
        val secretDot = arcadeState.relics.firstOrNull { it.type == RelicType.SECRET_DOT }
        assertNotNull(secretDot)
        assertEquals(SecretVault.SECRET_DOT_ROOM, secretDot!!.roomId)
        assertEquals(SecretVault.SECRET_DOT_POS, secretDot.pos)

        // Dead-end southern wall blocks entry without Bridge
        val blockedPos = SecretVault.resolveVaultCollisions(
            roomId = SecretVault.SECRET_DOT_ROOM,
            candidatePos = Vec2(84f, 138f),
            radius = 16f,
            bridgeCorridorRect = null,
            barrierParted = false,
        )
        assertTrue("Dead-end wall must block unbridged entry", blockedPos.y >= 156f || blockedPos.y <= 110f)

        // Bridge placed vertically across the dead-end wall allows crossing straight through!
        val bridgeRelic = RelicEntity("b", RelicType.BRIDGE, SecretVault.SECRET_DOT_ROOM, Vec2(84f, 138f))
        val bridgedState = arcadeState.copy(
            currentRoomId = SecretVault.SECRET_DOT_ROOM,
            player = PlayerState(pos = Vec2(84f, 138f)),
            relics = listOf(bridgeRelic, secretDot),
        )
        val corridor = RelicSystem.computeBridgeCorridor(bridgedState, SecretVault.SECRET_DOT_ROOM)
        assertNotNull(corridor)
        val passedPos = SecretVault.resolveVaultCollisions(
            roomId = SecretVault.SECRET_DOT_ROOM,
            candidatePos = Vec2(84f, 138f),
            radius = 16f,
            bridgeCorridorRect = corridor,
            barrierParted = false,
        )
        assertEquals(138f, passedPos.y, 0.5f)

        // Carrying the 1-pixel secret_dot into Kingdom Glades eastern corridor parts the arcane barrier!
        val gladeWithDot = arcadeState.copy(
            currentRoomId = SecretVault.BARRIER_ROOM,
            player = PlayerState(pos = SecretVault.BARRIER_TRIGGER_RECT.center, heldItemId = secretDot.id),
            relics = listOf(secretDot.copy(roomId = SecretVault.BARRIER_ROOM, pos = SecretVault.BARRIER_TRIGGER_RECT.center)),
        )
        val partedRes = SecretVault.step(gladeWithDot)
        assertTrue(partedRes.barrierJustParted)
        assertTrue(partedRes.state.secretVaultBarrierParted)
        assertTrue(partedRes.state.crtFilterUnlocked)
        assertFalse(partedRes.enterSanctumBoss)

        // Stepping through the opened Sanctum Gate enters the Evil Magician boss fight!
        val atSanctumGate = partedRes.state.copy(
            player = partedRes.state.player.copy(pos = SecretVault.SANCTUM_GATE_RECT.center),
        )
        val gateRes = SecretVault.step(atSanctumGate)
        assertTrue(gateRes.enterSanctumBoss)

        // Verify sanctumUnlocked persists cleanly in adventure_recharged_save_v1 JSON
        val saved = SaveData(crtFilterUnlocked = true, sanctumUnlocked = true, bestScores = mapOf("EVIL_MAGICIAN_BOSS" to 8500))
        val restored = ModeManager.deserializeSaveData(ModeManager.serializeSaveData(saved))
        assertTrue(restored.sanctumUnlocked)
        assertTrue(restored.crtFilterUnlocked)
        assertEquals(8500, restored.bestScores["EVIL_MAGICIAN_BOSS"])
    }

    @Test
    fun evilMagicianBossAllThreePhasesWorkEndToEnd() {
        var state = EvilMagicianBoss.createBossEncounterState(GameState())
        assertNotNull(state.bossFight)
        assertEquals(BossPhase.PHASE_1_ARCANE_VAULT, state.bossFight!!.phase)
        assertEquals(9, state.bossFight!!.bossHp)
        assertEquals(5, state.bossFight!!.pedestals.size)

        // PHASE 1: Hold Gold Key to scare Spectral Yorgle into the Magician's violet rune shield -> shatters!
        val goldKey = state.relics.first { it.type == RelicType.GOLD_KEY }
        val sword = state.relics.first { it.type == RelicType.SWORD }
        state = state.copy(
            player = state.player.copy(pos = Vec2(480f, 340f), heldItemId = goldKey.id),
            bossFight = state.bossFight!!.copy(
                spectralDragons = listOf(
                    state.bossFight!!.spectralDragons.first().copy(pos = Vec2(480f, 225f)),
                ),
            ),
        )
        val shatterRes = EvilMagicianBoss.step(state, 1f / 60f)
        assertTrue("Gold Key must scare Spectral Yorgle into shattering Phase 1 shield", shatterRes.shieldShattered)
        assertFalse(shatterRes.state.bossFight!!.shieldActive)

        // Swap to Sword and deal 3 hits (HP 9 -> 6) -> transitions to Phase 2 (Fractured Labyrinth)!
        state = shatterRes.state
        repeat(3) {
            val bossPos = state.bossFight!!.bossPos
            state = state.copy(
                player = state.player.copy(pos = bossPos + Vec2(0f, 40f), heldItemId = sword.id),
                relics = state.relics.map { if (it.id == sword.id) it.copy(pos = bossPos + Vec2(0f, 20f)) else it },
                bossFight = state.bossFight!!.copy(invulnTimer = 0f),
            )
            val hitRes = EvilMagicianBoss.step(state, 1f / 60f)
            assertTrue(hitRes.bossHit)
            state = hitRes.state
        }
        assertEquals(BossPhase.PHASE_2_FRACTURED_LABYRINTH, state.bossFight!!.phase)
        assertEquals(6, state.bossFight!!.bossHp)
        assertNotNull("Phase 2 must split floor with glowing chasm", state.bossFight!!.chasmRect)
        assertEquals(EvilMagicianBoss.SANCTUM_ROOM.id, state.bat.roomId)

        // PHASE 2: Chasm blocks without Bridge, allows crossing with Bridge; Magnet yanks White Key -> breaks seal!
        val blockedByChasm = EvilMagicianBoss.resolveArenaCollision(
            candidatePos = EvilMagicianBoss.CHASM_RECT.center,
            radius = 16f,
            boss = state.bossFight!!,
            bridgeCorridorRect = null,
        )
        assertTrue("Chasm must block player without Bridge", blockedByChasm.y <= EvilMagicianBoss.CHASM_RECT.y || blockedByChasm.y >= EvilMagicianBoss.CHASM_RECT.bottom)

        val bridgeRelic = state.relics.first { it.type == RelicType.BRIDGE }
        val bridgedCheckState = state.copy(
            relics = state.relics.map { if (it.id == bridgeRelic.id) it.copy(pos = EvilMagicianBoss.CHASM_RECT.center) else it },
        )
        val chasmCorridor = RelicSystem.computeBridgeCorridor(bridgedCheckState, EvilMagicianBoss.SANCTUM_ROOM.id)
        val crossedChasm = EvilMagicianBoss.resolveArenaCollision(
            candidatePos = EvilMagicianBoss.CHASM_RECT.center,
            radius = 16f,
            boss = state.bossFight!!,
            bridgeCorridorRect = chasmCorridor,
        )
        assertEquals(EvilMagicianBoss.CHASM_RECT.center.y, crossedChasm.y, 0.5f)

        // Activate Magnet tractor beam to extract orbiting White Key -> breaks Phase 2 seal!
        val whiteKey = state.relics.first { it.type == RelicType.WHITE_KEY }
        state = state.copy(
            player = state.player.copy(pos = Vec2(480f, 355f)),
            magnetBeamActive = true,
            relics = state.relics.map { if (it.id == whiteKey.id) it.copy(pos = Vec2(480f, 260f)) else it },
        )
        val sealRes = EvilMagicianBoss.step(state, 1f / 60f)
        assertTrue("Magnet beam pulling White Key must shatter Phase 2 seal", sealRes.shieldShattered)
        assertFalse(sealRes.state.bossFight!!.shieldActive)

        // Deal 3 Sword hits (HP 6 -> 3) -> transitions to Phase 3 (Chalice Resonance)!
        state = sealRes.state
        repeat(3) {
            val bossPos = state.bossFight!!.bossPos
            state = state.copy(
                player = state.player.copy(pos = bossPos + Vec2(0f, 40f), heldItemId = sword.id),
                relics = state.relics.map { if (it.id == sword.id) it.copy(pos = bossPos + Vec2(0f, 20f)) else it },
                bossFight = state.bossFight!!.copy(invulnTimer = 0f),
            )
            state = EvilMagicianBoss.step(state, 1f / 60f).state
        }
        assertEquals(BossPhase.PHASE_3_CHALICE_RESONANCE, state.bossFight!!.phase)
        assertEquals(3, state.bossFight!!.bossHp)
        assertEquals("Phase 3 must summon spectral silhouettes of all 3 dragons", 3, state.bossFight!!.spectralDragons.size)

        // PHASE 3: Advance until Magician drops Enchanted Chalice, grab it, & Dash-Reflect dark barrage 3 times!
        state = state.copy(bossFight = state.bossFight!!.copy(chaliceDropTimer = 0f))
        state = EvilMagicianBoss.step(state, 1f / 60f).state
        assertTrue(state.bossFight!!.chaliceDropped)
        val chalice = state.relics.first { it.type == RelicType.CHALICE }

        // Reflect 3 dark energy orbs into his staff to defeat him!
        repeat(3) { idx ->
            val pPos = Vec2(480f, 340f)
            val incomingOrb = BossProjectile(
                id = "test_orb_$idx",
                pos = pPos + Vec2(0f, -12f),
                vel = Vec2(0f, 240f),
            )
            state = state.copy(
                player = state.player.copy(pos = pPos, heldItemId = chalice.id, dashTimer = 0.14f, invulnTimer = 0.25f),
                bossFight = state.bossFight!!.copy(
                    invulnTimer = 0f,
                    projectiles = listOf(incomingOrb),
                ),
            )
            val reflectRes = EvilMagicianBoss.step(state, 1f / 60f)
            assertTrue("Chalice Dash must reflect dark energy barrage", reflectRes.barrageReflected)
            state = reflectRes.state

            // Step reflected orb until it slams into the Evil Magician's staff
            var safety = 0
            while (state.bossFight!!.projectiles.any { it.reflected } && safety < 90) {
                state = EvilMagicianBoss.step(state, 1f / 60f).state
                safety++
            }
        }

        assertEquals(0, state.bossFight!!.bossHp)
        assertEquals(BossPhase.DEFEATED, state.bossFight!!.phase)
        assertTrue(state.bossDefeated)
        assertEquals(GamePhase.VICTORY, state.phase)
    }
}
