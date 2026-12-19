package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.game.ArenaCombatant
import com.example.game.ArenaPhase
import com.example.game.BattleArenaState
import com.example.game.LootKind
import com.example.game.WORLD_SIZE
import com.example.i18n.LocalKuroganeStrings
import com.example.model.AppLanguage
import com.example.model.ControlElementId
import com.example.model.CustomControlsConfig
import com.example.model.GameAspectMode
import com.example.model.GraphicsPreset
import com.example.model.HudControlTransform
import com.example.model.MatchRoom
import com.example.model.VoiceSignal
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonSignal
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.SafeGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun ArenaCanvasScreen(
    arenaState: BattleArenaState?,
    activeRoom: MatchRoom?,
    controlsConfig: CustomControlsConfig,
    graphicsPreset: GraphicsPreset,
    aspectMode: GameAspectMode,
    voiceSignals: List<VoiceSignal>,
    isMicTransmitting: Boolean,
    speakingLevel: Float,
    voiceChannel: String,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onCycleAspectMode: () -> Unit,
    onStepFrame: (dt: Float, mx: Float, my: Float, ax: Float, ay: Float, firing: Boolean, ads: Boolean) -> Unit,
    onReload: () -> Unit,
    onHealPlate: () -> Unit,
    onDash: () -> Unit,
    onPing: (type: String, calloutKey: String) -> Unit,
    onStartVoicePtt: () -> Unit,
    onStopVoicePtt: () -> Unit,
    onExitToLobby: () -> Unit,
    onRedeploy: () -> Unit
) {
    val strings = LocalKuroganeStrings.current
    val haptics = LocalHapticFeedback.current

    BackHandler { onExitToLobby() }

    var moveVecX by remember { mutableFloatStateOf(0f) }
    var moveVecY by remember { mutableFloatStateOf(0f) }
    var aimVecX by remember { mutableFloatStateOf(0f) }
    var aimVecY by remember { mutableFloatStateOf(0f) }
    var isFiring by remember { mutableStateOf(false) }
    var isAds by remember { mutableStateOf(false) }
    var fpsCounter by remember { mutableStateOf(60) }

    // 60fps simulation frame loop
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        var frames = 0
        var accSec = 0f
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos == 0L) {
                    lastNanos = nanos
                    return@withFrameNanos
                }
                val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                lastNanos = nanos
                frames++
                accSec += dt
                if (accSec >= 0.5f) {
                    fpsCounter = (frames / accSec).roundToInt().coerceIn(24, 120)
                    frames = 0
                    accSec = 0f
                }
                onStepFrame(dt, moveVecX, moveVecY, aimVecX, aimVecY, isFiring, isAds)
            }
        }
    }

    val state = arenaState ?: return
    val local = state.localPlayer

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF04060B))
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        val ratio = aspectMode.ratio
        val viewportModifier = if (ratio != null) {
            val availW = maxWidth
            val availH = maxHeight
            val (targetW, targetH) = if (availW / availH > ratio) {
                (availH * ratio) to availH
            } else {
                availW to (availW / ratio)
            }
            Modifier
                .size(targetW, targetH)
                .clip(RoundedCornerShape(14.dp))
                .border(
                    BorderStroke(1.5.dp, ElectricCyan.copy(alpha = 0.55f)),
                    RoundedCornerShape(14.dp)
                )
        } else {
            Modifier.fillMaxSize()
        }

        BoxWithConstraints(
            modifier = viewportModifier.background(VoidObsidian)
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }
            val compactHeight = maxHeight < 520.dp
            val compactWidth = maxWidth < 360.dp

            // High-Level Graphics 2.5D Battle Royale Canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawBattleArena(
                    state = state,
                    graphicsPreset = graphicsPreset,
                    canvasW = size.width,
                    canvasH = size.height
                )
            }

            // Top Tactical HUD Bar (Alive, Kills, FPS, Aspect Toggle, Radar Mini-Map)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = GlassPanel,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, SteelBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HudMetricBadge(strings.aliveLabel, "${state.aliveCount}", ElectricCyan)
                                HudMetricBadge(strings.killsLabel, "${local?.kills ?: 0}", CrimsonSignal)
                                HudMetricBadge("FPS", "$fpsCounter", SafeGreen)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onCycleAspectMode)
                                .testTag("arena_aspect_toggle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = GlassPanel,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f))
                            ) {
                                Text(
                                    text = aspectMode.badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = onExitToLobby,
                            modifier = Modifier.testTag("arena_exit_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                contentDescription = "Exit Match",
                                tint = TextSecondary
                            )
                        }
                    }

                // Active Cross-Server & Voice Comms Feed
                val latestSignal = voiceSignals.firstOrNull()
                if (latestSignal != null || isMicTransmitting) {
                    Surface(
                        color = GlassPanel,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isMicTransmitting) SafeGreen else ElectricCyan.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isMicTransmitting) Icons.Rounded.Mic else Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = if (isMicTransmitting) SafeGreen else ElectricCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            val label = if (isMicTransmitting) {
                                "${local?.callsign.orEmpty()} • ${(speakingLevel * 100).roundToInt()}%"
                            } else {
                                "[${latestSignal?.originRegion}] ${latestSignal?.senderCallsign}: ${strings.calloutText(latestSignal?.calloutKey.orEmpty())}"
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                    }
                }

                // Kill feed
                state.killFeed.takeLast(2).forEach { entry ->
                    Surface(
                        color = VoidObsidian.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, CrimsonSignal.copy(alpha = 0.45f))
                    ) {
                        val weaponLabel = if (strings.language == AppLanguage.JA) entry.weaponNameJa else entry.weaponNameEn
                        Text(
                            text = "${entry.killerName} ⚡ ${entry.victimName} [$weaponLabel]",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Interactive Radar Mini-Map
            MiniRadarMap(
                state = state,
                roomCode = activeRoom?.roomCode ?: "MESH",
                modifier = Modifier.size(if (compactHeight) 82.dp else 100.dp)
            )
        }

        // Outside Safe Zone Warning Banner
        if (state.localOutsideZone && state.phase == ArenaPhase.COMBAT) {
            Surface(
                color = CrimsonSignal.copy(alpha = 0.86f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp)
            ) {
                Text(
                    text = strings.outsideZoneWarning,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Drop Pod Descent Overlay
        if (state.phase == ArenaPhase.DROPPING) {
            val altMeters = ((1f - state.dropProgress) * 1200f).roundToInt()
            Surface(
                color = GlassPanel,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ElectricCyan),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = strings.dropPodInbound,
                        style = MaterialTheme.typography.titleLarge,
                        color = ElectricCyan
                    )
                    Text(
                        text = "${altMeters}m • ${strings.tapMapToDrop}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
            }
        }

        // Bottom Center Vitals & Equipped Weapon Bar
        if (local != null && state.phase != ArenaPhase.FINISHED) {
            Surface(
                color = GlassPanel,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SteelBorder),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .width(if (compactWidth || compactHeight) 172.dp else 224.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.weaponName(local.weapon),
                            style = MaterialTheme.typography.labelLarge,
                            color = local.weapon.rarity.color
                        )
                        Text(
                            text = "${local.ammoInMag}/${local.weapon.magSize}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (local.ammoInMag <= 4) CrimsonSignal else TextPrimary
                        )
                    }
                    if (state.localReloadProgress > 0f) {
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { state.localReloadProgress },
                            color = AmberGold,
                            trackColor = VoidObsidian,
                            modifier = Modifier.fillMaxWidth().height(4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    // Shield Bar
                    LinearProgressIndicator(
                        progress = { (local.shield / local.maxShield).coerceIn(0f, 1f) },
                        color = ElectricCyan,
                        trackColor = VoidObsidian,
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    // HP Bar
                    LinearProgressIndicator(
                        progress = { (local.hp / local.maxHp).coerceIn(0f, 1f) },
                        color = if (local.hp > 35f) SafeGreen else CrimsonSignal,
                        trackColor = VoidObsidian,
                        modifier = Modifier.fillMaxWidth().height(7.dp)
                    )
                }
            }
        }

        // Custom-Positioned Combat Controls (Driven 100% by user's CustomControlsConfig!)
        if (state.phase == ArenaPhase.COMBAT) {
            val elements = controlsConfig.elements
            val stickScaleFactor = if (compactHeight) 0.82f else 1.0f

            // 1. Move Virtual Joystick
            val moveTransform = elements[ControlElementId.MOVE_STICK] ?: HudControlTransform(0.16f, 0.74f)
            PositionedControlSlot(moveTransform, widthPx, heightPx) {
                VirtualJoystick(
                    label = strings.moveShort,
                    accentColor = ElectricCyan,
                    baseSizeDp = 110f * moveTransform.scale * stickScaleFactor,
                    onVectorChanged = { x, y ->
                        moveVecX = x
                        moveVecY = y
                    }
                )
            }

            // 2. Aim & Fire Virtual Joystick
            val fireTransform = elements[ControlElementId.FIRE_STICK] ?: HudControlTransform(0.84f, 0.72f)
            PositionedControlSlot(fireTransform, widthPx, heightPx) {
                VirtualJoystick(
                    label = strings.fireShort,
                    accentColor = CrimsonSignal,
                    baseSizeDp = 114f * fireTransform.scale * stickScaleFactor,
                    onVectorChanged = { x, y ->
                        aimVecX = x
                        aimVecY = y
                        val active = hypot(x, y) > 0.16f
                        if (active && !isFiring) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        isFiring = active
                    }
                )
            }

            // 3. ADS Scope Toggle
            val adsTransform = elements[ControlElementId.ADS_BUTTON] ?: HudControlTransform(0.73f, 0.62f)
            PositionedControlSlot(adsTransform, widthPx, heightPx) {
                TacticalActionButton(
                    label = strings.adsShort,
                    icon = Icons.Rounded.CenterFocusStrong,
                    accent = if (isAds) AmberGold else ElectricCyan,
                    active = isAds,
                    scale = adsTransform.scale,
                    testTag = "hud_ads_button",
                    onClick = { isAds = !isAds }
                )
            }

            // 4. Reload Button
            val reloadTransform = elements[ControlElementId.RELOAD_BUTTON] ?: HudControlTransform(0.90f, 0.50f)
            PositionedControlSlot(reloadTransform, widthPx, heightPx) {
                TacticalActionButton(
                    label = strings.reloadShort,
                    icon = Icons.Rounded.Refresh,
                    accent = TextPrimary,
                    active = false,
                    scale = reloadTransform.scale,
                    testTag = "hud_reload_button",
                    onClick = onReload
                )
            }

            // 5. Armor Plate / Heal Button
            val healTransform = elements[ControlElementId.HEAL_BUTTON] ?: HudControlTransform(0.12f, 0.48f)
            PositionedControlSlot(healTransform, widthPx, heightPx) {
                TacticalActionButton(
                    label = "${strings.healShort}(${local?.plates ?: 0})",
                    icon = Icons.Rounded.Shield,
                    accent = ElectricCyan,
                    active = false,
                    scale = healTransform.scale,
                    testTag = "hud_heal_button",
                    onClick = onHealPlate
                )
            }

            // 6. Tactical Dash Button
            val dashTransform = elements[ControlElementId.DASH_BUTTON] ?: HudControlTransform(0.76f, 0.84f)
            val dashReady = (local?.dashCooldownUntilMs ?: 0L) <= state.elapsedMs
            PositionedControlSlot(dashTransform, widthPx, heightPx) {
                TacticalActionButton(
                    label = strings.dashShort,
                    icon = Icons.Rounded.Bolt,
                    accent = if (dashReady) SafeGreen else TextSecondary,
                    active = dashReady,
                    scale = dashTransform.scale,
                    testTag = "hud_dash_button",
                    onClick = {
                        if (dashReady) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDash()
                        }
                    }
                )
            }

            // 7. Voice Push-to-Talk Button
            val pttTransform = elements[ControlElementId.VOICE_PTT_BUTTON] ?: HudControlTransform(0.24f, 0.48f)
            PositionedControlSlot(pttTransform, widthPx, heightPx) {
                Surface(
                    color = if (isMicTransmitting) SafeGreen.copy(alpha = 0.30f) else GlassPanel,
                    shape = CircleShape,
                    border = BorderStroke(
                        1.5.dp,
                        when {
                            voiceChannel == "muted" -> SteelBorder
                            isMicTransmitting -> SafeGreen
                            else -> ElectricCyan
                        }
                    ),
                    modifier = Modifier
                        .size((52f * pttTransform.scale).coerceAtLeast(48f).dp)
                        .pointerInput(hasMicPermission) {
                            detectTapGestures(
                                onPress = {
                                    if (!hasMicPermission) {
                                        onRequestMicPermission()
                                        return@detectTapGestures
                                    }
                                    onStartVoicePtt()
                                    tryAwaitRelease()
                                    onStopVoicePtt()
                                }
                            )
                        }
                        .testTag("hud_ptt_button")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (voiceChannel == "muted") Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = strings.pttShort,
                            tint = if (isMicTransmitting) SafeGreen else TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.pttShort,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary
                        )
                    }
                }
            }

            // 8. Quick Tactical Ping Button
            val pingTransform = elements[ControlElementId.PING_BUTTON] ?: HudControlTransform(0.88f, 0.34f)
            PositionedControlSlot(pingTransform, widthPx, heightPx) {
                TacticalActionButton(
                    label = strings.pingShort,
                    icon = Icons.Rounded.Flag,
                    accent = AmberGold,
                    active = false,
                    scale = pingTransform.scale,
                    testTag = "hud_ping_button",
                    onClick = { onPing("enemy", "enemy_spotted") }
                )
            }
        }

        // Match Summary Overlay (Victory Royale / Eliminated)
        if (state.phase == ArenaPhase.FINISHED) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VoidObsidian.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = TacticalSlate,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(2.dp, if (state.didWin) AmberGold else CrimsonSignal),
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (state.didWin) strings.victoryTitle else strings.eliminatedTitle,
                            style = MaterialTheme.typography.headlineLarge,
                            color = if (state.didWin) AmberGold else CrimsonSignal,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            HudMetricBadge(strings.placementLabel, "#${state.placement}", AmberGold)
                            HudMetricBadge(strings.killsLabel, "${local?.kills ?: 0}", ElectricCyan)
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = onExitToLobby,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("match_return_lobby_button")
                            ) {
                                Text(strings.returnToLobby, style = MaterialTheme.typography.labelLarge)
                            }
                            Button(
                                onClick = onRedeploy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricCyan,
                                    contentColor = VoidObsidian
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("match_redeploy_button")
                            ) {
                                Text(strings.playAgain, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun PositionedControlSlot(
    transform: HudControlTransform,
    parentWidthPx: Float,
    parentHeightPx: Float,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val halfSizePx = with(density) { (28f * transform.scale).dp.toPx() }
    val offsetX = (parentWidthPx * transform.xFraction - halfSizePx)
        .coerceIn(8f, (parentWidthPx - halfSizePx * 2f - 8f).coerceAtLeast(8f))
        .roundToInt()
    val offsetY = (parentHeightPx * transform.yFraction - halfSizePx)
        .coerceIn(8f, (parentHeightPx - halfSizePx * 2f - 8f).coerceAtLeast(8f))
        .roundToInt()
    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX, offsetY) }
            .alpha(transform.alpha)
    ) {
        content()
    }
}

@Composable
private fun VirtualJoystick(
    label: String,
    accentColor: Color,
    baseSizeDp: Float,
    onVectorChanged: (Float, Float) -> Unit
) {
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }
    val sizeDp = baseSizeDp.coerceAtLeast(72f).dp

    Box(
        modifier = Modifier
            .size(sizeDp)
            .pointerInput(Unit) {
                val maxRadius = (size.width / 2f) * 0.72f
                detectDragGestures(
                    onDragEnd = {
                        knobX = 0f
                        knobY = 0f
                        onVectorChanged(0f, 0f)
                    },
                    onDragCancel = {
                        knobX = 0f
                        knobY = 0f
                        onVectorChanged(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val nx = knobX + dragAmount.x
                        val ny = knobY + dragAmount.y
                        val dist = hypot(nx, ny)
                        if (dist > maxRadius && dist > 0.001f) {
                            knobX = (nx / dist) * maxRadius
                            knobY = (ny / dist) * maxRadius
                        } else {
                            knobX = nx
                            knobY = ny
                        }
                        onVectorChanged(
                            (knobX / maxRadius).coerceIn(-1f, 1f),
                            (knobY / maxRadius).coerceIn(-1f, 1f)
                        )
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f
            drawCircle(
                color = VoidObsidian.copy(alpha = 0.52f),
                radius = radius,
                center = center
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.55f),
                radius = radius,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.25f),
                radius = radius * 0.45f,
                center = center + Offset(knobX, knobY)
            )
            drawCircle(
                color = accentColor,
                radius = radius * 0.34f,
                center = center + Offset(knobX, knobY)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary.copy(alpha = 0.65f),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
        )
    }
}

@Composable
private fun TacticalActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    active: Boolean,
    scale: Float,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (active) accent.copy(alpha = 0.28f) else GlassPanel,
        shape = CircleShape,
        border = BorderStroke(1.5.dp, accent.copy(alpha = if (active) 1f else 0.65f)),
        modifier = Modifier
            .size((52f * scale).coerceAtLeast(48f).dp)
            .testTag(testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HudMetricBadge(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun MiniRadarMap(
    state: BattleArenaState,
    roomCode: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = GlassPanel,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f)),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                val scale = size.minDimension / WORLD_SIZE
                // Obstacles
                state.obstacles.forEach { o ->
                    drawRect(
                        color = SteelBorder,
                        topLeft = Offset(o.x * scale, o.y * scale),
                        size = Size(o.w * scale, o.h * scale)
                    )
                }
                // Safe zone ring
                drawCircle(
                    color = ElectricCyan,
                    radius = state.zoneRadius * scale,
                    center = Offset(state.zoneCenterX * scale, state.zoneCenterY * scale),
                    style = Stroke(width = 1.5.dp.toPx())
                )
                // Loot pings
                state.lootItems.filter { !it.collected }.forEach { item ->
                    drawCircle(
                        color = item.rarity.color.copy(alpha = 0.7f),
                        radius = 1.8.dp.toPx(),
                        center = Offset(item.x * scale, item.y * scale)
                    )
                }
                // Combatants
                state.combatants.filter { it.alive }.forEach { c ->
                    drawCircle(
                        color = when {
                            c.isLocal -> SafeGreen
                            c.isRemoteHuman -> AmberGold
                            else -> CrimsonSignal
                        },
                        radius = if (c.isLocal) 3.5.dp.toPx() else 2.2.dp.toPx(),
                        center = Offset(c.x * scale, c.y * scale)
                    )
                }
                // Tactical pings
                state.pings.forEach { p ->
                    drawCircle(
                        color = AmberGold,
                        radius = 4.dp.toPx(),
                        center = Offset(p.x * scale, p.y * scale),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
            Text(
                text = roomCode,
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCyan,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp)
            )
        }
    }
}

private fun DrawScope.drawBattleArena(
    state: BattleArenaState,
    graphicsPreset: GraphicsPreset,
    canvasW: Float,
    canvasH: Float
) {
    val local = state.localPlayer
    val camX = local?.x ?: (WORLD_SIZE * 0.5f)
    val camY = local?.y ?: (WORLD_SIZE * 0.5f)
    val zoom = when {
        state.phase == ArenaPhase.DROPPING -> 0.55f + state.dropProgress * 0.45f
        state.localIsAds -> 1.18f
        else -> 1.0f
    }
    val shakeX = if (state.screenShake > 0.2f) (Random.nextFloat() - 0.5f) * state.screenShake else 0f
    val shakeY = if (state.screenShake > 0.2f) (Random.nextFloat() - 0.5f) * state.screenShake else 0f

    fun toScreen(wx: Float, wy: Float): Offset {
        return Offset(
            (wx - camX) * zoom + canvasW * 0.5f + shakeX,
            (wy - camY) * zoom + canvasH * 0.5f + shakeY
        )
    }

    // 1. Cyber Arena Floor Gradient
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF10192B), VoidObsidian),
            center = Offset(canvasW * 0.5f, canvasH * 0.5f),
            radius = canvasW.coerceAtLeast(canvasH)
        )
    )

    // 2. Tactical Cyber Grid
    val gridStep = 120f
    val startX = ((camX - canvasW / (2f * zoom)) / gridStep).toInt() * gridStep
    val endX = camX + canvasW / (2f * zoom) + gridStep
    val startY = ((camY - canvasH / (2f * zoom)) / gridStep).toInt() * gridStep
    val endY = camY + canvasH / (2f * zoom) + gridStep

    var gx = startX
    while (gx <= endX) {
        if (gx in 0f..WORLD_SIZE) {
            val sx = toScreen(gx, 0f).x
            drawLine(
                color = Color(0xFF1A263D),
                start = Offset(sx, 0f),
                end = Offset(sx, canvasH),
                strokeWidth = 1f
            )
        }
        gx += gridStep
    }
    var gy = startY
    while (gy <= endY) {
        if (gy in 0f..WORLD_SIZE) {
            val sy = toScreen(0f, gy).y
            drawLine(
                color = Color(0xFF1A263D),
                start = Offset(0f, sy),
                end = Offset(canvasW, sy),
                strokeWidth = 1f
            )
        }
        gy += gridStep
    }

    // Arena Boundary Perimeter
    val tl = toScreen(0f, 0f)
    val br = toScreen(WORLD_SIZE, WORLD_SIZE)
    drawRect(
        color = CrimsonSignal.copy(alpha = 0.7f),
        topLeft = tl,
        size = Size(br.x - tl.x, br.y - tl.y),
        style = Stroke(width = 4f * zoom)
    )

    // 3. Sector Hologram Rings on Floor
    state.sectors.forEach { sector ->
        val pos = toScreen(sector.centerX, sector.centerY)
        drawCircle(
            color = sector.accentColor.copy(alpha = 0.08f),
            radius = 220f * zoom,
            center = pos
        )
        drawCircle(
            color = sector.accentColor.copy(alpha = 0.25f),
            radius = 220f * zoom,
            center = pos,
            style = Stroke(width = 1.5f * zoom)
        )
    }

    // 4. Local Player Tactical Sight Cone (Ultra / High Graphics)
    if (local != null && local.alive && graphicsPreset != GraphicsPreset.PERFORMANCE) {
        val lp = toScreen(local.x, local.y)
        val coneRange = local.weapon.rangeWorld * zoom
        val fovHalf = if (state.localIsAds) 0.18f else 0.34f
        val conePath = Path().apply {
            moveTo(lp.x, lp.y)
            lineTo(
                lp.x + cos(local.headingRad - fovHalf) * coneRange,
                lp.y + sin(local.headingRad - fovHalf) * coneRange
            )
            lineTo(
                lp.x + cos(local.headingRad + fovHalf) * coneRange,
                lp.y + sin(local.headingRad + fovHalf) * coneRange
            )
            close()
        }
        drawPath(
            path = conePath,
            brush = Brush.radialGradient(
                colors = listOf(ElectricCyan.copy(alpha = 0.14f), Color.Transparent),
                center = lp,
                radius = coneRange
            )
        )
    }

    // 5. Loot Crates with Rarity Bloom
    state.lootItems.filter { !it.collected }.forEach { loot ->
        val p = toScreen(loot.x, loot.y)
        val pulseR = (14f + sin(state.stormPulsePhase * 2f) * 2.5f) * zoom
        if (graphicsPreset != GraphicsPreset.PERFORMANCE) {
            drawCircle(
                color = loot.rarity.color.copy(alpha = 0.24f),
                radius = pulseR * 1.6f,
                center = p
            )
        }
        val boxColor = when (loot.kind) {
            LootKind.WEAPON -> loot.rarity.color
            LootKind.ARMOR_PLATE -> ElectricCyan
            LootKind.MEDKIT -> SafeGreen
        }
        drawRoundRect(
            color = boxColor,
            topLeft = Offset(p.x - 10f * zoom, p.y - 10f * zoom),
            size = Size(20f * zoom, 20f * zoom),
            cornerRadius = CornerRadius(4f * zoom, 4f * zoom)
        )
    }

    // 6. 2.5D Architectural Cover Structures + Drop Shadows
    state.obstacles.forEach { o ->
        val topLeft = toScreen(o.x, o.y)
        val w = o.w * zoom
        val h = o.h * zoom
        val shadowOffset = 14f * o.heightFactor * zoom
        // Drop shadow
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(topLeft.x + shadowOffset, topLeft.y + shadowOffset),
            size = Size(w, h),
            cornerRadius = CornerRadius(6f * zoom, 6f * zoom)
        )
        // Building volume
        drawRoundRect(
            color = Color(0xFF172133),
            topLeft = topLeft,
            size = Size(w, h),
            cornerRadius = CornerRadius(6f * zoom, 6f * zoom)
        )
        // Neon roof rim
        drawRoundRect(
            color = o.trimColor.copy(alpha = 0.72f),
            topLeft = topLeft,
            size = Size(w, h),
            cornerRadius = CornerRadius(6f * zoom, 6f * zoom),
            style = Stroke(width = 2.2f * zoom)
        )
    }

    // 7. Combatants (Operators + Weapon Barrel + Health/Shield + Voice Indicator)
    state.combatants.filter { it.alive }.forEach { c ->
        val p = toScreen(c.x, c.y)
        val radius = 17f * zoom
        val bodyColor = when {
            c.isLocal -> c.operator.accentColor
            c.isRemoteHuman -> AmberGold
            else -> CrimsonSignal
        }

        // Voice speaking pulse ring
        if (c.micActive || c.speakingLevel > 0.08f) {
            drawCircle(
                color = SafeGreen.copy(alpha = 0.45f),
                radius = radius * (1.4f + c.speakingLevel * 0.7f),
                center = p,
                style = Stroke(width = 2.5f * zoom)
            )
        }

        // Weapon barrel
        val barrelEnd = Offset(
            p.x + cos(c.headingRad) * 28f * zoom,
            p.y + sin(c.headingRad) * 28f * zoom
        )
        drawLine(
            color = Color(0xFFD5E1F5),
            start = p,
            end = barrelEnd,
            strokeWidth = 5f * zoom,
            cap = StrokeCap.Round
        )

        // Muzzle flash bloom
        if (state.elapsedMs < c.muzzleFlashUntilMs) {
            drawCircle(
                color = AmberGold,
                radius = 12f * zoom,
                center = barrelEnd
            )
        }

        // Operator armor disc
        drawCircle(
            color = VoidObsidian,
            radius = radius + 2f * zoom,
            center = p
        )
        drawCircle(
            color = if (state.elapsedMs < c.hitFlashUntilMs) Color.White else bodyColor,
            radius = radius,
            center = p
        )
        // Shield arc around enemy/player
        if (c.shield > 0f) {
            drawArc(
                color = ElectricCyan,
                startAngle = -90f,
                sweepAngle = 360f * (c.shield / c.maxShield).coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(p.x - radius - 4f * zoom, p.y - radius - 4f * zoom),
                size = Size((radius + 4f * zoom) * 2f, (radius + 4f * zoom) * 2f),
                style = Stroke(width = 2.5f * zoom)
            )
        }

        // Mini HP bar above non-local combatants
        if (!c.isLocal) {
            val barW = 34f * zoom
            val barTop = p.y - radius - 10f * zoom
            drawRect(
                color = VoidObsidian.copy(alpha = 0.8f),
                topLeft = Offset(p.x - barW / 2f, barTop),
                size = Size(barW, 4f * zoom)
            )
            drawRect(
                color = CrimsonSignal,
                topLeft = Offset(p.x - barW / 2f, barTop),
                size = Size(barW * (c.hp / c.maxHp).coerceIn(0f, 1f), 4f * zoom)
            )
        }
    }

    // 8. Bullet Tracers with Motion Trail + Bloom
    state.projectiles.forEach { proj ->
        val p1 = toScreen(proj.prevX, proj.prevY)
        val p2 = toScreen(proj.x, proj.y)
        if (graphicsPreset == GraphicsPreset.ULTRA) {
            drawLine(
                color = proj.color.copy(alpha = 0.35f),
                start = p1,
                end = p2,
                strokeWidth = 7f * zoom,
                cap = StrokeCap.Round
            )
        }
        drawLine(
            color = Color.White,
            start = p1,
            end = p2,
            strokeWidth = 2.8f * zoom,
            cap = StrokeCap.Round
        )
    }

    // 9. Particles (Sparks, Smoke, Drops)
    state.particles.forEach { part ->
        val p = toScreen(part.x, part.y)
        val alpha = (part.life / part.maxLife).coerceIn(0f, 1f)
        drawCircle(
            color = part.color.copy(alpha = alpha),
            radius = part.radius * zoom * alpha,
            center = p
        )
    }

    // 10. Tactical Ping Beacons
    state.pings.forEach { ping ->
        val p = toScreen(ping.x, ping.y)
        val r = (18f + sin(state.stormPulsePhase * 3f) * 6f) * zoom
        drawCircle(
            color = AmberGold,
            radius = r,
            center = p,
            style = Stroke(width = 2.5f * zoom)
        )
    }

    // 11. Closing Plasma Storm Ring + Procedural Lightning Arcs
    val zc = toScreen(state.zoneCenterX, state.zoneCenterY)
    val zr = state.zoneRadius * zoom
    drawCircle(
        color = CrimsonSignal.copy(alpha = 0.85f),
        radius = zr,
        center = zc,
        style = Stroke(width = 4f * zoom)
    )
    if (graphicsPreset != GraphicsPreset.PERFORMANCE) {
        drawCircle(
            color = ElectricCyan.copy(alpha = 0.35f),
            radius = zr + 8f * zoom,
            center = zc,
            style = Stroke(width = 10f * zoom)
        )
        // Animated lightning arcs along storm perimeter
        val arcCount = if (graphicsPreset == GraphicsPreset.ULTRA) 12 else 6
        repeat(arcCount) { idx ->
            val a1 = state.stormPulsePhase + idx * (2f * PI.toFloat() / arcCount)
            val a2 = a1 + 0.14f
            drawLine(
                color = ElectricCyan.copy(alpha = 0.75f),
                start = Offset(zc.x + cos(a1) * zr, zc.y + sin(a1) * zr),
                end = Offset(
                    zc.x + cos(a2) * (zr + (if (idx % 2 == 0) 14f else -14f) * zoom),
                    zc.y + sin(a2) * (zr + (if (idx % 2 == 0) 14f else -14f) * zoom)
                ),
                strokeWidth = 2.2f * zoom
            )
        }
    }

    // 12. Center Hitmarker Crosshair Flash
    if (state.elapsedMs < state.hitMarkerFlashUntilMs) {
        val cx = canvasW * 0.5f
        val cy = canvasH * 0.5f
        val d = 14f
        val g = 5f
        drawLine(CrimsonSignal, Offset(cx - d, cy - d), Offset(cx - g, cy - g), strokeWidth = 3f)
        drawLine(CrimsonSignal, Offset(cx + d, cy - d), Offset(cx + g, cy - g), strokeWidth = 3f)
        drawLine(CrimsonSignal, Offset(cx - d, cy + d), Offset(cx - g, cy + g), strokeWidth = 3f)
        drawLine(CrimsonSignal, Offset(cx + d, cy + d), Offset(cx + g, cy + g), strokeWidth = 3f)
    }

    // 13. Storm Danger Vignette
    if (state.localOutsideZone) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, CrimsonSignal.copy(alpha = 0.35f)),
                center = Offset(canvasW * 0.5f, canvasH * 0.5f),
                radius = canvasW.coerceAtLeast(canvasH) * 0.68f
            )
        )
    }
}
