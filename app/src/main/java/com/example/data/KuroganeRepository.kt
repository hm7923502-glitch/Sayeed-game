package com.example.data

import android.content.Context
import com.example.R
import com.example.model.MatchPlayer
import com.example.model.MatchRoom
import com.example.model.ServerRegion
import com.example.model.UserProfile
import com.example.model.VoiceSignal
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.random.Random

data class RoomPage(
    val rooms: List<MatchRoom>,
    val lastCursor: DocumentSnapshot?,
    val hasMore: Boolean
)

class KuroganeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        const val OPEN_ROOMS_PAGE_SIZE = 10
        const val MAX_MATCH_PLAYERS = 16L
        const val VOICE_SIGNAL_LIMIT = 16L
    }
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        defaultCallsign: String,
        preferredLanguage: String
    ): Result<UserProfile> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (existing != null) {
                return Result.success(existing)
            }
            val safeCallsign = sanitizeCallsign(defaultCallsign)
            val lang = if (preferredLanguage == "ja") "ja" else "en"
            val defaultRegion = if (lang == "ja") ServerRegion.JP_TYO.code else ServerRegion.CROSS_GLOBAL.code
            val payload = mapOf(
                "userId" to uid,
                "callsign" to safeCallsign,
                "operatorId" to "raijin",
                "preferredLanguage" to lang,
                "preferredRegion" to defaultRegion,
                "crossServerEnabled" to true,
                "wins" to 0L,
                "eliminations" to 0L,
                "matchesPlayed" to 0L,
                "rankPoints" to 1000L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                UserProfile(
                    id = uid,
                    userId = uid,
                    callsign = safeCallsign,
                    operatorId = "raijin",
                    preferredLanguage = lang,
                    preferredRegion = defaultRegion,
                    crossServerEnabled = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        callsign: String,
        operatorId: String,
        preferredLanguage: String,
        preferredRegion: String,
        crossServerEnabled: Boolean
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val safeCallsign = sanitizeCallsign(callsign)
            val safeOp = if (operatorId in setOf("raijin", "kagerou", "tetsu")) operatorId else "raijin"
            val safeLang = if (preferredLanguage == "ja") "ja" else "en"
            val safeRegion = ServerRegion.fromCode(preferredRegion).code
            db.collection("users").document(uid).update(
                mapOf(
                    "callsign" to safeCallsign,
                    "operatorId" to safeOp,
                    "preferredLanguage" to safeLang,
                    "preferredRegion" to safeRegion,
                    "crossServerEnabled" to crossServerEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchOutcome(won: Boolean, eliminations: Int): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val safeElims = eliminations.coerceIn(0, 99).toLong()
            val rpDelta = (if (won) 45L else 10L) + safeElims * 8L
            db.collection("users").document(uid).update(
                mapOf(
                    "wins" to FieldValue.increment(if (won) 1L else 0L),
                    "eliminations" to FieldValue.increment(safeElims),
                    "matchesPlayed" to FieldValue.increment(1L),
                    "rankPoints" to FieldValue.increment(rpDelta),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeOpenMatchRooms(
        currentUserId: String,
        pageSize: Int = OPEN_ROOMS_PAGE_SIZE
    ): Flow<RoomPage> = flow {
        val uid = requireUserId()
        check(uid == currentUserId) { "Session UID mismatch." }
        val path = "match_rooms"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", "waiting")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(pageSize.toLong())
                .snapshots()
                .map { snapshot ->
                    val rooms = snapshot.toObjects(
                        MatchRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    RoomPage(
                        rooms = rooms,
                        lastCursor = snapshot.documents.lastOrNull(),
                        hasMore = snapshot.documents.size >= pageSize
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchMoreOpenMatchRooms(
        currentUserId: String,
        afterCursor: DocumentSnapshot,
        pageSize: Int = OPEN_ROOMS_PAGE_SIZE
    ): Result<RoomPage> {
        val path = "match_rooms"
        return try {
            val uid = requireUserId()
            check(uid == currentUserId) { "Session UID mismatch." }
            val snapshot = db.collection(path)
                .whereEqualTo("status", "waiting")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .startAfter(afterCursor)
                .limit(pageSize.toLong())
                .get()
                .await()
            val rooms = snapshot.toObjects(
                MatchRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(
                RoomPage(
                    rooms = rooms,
                    lastCursor = snapshot.documents.lastOrNull(),
                    hasMore = snapshot.documents.size >= pageSize
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun observeMatchRoom(roomId: String): Flow<MatchRoom?> = flow {
        val uid = requireUserId()
        val path = "match_rooms/$roomId"
        emitAll(
            db.collection("match_rooms").document(roomId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createMatchRoom(profile: UserProfile): Result<MatchRoom> {
        var path = "match_rooms"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("match_rooms").document()
            val roomId = roomRef.id
            path = roomRef.path
            val roomCode = generateRoomCode()
            val region = ServerRegion.fromCode(profile.preferredRegion)

            val roomPayload = mapOf(
                "hostId" to uid,
                "roomCode" to roomCode,
                "primaryRegion" to region.code,
                "crossServerBridge" to profile.crossServerEnabled,
                "status" to "waiting",
                "playerUids" to listOf(uid),
                "maxPlayers" to 12L,
                "zoneRadius" to 0.95,
                "zoneCenterX" to 0.5,
                "zoneCenterY" to 0.5,
                "winnerUid" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val playerRef = roomRef.collection("players").document(uid)
            val playerPayload = buildInitialPlayerPayload(
                uid = uid,
                roomId = roomId,
                memberUids = listOf(uid),
                profile = profile,
                latencyMs = region.basePingMs.toLong()
            )
            db.runBatch { batch ->
                batch.set(roomRef, roomPayload)
                batch.set(playerRef, playerPayload)
            }.await()

            val createdRoom = MatchRoom(
                id = roomId,
                hostId = uid,
                roomCode = roomCode,
                primaryRegion = region.code,
                crossServerBridge = profile.crossServerEnabled,
                status = "waiting",
                playerUids = listOf(uid),
                maxPlayers = 12L
            )
            Result.success(createdRoom)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinMatchRoom(room: MatchRoom, profile: UserProfile): Result<MatchRoom> {
        val path = "match_rooms/${room.id}"
        return try {
            val uid = requireUserId()
            require(room.id.isNotBlank()) { "Room ID required" }
            val roomRef = db.collection("match_rooms").document(room.id)
            val updatedMemberUids = (room.playerUids + uid).distinct().take(16)
            val region = ServerRegion.fromCode(profile.preferredRegion)
            val playerRef = roomRef.collection("players").document(uid)
            val existingPlayer = playerRef.get().await()

            db.runBatch { batch ->
                if (uid !in room.playerUids) {
                    batch.update(
                        roomRef,
                        mapOf(
                            "playerUids" to FieldValue.arrayUnion(uid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (!existingPlayer.exists()) {
                    batch.set(
                        playerRef,
                        buildInitialPlayerPayload(
                            uid = uid,
                            roomId = room.id,
                            memberUids = updatedMemberUids,
                            profile = profile,
                            latencyMs = region.basePingMs.toLong()
                        )
                    )
                } else {
                    batch.update(
                        playerRef,
                        mapOf(
                            "memberUids" to updatedMemberUids,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(room.copy(playerUids = updatedMemberUids))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(roomCodeInput: String, profile: UserProfile): Result<MatchRoom> {
        val code = roomCodeInput.trim().uppercase()
        return try {
            val uid = requireUserId()
            require(code.length in 4..12) { "Invalid room code" }
            val snapshot = db.collection("match_rooms")
                .whereEqualTo("status", "waiting")
                .whereEqualTo("roomCode", code)
                .limit(1)
                .get()
                .await()
            val room = snapshot.toObjects(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .firstOrNull()
                ?: return Result.failure(IllegalStateException("Room $code not found or already active"))
            joinMatchRoom(room, profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "match_rooms")
            Result.failure(e)
        }
    }

    suspend fun quickMatchmake(profile: UserProfile): Result<MatchRoom> {
        return try {
            requireUserId()
            val baseQuery = db.collection("match_rooms")
                .whereEqualTo("status", "waiting")
            val targetedQuery = if (profile.crossServerEnabled) {
                baseQuery
            } else {
                baseQuery.whereEqualTo("primaryRegion", profile.preferredRegion)
            }
            val openRooms = targetedQuery
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(5)
                .get()
                .await()
                .toObjects(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            val candidate = openRooms.firstOrNull { room ->
                room.playerUids.size < room.maxPlayers &&
                    (room.crossServerBridge || room.primaryRegion == profile.preferredRegion)
            }
            if (candidate != null) {
                joinMatchRoom(candidate, profile)
            } else {
                createMatchRoom(profile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "match_rooms")
            Result.failure(e)
        }
    }

    suspend fun leaveMatchRoom(room: MatchRoom): Result<Unit> {
        val path = "match_rooms/${room.id}"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("match_rooms").document(room.id)
            val playerRef = roomRef.collection("players").document(uid)
            db.runBatch { batch ->
                batch.delete(playerRef)
                if (room.hostId == uid && (room.playerUids.size <= 1 || room.status == "finished")) {
                    batch.delete(roomRef)
                } else if (room.status == "waiting" && uid in room.playerUids && room.hostId != uid) {
                    batch.update(
                        roomRef,
                        mapOf(
                            "playerUids" to FieldValue.arrayRemove(uid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMatchRoomState(
        roomId: String,
        status: String,
        zoneRadius: Double,
        zoneCenterX: Double,
        zoneCenterY: Double,
        winnerUid: String = ""
    ): Result<Unit> {
        val path = "match_rooms/$roomId"
        return try {
            requireUserId()
            val safeStatus = if (status in setOf("waiting", "dropping", "active", "finished")) status else "active"
            db.collection("match_rooms").document(roomId).update(
                mapOf(
                    "status" to safeStatus,
                    "zoneRadius" to zoneRadius.coerceIn(0.05, 1.0),
                    "zoneCenterX" to zoneCenterX.coerceIn(0.0, 1.0),
                    "zoneCenterY" to zoneCenterY.coerceIn(0.0, 1.0),
                    "winnerUid" to winnerUid.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMatchPlayers(roomId: String, currentUserId: String): Flow<List<MatchPlayer>> = flow {
        val uid = requireUserId()
        check(uid == currentUserId) { "Session UID mismatch." }
        val path = "match_rooms/$roomId/players"
        emitAll(
            db.collection("match_rooms").document(roomId).collection("players")
                .whereArrayContains("memberUids", uid)
                .limit(MAX_MATCH_PLAYERS)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MatchPlayer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncPlayerAndRoomState(
        roomId: String,
        memberUids: List<String>,
        posX: Double,
        posY: Double,
        headingDeg: Double,
        hp: Int,
        shield: Int,
        kills: Int,
        weaponId: String,
        alive: Boolean,
        micActive: Boolean,
        speakingLevel: Double,
        voiceChannel: String,
        pingX: Double,
        pingY: Double,
        pingType: String,
        updateHostRoom: Boolean = false,
        roomStatus: String = "active",
        zoneRadius: Double = 0.95,
        zoneCenterX: Double = 0.5,
        zoneCenterY: Double = 0.5,
        winnerUid: String = ""
    ): Result<Unit> {
        var path = "match_rooms/$roomId/players"
        return try {
            val uid = requireUserId()
            path = "match_rooms/$roomId/players/$uid"
            val safeMembers = (memberUids + uid).distinct().take(16)
            val safeChannel = if (voiceChannel in setOf("squad", "proximity", "muted")) voiceChannel else "squad"
            val safePingType = if (pingType in setOf("none", "enemy", "loot", "regroup")) pingType else "none"
            val roomRef = db.collection("match_rooms").document(roomId)
            val playerRef = roomRef.collection("players").document(uid)

            val playerUpdate = mapOf(
                "memberUids" to safeMembers,
                "posX" to posX.coerceIn(0.0, 1.0),
                "posY" to posY.coerceIn(0.0, 1.0),
                "headingDeg" to headingDeg.coerceIn(-360.0, 360.0),
                "hp" to hp.coerceIn(0, 100).toLong(),
                "shield" to shield.coerceIn(0, 100).toLong(),
                "kills" to kills.coerceIn(0, 99).toLong(),
                "weaponId" to weaponId.take(32).ifBlank { "kuro_47" },
                "alive" to alive,
                "micActive" to micActive,
                "speakingLevel" to speakingLevel.coerceIn(0.0, 1.0),
                "voiceChannel" to safeChannel,
                "pingX" to pingX.coerceIn(0.0, 1.0),
                "pingY" to pingY.coerceIn(0.0, 1.0),
                "pingType" to safePingType,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (updateHostRoom) {
                val safeStatus = if (roomStatus in setOf("waiting", "dropping", "active", "finished")) roomStatus else "active"
                val roomUpdate = mapOf(
                    "status" to safeStatus,
                    "zoneRadius" to zoneRadius.coerceIn(0.05, 1.0),
                    "zoneCenterX" to zoneCenterX.coerceIn(0.0, 1.0),
                    "zoneCenterY" to zoneCenterY.coerceIn(0.0, 1.0),
                    "winnerUid" to winnerUid.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.runBatch { batch ->
                    batch.update(playerRef, playerUpdate)
                    batch.update(roomRef, roomUpdate)
                }.await()
            } else {
                playerRef.update(playerUpdate).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeVoiceSignals(roomId: String, currentUserId: String): Flow<List<VoiceSignal>> = flow {
        val uid = requireUserId()
        check(uid == currentUserId) { "Session UID mismatch." }
        val path = "match_rooms/$roomId/voice_signals"
        emitAll(
            db.collection("match_rooms").document(roomId).collection("voice_signals")
                .whereArrayContains("memberUids", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(VOICE_SIGNAL_LIMIT)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VoiceSignal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendVoiceSignal(
        roomId: String,
        memberUids: List<String>,
        profile: UserProfile,
        channel: String,
        calloutKey: String,
        audioBase64: String = "",
        durationMs: Int = 0
    ): Result<Unit> {
        var path = "match_rooms/$roomId/voice_signals"
        return try {
            val uid = requireUserId()
            val signalId = "sig_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            path = "match_rooms/$roomId/voice_signals/$signalId"
            val safeMembers = (memberUids + uid).distinct().take(16)
            val safeChannel = if (channel == "proximity") "proximity" else "squad"
            val safeAudio = audioBase64.take(32000)
            db.collection("match_rooms").document(roomId)
                .collection("voice_signals").document(signalId)
                .set(
                    mapOf(
                        "senderUid" to uid,
                        "senderCallsign" to sanitizeCallsign(profile.callsign),
                        "originRegion" to ServerRegion.fromCode(profile.preferredRegion).code,
                        "roomId" to roomId,
                        "memberUids" to safeMembers,
                        "channel" to safeChannel,
                        "calloutKey" to calloutKey.take(32).ifBlank { "voice_burst" },
                        "audioBase64" to safeAudio,
                        "durationMs" to durationMs.coerceIn(0, 5000).toLong(),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun buildInitialPlayerPayload(
        uid: String,
        roomId: String,
        memberUids: List<String>,
        profile: UserProfile,
        latencyMs: Long
    ): Map<String, Any> = mapOf(
        "userId" to uid,
        "roomId" to roomId,
        "memberUids" to memberUids,
        "callsign" to sanitizeCallsign(profile.callsign),
        "operatorId" to profile.operatorId,
        "originRegion" to ServerRegion.fromCode(profile.preferredRegion).code,
        "latencyMs" to latencyMs.coerceIn(0L, 999L),
        "posX" to 0.5,
        "posY" to 0.5,
        "headingDeg" to 0.0,
        "hp" to 100L,
        "shield" to 50L,
        "kills" to 0L,
        "weaponId" to "kuro_47",
        "alive" to true,
        "micActive" to false,
        "speakingLevel" to 0.0,
        "voiceChannel" to "squad",
        "pingX" to 0.5,
        "pingY" to 0.5,
        "pingType" to "none",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun sanitizeCallsign(raw: String): String {
        val trimmed = raw.trim()
        return when {
            trimmed.length < 2 -> "OP-${Random.nextInt(100, 999)}"
            trimmed.length > 24 -> trimmed.take(24)
            else -> trimmed
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }
}
