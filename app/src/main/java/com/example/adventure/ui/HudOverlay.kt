package com.example.adventure.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.adventure.render.SpriteAtlas
import com.example.adventure.types.BiomeType
import com.example.adventure.types.BossFightState
import com.example.adventure.types.BossPhase
import com.example.adventure.types.FpsMode
import com.example.adventure.types.GameState
import com.example.adventure.world.RoomGraph
import com.example.ui.theme.AlabasterSilver
import com.example.ui.theme.CrimsonEmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GladeEmerald
import com.example.ui.theme.GoldenCrown
import com.example.ui.theme.HudHeartEmpty
import com.example.ui.theme.HudHeartFull
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.MazeViolet
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface

/**
 * Crease-safe HUD designed for standard phones, tablets, and foldables:
 * - Top-Left: Score, Hearts, 60/120 FPS Toggle, and Mute/Volume button
 * - Top-Right: Room Name, Map Toggle, Pause Menu (CRT filter), and Held Relic Slot
 * - Center vertical seam remains completely clear to avoid foldable crease splits.
 */
@Composable
fun CreaseSafeHud(
    state: GameState,
    onToggleFps: () -> Unit,
    onCycleAudioVolume: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val room = RoomGraph.getRoom(state.currentRoomId)
    val activeBoss = state.bossFight?.takeIf { it.active }
    val roomTitle = if (activeBoss != null) "Obsidian Sanctum" else room.name
    val biomeColor = if (activeBoss != null) {
        MazeViolet
    } else {
        when (room.biome) {
            BiomeType.GOLDEN_CASTLE -> GoldenCrown
            BiomeType.WHITE_CASTLE -> AlabasterSilver
            BiomeType.BLACK_CASTLE -> CrimsonEmber
            BiomeType.INVISIBLE_MAZE -> ElectricCyan
            BiomeType.GLADES -> GladeEmerald
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        // TOP-LEFT ANCHOR: Score, Hearts, FPS Toggle & Mute/Volume Button
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .widthIn(max = 188.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                color = ObsidianSurface.copy(alpha = 0.88f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ObsidianBorder),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.hud_score_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = HudTextSecondary,
                        )
                        Text(
                            text = state.score.toString().padStart(6, '0'),
                            style = MaterialTheme.typography.labelMedium,
                            color = GoldenCrown,
                            modifier = Modifier.testTag("hud_score_value"),
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.testTag("hud_hearts_row"),
                    ) {
                        for (i in 0 until state.player.maxHp) {
                            val filled = i < state.player.hp
                            Icon(
                                imageVector = if (filled) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = stringResource(
                                    if (filled) R.string.cd_heart_full else R.string.cd_heart_empty,
                                ),
                                tint = if (filled) HudHeartFull else HudHeartEmpty,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // FPS Toggle + Mute/Volume Button Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    color = ObsidianCard.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (state.fpsMode == FpsMode.FPS_120) ElectricCyan else ObsidianBorder,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onToggleFps)
                        .testTag("fps_toggle_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = stringResource(R.string.cd_fps_toggle),
                            tint = if (state.fpsMode == FpsMode.FPS_120) ElectricCyan else GoldenCrown,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (state.fpsMode == FpsMode.FPS_120) {
                                "120·${state.measuredFps}"
                            } else {
                                "60·${state.measuredFps}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.fpsMode == FpsMode.FPS_120) ElectricCyan else HudTextPrimary,
                        )
                    }
                }

                // Audio Mute / Volume Toggle Button
                val volIcon = when {
                    state.audioVolume <= 0.05f -> Icons.AutoMirrored.Filled.VolumeOff
                    state.audioVolume < 0.75f -> Icons.AutoMirrored.Filled.VolumeDown
                    else -> Icons.AutoMirrored.Filled.VolumeUp
                }
                val volTint = if (state.audioVolume <= 0.05f) CrimsonEmber else ElectricCyan
                Surface(
                    color = ObsidianCard.copy(alpha = 0.92f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, if (state.audioVolume <= 0.05f) CrimsonEmber.copy(alpha = 0.65f) else ObsidianBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onCycleAudioVolume)
                        .testTag("audio_mute_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = volIcon,
                            contentDescription = if (state.audioVolume <= 0.05f) "Unmute audio" else "Adjust or mute audio volume",
                            tint = volTint,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Compact Mode / Challenge / Sonar Pulse Pill (strictly inside top-left crease-safe anchor)
            val modeBadgeText = when {
                state.activeChallengeId != null -> {
                    val elapsed = com.example.adventure.modes.ModeManager.formatTime(state.elapsedSeconds)
                    val par = state.activeChallengeParSeconds?.let { com.example.adventure.modes.ModeManager.formatTime(it) } ?: "--"
                    "$elapsed / PAR $par"
                }
                state.arcadeSubMode == com.example.adventure.types.ArcadeSubMode.ENDLESS_KINGDOM ->
                    "ENDLESS TIER ${state.endlessTier}"
                state.activeSeedCode.isNotBlank() ->
                    "SEED ${state.activeSeedCode.take(10)}"
                else -> null
            }
            if (modeBadgeText != null || state.sonarPulsesRemaining != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (modeBadgeText != null) {
                        Surface(
                            color = ObsidianCard.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GoldenCrown.copy(alpha = 0.55f)),
                        ) {
                            Text(
                                text = modeBadgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldenCrown,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    state.sonarPulsesRemaining?.let { pulses ->
                        Surface(
                            color = ObsidianCard.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                text = "SONAR x$pulses",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }

        // TOP-RIGHT ANCHOR: Room Name, Map & Pause Buttons, Held Relic Slot
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .widthIn(max = 216.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Surface(
                    color = ObsidianSurface.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, biomeColor.copy(alpha = 0.55f)),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            text = roomTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = HudTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("hud_room_name"),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(biomeColor),
                            )
                            Text(
                                text = if (activeBoss != null) {
                                    "PHASE ${activeBoss.phase.phaseNumber} · BOSS"
                                } else {
                                    stringResource(R.string.hud_rooms_discovered, state.roomsVisited.size)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = HudTextSecondary,
                            )
                        }
                    }
                }

                // Map Button
                Surface(
                    color = ObsidianCard.copy(alpha = 0.92f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenMap)
                        .testTag("map_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Map,
                            contentDescription = stringResource(R.string.cd_world_map),
                            tint = GoldenCrown,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }

                // Pause & Classic 2600 CRT Menu Button
                Surface(
                    color = ObsidianCard.copy(alpha = 0.92f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, if (state.crtFilterEnabled) ElectricCyan else ObsidianBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenPause)
                        .testTag("pause_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = stringResource(R.string.cd_pause_menu),
                            tint = if (state.crtFilterEnabled) ElectricCyan else HudTextPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }

            // Held Relic Slot (supports Dual-Hold secondary badge)
            val held = state.heldRelic
            val secondary = state.secondaryHeldRelic
            Surface(
                color = ObsidianSurface.copy(alpha = 0.9f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = when {
                        state.dualHoldTimer > 0f -> ElectricCyan.copy(alpha = 0.8f)
                        held != null -> GoldenCrown.copy(alpha = 0.7f)
                        else -> ObsidianBorder
                    },
                ),
                modifier = Modifier.testTag("hud_held_relic_slot"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (state.dualHoldTimer > 0f) {
                                "DUAL-HOLD ${state.dualHoldTimer.toInt() + 1}s"
                            } else {
                                stringResource(R.string.hud_held_label)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.dualHoldTimer > 0f) ElectricCyan else HudTextSecondary,
                        )
                        Text(
                            text = held?.type?.displayName ?: stringResource(R.string.hud_empty_slot),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (held != null) GoldenCrown else HudTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianCard)
                            .border(
                                width = 1.dp,
                                color = if (held != null) GoldenCrown.copy(alpha = 0.55f) else ObsidianBorder,
                                shape = RoundedCornerShape(10.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (held != null) {
                            Canvas(modifier = Modifier.size(26.dp)) {
                                with(SpriteAtlas) {
                                    drawRelicIcon(
                                        type = held.type,
                                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                                        scale = size.minDimension / 34f,
                                        animTime = state.animTime,
                                        classic2600Mode = state.crtFilterEnabled,
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x33FFFFFF)),
                            )
                        }
                    }

                    if (state.dualHoldTimer > 0f) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(ObsidianCard)
                                .border(
                                    width = 1.dp,
                                    color = if (secondary != null) ElectricCyan else ObsidianBorder,
                                    shape = RoundedCornerShape(9.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (secondary != null) {
                                Canvas(modifier = Modifier.size(22.dp)) {
                                    with(SpriteAtlas) {
                                        drawRelicIcon(
                                            type = secondary.type,
                                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                                            scale = size.minDimension / 34f,
                                            animTime = state.animTime,
                                            classic2600Mode = state.crtFilterEnabled,
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "+2",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                )
                            }
                        }
                    }
                }
            }

            // Player 2 (Cyan Knight) Held Relic Pill when 2P Local Co-op is enabled
            if (state.player2 != null) {
                val p2Held = state.player2HeldRelic
                Surface(
                    color = ObsidianCard.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                    modifier = Modifier.testTag("hud_p2_held_relic"),
                ) {
                    Text(
                        text = "P2: ${p2Held?.type?.displayName ?: "Empty"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }

            // Compact Active Power-Up Countdown Pills (strictly inside top-right crease-safe column)
            if (state.sonarIlluminateTimer > 0f || state.decoyCube != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.sonarIlluminateTimer > 0f) {
                        Surface(
                            color = ObsidianCard.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                text = "SONAR ${state.sonarIlluminateTimer.toInt() + 1}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    state.decoyCube?.let { decoy ->
                        Surface(
                            color = ObsidianCard.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MazeViolet.copy(alpha = 0.8f)),
                        ) {
                            Text(
                                text = "DECOY ${decoy.remainingTimer.toInt() + 1}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MazeViolet,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuestBannerToast(
    message: String?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        if (message != null) {
            Surface(
                color = ObsidianCard.copy(alpha = 0.92f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GoldenCrown.copy(alpha = 0.65f)),
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/**
 * Dramatic bottom-edge Boss Health Bar engineered to remain 100% crease-safe on foldables:
 * splits Phase Name + Objective Hint on the left wing and the 9-pip Boss HP Bar + Shield status
 * on the right wing, leaving the vertical center fold seam unobstructed.
 */
@Composable
fun BossHealthBarOverlay(
    boss: BossFightState,
    modifier: Modifier = Modifier,
) {
    val phaseHint = when (boss.phase) {
        BossPhase.PHASE_1_ARCANE_VAULT ->
            if (boss.shieldActive) "Hold Gold Key to scare Yorgle into shield" else "Shield broken! Strike with Sword!"
        BossPhase.PHASE_2_FRACTURED_LABYRINTH ->
            if (boss.shieldActive) "Bridge chasm & Magnet the orbiting White Key" else "Seal broken! Cross & strike with Sword!"
        BossPhase.PHASE_3_CHALICE_RESONANCE ->
            if (boss.chaliceDropped) "Grab Chalice & Dash-Reflect dark barrage!" else "Evade dragons & await Chalice surge!"
        BossPhase.DEFEATED -> "The Evil Magician is defeated!"
    }
    val statusLabel = when {
        boss.phase == BossPhase.PHASE_3_CHALICE_RESONANCE -> "REFLECT!"
        boss.shieldActive -> "SHIELDED"
        else -> "VULNERABLE"
    }
    val statusColor = when {
        boss.phase == BossPhase.PHASE_3_CHALICE_RESONANCE -> ElectricCyan
        boss.shieldActive -> MazeViolet
        else -> GoldenCrown
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("boss_health_bar"),
        verticalAlignment = Alignment.Bottom,
    ) {
        // Left wing: Evil Magician Title, Phase Name & Tactical Relic Hint
        Surface(
            color = ObsidianSurface.copy(alpha = 0.92f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.2.dp, MazeViolet.copy(alpha = 0.72f)),
            modifier = Modifier.weight(1f),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "EVIL MAGICIAN",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldenCrown,
                        maxLines = 1,
                    )
                    Text(
                        text = "· ${boss.phase.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MazeViolet,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = phaseHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = HudTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Open center channel across foldable vertical crease
        Spacer(modifier = Modifier.width(36.dp))

        // Right wing: 9-Pip Segmented Boss HP Bar + Shield/Reflect Status Pill
        Surface(
            color = ObsidianSurface.copy(alpha = 0.92f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.2.dp, statusColor.copy(alpha = 0.78f)),
            modifier = Modifier.weight(1f),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                    )
                    Text(
                        text = "HP ${boss.bossHp}/${boss.bossMaxHp}",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldenCrown,
                        modifier = Modifier.testTag("boss_hp_text"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    for (pip in 1..boss.bossMaxHp) {
                        val filled = pip <= boss.bossHp
                        val pipColor = when {
                            !filled -> Color(0xFF211730)
                            pip <= 3 -> CrimsonEmber
                            pip <= 6 -> MazeViolet
                            else -> GoldenCrown
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(pipColor)
                                .border(
                                    width = 0.8.dp,
                                    color = if (filled) Color.White.copy(alpha = 0.35f) else ObsidianBorder,
                                    shape = RoundedCornerShape(3.dp),
                                ),
                        )
                    }
                }
            }
        }
    }
}
