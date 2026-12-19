package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ControlsPreferencesRepository
import com.example.data.KuroganeRepository
import com.example.data.RoomPage
import com.example.game.ArenaPhase
import com.example.game.BattleArenaState
import com.example.game.BattleRoyaleEngine
import com.example.game.WORLD_SIZE
import com.example.model.AppLanguage
import com.example.model.ControlElementId
import com.example.model.ControlPreset
import com.example.model.CustomControlsConfig
import com.example.model.GameAspectMode
import com.example.model.GraphicsPreset
import com.example.model.HudControlTransform
import com.example.model.MatchPlayer
import com.example.model.MatchRoom
import com.example.model.OperatorSpec
import com.example.model.ServerRegion
import com.example.model.UserProfile
import com.example.model.VoiceSignal
import com.example.voice.VoiceCommsEngine
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MainDestination {
    LOBBY,
    SERVERS,
    CONTROLS,
    COMMS_GRAPHICS,
    ARENA
}

class KuroganeViewModel(
    private val repository: KuroganeRepository,
    private val prefsRepository: ControlsPreferencesRepository,
    val voiceEngine: VoiceCommsEngine,
    private val currentUserId: String,
    private val defaultCallsign: String
) : ViewModel() {

    private val engine = BattleRoyaleEngine()

    private val _destination = MutableStateFlow(MainDestination.LOBBY)
    val destination: StateFlow<MainDestination> = _destination.asStateFlow()

    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId: StateFlow<String?> = _activeRoomId.asStateFlow()

    private val _arenaState = MutableStateFlow<BattleArenaState?>(null)
    val arenaState: StateFlow<BattleArenaState?> = _arenaState.asStateFlow()

    private val _voiceChannel = MutableStateFlow("squad")
    val voiceChannel: StateFlow<String> = _voiceChannel.asStateFlow()

    private val _actionStatusMessage = MutableStateFlow<String?>(null)
    val actionStatusMessage: StateFlow<String?> = _actionStatusMessage.asStateFlow()

    private val _isMatchmakingBusy = MutableStateFlow(false)
    val isMatchmakingBusy: StateFlow<Boolean> = _isMatchmakingBusy.asStateFlow()

    private val _extraOpenRooms = MutableStateFlow<List<MatchRoom>>(emptyList())
    private val _extraLastCursor = MutableStateFlow<DocumentSnapshot?>(null)
    private val _extraHasMore = MutableStateFlow<Boolean?>(null)
    private val _isLoadingMoreRooms = MutableStateFlow(false)
    val isLoadingMoreRooms: StateFlow<Boolean> = _isLoadingMoreRooms.asStateFlow()

    private var telemetrySyncJob: Job? = null
    private val seenVoiceSignalIds = mutableSetOf<String>()
    private var outcomeRecordedForRoomId: String? = null

    val language: StateFlow<AppLanguage> = prefsRepository.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppLanguage.EN)

    val graphicsPreset: StateFlow<GraphicsPreset> = prefsRepository.graphicsPresetFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), GraphicsPreset.ULTRA)

    val aspectMode: StateFlow<GameAspectMode> = prefsRepository.aspectModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), GameAspectMode.RATIO_16_19)

    val controlsConfig: StateFlow<CustomControlsConfig> = prefsRepository.controlsConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CustomControlsConfig())

    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load operator profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val liveOpenRoomsPageState: StateFlow<UiState<RoomPage>> = repository.observeOpenMatchRooms(currentUserId)
        .map<RoomPage, UiState<RoomPage>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing open rooms", root)
            emit(UiState.Error(root.message ?: "Failed to load cross-server lobbies"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val openRoomsState: StateFlow<UiState<List<MatchRoom>>> = combine(
        liveOpenRoomsPageState,
        _extraOpenRooms
    ) { pageState, extra ->
        when (pageState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> pageState
            is UiState.Success -> UiState.Success((pageState.data.rooms + extra).distinctBy { it.id })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val hasMoreOpenRooms: StateFlow<Boolean> = combine(
        liveOpenRoomsPageState,
        _extraHasMore
    ) { pageState, extraHasMore ->
        extraHasMore ?: (pageState as? UiState.Success)?.data?.hasMore ?: false
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeRoom: StateFlow<MatchRoom?> = _activeRoomId.flatMapLatest { roomId ->
        if (roomId == null) flowOf(null)
        else repository.observeMatchRoom(roomId).catch { error ->
            if (error is CancellationException &&
                generateSequence<Throwable>(error) { it.cause }.none { it is FirebaseFirestoreException }
            ) throw error
            emit(null)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val remotePlayers: StateFlow<List<MatchPlayer>> = _activeRoomId.flatMapLatest { roomId ->
        if (roomId == null) flowOf(emptyList())
        else repository.observeMatchPlayers(roomId, currentUserId).catch { error ->
            if (error is CancellationException &&
                generateSequence<Throwable>(error) { it.cause }.none { it is FirebaseFirestoreException }
            ) throw error
            emit(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val voiceSignals: StateFlow<List<VoiceSignal>> = _activeRoomId.flatMapLatest { roomId ->
        if (roomId == null) flowOf(emptyList())
        else repository.observeVoiceSignals(roomId, currentUserId).catch { error ->
            if (error is CancellationException &&
                generateSequence<Throwable>(error) { it.cause }.none { it is FirebaseFirestoreException }
            ) throw error
            emit(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            val lang = language.value
            repository.ensureUserProfile(defaultCallsign, lang.code)
        }

        // Play incoming voice audio bursts from remote squadmates
        viewModelScope.launch {
            voiceSignals.collect { signals ->
                signals.forEach { sig ->
                    if (sig.id.isNotBlank() && seenVoiceSignalIds.add(sig.id)) {
                        if (sig.senderUid != currentUserId &&
                            sig.audioBase64.isNotBlank() &&
                            _voiceChannel.value != "muted"
                        ) {
                            voiceEngine.playRemoteVoiceBurst(sig.audioBase64)
                        }
                    }
                }
            }
        }

        // When host transitions activeRoom status to "dropping" or "active", auto-launch Arena for joined players
        viewModelScope.launch {
            activeRoom.collect { room ->
                if (room != null &&
                    (room.status == "dropping" || room.status == "active") &&
                    _destination.value != MainDestination.ARENA
                ) {
                    launchLocalArena(room)
                }
            }
        }
    }

    fun navigateTo(dest: MainDestination) {
        _destination.value = dest
    }

    fun clearStatusMessage() {
        _actionStatusMessage.value = null
    }

    fun loadMoreOpenRooms() {
        if (_isLoadingMoreRooms.value) return
        val cursor = _extraLastCursor.value
            ?: (liveOpenRoomsPageState.value as? UiState.Success)?.data?.lastCursor
            ?: return
        viewModelScope.launch {
            _isLoadingMoreRooms.value = true
            val result = repository.fetchMoreOpenMatchRooms(currentUserId, cursor)
            result.onSuccess { page ->
                _extraOpenRooms.value = (_extraOpenRooms.value + page.rooms).distinctBy { it.id }
                _extraLastCursor.value = page.lastCursor
                _extraHasMore.value = page.hasMore
            }.onFailure { err ->
                _actionStatusMessage.value = err.message ?: "Failed to load more lobbies"
            }
            _isLoadingMoreRooms.value = false
        }
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val next = if (language.value == AppLanguage.EN) AppLanguage.JA else AppLanguage.EN
            prefsRepository.saveLanguage(next)
            val profile = (userProfileState.value as? UiState.Success)?.data
            if (profile != null) {
                repository.updateUserProfile(
                    callsign = profile.callsign,
                    operatorId = profile.operatorId,
                    preferredLanguage = next.code,
                    preferredRegion = profile.preferredRegion,
                    crossServerEnabled = profile.crossServerEnabled
                )
            }
        }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            prefsRepository.saveLanguage(lang)
            val profile = (userProfileState.value as? UiState.Success)?.data
            if (profile != null) {
                repository.updateUserProfile(
                    callsign = profile.callsign,
                    operatorId = profile.operatorId,
                    preferredLanguage = lang.code,
                    preferredRegion = profile.preferredRegion,
                    crossServerEnabled = profile.crossServerEnabled
                )
            }
        }
    }

    fun setGraphicsPreset(preset: GraphicsPreset) {
        viewModelScope.launch {
            prefsRepository.saveGraphicsPreset(preset)
        }
    }

    fun setAspectMode(mode: GameAspectMode) {
        viewModelScope.launch {
            prefsRepository.saveAspectMode(mode)
        }
    }

    fun cycleAspectMode() {
        val entries = GameAspectMode.entries
        val next = entries[(entries.indexOf(aspectMode.value) + 1) % entries.size]
        setAspectMode(next)
    }

    fun updateOperatorAndRegion(
        callsign: String? = null,
        operatorId: String? = null,
        region: ServerRegion? = null,
        crossServerEnabled: Boolean? = null
    ) {
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data ?: return@launch
            val res = repository.updateUserProfile(
                callsign = callsign ?: profile.callsign,
                operatorId = operatorId ?: profile.operatorId,
                preferredLanguage = language.value.code,
                preferredRegion = region?.code ?: profile.preferredRegion,
                crossServerEnabled = crossServerEnabled ?: profile.crossServerEnabled
            )
            if (res.isFailure) {
                _actionStatusMessage.value = res.exceptionOrNull()?.message
            }
        }
    }

    fun quickDeploy() {
        if (_isMatchmakingBusy.value) return
        viewModelScope.launch {
            _isMatchmakingBusy.value = true
            val profile = currentProfileOrFallback()
            val result = repository.quickMatchmake(profile)
            result.onSuccess { room ->
                _activeRoomId.value = room.id
                if (room.hostId == currentUserId) {
                    repository.updateMatchRoomState(room.id, "dropping", 0.95, 0.5, 0.5)
                }
                launchLocalArena(room)
            }.onFailure { err ->
                _actionStatusMessage.value = err.message ?: "Matchmaking failed"
            }
            _isMatchmakingBusy.value = false
        }
    }

    fun createSquadRoom() {
        if (_isMatchmakingBusy.value) return
        viewModelScope.launch {
            _isMatchmakingBusy.value = true
            val profile = currentProfileOrFallback()
            val result = repository.createMatchRoom(profile)
            result.onSuccess { room ->
                _activeRoomId.value = room.id
            }.onFailure { err ->
                _actionStatusMessage.value = err.message ?: "Failed to create room"
            }
            _isMatchmakingBusy.value = false
        }
    }

    fun joinRoom(room: MatchRoom) {
        if (_isMatchmakingBusy.value) return
        viewModelScope.launch {
            _isMatchmakingBusy.value = true
            val profile = currentProfileOrFallback()
            val result = repository.joinMatchRoom(room, profile)
            result.onSuccess { joined ->
                _activeRoomId.value = joined.id
            }.onFailure { err ->
                _actionStatusMessage.value = err.message ?: "Failed to join room"
            }
            _isMatchmakingBusy.value = false
        }
    }

    fun joinRoomByCode(code: String) {
        if (_isMatchmakingBusy.value || code.isBlank()) return
        viewModelScope.launch {
            _isMatchmakingBusy.value = true
            val profile = currentProfileOrFallback()
            val result = repository.joinRoomByCode(code, profile)
            result.onSuccess { joined ->
                _activeRoomId.value = joined.id
            }.onFailure { err ->
                _actionStatusMessage.value = err.message ?: "Room code not found"
            }
            _isMatchmakingBusy.value = false
        }
    }

    fun leaveActiveRoom() {
        val room = activeRoom.value ?: run {
            _activeRoomId.value = null
            return
        }
        viewModelScope.launch {
            stopArenaAndSync()
            repository.leaveMatchRoom(room)
            _activeRoomId.value = null
            _destination.value = MainDestination.LOBBY
        }
    }

    fun launchDropFromWaitingRoom() {
        val room = activeRoom.value ?: return
        viewModelScope.launch {
            if (room.hostId == currentUserId) {
                repository.updateMatchRoomState(room.id, "dropping", 0.95, 0.5, 0.5)
            }
            launchLocalArena(room)
        }
    }

    private fun launchLocalArena(room: MatchRoom) {
        val profile = currentProfileOrFallback()
        outcomeRecordedForRoomId = null
        seenVoiceSignalIds.clear()
        _arenaState.value = engine.createInitialState(
            localUid = currentUserId,
            localCallsign = profile.callsign,
            localOperator = OperatorSpec.fromId(profile.operatorId),
            localRegion = ServerRegion.fromCode(profile.preferredRegion),
            remotePlayers = remotePlayers.value
        )
        _destination.value = MainDestination.ARENA
        startTelemetrySyncLoop(room.id)
    }

    private fun startTelemetrySyncLoop(roomId: String) {
        telemetrySyncJob?.cancel()
        telemetrySyncJob = viewModelScope.launch {
            var lastSignature = ""
            var ticksSinceSync = 0
            while (isActive && _destination.value == MainDestination.ARENA) {
                delay(450L)
                ticksSinceSync++
                val arena = _arenaState.value ?: continue
                val local = arena.localPlayer ?: continue
                val room = activeRoom.value
                val memberUids = room?.playerUids ?: listOf(currentUserId)
                val lastPing = arena.pings.lastOrNull()
                val updateHostRoom = room != null && room.hostId == currentUserId && room.status != "finished"
                val targetStatus = when (arena.phase) {
                    ArenaPhase.DROPPING -> "dropping"
                    ArenaPhase.COMBAT -> "active"
                    ArenaPhase.FINISHED -> "finished"
                }
                val signature = buildString {
                    append(((local.x / WORLD_SIZE) * 200f).roundToInt())
                    append(':').append(((local.y / WORLD_SIZE) * 200f).roundToInt())
                    append(':').append(local.hp.toInt())
                    append(':').append(local.shield.toInt())
                    append(':').append(local.kills)
                    append(':').append(local.weapon.id)
                    append(':').append(local.alive)
                    append(':').append(voiceEngine.isTransmitting.value)
                    append(':').append(lastPing?.type ?: "none")
                    append(':').append(targetStatus)
                    append(':').append((arena.zoneRadius / WORLD_SIZE * 100f).roundToInt())
                }
                if (signature == lastSignature && ticksSinceSync < 4 && arena.phase != ArenaPhase.FINISHED) {
                    continue
                }
                lastSignature = signature
                ticksSinceSync = 0

                repository.syncPlayerAndRoomState(
                    roomId = roomId,
                    memberUids = memberUids,
                    posX = (local.x / WORLD_SIZE).toDouble(),
                    posY = (local.y / WORLD_SIZE).toDouble(),
                    headingDeg = Math.toDegrees(local.headingRad.toDouble()).coerceIn(-360.0, 360.0),
                    hp = local.hp.toInt(),
                    shield = local.shield.toInt(),
                    kills = local.kills,
                    weaponId = local.weapon.id,
                    alive = local.alive,
                    micActive = voiceEngine.isTransmitting.value,
                    speakingLevel = voiceEngine.speakingLevel.value.toDouble(),
                    voiceChannel = _voiceChannel.value,
                    pingX = ((lastPing?.x ?: local.x) / WORLD_SIZE).toDouble(),
                    pingY = ((lastPing?.y ?: local.y) / WORLD_SIZE).toDouble(),
                    pingType = lastPing?.type ?: "none",
                    updateHostRoom = updateHostRoom,
                    roomStatus = targetStatus,
                    zoneRadius = (arena.zoneRadius / WORLD_SIZE).toDouble().coerceIn(0.05, 1.0),
                    zoneCenterX = (arena.zoneCenterX / WORLD_SIZE).toDouble().coerceIn(0.0, 1.0),
                    zoneCenterY = (arena.zoneCenterY / WORLD_SIZE).toDouble().coerceIn(0.0, 1.0),
                    winnerUid = if (arena.phase == ArenaPhase.FINISHED && arena.didWin) currentUserId else ""
                )
            }
        }
    }

    fun stepArena(
        dtSec: Float,
        moveX: Float,
        moveY: Float,
        aimX: Float,
        aimY: Float,
        isFiring: Boolean,
        isAds: Boolean
    ) {
        val current = _arenaState.value ?: return
        val ctrl = controlsConfig.value
        val next = engine.step(
            state = current,
            dtSec = dtSec,
            moveX = moveX,
            moveY = moveY,
            aimX = aimX,
            aimY = aimY,
            isFiring = isFiring,
            isAds = isAds,
            autoFire = ctrl.autoFire,
            aimAssist = ctrl.aimAssist,
            sensitivity = ctrl.aimSensitivity,
            remotePlayers = remotePlayers.value,
            localMicActive = voiceEngine.isTransmitting.value,
            localSpeakingLevel = voiceEngine.speakingLevel.value
        )
        _arenaState.value = next

        if (next.phase == ArenaPhase.FINISHED) {
            val roomId = _activeRoomId.value ?: "solo"
            if (outcomeRecordedForRoomId != roomId) {
                outcomeRecordedForRoomId = roomId
                val elims = next.localPlayer?.kills ?: 0
                viewModelScope.launch {
                    repository.recordMatchOutcome(won = next.didWin, eliminations = elims)
                }
            }
        }
    }

    fun triggerReload() {
        _arenaState.value = _arenaState.value?.let { engine.triggerLocalReload(it) }
    }

    fun triggerHealPlate() {
        _arenaState.value = _arenaState.value?.let { engine.triggerLocalPlateHeal(it) }
    }

    fun triggerDash() {
        _arenaState.value = _arenaState.value?.let { engine.triggerLocalDash(it) }
    }

    fun sendTacticalPing(type: String, calloutKey: String) {
        val profile = currentProfileOrFallback()
        _arenaState.value = _arenaState.value?.let {
            engine.addTacticalPing(it, type, profile.callsign)
        }
        val roomId = _activeRoomId.value ?: return
        val members = activeRoom.value?.playerUids ?: listOf(currentUserId)
        val channel = if (_voiceChannel.value == "proximity") "proximity" else "squad"
        viewModelScope.launch {
            repository.sendVoiceSignal(
                roomId = roomId,
                memberUids = members,
                profile = profile,
                channel = channel,
                calloutKey = calloutKey
            )
        }
    }

    fun setVoiceChannel(channel: String) {
        _voiceChannel.value = channel
        if (channel == "muted") {
            voiceEngine.stopCapture()
        }
    }

    fun startVoicePtt() {
        if (_voiceChannel.value == "muted") _voiceChannel.value = "squad"
        voiceEngine.startCapture { audioBase64, durationMs ->
            val roomId = _activeRoomId.value ?: return@startCapture
            val members = activeRoom.value?.playerUids ?: listOf(currentUserId)
            val profile = currentProfileOrFallback()
            val channel = if (_voiceChannel.value == "proximity") "proximity" else "squad"
            viewModelScope.launch {
                repository.sendVoiceSignal(
                    roomId = roomId,
                    memberUids = members,
                    profile = profile,
                    channel = channel,
                    calloutKey = "voice_burst",
                    audioBase64 = audioBase64,
                    durationMs = durationMs
                )
            }
        }
    }

    fun stopVoicePtt() {
        voiceEngine.stopCapture()
    }

    fun exitArenaToLobby() {
        viewModelScope.launch {
            stopArenaAndSync()
            activeRoom.value?.let { repository.leaveMatchRoom(it) }
            _activeRoomId.value = null
            _destination.value = MainDestination.LOBBY
        }
    }

    fun redeployFromArena() {
        viewModelScope.launch {
            stopArenaAndSync()
            activeRoom.value?.let { repository.leaveMatchRoom(it) }
            _activeRoomId.value = null
            quickDeploy()
        }
    }

    private fun stopArenaAndSync() {
        telemetrySyncJob?.cancel()
        telemetrySyncJob = null
        voiceEngine.stopCapture()
        _arenaState.value = null
    }

    fun updateControlElement(id: ControlElementId, transform: HudControlTransform) {
        val current = controlsConfig.value
        val updated = current.copy(
            elements = current.elements.toMutableMap().apply { put(id, transform) }
        )
        viewModelScope.launch {
            prefsRepository.saveControlsConfig(updated)
        }
    }

    fun applyControlPreset(preset: ControlPreset) {
        viewModelScope.launch {
            prefsRepository.applyPreset(preset)
        }
    }

    fun updateControlTuning(
        sensitivity: Float? = null,
        autoFire: Boolean? = null,
        aimAssist: Boolean? = null
    ) {
        val current = controlsConfig.value
        val updated = current.copy(
            aimSensitivity = sensitivity ?: current.aimSensitivity,
            autoFire = autoFire ?: current.autoFire,
            aimAssist = aimAssist ?: current.aimAssist
        )
        viewModelScope.launch {
            prefsRepository.saveControlsConfig(updated)
        }
    }

    private fun currentProfileOrFallback(): UserProfile {
        return (userProfileState.value as? UiState.Success)?.data ?: UserProfile(
            id = currentUserId,
            userId = currentUserId,
            callsign = defaultCallsign,
            operatorId = "raijin",
            preferredLanguage = language.value.code,
            preferredRegion = if (language.value == AppLanguage.JA) ServerRegion.JP_TYO.code else ServerRegion.CROSS_GLOBAL.code,
            crossServerEnabled = true
        )
    }

    override fun onCleared() {
        super.onCleared()
        stopArenaAndSync()
    }

    private companion object {
        const val TAG = "KuroganeVM"
    }
}
