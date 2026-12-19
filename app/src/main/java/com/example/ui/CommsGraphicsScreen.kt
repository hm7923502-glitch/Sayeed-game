package com.example.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalKuroganeStrings
import com.example.model.AppLanguage
import com.example.model.GameAspectMode
import com.example.model.GraphicsPreset
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonSignal
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.SafeGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian

@Composable
fun CommsGraphicsScreen(
    hasMicPermission: Boolean,
    isMicTransmitting: Boolean,
    speakingLevel: Float,
    voiceChannel: String,
    graphicsPreset: GraphicsPreset,
    aspectMode: GameAspectMode,
    language: AppLanguage,
    onRequestMicPermission: () -> Unit,
    onStartVoiceTest: () -> Unit,
    onStopVoiceTest: () -> Unit,
    onSelectVoiceChannel: (String) -> Unit,
    onSelectGraphics: (GraphicsPreset) -> Unit,
    onSelectAspectMode: (GameAspectMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalKuroganeStrings.current
    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Real-Time Voice Chat Card
        Surface(
            color = TacticalSlate,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, if (isMicTransmitting) SafeGreen else SteelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (voiceChannel == "muted") Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = if (isMicTransmitting) SafeGreen else ElectricCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.voiceCommsTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                    }
                    Surface(
                        color = if (voiceChannel == "muted") CrimsonSignal.copy(alpha = 0.2f) else SafeGreen.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (voiceChannel == "muted") strings.micMuted else strings.micReady,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (voiceChannel == "muted") CrimsonSignal else SafeGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = strings.voiceCommsDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                // Voice Channel Selector
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "squad" to strings.channelSquad,
                        "proximity" to strings.channelProximity,
                        "muted" to strings.channelMuted
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = voiceChannel == key,
                            onClick = { onSelectVoiceChannel(key) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan,
                                selectedLabelColor = VoidObsidian
                            ),
                            modifier = Modifier.testTag("voice_channel_$key")
                        )
                    }
                }

                // Live Audio Waveform Bar Meter
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(VoidObsidian)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Voice Level",
                        tint = if (isMicTransmitting) SafeGreen else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    val bars = 18
                    repeat(bars) { idx ->
                        val threshold = (idx + 1) / bars.toFloat()
                        val lit = isMicTransmitting && speakingLevel >= threshold * 0.65f
                        val barColor = when {
                            !lit -> SteelBorder.copy(alpha = 0.4f)
                            idx > 14 -> CrimsonSignal
                            idx > 10 -> AmberGold
                            else -> SafeGreen
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(if (lit) 22.dp else 8.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(barColor)
                        )
                    }
                }

                if (!hasMicPermission) {
                    Button(
                        onClick = onRequestMicPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberGold,
                            contentColor = VoidObsidian
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("grant_mic_permission_button")
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.micPermissionGrant, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = { if (isMicTransmitting) onStopVoiceTest() else onStartVoiceTest() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isMicTransmitting) CrimsonSignal else ElectricCyan,
                            contentColor = if (isMicTransmitting) TextPrimary else VoidObsidian
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("voice_test_button")
                    ) {
                        Icon(if (isMicTransmitting) Icons.Rounded.MicOff else Icons.Rounded.Mic, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isMicTransmitting) strings.micMuted else strings.testVoiceLoop,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = strings.pushToTalkHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        // High-Level Graphics Quality Card
        Surface(
            color = TacticalSlate,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, SteelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.HighQuality, contentDescription = null, tint = AmberGold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.graphicsTitle, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                }
                Text(strings.graphicsDesc, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                GraphicsPreset.entries.forEach { preset ->
                    val active = graphicsPreset == preset
                    Surface(
                        color = if (active) ElevatedSlate else VoidObsidian,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, if (active) AmberGold else SteelBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectGraphics(preset) }
                            .testTag("graphics_preset_${preset.id}")
                    ) {
                        Text(
                            text = strings.graphicsName(preset),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (active) AmberGold else TextPrimary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }

        // Game Viewport Aspect Ratio Card (16:19 default)
        Surface(
            color = TacticalSlate,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, SteelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AspectRatio, contentDescription = null, tint = ElectricCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.aspectRatioTitle, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                }
                Text(strings.aspectRatioDesc, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                GameAspectMode.entries.forEach { mode ->
                    val active = aspectMode == mode
                    Surface(
                        color = if (active) ElevatedSlate else VoidObsidian,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, if (active) ElectricCyan else SteelBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectAspectMode(mode) }
                            .testTag("aspect_mode_${mode.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.aspectModeLabel(mode),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (active) ElectricCyan else TextPrimary
                            )
                            Text(
                                text = mode.badgeLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) AmberGold else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Japanese / English Localization Card
        Surface(
            color = TacticalSlate,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, SteelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = ElectricCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.languageSectionTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(
                        AppLanguage.EN to "English (EN)",
                        AppLanguage.JA to "日本語 (JP)"
                    ).forEach { (lang, label) ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { onSelectLanguage(lang) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan,
                                selectedLabelColor = VoidObsidian
                            ),
                            modifier = Modifier.testTag("language_chip_${lang.code}")
                        )
                    }
                }
            }
        }

        // Sign Out
        OutlinedButton(
            onClick = onSignOut,
            border = BorderStroke(1.dp, CrimsonSignal.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = CrimsonSignal)
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.signOut, color = CrimsonSignal, fontWeight = FontWeight.Bold)
        }
    }
}
