package com.example.adventure.render

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.adventure.systems.RelicSystem
import com.example.adventure.types.BiomeType
import com.example.adventure.types.GameState
import com.example.adventure.types.GateLockColor
import com.example.adventure.types.PlayerState
import com.example.adventure.types.Rect
import com.example.adventure.types.RoomDefinition
import com.example.adventure.types.SonarRipple
import com.example.adventure.types.TransitionDirection
import com.example.adventure.world.RoomGraph
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Painted procedural biome renderer with off-screen cached tile textures for 60–120 FPS performance,
 * flickering torches/braziers, wireframe sonar reveal in the Invisible Maze, screen shake,
 * directional sparks, and toggleable Classic 2600 CRT Filter mode.
 */
object BiomeRenderer {
    private val InkOutline = Color(0xFF080A0F)
    private val NeonCyan = Color(0xFF3CE8FF)
    private val TealBrazier = Color(0xFF2BF0D0)

    private val cachedFloorBitmaps = mutableMapOf<BiomeType, ImageBitmap>()

    private data class BiomeStyle(
        val wallFill: Color,
        val wallTrim: Color,
        val wallShadow: Color,
        val accentGlow: Color,
    )

    private fun styleFor(biome: BiomeType): BiomeStyle = when (biome) {
        BiomeType.GOLDEN_CASTLE -> BiomeStyle(
            wallFill = Color(0xFF2B2219),
            wallTrim = Color(0xFFF6B73C),
            wallShadow = Color(0xFF110D09),
            accentGlow = Color(0xFFFFCA55),
        )
        BiomeType.WHITE_CASTLE -> BiomeStyle(
            wallFill = Color(0xFF283546),
            wallTrim = Color(0xFFBEE9FF),
            wallShadow = Color(0xFF121A24),
            accentGlow = Color(0xFF8BE2FF),
        )
        BiomeType.BLACK_CASTLE -> BiomeStyle(
            wallFill = Color(0xFF1E1B26),
            wallTrim = Color(0xFF2BF0D0),
            wallShadow = Color(0xFF0A090F),
            accentGlow = Color(0xFF2BF0D0),
        )
        BiomeType.INVISIBLE_MAZE -> BiomeStyle(
            wallFill = Color(0xFF0A1422),
            wallTrim = NeonCyan,
            wallShadow = Color(0xFF04070D),
            accentGlow = NeonCyan,
        )
        BiomeType.GLADES -> BiomeStyle(
            wallFill = Color(0xFF1B3A2C),
            wallTrim = Color(0xFF47E598),
            wallShadow = Color(0xFF0B1C14),
            accentGlow = Color(0xFF39D98A),
        )
    }

    /**
     * Generates and caches an off-screen painted tile floor texture per biome once,
     * eliminating hundreds of per-frame draw calls at 60–120 FPS.
     */
    private fun getOrBakeBiomeFloor(biome: BiomeType): ImageBitmap =
        cachedFloorBitmaps.getOrPut(biome) {
            val w = RoomGraph.WORLD_WIDTH.toInt()
            val h = RoomGraph.WORLD_HEIGHT.toInt()
            val bitmap = ImageBitmap(w, h, ImageBitmapConfig.Argb8888)
            val canvas = Canvas(bitmap)
            val paint = Paint().apply { isAntiAlias = true }
            val strokePaint = Paint().apply {
                isAntiAlias = true
                style = PaintingStyle.Stroke
            }

            when (biome) {
                BiomeType.GOLDEN_CASTLE -> {
                    // Dark obsidian flagstones with warm amber mortar seams
                    paint.color = Color(0xFF141317)
                    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                    val tileW = 64f
                    val tileH = 48f
                    var row = 0
                    var y = 0f
                    while (y < h) {
                        val stagger = if (row % 2 == 0) 0f else tileW * 0.5f
                        var x = -stagger
                        while (x < w) {
                            val shade = ((row * 17 + (x / tileW).toInt() * 31) and 3)
                            paint.color = when (shade) {
                                0 -> Color(0xFF1B191E)
                                1 -> Color(0xFF17161B)
                                2 -> Color(0xFF1E1A18)
                                else -> Color(0xFF151419)
                            }
                            canvas.drawRect(x + 2f, y + 2f, x + tileW - 2f, y + tileH - 2f, paint)
                            strokePaint.color = Color(0x2AF6B73C)
                            strokePaint.strokeWidth = 1.2f
                            canvas.drawRect(x + 2f, y + 2f, x + tileW - 2f, y + tileH - 2f, strokePaint)
                            x += tileW
                        }
                        y += tileH
                        row++
                    }
                }

                BiomeType.WHITE_CASTLE -> {
                    // Frost-rimmed slate tiles with crisp silver-cyan inlays
                    paint.color = Color(0xFF131B26)
                    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                    val tile = 60f
                    var r = 0
                    var y = 0f
                    while (y < h) {
                        var c = 0
                        var x = 0f
                        while (x < w) {
                            paint.color = if ((r + c) % 2 == 0) Color(0xFF1A2533) else Color(0xFF151F2C)
                            canvas.drawRect(x + 2f, y + 2f, x + tile - 2f, y + tile - 2f, paint)
                            strokePaint.color = Color(0x30AEE8FF)
                            strokePaint.strokeWidth = 1.2f
                            canvas.drawRect(x + 3f, y + 3f, x + tile - 3f, y + tile - 3f, strokePaint)
                            x += tile
                            c++
                        }
                        y += tile
                        r++
                    }
                }

                BiomeType.BLACK_CASTLE -> {
                    // Deep obsidian catacombs with faint arcane teal floor runes
                    paint.color = Color(0xFF0E0D14)
                    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                    val tile = 64f
                    var y = 0f
                    var row = 0
                    while (y < h) {
                        var x = 0f
                        var col = 0
                        while (x < w) {
                            paint.color = if ((row + col) % 2 == 0) Color(0xFF13111C) else Color(0xFF100E17)
                            canvas.drawRect(x + 1.5f, y + 1.5f, x + tile - 1.5f, y + tile - 1.5f, paint)
                            strokePaint.color = Color(0x1E2BF0D0)
                            strokePaint.strokeWidth = 1f
                            canvas.drawRect(x + 2f, y + 2f, x + tile - 2f, y + tile - 2f, strokePaint)
                            // Faint geometric arcane floor runes on select slabs
                            if ((row + col) % 3 == 0) {
                                val cx = x + tile * 0.5f
                                val cy = y + tile * 0.5f
                                strokePaint.color = Color(0x282BF0D0)
                                canvas.drawCircle(Offset(cx, cy), 11f, strokePaint)
                                canvas.drawLine(Offset(cx - 8f, cy), Offset(cx + 8f, cy), strokePaint)
                                canvas.drawLine(Offset(cx, cy - 8f), Offset(cx, cy + 8f), strokePaint)
                            }
                            x += tile
                            col++
                        }
                        y += tile
                        row++
                    }
                }

                BiomeType.INVISIBLE_MAZE -> {
                    // Pitch-black void so sonar wireframe rings pop crisply
                    paint.color = Color(0xFF06070B)
                    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                }

                BiomeType.GLADES -> {
                    // Nocturnal emerald glade stones & mossy tiles
                    paint.color = Color(0xFF0E1D17)
                    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                    val tile = 60f
                    var r = 0
                    var y = 0f
                    while (y < h) {
                        var c = 0
                        var x = 0f
                        while (x < w) {
                            paint.color = if ((r + c) % 2 == 0) Color(0xFF13261E) else Color(0xFF102019)
                            canvas.drawRect(x + 2f, y + 2f, x + tile - 2f, y + tile - 2f, paint)
                            strokePaint.color = Color(0x1E39D98A)
                            strokePaint.strokeWidth = 1f
                            canvas.drawRect(x + 2f, y + 2f, x + tile - 2f, y + tile - 2f, strokePaint)
                            x += tile
                            c++
                        }
                        y += tile
                        r++
                    }
                }
            }

            bitmap
        }

    fun DrawScope.renderWorld(state: GameState) {
        val room = RoomGraph.getRoom(state.currentRoomId)
        val style = styleFor(room.biome)
        val classic2600 = state.crtFilterEnabled

        // Full-viewport Obsidian base (#0D0F14)
        drawRect(color = Color(0xFF0D0F14))

        val scale = min(size.width / RoomGraph.WORLD_WIDTH, size.height / RoomGraph.WORLD_HEIGHT)
        val playW = RoomGraph.WORLD_WIDTH * scale
        val playH = RoomGraph.WORLD_HEIGHT * scale
        val offsetX = (size.width - playW) * 0.5f
        val offsetY = (size.height - playH) * 0.5f

        val slideEase = (1f - state.transition.progress).let { it * it }
        val slidePixels = 54f * slideEase
        val slideDx = when (state.transition.direction) {
            TransitionDirection.EAST -> slidePixels
            TransitionDirection.WEST -> -slidePixels
            else -> 0f
        }
        val slideDy = when (state.transition.direction) {
            TransitionDirection.SOUTH, TransitionDirection.GATE_EXIT -> slidePixels
            TransitionDirection.NORTH, TransitionDirection.GATE_ENTER -> -slidePixels
            else -> 0f
        }

        // Subtle screen shake offset on parries & dragon kills
        val shakeMag = if (state.screenShakeTimer > 0f) state.screenShakeIntensity * (state.screenShakeTimer / 0.25f).coerceIn(0f, 1f) else 0f
        val shakeX = if (shakeMag > 0.1f) sin(state.animTime * 95f) * shakeMag else 0f
        val shakeY = if (shakeMag > 0.1f) cos(state.animTime * 112f) * shakeMag else 0f

        // Outer neon Recharged frame
        drawRoundRect(
            color = style.accentGlow.copy(alpha = 0.28f),
            topLeft = Offset(offsetX - 3f, offsetY - 3f),
            size = Size(playW + 6f, playH + 6f),
            cornerRadius = CornerRadius(12f, 12f),
            style = Stroke(width = 2.5f),
        )

        clipRect(
            left = offsetX,
            top = offsetY,
            right = offsetX + playW,
            bottom = offsetY + playH,
        ) {
            withTransform({
                translate(left = offsetX + slideDx + shakeX, top = offsetY + slideDy + shakeY)
                scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
            }) {
                // 1. Dedicated Obsidian Sanctum Boss Arena OR standard cached biome floor
                val activeBoss = state.bossFight
                if (activeBoss != null) {
                    with(com.example.adventure.boss.EvilMagicianBoss) {
                        drawSanctumArenaFloor(state, activeBoss, classic2600)
                    }
                } else {
                    if (classic2600) {
                        val classicFloor = when (room.biome) {
                            BiomeType.INVISIBLE_MAZE -> Color(0xFF000000)
                            else -> Color(0xFF202028)
                        }
                        drawRect(color = classicFloor, size = Size(RoomGraph.WORLD_WIDTH, RoomGraph.WORLD_HEIGHT))
                    } else {
                        val floorTex = getOrBakeBiomeFloor(room.biome)
                        drawImage(
                            image = floorTex,
                            srcOffset = IntOffset.Zero,
                            srcSize = IntSize(floorTex.width, floorTex.height),
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(RoomGraph.WORLD_WIDTH.toInt(), RoomGraph.WORLD_HEIGHT.toInt()),
                        )
                        drawBiomeAmbientDetails(room, state.animTime)
                    }

                    drawDoorwayHints(room, style, state.animTime)

                    if (room.isSanctuaryGoal) {
                        drawSanctuaryAltar(state.animTime)
                    }

                    // 2. Sonar & Footstep Wireframe Ripple Rings
                    val roomRipples = state.ripples.filter { it.roomId == room.id }
                    drawSonarWireframeRipples(roomRipples, room.isInvisibleMaze)

                    // 3. Architectural walls (or wireframe-revealed walls in Invisible Maze)
                    drawRoomWalls(
                        room = room,
                        style = style,
                        ripples = roomRipples,
                        bridgeCorridor = state.bridgeCorridorRect,
                        sonarIlluminateTimer = state.sonarIlluminateTimer,
                        classic2600 = classic2600,
                    )

                    // 3b. Secret Vault dead-end walls (Black Castle) & Arcane Barrier / Sanctum Gate (Kingdom Glades)
                    with(com.example.adventure.world.SecretVault) {
                        drawVaultFeatures(state, classic2600)
                    }

                    // 4. Flickering Wall Torches (Golden Castle) & Glowing Teal Braziers (Black Castle)
                    if (!classic2600) {
                        drawBiomeLightFixtures(room, state.animTime)
                    }
                }

                // 5. Arcane Bridge glowing vertical collision-override corridor
                state.bridgeCorridorRect?.let { corridor ->
                    drawBridgeCorridor(corridor, state.animTime, classic2600)
                }

                // 6. Castle Gate facade (standard rooms only)
                if (activeBoss == null && room.gateRect != null && room.gateLockColor != null) {
                    drawCastleGate(
                        gateRect = room.gateRect,
                        lockColor = room.gateLockColor,
                        isUnlocked = room.gateLockColor in state.unlockedGates,
                        animTime = state.animTime,
                        classic2600 = classic2600,
                    )
                }

                // 7. Magnet cyan tractor-beam cone
                if (state.magnetBeamActive) {
                    drawMagnetTractorBeam(state.player, state.animTime)
                }

                // 8. Active Holographic Decoy Cube
                state.decoyCube?.takeIf { it.roomId == room.id }?.let { decoy ->
                    with(SpriteAtlas) { drawDecoyCube(decoy, state.animTime, classic2600) }
                }

                // 9. Power-Up Drops
                for (pu in state.powerUps) {
                    if (pu.roomId == room.id) {
                        with(SpriteAtlas) { drawPowerUp(pu, state.animTime, classic2600) }
                    }
                }

                // 10. Floor Relics
                val excludedIds = buildSet {
                    state.player.heldItemId?.let(::add)
                    state.player.secondaryHeldItemId?.let(::add)
                    state.player2?.heldItemId?.let(::add)
                    state.bat.heldRelicId?.let(::add)
                    state.extraBats.forEach { it.heldRelicId?.let(::add) }
                }
                for (relic in state.relics) {
                    if (relic.roomId == room.id && relic.id !in excludedIds) {
                        with(SpriteAtlas) {
                            drawRelicEntity(relic, state.animTime, isHeld = false, facingAngleDeg = 0f, classic2600Mode = classic2600)
                        }
                    }
                }

                // 11. Dragons (Yorgle, Grundle, Rhindle) OR Evil Magician Boss Entities
                if (activeBoss != null) {
                    with(com.example.adventure.boss.EvilMagicianBoss) {
                        drawBossEntities(state, activeBoss, classic2600)
                    }
                } else {
                    for (enemy in state.enemies) {
                        if (enemy.roomId == room.id) {
                            with(SpriteAtlas) { drawDragon(enemy, state.animTime, classic2600) }
                        }
                    }
                }

                // 12. Hero P1 (Gold) & Held Relics
                with(SpriteAtlas) {
                    drawHero(
                        player = state.player,
                        capeTrail = state.heroCapeTrail,
                        hasChalice = state.heldRelic?.type == com.example.adventure.types.RelicType.CHALICE ||
                            state.secondaryHeldRelic?.type == com.example.adventure.types.RelicType.CHALICE,
                        dualHoldActive = state.dualHoldTimer > 0f,
                        animTime = state.animTime,
                        classic2600Mode = classic2600,
                        isPlayerTwoCyan = false,
                    )
                }

                val facingAngleDeg = (atan2(state.player.facing.y, state.player.facing.x) * 180f / PI.toFloat()) + 90f
                state.heldRelic?.takeIf { it.roomId == room.id }?.let { primary ->
                    with(SpriteAtlas) { drawRelicEntity(primary, state.animTime, isHeld = true, facingAngleDeg = facingAngleDeg, classic2600Mode = classic2600) }
                }
                state.secondaryHeldRelic?.takeIf { it.roomId == room.id }?.let { secondary ->
                    with(SpriteAtlas) { drawRelicEntity(secondary, state.animTime, isHeld = true, facingAngleDeg = facingAngleDeg, classic2600Mode = classic2600) }
                }

                // 12b. Player 2 (Cyan Knight in 2P Local Co-op) & Held Relic
                state.player2?.let { p2 ->
                    with(SpriteAtlas) {
                        drawHero(
                            player = p2,
                            capeTrail = state.player2CapeTrail,
                            hasChalice = state.player2HeldRelic?.type == com.example.adventure.types.RelicType.CHALICE,
                            dualHoldActive = false,
                            animTime = state.animTime,
                            classic2600Mode = classic2600,
                            isPlayerTwoCyan = true,
                        )
                    }
                    val p2FacingDeg = (atan2(p2.facing.y, p2.facing.x) * 180f / PI.toFloat()) + 90f
                    state.player2HeldRelic?.takeIf { it.roomId == room.id }?.let { p2Relic ->
                        with(SpriteAtlas) { drawRelicEntity(p2Relic, state.animTime, isHeld = true, facingAngleDeg = p2FacingDeg, classic2600Mode = classic2600) }
                    }
                }

                // 13. Black Bat + Ribbon Trail (+ Extra Bats for Bat Heist Challenge)
                if (state.bat.roomId == room.id) {
                    val batRelic = state.bat.heldRelicId?.let { id -> state.relics.firstOrNull { it.id == id } }
                    with(SpriteAtlas) { drawBlackBat(state.bat, state.batTrail, batRelic, state.animTime, classic2600) }
                }
                for (extraBat in state.extraBats) {
                    if (extraBat.roomId == room.id) {
                        val extraRelic = extraBat.heldRelicId?.let { id -> state.relics.firstOrNull { it.id == id } }
                        with(SpriteAtlas) { drawBlackBat(extraBat, emptyList(), extraRelic, state.animTime, classic2600) }
                    }
                }

                // 14. Directional Spark Particle Bursts (streaked along velocity for Recharged arcade punch!)
                for (p in state.particles) {
                    val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                    val col = Color(p.colorArgb).copy(alpha = alpha)
                    val speed = p.vel.length()
                    if (!classic2600 && speed > 40f) {
                        val dir = p.vel.normalized()
                        val streakLen = (speed * 0.045f).coerceIn(4f, 16f)
                        drawLine(
                            color = col,
                            start = Offset(p.pos.x - dir.x * streakLen, p.pos.y - dir.y * streakLen),
                            end = Offset(p.pos.x + dir.x * 2f, p.pos.y + dir.y * 2f),
                            strokeWidth = p.size * 0.65f,
                            cap = StrokeCap.Round,
                        )
                    } else {
                        drawCircle(
                            color = col,
                            radius = p.size * (0.5f + 0.5f * alpha),
                            center = Offset(p.pos.x, p.pos.y),
                        )
                    }
                }

                // Hit-stop dramatic brief white impact sheen on dragon kills
                if (state.hitStopTimer > 0f) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.14f),
                        size = Size(RoomGraph.WORLD_WIDTH, RoomGraph.WORLD_HEIGHT),
                    )
                }

                // Room transition camera flash
                if (state.transition.flashAlpha > 0.01f) {
                    drawRect(
                        color = style.accentGlow.copy(alpha = state.transition.flashAlpha * 0.42f),
                        size = Size(RoomGraph.WORLD_WIDTH, RoomGraph.WORLD_HEIGHT),
                    )
                }
            }

            // 15. Optional Classic 2600 CRT Scanlines & Phosphor Vignette Overlay
            if (classic2600) {
                drawCrtScanlinesOverlay(offsetX, offsetY, playW, playH)
            }
        }
    }

    private fun DrawScope.drawCrtScanlinesOverlay(left: Float, top: Float, width: Float, height: Float) {
        var y = top
        while (y < top + height) {
            drawLine(
                color = Color(0x4A000000),
                start = Offset(left, y),
                end = Offset(left + width, y),
                strokeWidth = 2f,
            )
            y += 5f
        }
        // Subtle warm phosphor vignette
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color(0x55000000)),
                center = Offset(left + width * 0.5f, top + height * 0.5f),
                radius = maxOf(width, height) * 0.68f,
            ),
            topLeft = Offset(left, top),
            size = Size(width, height),
        )
    }

    private fun DrawScope.drawBiomeAmbientDetails(room: RoomDefinition, animTime: Float) {
        when (room.biome) {
            BiomeType.GLADES -> {
                for (i in 0 until 10) {
                    val fx = 110f + ((i * 117 + animTime * 22f) % 740f)
                    val fy = 110f + sin(animTime * 1.4f + i * 1.3f) * 180f + 190f
                    val pulse = 0.35f + 0.45f * sin(animTime * 3.5f + i)
                    drawCircle(
                        color = Color(0xFF9BF6B5).copy(alpha = pulse),
                        radius = 4.2f,
                        center = Offset(fx, fy),
                    )
                }
            }
            BiomeType.WHITE_CASTLE -> {
                // Subtle drifting frost motes
                for (i in 0 until 8) {
                    val fx = 100f + ((i * 131 + animTime * 14f) % 760f)
                    val fy = 80f + ((i * 89 + animTime * 24f) % 440f)
                    drawCircle(color = Color(0x45D6F4FF), radius = 3f, center = Offset(fx, fy))
                }
            }
            else -> Unit
        }
    }

    private fun DrawScope.drawBiomeLightFixtures(room: RoomDefinition, animTime: Float) {
        when (room.biome) {
            BiomeType.GOLDEN_CASTLE -> {
                // Flickering Amber-Gold Wall Torches mounted along upper battlements & walls
                val torchSpots = listOf(
                    Offset(120f, 36f),
                    Offset(275f, 36f),
                    Offset(685f, 36f),
                    Offset(840f, 36f),
                    Offset(120f, RoomGraph.WORLD_HEIGHT - 36f),
                    Offset(840f, RoomGraph.WORLD_HEIGHT - 36f),
                )
                for ((idx, pos) in torchSpots.withIndex()) {
                    val flicker = 0.78f + 0.22f * sin(animTime * 14f + idx * 2.1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFFB830).copy(alpha = 0.36f * flicker), Color.Transparent),
                            center = pos,
                            radius = 78f * flicker,
                        ),
                        radius = 78f * flicker,
                        center = pos,
                    )
                    drawCircle(color = InkOutline, radius = 7f, center = pos)
                    drawCircle(color = Color(0xFFFF981A), radius = 5f * flicker, center = pos)
                    drawCircle(color = Color(0xFFFFF1B8), radius = 2.6f, center = pos)
                }
            }

            BiomeType.BLACK_CASTLE -> {
                // Glowing Teal Braziers casting eerie catacomb light
                val brazierSpots = listOf(
                    Offset(94f, 96f),
                    Offset(866f, 96f),
                    Offset(94f, RoomGraph.WORLD_HEIGHT - 96f),
                    Offset(866f, RoomGraph.WORLD_HEIGHT - 96f),
                )
                for ((idx, pos) in brazierSpots.withIndex()) {
                    val flicker = 0.80f + 0.20f * sin(animTime * 11f + idx * 1.7f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(TealBrazier.copy(alpha = 0.34f * flicker), Color.Transparent),
                            center = pos,
                            radius = 96f * flicker,
                        ),
                        radius = 96f * flicker,
                        center = pos,
                    )
                    drawCircle(color = InkOutline, radius = 11f, center = pos)
                    drawCircle(color = Color(0xFF293640), radius = 9f, center = pos)
                    drawCircle(color = TealBrazier.copy(alpha = 0.92f), radius = 5.5f * flicker, center = pos)
                    drawCircle(color = Color.White.copy(alpha = 0.85f), radius = 2.5f, center = pos)
                }
            }

            else -> Unit
        }
    }

    private fun DrawScope.drawSonarWireframeRipples(ripples: List<SonarRipple>, isInvisibleMaze: Boolean) {
        for (ripple in ripples) {
            val ringColor = if (ripple.isSonarPulse || isInvisibleMaze) NeonCyan else Color(0xFF9D6BFF)
            val center = Offset(ripple.origin.x, ripple.origin.y)
            // Outer glowing wireframe ring
            drawCircle(
                color = ringColor.copy(alpha = ripple.alpha * 0.82f),
                radius = ripple.radius,
                center = center,
                style = Stroke(width = if (ripple.isSonarPulse) 4.2f else 2.6f),
            )
            // Secondary inner echo wireframe ring
            if (ripple.radius > 24f) {
                drawCircle(
                    color = ringColor.copy(alpha = ripple.alpha * 0.36f),
                    radius = ripple.radius - 16f,
                    center = center,
                    style = Stroke(width = 1.5f),
                )
            }
        }
    }

    private fun DrawScope.drawRoomWalls(
        room: RoomDefinition,
        style: BiomeStyle,
        ripples: List<SonarRipple>,
        bridgeCorridor: Rect?,
        sonarIlluminateTimer: Float,
        classic2600: Boolean,
    ) {
        for (wall in room.walls) {
            val isPerimeter = wall.left <= 1f || wall.top <= 1f ||
                wall.right >= RoomGraph.WORLD_WIDTH - 1f || wall.bottom >= RoomGraph.WORLD_HEIGHT - 1f

            val visibility = if (!room.isInvisibleMaze) {
                1f
            } else if (sonarIlluminateTimer > 0f) {
                val fade = (sonarIlluminateTimer / 1.0f).coerceIn(0.4f, 1f)
                0.96f * fade
            } else {
                var maxVis = if (isPerimeter) 0.10f else 0.0f
                for (ripple in ripples) {
                    val nearestX = ripple.origin.x.coerceIn(wall.left, wall.right)
                    val nearestY = ripple.origin.y.coerceIn(wall.top, wall.bottom)
                    val dist = hypot(ripple.origin.x - nearestX, ripple.origin.y - nearestY)
                    val bandWidth = if (ripple.isSonarPulse) 145f else 90f
                    if (dist <= ripple.radius + 28f) {
                        val waveFactor = (1f - ((ripple.radius - dist).coerceAtLeast(0f) / bandWidth)).coerceIn(0f, 1f)
                        val vis = (waveFactor * ripple.alpha * 1.3f).coerceIn(0f, 1f)
                        if (vis > maxVis) maxVis = vis
                    }
                }
                maxVis
            }

            if (visibility <= 0.01f) continue

            val bridged = !isPerimeter && bridgeCorridor != null && wall.intersects(bridgeCorridor)
            val alpha = if (bridged) visibility * 0.34f else visibility

            if (classic2600) {
                val classicWall = when (room.biome) {
                    BiomeType.GOLDEN_CASTLE -> Color(0xFFD9A626)
                    BiomeType.WHITE_CASTLE -> Color(0xFFC9D4E0)
                    BiomeType.BLACK_CASTLE -> Color(0xFF4F5566)
                    BiomeType.INVISIBLE_MAZE -> NeonCyan
                    BiomeType.GLADES -> Color(0xFF2EA85C)
                }
                drawRect(
                    color = classicWall.copy(alpha = alpha),
                    topLeft = Offset(wall.x, wall.y),
                    size = Size(wall.width, wall.height),
                )
                continue
            }

            if (room.isInvisibleMaze) {
                // Crisp cyan wireframe hidden wall geometry revealed by Sonar/Footstep ripples!
                drawRoundRect(
                    color = style.wallFill.copy(alpha = alpha * 0.55f),
                    topLeft = Offset(wall.x, wall.y),
                    size = Size(wall.width, wall.height),
                    cornerRadius = CornerRadius(4f, 4f),
                )
                drawRoundRect(
                    color = NeonCyan.copy(alpha = alpha),
                    topLeft = Offset(wall.x + 1.5f, wall.y + 1.5f),
                    size = Size(wall.width - 3f, wall.height - 3f),
                    cornerRadius = CornerRadius(4f, 4f),
                    style = Stroke(width = 2.6f),
                )
                // Internal wireframe cross-hatch diagonal
                drawLine(
                    color = NeonCyan.copy(alpha = alpha * 0.38f),
                    start = Offset(wall.left + 6f, wall.top + 6f),
                    end = Offset(wall.right - 6f, wall.bottom - 6f),
                    strokeWidth = 1.4f,
                )
            } else {
                // Bold-lined Recharged architectural walls with glowing biome trim
                drawRoundRect(
                    color = style.wallShadow.copy(alpha = alpha * 0.85f),
                    topLeft = Offset(wall.x + 4f, wall.y + 6f),
                    size = Size(wall.width, wall.height),
                    cornerRadius = CornerRadius(5f, 5f),
                )
                drawRoundRect(
                    color = style.wallFill.copy(alpha = alpha),
                    topLeft = Offset(wall.x, wall.y),
                    size = Size(wall.width, wall.height),
                    cornerRadius = CornerRadius(5f, 5f),
                )
                // Bold ink exterior outline
                drawRoundRect(
                    color = InkOutline.copy(alpha = alpha),
                    topLeft = Offset(wall.x, wall.y),
                    size = Size(wall.width, wall.height),
                    cornerRadius = CornerRadius(5f, 5f),
                    style = Stroke(width = 3.2f),
                )
                // Luminous inner architectural trim (amber-gold / frost silver-cyan / teal / emerald)
                drawRoundRect(
                    color = style.wallTrim.copy(alpha = alpha * 0.82f),
                    topLeft = Offset(wall.x + 3.5f, wall.y + 3.5f),
                    size = Size((wall.width - 7f).coerceAtLeast(2f), (wall.height - 7f).coerceAtLeast(2f)),
                    cornerRadius = CornerRadius(3f, 3f),
                    style = Stroke(width = 2f),
                )
            }
        }
    }

    private fun DrawScope.drawBridgeCorridor(corridor: Rect, animTime: Float, classic2600: Boolean) {
        val pulse = 0.55f + 0.35f * sin(animTime * 6f)
        if (classic2600) {
            drawRect(Color(0xFF9D6BFF), Offset(corridor.left, corridor.top), Size(6f, corridor.height))
            drawRect(Color(0xFF9D6BFF), Offset(corridor.right - 6f, corridor.top), Size(6f, corridor.height))
            return
        }
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    NeonCyan.copy(alpha = 0.08f),
                    NeonCyan.copy(alpha = 0.28f * pulse),
                    NeonCyan.copy(alpha = 0.08f),
                ),
                startY = corridor.top,
                endY = corridor.bottom,
            ),
            topLeft = Offset(corridor.left, corridor.top),
            size = Size(corridor.width, corridor.height),
            cornerRadius = CornerRadius(10f, 10f),
        )
        drawLine(NeonCyan.copy(alpha = 0.9f), Offset(corridor.left + 4f, corridor.top + 6f), Offset(corridor.left + 4f, corridor.bottom - 6f), 4.5f, StrokeCap.Round)
        drawLine(NeonCyan.copy(alpha = 0.9f), Offset(corridor.right - 4f, corridor.top + 6f), Offset(corridor.right - 4f, corridor.bottom - 6f), 4.5f, StrokeCap.Round)
        var ry = corridor.top + 22f
        while (ry < corridor.bottom - 14f) {
            drawLine(Color.White.copy(alpha = 0.45f * pulse), Offset(corridor.left + 8f, ry), Offset(corridor.right - 8f, ry), 2.2f)
            ry += 24f
        }
    }

    private fun DrawScope.drawMagnetTractorBeam(player: PlayerState, animTime: Float) {
        val dir = player.facing.normalized()
        val angleRad = atan2(dir.y, dir.x)
        val halfAngle = 0.65f
        val range = RelicSystem.MAGNET_CONE_RANGE
        val origin = Offset(player.pos.x, player.pos.y)
        val leftTip = Offset(origin.x + cos(angleRad - halfAngle) * range, origin.y + sin(angleRad - halfAngle) * range)
        val rightTip = Offset(origin.x + cos(angleRad + halfAngle) * range, origin.y + sin(angleRad + halfAngle) * range)

        val conePath = Path().apply {
            moveTo(origin.x, origin.y)
            lineTo(leftTip.x, leftTip.y)
            lineTo(rightTip.x, rightTip.y)
            close()
        }
        drawPath(
            path = conePath,
            brush = Brush.radialGradient(
                colors = listOf(NeonCyan.copy(alpha = 0.36f), NeonCyan.copy(alpha = 0.06f)),
                center = origin,
                radius = range,
            ),
        )
        drawPath(conePath, color = NeonCyan.copy(alpha = 0.6f), style = Stroke(width = 2.4f))

        val angleDeg = angleRad * 180f / PI.toFloat()
        for (ring in 0 until 4) {
            val phase = (1f - ((animTime * 1.45f + ring * 0.25f) % 1f))
            val r = 45f + phase * (range - 65f)
            drawArc(
                color = Color(0xFFB3F7FF).copy(alpha = (1f - phase) * 0.78f),
                startAngle = angleDeg - 34f,
                sweepAngle = 68f,
                useCenter = false,
                topLeft = Offset(origin.x - r, origin.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = 3.2f, cap = StrokeCap.Round),
            )
        }
    }

    private fun DrawScope.drawCastleGate(
        gateRect: Rect,
        lockColor: GateLockColor,
        isUnlocked: Boolean,
        animTime: Float,
        classic2600: Boolean,
    ) {
        val gateAccent = when (lockColor) {
            GateLockColor.GOLD -> Color(0xFFF6C445)
            GateLockColor.WHITE -> Color(0xFFD6F4FF)
            GateLockColor.BLACK -> TealBrazier
        }

        drawRoundRect(
            color = Color(0xFF07080C),
            topLeft = Offset(gateRect.x, gateRect.y),
            size = Size(gateRect.width, gateRect.height),
            cornerRadius = CornerRadius(if (classic2600) 0f else 8f, if (classic2600) 0f else 8f),
        )

        if (isUnlocked) {
            val pulse = 0.55f + 0.3f * sin(animTime * 4f)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(gateAccent.copy(alpha = 0.55f * pulse), gateAccent.copy(alpha = 0.1f)),
                    startY = gateRect.top,
                    endY = gateRect.bottom,
                ),
                topLeft = Offset(gateRect.x + 6f, gateRect.y + 4f),
                size = Size(gateRect.width - 12f, gateRect.height - 8f),
                cornerRadius = CornerRadius(6f, 6f),
            )
            for (i in 1..6) {
                val bx = gateRect.x + (gateRect.width / 7f) * i
                drawLine(gateAccent, Offset(bx, gateRect.top), Offset(bx, gateRect.top + 14f), 4f, StrokeCap.Round)
            }
        } else {
            for (i in 1..6) {
                val bx = gateRect.x + (gateRect.width / 7f) * i
                drawLine(gateAccent.copy(alpha = 0.88f), Offset(bx, gateRect.top + 4f), Offset(bx, gateRect.bottom - 4f), 5f, StrokeCap.Round)
            }
            drawLine(gateAccent, Offset(gateRect.left + 8f, gateRect.top + gateRect.height * 0.45f), Offset(gateRect.right - 8f, gateRect.top + gateRect.height * 0.45f), 5f)
            val c = gateRect.center
            drawCircle(InkOutline, 17f, Offset(c.x, c.y))
            drawCircle(gateAccent, 15.5f, Offset(c.x, c.y), style = Stroke(width = 3f))
            drawCircle(gateAccent, 5f, Offset(c.x, c.y - 3f))
            drawLine(gateAccent, Offset(c.x, c.y), Offset(c.x, c.y + 8f), 3.5f, StrokeCap.Round)
        }

        drawRoundRect(
            color = gateAccent,
            topLeft = Offset(gateRect.x, gateRect.y),
            size = Size(gateRect.width, gateRect.height),
            cornerRadius = CornerRadius(if (classic2600) 0f else 8f, if (classic2600) 0f else 8f),
            style = Stroke(width = 3.2f),
        )
    }

    private fun DrawScope.drawSanctuaryAltar(animTime: Float) {
        val center = Offset(480f, 210f)
        val pulse = 0.55f + 0.35f * sin(animTime * 3.2f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFF6C445).copy(alpha = 0.42f * pulse), Color.Transparent),
                center = center,
                radius = 104f,
            ),
            radius = 104f,
            center = center,
        )
        drawCircle(Color(0xFFF6C445).copy(alpha = 0.8f), 48f, center, style = Stroke(width = 3.2f))
        drawCircle(Color(0xFFFFE599).copy(alpha = 0.5f), 34f, center, style = Stroke(width = 1.6f))
    }

    private fun DrawScope.drawDoorwayHints(room: RoomDefinition, style: BiomeStyle, animTime: Float) {
        val alpha = 0.4f + 0.3f * sin(animTime * 3.5f)
        val color = style.accentGlow.copy(alpha = alpha)
        if (room.neighbors.north != null) drawChevron(Offset(480f, 20f), -90f, color)
        if (room.neighbors.south != null || room.gateExitTargetRoom != null) drawChevron(Offset(480f, RoomGraph.WORLD_HEIGHT - 20f), 90f, color)
        if (room.neighbors.east != null) drawChevron(Offset(RoomGraph.WORLD_WIDTH - 20f, 300f), 0f, color)
        if (room.neighbors.west != null) drawChevron(Offset(20f, 300f), 180f, color)
    }

    private fun DrawScope.drawChevron(center: Offset, angleDeg: Float, color: Color) {
        withTransform({ rotate(degrees = angleDeg, pivot = center) }) {
            val path = Path().apply {
                moveTo(center.x - 8f, center.y - 12f)
                lineTo(center.x + 8f, center.y)
                lineTo(center.x - 8f, center.y + 12f)
            }
            drawPath(path, color = color, style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
