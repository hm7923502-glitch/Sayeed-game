package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.i18n.LocalKuroganeStrings
import com.example.model.GameAspectMode
import com.example.model.MatchPlayer
import com.example.model.MatchRoom
import com.example.model.OperatorSpec
import com.example.model.ServerRegion
import com.example.model.UserProfile
import com.example.model.WeaponSpec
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
import com.example.viewmodel.UiState

@Composable
fun LobbyScreen(
    profileState: UiState<UserProfile?>,
    activeRoom: MatchRoom?,
    remotePlayers: List<MatchPlayer>,
    currentUserId: String,
    aspectMode: GameAspectMode,
    isMatchmakingBusy: Boolean,
    statusMessage: String?,
    onToggleLanguage: () -> Unit,
    onUpdateProfile: (callsign: String?, operatorId: String?) -> Unit,
    onQuickDeploy: () -> Unit,
    onCreateRoom: () -> Unit,
    onLaunchDrop: () -> Unit,
    onLeaveRoom: () -> Unit,
    onDismissStatus: () -> Unit
) {
    val strings = LocalKuroganeStrings.current
    val profile = (profileState as? UiState.Success)?.data
    val selectedOp = OperatorSpec.fromId(profile?.operatorId ?: "raijin")
    val selectedRegion = ServerRegion.fromCode(profile?.preferredRegion ?: "JP-TYO")
    var editingCallsign by remember(profile?.callsign) { mutableStateOf(false) }
    var callsignDraft by remember(profile?.callsign) { mutableStateOf(profile?.callsign ?: "RAIJIN-01") }
    var previewWeapon by remember { mutableStateOf(WeaponSpec.KURO_47) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian)
    ) {
        val isWide = maxWidth >= 660.dp

        // Full-bleed PUBG-style Neo-Tokyo staging background
        Image(
            painter = painterResource(id = R.drawable.img_arena_banner_1797562488056),
            contentDescription = "Neo-Tokyo Staging Grounds",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            VoidObsidian.copy(alpha = 0.74f),
                            VoidObsidian.copy(alpha = 0.42f),
                            VoidObsidian.copy(alpha = 0.92f)
                        )
                    )
                )
        )

        if (isWide) {
            // Wide / Landscape PUBG Lobby Layout: Top HUD + Center Operator Stage + Left Start Stack + Right Armory/Squad Stack
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                PubgTopHeaderBar(
                    callsign = profile?.callsign ?: "RAIJIN-01",
                    rankPoints = profile?.rankPoints ?: 1000L,
                    wins = profile?.wins ?: 0L,
                    elims = profile?.eliminations ?: 0L,
                    region = selectedRegion,
                    onToggleEdit = { editingCallsign = !editingCallsign },
                    onToggleLanguage = onToggleLanguage
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Left Dock: Map Mode + START Button + Squad Slots
                    Column(
                        modifier = Modifier.width(268.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (activeRoom != null) {
                            ActiveSquadRoomCard(
                                room = activeRoom,
                                players = remotePlayers,
                                isHost = activeRoom.hostId == currentUserId,
                                onLaunchDrop = onLaunchDrop,
                                onLeaveRoom = onLeaveRoom
                            )
                        } else {
                            PubgModeAndStartCluster(
                                region = selectedRegion,
                                aspectMode = aspectMode,
                                isBusy = isMatchmakingBusy,
                                onStart = onQuickDeploy,
                                onCreateRoom = onCreateRoom
                            )
                            PubgSquadSlotsRow(
                                callsign = profile?.callsign ?: "RAIJIN-01",
                                region = selectedRegion,
                                remotePlayers = remotePlayers
                            )
                        }
                    }

                    // Center Stage: Standing Operator Showcase on Holographic Pedestal
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        OperatorPedestalStage(
                            operator = selectedOp,
                            weapon = previewWeapon
                        )
                    }

                    // Right Dock: Operator Switcher + Armory Loadout Preview
                    Column(
                        modifier = Modifier.width(250.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PubgRightArmoryPanel(
                            selectedOp = selectedOp,
                            previewWeapon = previewWeapon,
                            onSelectOperator = { onUpdateProfile(null, it.id) },
                            onSelectWeapon = { previewWeapon = it }
                        )
                    }
                }
            }
        } else {
            // Portrait / Compact PUBG Lobby Layout
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    PubgTopHeaderBar(
                        callsign = profile?.callsign ?: "RAIJIN-01",
                        rankPoints = profile?.rankPoints ?: 1000L,
                        wins = profile?.wins ?: 0L,
                        elims = profile?.eliminations ?: 0L,
                        region = selectedRegion,
                        onToggleEdit = { editingCallsign = !editingCallsign },
                        onToggleLanguage = onToggleLanguage
                    )
                }

                if (statusMessage != null) {
                    item {
                        Surface(
                            onClick = onDismissStatus,
                            color = CrimsonSignal.copy(alpha = 0.22f),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, CrimsonSignal)
                        ) {
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.fillMaxWidth().padding(12.dp)
                            )
                        }
                    }
                }

                if (editingCallsign) {
                    item {
                        Surface(
                            color = TacticalSlate.copy(alpha = 0.94f),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, ElectricCyan)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = callsignDraft,
                                    onValueChange = { if (it.length <= 24) callsignDraft = it },
                                    label = { Text(strings.callsignLabel) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("callsign_input")
                                )
                                Button(
                                    onClick = {
                                        onUpdateProfile(callsignDraft, null)
                                        editingCallsign = false
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElectricCyan,
                                        contentColor = VoidObsidian
                                    ),
                                    modifier = Modifier.height(52.dp).testTag("save_callsign_button")
                                ) {
                                    Text(strings.saveProfile)
                                }
                            }
                        }
                    }
                }

                // Center Operator Pedestal Showcase + Squad Strip
                item {
                    OperatorPedestalStage(
                        operator = selectedOp,
                        weapon = previewWeapon,
                        modifier = Modifier.fillMaxWidth().height(236.dp)
                    )
                }

                item {
                    PubgSquadSlotsRow(
                        callsign = profile?.callsign ?: "RAIJIN-01",
                        region = selectedRegion,
                        remotePlayers = remotePlayers
                    )
                }

                // PUBG-Style Mode Card + Bright Amber START Button (or Active Room)
                item {
                    if (activeRoom != null) {
                        ActiveSquadRoomCard(
                            room = activeRoom,
                            players = remotePlayers,
                            isHost = activeRoom.hostId == currentUserId,
                            onLaunchDrop = onLaunchDrop,
                            onLeaveRoom = onLeaveRoom
                        )
                    } else {
                        PubgModeAndStartCluster(
                            region = selectedRegion,
                            aspectMode = aspectMode,
                            isBusy = isMatchmakingBusy,
                            onStart = onQuickDeploy,
                            onCreateRoom = onCreateRoom
                        )
                    }
                }

                // Operator & Weapon Armory Selector
                item {
                    PubgRightArmoryPanel(
                        selectedOp = selectedOp,
                        previewWeapon = previewWeapon,
                        onSelectOperator = { onUpdateProfile(null, it.id) },
                        onSelectWeapon = { previewWeapon = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun PubgTopHeaderBar(
    callsign: String,
    rankPoints: Long,
    wins: Long,
    elims: Long,
    region: ServerRegion,
    onToggleEdit: () -> Unit,
    onToggleLanguage: () -> Unit
) {
    val strings = LocalKuroganeStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // PUBG Top-Left Profile + Tier Pill
        Surface(
            color = GlassPanel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, SteelBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = AmberGold.copy(alpha = 0.2f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, AmberGold),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.MilitaryTech,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = callsign,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = AmberGold.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "${strings.lobbyTierAce} $rankPoints",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = "${strings.careerWins}: $wins  •  ${strings.careerElims}: $elims",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                IconButton(
                    onClick = onToggleEdit,
                    modifier = Modifier.testTag("edit_callsign_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = strings.callsignLabel,
                        tint = ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Top-Right Server Latency + Language Switcher
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = GlassPanel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = SafeGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${region.flagLabel} ${region.basePingMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = SafeGreen
                    )
                }
            }

            Surface(
                onClick = onToggleLanguage,
                color = GlassPanel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SteelBorder),
                modifier = Modifier.testTag("lobby_language_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = "Language",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (strings.language.code == "ja") "EN" else "日本語",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun OperatorPedestalStage(
    operator: OperatorSpec,
    weapon: WeaponSpec,
    modifier: Modifier = Modifier
) {
    val strings = LocalKuroganeStrings.current
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // Holographic Floor Spotlight Ring
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.84f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(operator.accentColor.copy(alpha = 0.40f), Color.Transparent),
                    center = center,
                    radius = size.minDimension * 0.48f
                ),
                radius = size.minDimension * 0.48f,
                center = center
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(2.dp, operator.accentColor),
                color = VoidObsidian.copy(alpha = 0.5f)
            ) {
                Image(
                    painter = painterResource(id = operator.portraitRes),
                    contentDescription = strings.operatorName(operator),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(164.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                color = GlassPanel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, operator.accentColor.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.operatorName(operator),
                        style = MaterialTheme.typography.titleMedium,
                        color = operator.accentColor
                    )
                    Text(
                        text = "•",
                        color = TextSecondary
                    )
                    Text(
                        text = strings.weaponName(weapon),
                        style = MaterialTheme.typography.labelSmall,
                        color = weapon.rarity.color
                    )
                }
            }
        }
    }
}

@Composable
private fun PubgSquadSlotsRow(
    callsign: String,
    region: ServerRegion,
    remotePlayers: List<MatchPlayer>
) {
    val strings = LocalKuroganeStrings.current
    Surface(
        color = GlassPanel,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SteelBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.lobbySquadTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
                Text(
                    text = "${(remotePlayers.size.coerceAtLeast(1))}/4",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (slot in 0 until 4) {
                    val member = remotePlayers.getOrNull(slot)
                    val filled = slot == 0 || member != null
                    val slotName = when {
                        member != null -> member.callsign
                        slot == 0 -> callsign
                        else -> strings.lobbyEmptySlot
                    }
                    val slotRegion = member?.originRegion ?: if (slot == 0) region.flagLabel else "+"
                    Surface(
                        color = if (filled) ElevatedSlate else VoidObsidian.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (filled) ElectricCyan.copy(alpha = 0.6f) else SteelBorder
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = slotRegion,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (filled) SafeGreen else TextSecondary
                            )
                            Text(
                                text = slotName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (filled) TextPrimary else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PubgModeAndStartCluster(
    region: ServerRegion,
    aspectMode: GameAspectMode,
    isBusy: Boolean,
    onStart: () -> Unit,
    onCreateRoom: () -> Unit
) {
    val strings = LocalKuroganeStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // PUBG Map & Mode Selector Card
        Surface(
            color = GlassPanel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, SteelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Map,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = strings.lobbyModeTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${strings.lobbyModeSubtitle} • ${strings.regionName(region)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = ElectricCyan.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = aspectMode.badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Iconic Amber-Gold PUBG START Button + Create Room Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onStart,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberGold,
                    contentColor = VoidObsidian
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1.4f)
                    .height(58.dp)
                    .testTag("quick_deploy_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = VoidObsidian,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.matchmakingSearching, style = MaterialTheme.typography.titleMedium)
                } else {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.lobbyStartButton,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            OutlinedButton(
                onClick = onCreateRoom,
                enabled = !isBusy,
                border = BorderStroke(1.2.dp, ElectricCyan),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp)
                    .testTag("create_squad_room_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = strings.createRoom,
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PubgRightArmoryPanel(
    selectedOp: OperatorSpec,
    previewWeapon: WeaponSpec,
    onSelectOperator: (OperatorSpec) -> Unit,
    onSelectWeapon: (WeaponSpec) -> Unit
) {
    val strings = LocalKuroganeStrings.current
    Surface(
        color = GlassPanel,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SteelBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = strings.selectOperator,
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(OperatorSpec.entries, key = { it.id }) { op ->
                    val isSelected = op == selectedOp
                    Surface(
                        color = if (isSelected) ElevatedSlate else VoidObsidian.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            if (isSelected) 1.5.dp else 1.dp,
                            if (isSelected) op.accentColor else SteelBorder
                        ),
                        modifier = Modifier
                            .width(126.dp)
                            .clickable { onSelectOperator(op) }
                            .testTag("operator_card_${op.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                painter = painterResource(id = op.portraitRes),
                                contentDescription = strings.operatorName(op),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = op.enName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) op.accentColor else TextPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = strings.operatorRole(op),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = op.accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = strings.lobbyLoadoutWeapon,
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(WeaponSpec.entries, key = { it.id }) { weapon ->
                    val active = weapon == previewWeapon
                    Surface(
                        color = if (active) ElevatedSlate else VoidObsidian.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            if (active) 1.5.dp else 1.dp,
                            if (active) weapon.rarity.color else SteelBorder
                        ),
                        modifier = Modifier
                            .clickable { onSelectWeapon(weapon) }
                            .testTag("armory_weapon_${weapon.id}")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                            Text(
                                text = strings.weaponName(weapon),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) weapon.rarity.color else TextPrimary
                            )
                            Text(
                                text = "DMG ${weapon.damage} • MAG ${weapon.magSize}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveSquadRoomCard(
    room: MatchRoom,
    players: List<MatchPlayer>,
    isHost: Boolean,
    onLaunchDrop: () -> Unit,
    onLeaveRoom: () -> Unit
) {
    val strings = LocalKuroganeStrings.current
    Surface(
        color = ElevatedSlate.copy(alpha = 0.94f),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.5.dp, SafeGreen),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = SafeGreen)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "${room.roomCode} • ${room.primaryRegion}",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = strings.waitingForSquad,
                            style = MaterialTheme.typography.labelSmall,
                            color = SafeGreen
                        )
                    }
                }
                IconButton(
                    onClick = onLeaveRoom,
                    modifier = Modifier.testTag("leave_room_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                        contentDescription = strings.leaveSquad,
                        tint = CrimsonSignal
                    )
                }
            }

            players.forEach { p ->
                Surface(
                    color = GlassPanel,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, SteelBorder)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "[${p.originRegion}]",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = p.callsign,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (p.micActive) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = "Voice Active",
                                    tint = SafeGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = "${p.latencyMs}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = SafeGreen
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onLaunchDrop,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberGold,
                    contentColor = VoidObsidian
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("launch_drop_pod_button")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isHost) strings.dropNow else "${strings.dropNow} (${strings.hostLabel})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
