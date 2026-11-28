package com.example.adventure.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.adventure.types.GameState
import com.example.ui.theme.CrimsonEmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoldenCrown
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.MazeViolet
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid

@Composable
fun PauseMenuOverlay(
    state: GameState,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onToggleCrt: (devOverride: Boolean) -> Unit,
    onCycleVolume: () -> Unit,
    onReturnToTitle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onResume)

    val volLabel = when {
        state.audioVolume <= 0.05f -> "MUTED (0%)"
        state.audioVolume < 0.75f -> "SYNTH AUDIO (50%)"
        else -> "SYNTH AUDIO (100%)"
    }
    val volIcon = when {
        state.audioVolume <= 0.05f -> Icons.AutoMirrored.Filled.VolumeOff
        state.audioVolume < 0.75f -> Icons.AutoMirrored.Filled.VolumeDown
        else -> Icons.AutoMirrored.Filled.VolumeUp
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid.copy(alpha = 0.84f))
            .clickable(onClick = onResume),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = ObsidianSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.5.dp, GoldenCrown.copy(alpha = 0.5f)),
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 420.dp)
                .clickable(enabled = false) {},
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "PAUSED",
                    style = MaterialTheme.typography.headlineSmall,
                    color = GoldenCrown,
                )

                // Classic 2600 CRT Filter Card (selectable once unlocked OR testable anytime via Dev Toggle)
                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        if (state.crtFilterEnabled) ElectricCyan else ObsidianBorder,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tv,
                                    contentDescription = null,
                                    tint = if (state.crtFilterEnabled) ElectricCyan else GoldenCrown,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column {
                                    Text(
                                        text = "Classic 2600 CRT Filter",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = HudTextPrimary,
                                    )
                                    Text(
                                        text = if (state.crtFilterUnlocked) {
                                            "Blocky 1980 Atari sprites + CRT scanlines"
                                        } else {
                                            "Unlocks on Victory / Secret Dot (or use Dev Toggle)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = HudTextSecondary,
                                    )
                                }
                            }

                            Switch(
                                checked = state.crtFilterEnabled,
                                onCheckedChange = { onToggleCrt(true) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianVoid,
                                    checkedTrackColor = ElectricCyan,
                                ),
                                modifier = Modifier.testTag("crt_filter_switch"),
                            )
                        }

                        if (!state.crtFilterUnlocked) {
                            Surface(
                                color = MazeViolet.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MazeViolet.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggleCrt(true) }
                                    .testTag("crt_dev_toggle"),
                            ) {
                                Text(
                                    text = "DEV PREVIEW: ENABLE CLASSIC 2600 CRT MODE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                // Synth Audio Volume Selector
                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onCycleVolume)
                        .testTag("pause_volume_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = volIcon,
                                contentDescription = null,
                                tint = if (state.audioVolume <= 0.05f) CrimsonEmber else ElectricCyan,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = volLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = HudTextPrimary,
                            )
                        }
                        Text(
                            text = "TAP TO CYCLE",
                            style = MaterialTheme.typography.labelSmall,
                            color = HudTextSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldenCrown,
                        contentColor = ObsidianVoid,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("resume_button"),
                ) {
                    Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.resume_arcade), style = MaterialTheme.typography.labelLarge)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onRestart,
                        border = BorderStroke(1.dp, ObsidianBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pause_restart_button"),
                    ) {
                        Icon(imageVector = Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "RESTART", style = MaterialTheme.typography.labelMedium)
                    }

                    OutlinedButton(
                        onClick = onReturnToTitle,
                        border = BorderStroke(1.dp, ObsidianBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pause_title_button"),
                    ) {
                        Icon(imageVector = Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "TITLE", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
