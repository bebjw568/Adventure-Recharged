package com.example.adventure.ui

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.adventure.engine.GameViewModel
import com.example.adventure.render.BiomeRenderer
import com.example.adventure.types.FpsMode
import com.example.adventure.types.GamePhase
import com.example.ui.theme.ObsidianVoid

@Composable
fun AdventureScreen(
    gameViewModel: GameViewModel = viewModel(),
) {
    val state by gameViewModel.state.collectAsStateWithLifecycle()
    var showMapOverlay by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Load persistent progress (`adventure_recharged_save_v1`) once on screen entry
    LaunchedEffect(context) {
        gameViewModel.attachContext(context.applicationContext)
    }

    // Pause synth soundtrack cleanly when app moves to background
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> gameViewModel.setAppForeground(true)
                Lifecycle.Event.ON_PAUSE -> gameViewModel.setAppForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Request preferred refresh rate (60Hz vs 120Hz) on supported Android displays
    DisposableEffect(state.fpsMode, context) {
        val window = (context as? Activity)?.window
        if (window != null) {
            val params = window.attributes
            params.preferredRefreshRate = state.fpsMode.targetFps.toFloat()
            window.attributes = params
        }
        onDispose {}
    }

    // Request keyboard focus whenever entering active play
    LaunchedEffect(state.phase, showMapOverlay, state.isPaused) {
        if (state.phase == GamePhase.PLAYING && !showMapOverlay && !state.isPaused) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    // Fixed-timestep 60 Hz logic loop driven by choreographer frames with 60/120 FPS render toggle
    LaunchedEffect(gameViewModel, state.fpsMode) {
        var lastProcessedNanos = 0L
        val minRenderIntervalNs = if (state.fpsMode == FpsMode.FPS_60) 15_500_000L else 0L

        while (true) {
            withFrameNanos { frameNanos ->
                if (lastProcessedNanos == 0L) {
                    lastProcessedNanos = frameNanos
                    return@withFrameNanos
                }
                val elapsedNanos = frameNanos - lastProcessedNanos
                if (elapsedNanos >= minRenderIntervalNs) {
                    val deltaSec = elapsedNanos / 1_000_000_000f
                    lastProcessedNanos = frameNanos
                    gameViewModel.onAnimationFrame(deltaSec)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { keyEvent ->
                if (state.phase == GamePhase.PLAYING && !showMapOverlay && !state.isPaused) {
                    gameViewModel.notifyUserGesture()
                    gameViewModel.inputManager.handleKeyEvent(keyEvent)
                } else {
                    false
                }
            },
    ) {
        // Full-viewport HiDPI 2D Canvas rendered via BiomeRenderer + SpriteAtlas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("game_world_canvas"),
        ) {
            with(BiomeRenderer) {
                renderWorld(state)
            }
        }

        // Active Gameplay Overlays (Crease-safe HUD + Multi-touch Controls + Toast)
        if (state.phase == GamePhase.PLAYING) {
            if (!state.isPaused && !showMapOverlay) {
                TouchControlsOverlay(
                    inputManager = gameViewModel.inputManager,
                    state = state,
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                )
            }

            CreaseSafeHud(
                state = state,
                onToggleFps = { gameViewModel.toggleFpsMode() },
                onCycleAudioVolume = { gameViewModel.cycleAudioVolume() },
                onOpenMap = { showMapOverlay = true },
                onOpenPause = { gameViewModel.togglePause() },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            )

            val activeBoss = state.bossFight?.takeIf { it.active }
            if (activeBoss != null && !state.isPaused && !showMapOverlay) {
                BossHealthBarOverlay(
                    boss = activeBoss,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding(),
                )
            }

            QuestBannerToast(
                message = state.bannerMessage,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, bottom = if (activeBoss != null) 172.dp else 152.dp),
            )
        }

        // Main Mode Hub (Arcade / 12 Challenges / Custom Seed, 2P Co-op & Secret Sanctum Boss)
        if (state.phase == GamePhase.TITLE) {
            RechargedMainHubOverlay(
                state = state,
                onStartArcade = { subMode, seed, coop ->
                    gameViewModel.startArcadeMode(subMode, seed, coop)
                },
                onStartChallenge = { missionId, coop ->
                    gameViewModel.startChallengeMission(missionId, coop)
                },
                onStartSecretBoss = { coop ->
                    gameViewModel.startSecretBossFight(coop)
                },
                onToggleFps = { gameViewModel.toggleFpsMode() },
                modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
            )
        }

        // Pause Menu Overlay (includes Classic 2600 CRT Filter toggle + Dev Toggle & Audio Volume)
        if (state.phase == GamePhase.PLAYING && state.isPaused) {
            PauseMenuOverlay(
                state = state,
                onResume = { gameViewModel.togglePause() },
                onRestart = { gameViewModel.startNewArcadeRun() },
                onToggleCrt = { devOverride -> gameViewModel.toggleCrtFilter(devOverride) },
                onCycleVolume = { gameViewModel.cycleAudioVolume() },
                onReturnToTitle = { gameViewModel.returnToTitle() },
                modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
            )
        }

        // Victory or Game Over Overlay
        if (state.phase == GamePhase.VICTORY || state.phase == GamePhase.GAME_OVER) {
            EndRunOverlay(
                state = state,
                onRestart = { gameViewModel.startNewArcadeRun() },
                onReturnToHub = { gameViewModel.returnToTitle() },
                modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
            )
        }

        // 12-Room Realm Map Modal
        if (showMapOverlay && state.phase == GamePhase.PLAYING && !state.isPaused) {
            RealmMapOverlay(
                state = state,
                onDismiss = { showMapOverlay = false },
                modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
            )
        }
    }
}
