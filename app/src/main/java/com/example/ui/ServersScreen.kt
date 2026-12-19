package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalKuroganeStrings
import com.example.model.MatchRoom
import com.example.model.ServerRegion
import com.example.model.UserProfile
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
import com.example.viewmodel.UiState

@Composable
fun ServersScreen(
    profileState: UiState<UserProfile?>,
    openRoomsState: UiState<List<MatchRoom>>,
    hasMoreRooms: Boolean,
    isLoadingMoreRooms: Boolean,
    isMatchmakingBusy: Boolean,
    onSelectRegion: (ServerRegion) -> Unit,
    onToggleCrossServer: (Boolean) -> Unit,
    onJoinRoom: (MatchRoom) -> Unit,
    onJoinByCode: (String) -> Unit,
    onLoadMoreRooms: () -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalKuroganeStrings.current
    BackHandler { onBack() }

    val profile = (profileState as? UiState.Success)?.data
    val selectedRegion = ServerRegion.fromCode(profile?.preferredRegion ?: "JP-TYO")
    val crossServerEnabled = profile?.crossServerEnabled ?: true
    var codeInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cross-Server Mesh Card
        item {
            Surface(
                color = TacticalSlate,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, if (crossServerEnabled) ElectricCyan else SteelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Hub, contentDescription = null, tint = ElectricCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.crossServerMeshTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.crossServerMeshDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = crossServerEnabled,
                        onCheckedChange = onToggleCrossServer,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = VoidObsidian,
                            checkedTrackColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("cross_server_switch")
                    )
                }
            }
        }

        // Primary Region Node Selector
        item {
            Text(
                text = strings.selectRegion,
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ServerRegion.entries.forEach { region ->
                    val active = region == selectedRegion
                    val pingColor = when {
                        region.basePingMs < 40 -> SafeGreen
                        region.basePingMs < 100 -> AmberGold
                        else -> CrimsonSignal
                    }
                    Surface(
                        color = if (active) ElevatedSlate else TacticalSlate,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(
                            width = if (active) 1.5.dp else 1.dp,
                            color = if (active) ElectricCyan else SteelBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectRegion(region) }
                            .testTag("server_region_${region.code}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = ElectricCyan.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = region.flagLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = strings.regionName(region),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = region.code,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Wifi,
                                    contentDescription = "Latency",
                                    tint = pingColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${region.basePingMs} ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = pingColor
                                )
                            }
                        }
                    }
                }
            }
        }

        // Join by Room Code
        item {
            Text(
                text = strings.joinRoomCode,
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { if (it.length <= 12) codeInput = it.uppercase() },
                    placeholder = { Text(strings.roomCodeHint) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("room_code_input")
                )
                Button(
                    onClick = { onJoinByCode(codeInput) },
                    enabled = codeInput.trim().length >= 4 && !isMatchmakingBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = VoidObsidian
                    ),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("join_room_code_button")
                ) {
                    Text(strings.joinAction, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Open Cross-Server Rooms List
        item {
            Text(
                text = strings.openCrossServerRooms,
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
        }

        when (openRoomsState) {
            is UiState.Loading -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = CrimsonSignal.copy(alpha = 0.16f),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, CrimsonSignal)
                    ) {
                        Text(
                            text = openRoomsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrimsonSignal,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                val rooms = openRoomsState.data
                if (rooms.isEmpty()) {
                    item {
                        Surface(
                            color = TacticalSlate,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, SteelBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = strings.noOpenRooms,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(rooms, key = { it.id }) { room ->
                        val roomRegion = ServerRegion.fromCode(room.primaryRegion)
                        Surface(
                            color = TacticalSlate,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, SteelBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = room.roomCode,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = ElectricCyan
                                        )
                                        if (room.crossServerBridge) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Surface(
                                                color = SafeGreen.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = strings.bridgeActiveBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SafeGreen,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Groups,
                                            contentDescription = null,
                                            tint = TextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${room.playerUids.size}/${room.maxPlayers} • ${strings.regionName(roomRegion)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                Button(
                                    onClick = { onJoinRoom(room) },
                                    enabled = !isMatchmakingBusy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElectricCyan,
                                        contentColor = VoidObsidian
                                    ),
                                    modifier = Modifier.height(48.dp).testTag("join_room_${room.id}")
                                ) {
                                    Text(strings.joinAction, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    if (hasMoreRooms) {
                        item {
                            OutlinedButton(
                                onClick = onLoadMoreRooms,
                                enabled = !isLoadingMoreRooms,
                                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("load_more_rooms_button")
                            ) {
                                if (isLoadingMoreRooms) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = ElectricCyan,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(strings.loadMoreRooms, color = ElectricCyan, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
