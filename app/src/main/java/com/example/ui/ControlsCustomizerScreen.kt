package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalKuroganeStrings
import com.example.model.ControlElementId
import com.example.model.ControlPreset
import com.example.model.CustomControlsConfig
import com.example.model.GameAspectMode
import com.example.model.HudControlTransform
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonSignal
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.SafeGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import kotlin.math.roundToInt

@Composable
fun ControlsCustomizerScreen(
    controlsConfig: CustomControlsConfig,
    aspectMode: GameAspectMode,
    onUpdateElement: (ControlElementId, HudControlTransform) -> Unit,
    onApplyPreset: (ControlPreset) -> Unit,
    onUpdateTuning: (sensitivity: Float?, autoFire: Boolean?, aimAssist: Boolean?) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalKuroganeStrings.current
    BackHandler { onBack() }

    var selectedId by remember { mutableStateOf(ControlElementId.FIRE_STICK) }
    val selectedTransform = controlsConfig.elements[selectedId] ?: HudControlTransform(0.5f, 0.5f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.customControlsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = strings.customControlsSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            OutlinedButton(
                onClick = { onApplyPreset(controlsConfig.preset) },
                modifier = Modifier.testTag("reset_controls_button")
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.resetLayout)
            }
        }

        // Claw Presets Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ControlPreset.entries.forEach { preset ->
                val active = controlsConfig.preset == preset
                FilterChip(
                    selected = active,
                    onClick = { onApplyPreset(preset) },
                    label = { Text(strings.presetName(preset)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan,
                        selectedLabelColor = VoidObsidian
                    ),
                    modifier = Modifier.testTag("preset_chip_${preset.id}")
                )
            }
        }

        // Interactive Drag-and-Drop HUD Canvas Preview (matches 16:19 or selected aspect ratio)
        val previewRatio = aspectMode.ratio ?: (16f / 19f)
        val previewMaxWidth = if (previewRatio < 1f) 300.dp else 460.dp
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = TacticalSlate,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.5.dp, ElectricCyan.copy(alpha = 0.6f)),
                modifier = Modifier
                    .widthIn(max = previewMaxWidth)
                    .fillMaxWidth()
                    .aspectRatio(previewRatio)
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val density = LocalDensity.current
                    val boxW = with(density) { maxWidth.toPx() }
                    val boxH = with(density) { maxHeight.toPx() }

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val step = 32.dp.toPx()
                        var x = step
                        while (x < size.width) {
                            drawLine(SteelBorder.copy(alpha = 0.35f), Offset(x, 0f), Offset(x, size.height), 1f)
                            x += step
                        }
                        var y = step
                        while (y < size.height) {
                            drawLine(SteelBorder.copy(alpha = 0.35f), Offset(0f, y), Offset(size.width, y), 1f)
                            y += step
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = VoidObsidian.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = aspectMode.badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = strings.dragToReposition,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }

                ControlElementId.entries.forEach { id ->
                    val t = controlsConfig.elements[id] ?: HudControlTransform(0.5f, 0.5f)
                    val isSelected = id == selectedId
                    val isStick = id == ControlElementId.MOVE_STICK || id == ControlElementId.FIRE_STICK
                    val baseDp = if (isStick) 58f else 44f
                    val visualSizePx = with(density) { (baseDp * t.scale).coerceAtLeast(48f).dp.toPx() }
                    val accent = when (id) {
                        ControlElementId.FIRE_STICK -> CrimsonSignal
                        ControlElementId.MOVE_STICK -> ElectricCyan
                        ControlElementId.VOICE_PTT_BUTTON -> SafeGreen
                        ControlElementId.PING_BUTTON -> AmberGold
                        else -> ElectricCyan
                    }

                    val px = (boxW * t.xFraction - visualSizePx / 2f).roundToInt()
                    val py = (boxH * t.yFraction - visualSizePx / 2f).roundToInt()

                    Surface(
                        color = if (isSelected) accent.copy(alpha = 0.32f) else GlassPanel,
                        shape = CircleShape,
                        border = BorderStroke(if (isSelected) 2.dp else 1.dp, accent),
                        modifier = Modifier
                            .offset { IntOffset(px, py) }
                            .size((baseDp * t.scale).coerceAtLeast(48f).dp)
                            .alpha(t.alpha)
                            .clickable { selectedId = id }
                            .pointerInput(id, t) {
                                detectDragGestures(
                                    onDragStart = { selectedId = id },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val nextX = (t.xFraction + dragAmount.x / boxW).coerceIn(0.08f, 0.92f)
                                        val nextY = (t.yFraction + dragAmount.y / boxH).coerceIn(0.14f, 0.88f)
                                        onUpdateElement(id, t.copy(xFraction = nextX, yFraction = nextY))
                                    }
                                )
                            }
                            .testTag("hud_editor_control_${id.name}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = strings.controlElementName(id),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            }
        }

        // Selected Button Scale & Opacity Controls
        Surface(
            color = ElevatedSlate,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, SteelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.controlElementName(selectedId),
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricCyan
                    )
                    Text(
                        text = strings.layoutSaved,
                        style = MaterialTheme.typography.labelSmall,
                        color = SafeGreen
                    )
                }

                Text(
                    text = "${strings.scaleLabel}: ${(selectedTransform.scale * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Slider(
                    value = selectedTransform.scale,
                    onValueChange = { onUpdateElement(selectedId, selectedTransform.copy(scale = it)) },
                    valueRange = 0.7f..1.45f,
                    colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                )

                Text(
                    text = "${strings.opacityLabel}: ${(selectedTransform.alpha * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Slider(
                    value = selectedTransform.alpha,
                    onValueChange = { onUpdateElement(selectedId, selectedTransform.copy(alpha = it)) },
                    valueRange = 0.35f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                )
            }
        }

        // Global Aim Sensitivity & Combat Assists
        Surface(
            color = TacticalSlate,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, SteelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${strings.sensitivityLabel}: ${(controlsConfig.aimSensitivity * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )
                Slider(
                    value = controlsConfig.aimSensitivity,
                    onValueChange = { onUpdateTuning(it, null, null) },
                    valueRange = 0.5f..2.0f,
                    colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.aimAssistLabel, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                    Switch(
                        checked = controlsConfig.aimAssist,
                        onCheckedChange = { onUpdateTuning(null, null, it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidObsidian, checkedTrackColor = ElectricCyan),
                        modifier = Modifier.testTag("aim_assist_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.autoFireLabel, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                    Switch(
                        checked = controlsConfig.autoFire,
                        onCheckedChange = { onUpdateTuning(null, it, null) },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidObsidian, checkedTrackColor = CrimsonSignal),
                        modifier = Modifier.testTag("auto_fire_switch")
                    )
                }
            }
        }
    }
}
