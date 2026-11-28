package com.example.adventure.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.adventure.modes.ChallengeData
import com.example.adventure.modes.ChallengeMission
import com.example.adventure.modes.ModeManager
import com.example.adventure.render.SpriteAtlas
import com.example.adventure.types.ArcadeSubMode
import com.example.adventure.types.ChallengeCategory
import com.example.adventure.types.ChallengeMedal
import com.example.adventure.types.FpsMode
import com.example.adventure.types.GameState
import com.example.adventure.types.RelicType
import com.example.adventure.world.SeedRandomizer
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

private enum class HubTab(val label: String) {
    ARCADE("ARCADE"),
    CHALLENGES("CHALLENGES"),
    SEED_COOP("SEED & CO-OP"),
}

@Composable
fun RechargedMainHubOverlay(
    state: GameState,
    onStartArcade: (ArcadeSubMode, String, Boolean) -> Unit,
    onStartChallenge: (String, Boolean) -> Unit,
    onStartSecretBoss: (Boolean) -> Unit,
    onToggleFps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeTab by remember { mutableStateOf(HubTab.ARCADE) }
    var selectedArcadeMode by remember { mutableStateOf(state.arcadeSubMode) }
    var coopEnabled by remember { mutableStateOf(state.coopEnabled) }
    var customSeed by remember { mutableStateOf(state.activeSeedCode.ifBlank { SeedRandomizer.dailySeedCode() }) }
    var selectedCategory by remember { mutableStateOf<ChallengeCategory?>(null) }

    val earnedMedals = state.saveData.challengeMedals.values.count { it != ChallengeMedal.NONE }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        ObsidianVoid.copy(alpha = 0.76f),
                        ObsidianVoid.copy(alpha = 0.95f),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = ObsidianSurface.copy(alpha = 0.95f),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.5.dp, GoldenCrown.copy(alpha = 0.45f)),
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .widthIn(max = 560.dp)
                .heightIn(max = 680.dp),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header: Chalice Crest + Title + Quick FPS & Co-op badges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Canvas(modifier = Modifier.size(48.dp)) {
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(GoldenCrown.copy(alpha = 0.3f), Color.Transparent),
                                center = center,
                                radius = size.minDimension * 0.55f,
                            ),
                        )
                        with(SpriteAtlas) {
                            drawRelicIcon(
                                type = RelicType.CHALICE,
                                center = center,
                                scale = 1.45f,
                                animTime = state.animTime,
                                classic2600Mode = state.crtFilterEnabled,
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.title_main),
                            style = MaterialTheme.typography.headlineSmall,
                            color = GoldenCrown,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("title_heading"),
                        )
                        Text(
                            text = "Medals $earnedMedals/12 · Endless Best Tier ${state.saveData.endlessHighestTier}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // Quick 60/120 FPS Toggle
                    Surface(
                        color = ObsidianCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (state.fpsMode == FpsMode.FPS_120) ElectricCyan else ObsidianBorder,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onToggleFps)
                            .testTag("title_fps_toggle"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Speed,
                                contentDescription = stringResource(R.string.cd_fps_toggle),
                                tint = if (state.fpsMode == FpsMode.FPS_120) ElectricCyan else GoldenCrown,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "${state.fpsMode.targetFps}Hz",
                                style = MaterialTheme.typography.labelMedium,
                                color = HudTextPrimary,
                            )
                        }
                    }
                }

                // Primary Mode Navigation Tabs (Arcade / Challenges / Seed & Co-op)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HubTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Surface(
                            color = if (selected) GoldenCrown else ObsidianCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) GoldenCrown else ObsidianBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { activeTab = tab }
                                .testTag("hub_tab_${tab.name.lowercase()}"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) ObsidianVoid else HudTextPrimary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                // Active Tab Body
                Box(modifier = Modifier.weight(1f, fill = false)) {
                    when (activeTab) {
                        HubTab.ARCADE -> ArcadeModePanel(
                            state = state,
                            selectedMode = selectedArcadeMode,
                            coopEnabled = coopEnabled,
                            onSelectMode = { selectedArcadeMode = it },
                            onToggleCoop = { coopEnabled = !coopEnabled },
                            onLaunch = {
                                val seed = if (selectedArcadeMode == ArcadeSubMode.DAILY_SEED_LEVEL_3) {
                                    SeedRandomizer.dailySeedCode()
                                } else {
                                    ""
                                }
                                onStartArcade(selectedArcadeMode, seed, coopEnabled)
                            },
                        )

                        HubTab.CHALLENGES -> ChallengesPanel(
                            state = state,
                            selectedCategory = selectedCategory,
                            onSelectCategory = { selectedCategory = it },
                            onLaunchMission = { missionId -> onStartChallenge(missionId, coopEnabled) },
                        )

                        HubTab.SEED_COOP -> SeedAndCoopPanel(
                            state = state,
                            customSeed = customSeed,
                            coopEnabled = coopEnabled,
                            onSeedChange = { customSeed = it.uppercase().take(16) },
                            onToggleCoop = { coopEnabled = it },
                            onLaunchSeed = {
                                onStartArcade(ArcadeSubMode.DAILY_SEED_LEVEL_3, customSeed, coopEnabled)
                            },
                            onStartSecretBoss = { onStartSecretBoss(coopEnabled) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArcadeModePanel(
    state: GameState,
    selectedMode: ArcadeSubMode,
    coopEnabled: Boolean,
    onSelectMode: (ArcadeSubMode) -> Unit,
    onToggleCoop: () -> Unit,
    onLaunch: () -> Unit,
) {
    val dailySeed = remember { SeedRandomizer.dailySeedCode() }

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ArcadeSubMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val bestScore = state.saveData.bestScores[mode.name] ?: 0
            val badgeText = when (mode) {
                ArcadeSubMode.DAILY_SEED_LEVEL_3 -> dailySeed
                ArcadeSubMode.ENDLESS_KINGDOM -> "BEST TIER ${state.saveData.endlessHighestTier}"
                else -> if (bestScore > 0) "BEST $bestScore" else "READY"
            }
            val accent = when (mode) {
                ArcadeSubMode.CLASSIC_LEVEL_1 -> GladeEmerald
                ArcadeSubMode.CLASSIC_LEVEL_2 -> GoldenCrown
                ArcadeSubMode.DAILY_SEED_LEVEL_3 -> ElectricCyan
                ArcadeSubMode.ENDLESS_KINGDOM -> MazeViolet
            }

            Surface(
                color = if (selected) accent.copy(alpha = 0.16f) else ObsidianCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else ObsidianBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectMode(mode) }
                    .testTag("arcade_mode_${mode.name.lowercase()}"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = when (mode) {
                            ArcadeSubMode.DAILY_SEED_LEVEL_3 -> Icons.Filled.Today
                            ArcadeSubMode.ENDLESS_KINGDOM -> Icons.Filled.AllInclusive
                            else -> Icons.Filled.EmojiEvents
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = HudTextPrimary,
                        )
                        Text(
                            text = mode.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = HudTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        color = ObsidianSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Quick 1P / 2P Co-op bar + Launch CTA
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onToggleCoop,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (coopEnabled) ElectricCyan else ObsidianBorder),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("quick_coop_toggle"),
            ) {
                Icon(
                    imageVector = if (coopEnabled) Icons.Filled.Group else Icons.Filled.Person,
                    contentDescription = "Toggle 2-Player Local Co-op",
                    tint = if (coopEnabled) ElectricCyan else HudTextSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (coopEnabled) "2P CO-OP" else "1P SOLO",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (coopEnabled) ElectricCyan else HudTextPrimary,
                )
            }

            Button(
                onClick = onLaunch,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldenCrown,
                    contentColor = ObsidianVoid,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("play_arcade_button"),
            ) {
                Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "PLAY ${selectedMode.displayName.uppercase()}",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ChallengesPanel(
    state: GameState,
    selectedCategory: ChallengeCategory?,
    onSelectCategory: (ChallengeCategory?) -> Unit,
    onLaunchMission: (String) -> Unit,
) {
    val filtered = remember(selectedCategory) {
        if (selectedCategory == null) ChallengeData.missions
        else ChallengeData.missions.filter { it.category == selectedCategory }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Category filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CategoryFilterChip(
                label = "All (12)",
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
                tag = "challenge_cat_all",
            )
            ChallengeCategory.entries.forEach { cat ->
                CategoryFilterChip(
                    label = cat.displayName,
                    selected = selectedCategory == cat,
                    onClick = { onSelectCategory(cat) },
                    tag = "challenge_cat_${cat.name.lowercase()}",
                )
            }
        }

        // Scrollable 12-Mission List
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filtered, key = { it.id }) { mission ->
                ChallengeMissionCard(
                    mission = mission,
                    medal = state.saveData.challengeMedals[mission.id] ?: ChallengeMedal.NONE,
                    bestTime = state.saveData.challengeBestTimes[mission.id],
                    onPlay = { onLaunchMission(mission.id) },
                )
            }
        }
    }
}

@Composable
private fun CategoryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        color = if (selected) ElectricCyan.copy(alpha = 0.22f) else ObsidianCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (selected) ElectricCyan else ObsidianBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) ElectricCyan else HudTextSecondary,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ChallengeMissionCard(
    mission: ChallengeMission,
    medal: ChallengeMedal,
    bestTime: Float?,
    onPlay: () -> Unit,
) {
    val medalColor = when (medal) {
        ChallengeMedal.GOLD -> GoldenCrown
        ChallengeMedal.SILVER -> AlabasterSilver
        ChallengeMedal.BRONZE -> Color(0xFFCD7F32)
        ChallengeMedal.NONE -> ObsidianBorder
    }

    Surface(
        color = ObsidianCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (medal != ChallengeMedal.NONE) medalColor.copy(alpha = 0.7f) else ObsidianBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Medal pip
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (medal != ChallengeMedal.NONE) medalColor.copy(alpha = 0.22f) else ObsidianSurface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = medal.displayName,
                    tint = if (medal != ChallengeMedal.NONE) medalColor else HudTextSecondary.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp),
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = mission.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = HudTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "· ${mission.loadoutLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        maxLines = 1,
                    )
                }
                Text(
                    text = mission.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = HudTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val bestStr = bestTime?.let { " · Best ${ModeManager.formatTime(it)}" }.orEmpty()
                Text(
                    text = "Par ${ModeManager.formatTime(mission.parSeconds)} (Gold)$bestStr",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldenCrown,
                )
            }

            Button(
                onClick = onPlay,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldenCrown,
                    contentColor = ObsidianVoid,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(42.dp)
                    .testTag("challenge_play_${mission.id}"),
            ) {
                Text(text = "GO", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun SeedAndCoopPanel(
    state: GameState,
    customSeed: String,
    coopEnabled: Boolean,
    onSeedChange: (String) -> Unit,
    onToggleCoop: (Boolean) -> Unit,
    onLaunchSeed: () -> Unit,
    onStartSecretBoss: () -> Unit,
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Seed Randomizer Card
        Surface(
            color = ObsidianCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "SOLVABLE SEED RANDOMIZER (MULBERRY32 + BFS)",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                )
                Text(
                    text = "Every key, castle gate, and Chalice placement is verified reachable via BFS—zero soft-locks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = HudTextSecondary,
                )

                OutlinedTextField(
                    value = customSeed,
                    onValueChange = onSeedChange,
                    label = { Text("Seed Code") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = HudTextPrimary,
                        unfocusedTextColor = HudTextPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_seed_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onSeedChange(SeedRandomizer.dailySeedCode()) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("seed_daily_button"),
                    ) {
                        Icon(Icons.Filled.Today, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("DAILY", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { onSeedChange(SeedRandomizer.generateRandomSeedCode()) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("seed_random_button"),
                    ) {
                        Icon(Icons.Filled.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("RANDOM", style = MaterialTheme.typography.labelMedium)
                    }
                }

                Button(
                    onClick = onLaunchSeed,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = ObsidianVoid,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("play_seed_button"),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PLAY SEEDED LEVEL 3", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // 2-Player Local Co-op Card
        Surface(
            color = ObsidianCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, if (coopEnabled) GoldenCrown else ObsidianBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "2-PLAYER LOCAL CO-OP",
                            style = MaterialTheme.typography.titleSmall,
                            color = GoldenCrown,
                        )
                        Text(
                            text = "Toss relics toward your partner for a Relay Item Pass (+100)!",
                            style = MaterialTheme.typography.bodySmall,
                            color = HudTextSecondary,
                        )
                    }
                    Switch(
                        checked = coopEnabled,
                        onCheckedChange = onToggleCoop,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianVoid,
                            checkedTrackColor = ElectricCyan,
                        ),
                        modifier = Modifier.testTag("coop_mode_switch"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PlayerControlBadge(
                        title = "P1 · GOLD KNIGHT",
                        keys = "WASD · Space Dash · E Use · Q Pass",
                        accent = GoldenCrown,
                        modifier = Modifier.weight(1f),
                    )
                    PlayerControlBadge(
                        title = "P2 · CYAN KNIGHT",
                        keys = "Arrows · Shift Dash · Enter Use · Bksp Pass",
                        accent = ElectricCyan,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Signature Easter Egg Vault & 3-Phase Evil Magician Secret Boss Card
        val sanctumUnlocked = state.saveData.sanctumUnlocked || state.secretVaultBarrierParted
        val bestBossScore = state.saveData.bestScores["EVIL_MAGICIAN_BOSS"] ?: 0
        Surface(
            color = ObsidianCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.2.dp, MazeViolet.copy(alpha = if (sanctumUnlocked) 0.9f else 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "SECRET VAULT · EVIL MAGICIAN",
                        style = MaterialTheme.typography.titleSmall,
                        color = MazeViolet,
                    )
                    Surface(
                        color = if (sanctumUnlocked) GoldenCrown.copy(alpha = 0.2f) else ObsidianSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (sanctumUnlocked) GoldenCrown else MazeViolet.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = if (bestBossScore > 0) "BEST $bestBossScore" else if (sanctumUnlocked) "SANCTUM OPEN" else "EASTER EGG",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sanctumUnlocked) GoldenCrown else MazeViolet,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    text = "Hideout clue: Retrieve the microscopic 1-pixel Secret Dot from Black Castle's NW dead-end (Bridge or Magnet) & carry it to Emerald Glade's eastern arcane barrier to unlock CRT mode & the Sanctum Gate.",
                    style = MaterialTheme.typography.bodySmall,
                    color = HudTextSecondary,
                )
                Button(
                    onClick = onStartSecretBoss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MazeViolet,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("enter_sanctum_boss_button"),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (sanctumUnlocked) "ENTER OBSIDIAN SANCTUM (BOSS)" else "CHALLENGE EVIL MAGICIAN (3-PHASE BOSS)",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerControlBadge(
    title: String,
    keys: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = MaterialTheme.typography.labelSmall, color = accent)
            Text(text = keys, style = MaterialTheme.typography.labelSmall, color = HudTextSecondary)
        }
    }
}
