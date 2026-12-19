package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ControlsPreferencesRepository
import com.example.data.KuroganeRepository
import com.example.i18n.LocalKuroganeStrings
import com.example.i18n.stringsFor
import com.example.model.AppLanguage
import com.example.ui.ArenaCanvasScreen
import com.example.ui.AuthScreen
import com.example.ui.CommsGraphicsScreen
import com.example.ui.ControlsCustomizerScreen
import com.example.ui.LobbyScreen
import com.example.ui.ServersScreen
import com.example.ui.signOut
import com.example.ui.theme.CyanTint
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.KuroganeTheme
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import com.example.viewmodel.KuroganeViewModel
import com.example.viewmodel.MainDestination
import com.example.voice.VoiceCommsEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KuroganeTheme {
                KuroganeAppRoot()
            }
        }
    }
}

@Composable
fun KuroganeAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepo = remember(context) { ControlsPreferencesRepository(context.applicationContext) }
    val appLanguage by prefsRepo.languageFlow.collectAsState(initial = AppLanguage.EN)
    val strings = remember(appLanguage) { stringsFor(appLanguage) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    CompositionLocalProvider(LocalKuroganeStrings provides strings) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                onToggleLanguage = {
                    scope.launch {
                        val next = if (appLanguage == AppLanguage.EN) AppLanguage.JA else AppLanguage.EN
                        prefsRepo.saveLanguage(next)
                    }
                },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val uid = user.uid
            val defaultCallsign = user.displayName?.take(16)?.ifBlank { "RAIJIN-01" } ?: "RAIJIN-01"
            key(uid) {
                AuthenticatedKuroganeShell(
                    currentUserId = uid,
                    defaultCallsign = defaultCallsign
                )
            }
        }
    }
}

@Composable
fun AuthenticatedKuroganeShell(
    currentUserId: String,
    defaultCallsign: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalKuroganeStrings.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: KuroganeViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repo = KuroganeRepository(db)
                val prefs = ControlsPreferencesRepository(app)
                val voice = VoiceCommsEngine(app)
                KuroganeViewModel(
                    repository = repo,
                    prefsRepository = prefs,
                    voiceEngine = voice,
                    currentUserId = currentUserId,
                    defaultCallsign = defaultCallsign
                )
            }
        }
    )

    DisposableEffect(viewModel) {
        onDispose {
            viewModel.voiceEngine.release()
        }
    }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
    }

    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val openRoomsState by viewModel.openRoomsState.collectAsStateWithLifecycle()
    val hasMoreOpenRooms by viewModel.hasMoreOpenRooms.collectAsStateWithLifecycle()
    val isLoadingMoreRooms by viewModel.isLoadingMoreRooms.collectAsStateWithLifecycle()
    val activeRoom by viewModel.activeRoom.collectAsStateWithLifecycle()
    val remotePlayers by viewModel.remotePlayers.collectAsStateWithLifecycle()
    val voiceSignals by viewModel.voiceSignals.collectAsStateWithLifecycle()
    val controlsConfig by viewModel.controlsConfig.collectAsStateWithLifecycle()
    val graphicsPreset by viewModel.graphicsPreset.collectAsStateWithLifecycle()
    val aspectMode by viewModel.aspectMode.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val arenaState by viewModel.arenaState.collectAsStateWithLifecycle()
    val isMatchmakingBusy by viewModel.isMatchmakingBusy.collectAsStateWithLifecycle()
    val statusMessage by viewModel.actionStatusMessage.collectAsStateWithLifecycle()
    val isMicTransmitting by viewModel.voiceEngine.isTransmitting.collectAsStateWithLifecycle()
    val speakingLevel by viewModel.voiceEngine.speakingLevel.collectAsStateWithLifecycle()
    val voiceChannel by viewModel.voiceChannel.collectAsStateWithLifecycle()

    if (destination == MainDestination.ARENA) {
        ArenaCanvasScreen(
            arenaState = arenaState,
            activeRoom = activeRoom,
            controlsConfig = controlsConfig,
            graphicsPreset = graphicsPreset,
            aspectMode = aspectMode,
            voiceSignals = voiceSignals,
            isMicTransmitting = isMicTransmitting,
            speakingLevel = speakingLevel,
            voiceChannel = voiceChannel,
            hasMicPermission = hasMicPermission,
            onRequestMicPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
            onCycleAspectMode = viewModel::cycleAspectMode,
            onStepFrame = viewModel::stepArena,
            onReload = viewModel::triggerReload,
            onHealPlate = viewModel::triggerHealPlate,
            onDash = viewModel::triggerDash,
            onPing = viewModel::sendTacticalPing,
            onStartVoicePtt = viewModel::startVoicePtt,
            onStopVoicePtt = viewModel::stopVoicePtt,
            onExitToLobby = viewModel::exitArenaToLobby,
            onRedeploy = viewModel::redeployFromArena
        )
        return
    }

    val navItems = listOf(
        Triple(MainDestination.LOBBY, strings.tabDeploy, Icons.Rounded.Bolt),
        Triple(MainDestination.SERVERS, strings.tabServers, Icons.Rounded.Public),
        Triple(MainDestination.CONTROLS, strings.tabControls, Icons.Rounded.Tune),
        Triple(MainDestination.COMMS_GRAPHICS, strings.tabCommsGraphics, Icons.Rounded.GraphicEq)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = VoidObsidian,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = TacticalSlate) {
                        navItems.forEach { (dest, label, icon) ->
                            NavigationBarItem(
                                selected = destination == dest,
                                onClick = { viewModel.navigateTo(dest) },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = CyanTint,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = TacticalSlate) {
                        navItems.forEach { (dest, label, icon) ->
                            NavigationRailItem(
                                selected = destination == dest,
                                onClick = { viewModel.navigateTo(dest) },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = CyanTint,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("rail_${dest.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (destination) {
                        MainDestination.LOBBY -> LobbyScreen(
                            profileState = profileState,
                            activeRoom = activeRoom,
                            remotePlayers = remotePlayers,
                            currentUserId = currentUserId,
                            aspectMode = aspectMode,
                            isMatchmakingBusy = isMatchmakingBusy,
                            statusMessage = statusMessage,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onUpdateProfile = { callsign, opId ->
                                viewModel.updateOperatorAndRegion(callsign = callsign, operatorId = opId)
                            },
                            onQuickDeploy = viewModel::quickDeploy,
                            onCreateRoom = viewModel::createSquadRoom,
                            onLaunchDrop = viewModel::launchDropFromWaitingRoom,
                            onLeaveRoom = viewModel::leaveActiveRoom,
                            onDismissStatus = viewModel::clearStatusMessage
                        )
                        MainDestination.SERVERS -> ServersScreen(
                            profileState = profileState,
                            openRoomsState = openRoomsState,
                            hasMoreRooms = hasMoreOpenRooms,
                            isLoadingMoreRooms = isLoadingMoreRooms,
                            isMatchmakingBusy = isMatchmakingBusy,
                            onSelectRegion = { region -> viewModel.updateOperatorAndRegion(region = region) },
                            onToggleCrossServer = { enabled -> viewModel.updateOperatorAndRegion(crossServerEnabled = enabled) },
                            onJoinRoom = viewModel::joinRoom,
                            onJoinByCode = viewModel::joinRoomByCode,
                            onLoadMoreRooms = viewModel::loadMoreOpenRooms,
                            onBack = { viewModel.navigateTo(MainDestination.LOBBY) }
                        )
                        MainDestination.CONTROLS -> ControlsCustomizerScreen(
                            controlsConfig = controlsConfig,
                            aspectMode = aspectMode,
                            onUpdateElement = viewModel::updateControlElement,
                            onApplyPreset = viewModel::applyControlPreset,
                            onUpdateTuning = viewModel::updateControlTuning,
                            onBack = { viewModel.navigateTo(MainDestination.LOBBY) }
                        )
                        MainDestination.COMMS_GRAPHICS -> CommsGraphicsScreen(
                            hasMicPermission = hasMicPermission,
                            isMicTransmitting = isMicTransmitting,
                            speakingLevel = speakingLevel,
                            voiceChannel = voiceChannel,
                            graphicsPreset = graphicsPreset,
                            aspectMode = aspectMode,
                            language = language,
                            onRequestMicPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            onStartVoiceTest = viewModel::startVoicePtt,
                            onStopVoiceTest = viewModel::stopVoicePtt,
                            onSelectVoiceChannel = viewModel::setVoiceChannel,
                            onSelectGraphics = viewModel::setGraphicsPreset,
                            onSelectAspectMode = viewModel::setAspectMode,
                            onSelectLanguage = viewModel::setLanguage,
                            onSignOut = {
                                viewModel.voiceEngine.release()
                                signOut(credentialManager, scope)
                            },
                            onBack = { viewModel.navigateTo(MainDestination.LOBBY) }
                        )
                        MainDestination.ARENA -> Unit
                    }
                }
            }
        }
    }
}
