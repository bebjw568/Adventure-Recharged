package com.example.adventure.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.adventure.render.SpriteAtlas
import com.example.adventure.types.BiomeType
import com.example.adventure.types.FpsMode
import com.example.adventure.types.GamePhase
import com.example.adventure.types.GameState
import com.example.adventure.types.RelicType
import com.example.adventure.types.RoomId
import com.example.adventure.world.RoomGraph
import com.example.ui.theme.AlabasterSilver
import com.example.ui.theme.CrimsonEmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GladeEmerald
import com.example.ui.theme.GoldenCrown
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.MazeViolet
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TitleScreenOverlay(
    state: GameState,
    onPlayArcade: () -> Unit,
    onToggleFps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        ObsidianVoid.copy(alpha = 0.72f),
                        ObsidianVoid.copy(alpha = 0.94f),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = ObsidianSurface.copy(alpha = 0.94f),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.5.dp, GoldenCrown.copy(alpha = 0.45f)),
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 460.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Procedural vector crest (Enchanted Chalice)
                Canvas(modifier = Modifier.size(72.dp)) {
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(GoldenCrown.copy(alpha = 0.28f), Color.Transparent),
                            center = center,
                            radius = size.minDimension * 0.52f,
                        ),
                    )
                    with(SpriteAtlas) {
                        drawRelicIcon(
                            type = RelicType.CHALICE,
                            center = center,
                            scale = 2.0f,
                            animTime = state.animTime,
                            classic2600Mode = state.crtFilterEnabled,
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.title_main),
                    style = MaterialTheme.typography.displayMedium,
                    color = GoldenCrown,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("title_heading"),
                )

                Text(
                    text = stringResource(R.string.title_subtitle),
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = "Unlock the three castles, chart the sonar-veiled labyrinth, and return the Enchanted Chalice to the Golden Sanctuary.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextSecondary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Primary CTA
                Button(
                    onClick = onPlayArcade,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldenCrown,
                        contentColor = ObsidianVoid,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("play_arcade_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.play_arcade),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                // 60 / 120 FPS Toggle
                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        1.dp,
                        if (state.fpsMode == FpsMode.FPS_120) ElectricCyan else ObsidianBorder,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onToggleFps)
                        .testTag("title_fps_toggle"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = stringResource(R.string.cd_fps_toggle),
                            tint = if (state.fpsMode == FpsMode.FPS_120) ElectricCyan else GoldenCrown,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (state.fpsMode == FpsMode.FPS_120) "RENDER: 120 FPS (60 Hz LOGIC)" else "RENDER: 60 FPS (60 Hz LOGIC)",
                            style = MaterialTheme.typography.labelMedium,
                            color = HudTextPrimary,
                        )
                    }
                }

                // Compact control guide chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ControlChip("WASD / STICK", "Move")
                    ControlChip("SPACE / DASH", "i-Frame Dash")
                    ControlChip("E / USE", "Sonar & Parry")
                    ControlChip("Q / DROP", "Toss / Grab")
                }
            }
        }
    }
}

@Composable
private fun ControlChip(key: String, action: String) {
    Surface(
        color = ObsidianCard.copy(alpha = 0.85f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, ObsidianBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = key,
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan,
            )
            Text(
                text = action,
                style = MaterialTheme.typography.labelSmall,
                color = HudTextSecondary,
            )
        }
    }
}

@Composable
fun EndRunOverlay(
    state: GameState,
    onRestart: () -> Unit,
    onReturnToHub: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isVictory = state.phase == GamePhase.VICTORY
    val accent = if (isVictory) GoldenCrown else CrimsonEmber
    val minutes = (state.elapsedSeconds / 60f).toInt()
    val seconds = (state.elapsedSeconds % 60f).toInt()
    val formattedTime = "%02d:%02d".format(minutes, seconds)
    val medal = state.challengeMedalEarned

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid.copy(alpha = 0.84f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = ObsidianSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 440.dp),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val isBossVictory = isVictory && state.bossDefeated
                val isBossDefeat = !isVictory && state.bossFight != null

                if (isBossVictory) {
                    Canvas(modifier = Modifier.size(64.dp)) {
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(GoldenCrown.copy(alpha = 0.35f), MazeViolet.copy(alpha = 0.16f), Color.Transparent),
                                center = center,
                                radius = size.minDimension * 0.54f,
                            ),
                        )
                        with(SpriteAtlas) {
                            drawRelicIcon(
                                type = RelicType.CHALICE,
                                center = center,
                                scale = 1.85f,
                                animTime = state.animTime,
                                classic2600Mode = state.crtFilterEnabled,
                            )
                        }
                    }
                }

                Text(
                    text = when {
                        isBossVictory -> "EVIL MAGICIAN VANQUISHED!"
                        isBossDefeat -> "SANCTUM FALLEN"
                        state.activeChallengeTitle != null ->
                            if (isVictory) "${state.activeChallengeTitle.uppercase()} CLEARED" else "${state.activeChallengeTitle.uppercase()} FAILED"
                        else -> stringResource(if (isVictory) R.string.victory_heading else R.string.gameover_heading)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = accent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("end_run_heading"),
                )
                Text(
                    text = when {
                        isBossVictory -> "All three Sanctum trials conquered with every classic Adventure relic!"
                        isBossDefeat -> "The Evil Magician's arcane storm overwhelmed you. Claim the pedestal relics and strike back!"
                        state.activeChallengeParSeconds != null && isVictory ->
                            "Par ${com.example.adventure.modes.ModeManager.formatTime(state.activeChallengeParSeconds)} · Completed in $formattedTime"
                        else -> stringResource(if (isVictory) R.string.victory_subtitle else R.string.gameover_subtitle)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextSecondary,
                    textAlign = TextAlign.Center,
                )

                // Earned Challenge Medal Banner
                if (isVictory && medal != null && medal != com.example.adventure.types.ChallengeMedal.NONE) {
                    val medalColor = when (medal) {
                        com.example.adventure.types.ChallengeMedal.GOLD -> GoldenCrown
                        com.example.adventure.types.ChallengeMedal.SILVER -> AlabasterSilver
                        else -> Color(0xFFCD7F32)
                    }
                    Surface(
                        color = medalColor.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, medalColor),
                    ) {
                        Text(
                            text = "${medal.displayName.uppercase()} MEDAL EARNED!",
                            style = MaterialTheme.typography.titleMedium,
                            color = medalColor,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        )
                    }
                }

                // Run Stats Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    StatBadge("SCORE", state.score.toString(), GoldenCrown)
                    StatBadge("TIME", formattedTime, ElectricCyan)
                    when {
                        isBossVictory -> StatBadge("PHASES", "3/3", MazeViolet)
                        isBossDefeat -> StatBadge("PHASE", "${state.bossFight?.phase?.phaseNumber ?: 1}/3", MazeViolet)
                        state.arcadeSubMode == com.example.adventure.types.ArcadeSubMode.ENDLESS_KINGDOM && state.activeChallengeId == null ->
                            StatBadge("TIER", "${state.endlessTier}", MazeViolet)
                        else -> StatBadge("ROOMS", "${state.roomsVisited.size}/12", GladeEmerald)
                    }
                }

                if (state.secretFound || isBossVictory) {
                    Surface(
                        color = MazeViolet.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MazeViolet),
                    ) {
                        Text(
                            text = if (isBossVictory) {
                                "SANCTUM MASTERED · CLASSIC 2600 CRT UNLOCKED"
                            } else {
                                "CREATOR'S SECRET DOT DISCOVERED"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = GoldenCrown,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                Button(
                    onClick = onRestart,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = ObsidianVoid,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("restart_arcade_button"),
                ) {
                    Icon(imageVector = Icons.Filled.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isBossVictory -> "REMATCH EVIL MAGICIAN"
                            isBossDefeat -> "RETRY SANCTUM BOSS"
                            else -> stringResource(if (isVictory) R.string.play_again else R.string.retry_quest)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                androidx.compose.material3.OutlinedButton(
                    onClick = onReturnToHub,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("return_to_hub_button"),
                ) {
                    Text(
                        text = "MODE HUB & CHALLENGES",
                        style = MaterialTheme.typography.labelLarge,
                        color = HudTextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBadge(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = HudTextSecondary)
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = valueColor)
    }
}

@Composable
fun RealmMapOverlay(
    state: GameState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)

    val gridRows: List<List<RoomId?>> = listOf(
        listOf(RoomId.BLACK_CASTLE_CATACOMBS, RoomId.WHITE_CASTLE_HALL, RoomId.GOLDEN_CASTLE_INTERIOR, null, null),
        listOf(RoomId.BLACK_CASTLE_COURTYARD, RoomId.WHITE_CASTLE_COURTYARD, RoomId.GOLDEN_CASTLE_COURTYARD, RoomId.INVISIBLE_MAZE_NW, RoomId.INVISIBLE_MAZE_NE),
        listOf(null, RoomId.KINGDOM_GLADE_SOUTH, RoomId.KINGDOM_GLADE_NORTH, RoomId.INVISIBLE_MAZE_SW, RoomId.INVISIBLE_MAZE_SE),
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid.copy(alpha = 0.86f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = ObsidianSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, GoldenCrown.copy(alpha = 0.45f)),
            modifier = Modifier
                .padding(20.dp)
                .widthIn(max = 520.dp)
                .clickable(enabled = false) {},
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "12-ROOM REALM ATLAS",
                            style = MaterialTheme.typography.headlineSmall,
                            color = GoldenCrown,
                        )
                        Text(
                            text = "Discovered ${state.roomsVisited.size} of 12 rooms · Maze edges loop non-Euclidean",
                            style = MaterialTheme.typography.labelSmall,
                            color = HudTextSecondary,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_map_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close map",
                            tint = HudTextPrimary,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (row in gridRows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (roomId in row) {
                                if (roomId == null) {
                                    Spacer(modifier = Modifier.weight(1f))
                                } else {
                                    val def = RoomGraph.getRoom(roomId)
                                    val visited = roomId in state.roomsVisited
                                    val isCurrent = roomId == state.currentRoomId
                                    val accent = when (def.biome) {
                                        BiomeType.GOLDEN_CASTLE -> GoldenCrown
                                        BiomeType.WHITE_CASTLE -> AlabasterSilver
                                        BiomeType.BLACK_CASTLE -> CrimsonEmber
                                        BiomeType.INVISIBLE_MAZE -> MazeViolet
                                        BiomeType.GLADES -> GladeEmerald
                                    }
                                    Surface(
                                        color = when {
                                            isCurrent -> accent.copy(alpha = 0.28f)
                                            visited -> ObsidianCard
                                            else -> ObsidianVoid.copy(alpha = 0.65f)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            width = if (isCurrent) 2.dp else 1.dp,
                                            color = if (isCurrent) ElectricCyan else if (visited) accent.copy(alpha = 0.55f) else ObsidianBorder,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(54.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(4.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = if (visited) shortRoomLabel(roomId) else "???",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isCurrent) Color.White else if (visited) accent else HudTextSecondary,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                            )
                                            if (isCurrent) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(ElectricCyan),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun shortRoomLabel(roomId: RoomId): String = when (roomId) {
    RoomId.GOLDEN_CASTLE_COURTYARD -> "Gold\nCourt"
    RoomId.GOLDEN_CASTLE_INTERIOR -> "Gold\nSanct."
    RoomId.WHITE_CASTLE_COURTYARD -> "White\nCourt"
    RoomId.WHITE_CASTLE_HALL -> "White\nHall"
    RoomId.BLACK_CASTLE_COURTYARD -> "Black\nCourt"
    RoomId.BLACK_CASTLE_CATACOMBS -> "Black\nCrypt"
    RoomId.KINGDOM_GLADE_NORTH -> "Emerald\nGlade"
    RoomId.KINGDOM_GLADE_SOUTH -> "Cross-\nroads"
    RoomId.INVISIBLE_MAZE_NW -> "Maze\nI (NW)"
    RoomId.INVISIBLE_MAZE_NE -> "Maze\nII (NE)"
    RoomId.INVISIBLE_MAZE_SW -> "Maze\nIII (SW)"
    RoomId.INVISIBLE_MAZE_SE -> "Maze\nIV (SE)"
}
