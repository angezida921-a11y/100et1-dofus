package com.example.data

import android.content.Context
import com.example.R
import com.example.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class MultiplayerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Vous devez être connecté avec Google pour accéder au multijoueur.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> {
        val path = "users/$userId"
        return db.collection("users").document(userId)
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
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.GET, path)
                }
                throw error
            }
    }

    suspend fun ensureUserProfile(displayName: String, token: PlayerToken): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            val cleanName = displayName.trim().ifBlank { "Aventurier" }.take(40)
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "preferredToken" to token.name,
                    "gamesPlayed" to 0L,
                    "gamesWon" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredToken(token: PlayerToken): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "preferredToken" to token.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordGameOutcome(won: Boolean): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val updates = mutableMapOf<String, Any>(
                "gamesPlayed" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (won) {
                updates["gamesWon"] = FieldValue.increment(1L)
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observePublicWaitingRooms(): Flow<List<MultiplayerRoom>> = flow {
        val uid = requireUserId()
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereEqualTo("status", "waiting")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { MultiplayerMapper.snapshotToRoom(it) }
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

    fun observeMyRooms(): Flow<List<MultiplayerRoom>> = flow {
        val uid = requireUserId()
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { MultiplayerMapper.snapshotToRoom(it) }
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

    fun observeRoom(roomCode: String): Flow<MultiplayerRoom?> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomCode"
        emitAll(
            db.collection("rooms").document(roomCode)
                .snapshots()
                .map { snapshot -> MultiplayerMapper.snapshotToRoom(snapshot) }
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

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    suspend fun createRoom(
        hostName: String,
        hostToken: PlayerToken,
        maxPlayers: Int,
        startingPioux: Long,
        visibility: String,
        fillWithBots: Boolean
    ): Result<String> {
        var docPath = "rooms"
        return try {
            val uid = requireUserId()
            val cleanHostName = hostName.trim().ifBlank { "Hôte Dofus" }.take(40)
            val clampedMax = maxPlayers.coerceIn(2, 12)
            val clampedPioux = startingPioux.coerceIn(500_000L, 5_000_000L)
            val safeVis = if (visibility == "private") "private" else "public"

            var createdCode = ""
            repeat(5) {
                val candidate = generateRoomCode()
                val ref = db.collection("rooms").document(candidate)
                if (!ref.get().await().exists()) {
                    createdCode = candidate
                    return@repeat
                }
            }
            if (createdCode.isEmpty()) createdCode = generateRoomCode()
            docPath = "rooms/$createdCode"

            val hostPlayer = Player(
                id = 0,
                uid = uid,
                name = cleanHostName,
                color = MultiplayerMapper.playerPalette[0],
                token = hostToken,
                isBot = false,
                pioux = clampedPioux,
                position = 0,
                trapStock = 2
            )

            val payload = mapOf(
                "roomCode" to createdCode,
                "hostUid" to uid,
                "hostName" to cleanHostName,
                "status" to "waiting",
                "visibility" to safeVis,
                "maxPlayers" to clampedMax,
                "startingPioux" to clampedPioux,
                "fillWithBots" to fillWithBots,
                "memberUids" to listOf(uid),
                "players" to listOf(MultiplayerMapper.playerToMap(hostPlayer)),
                "tileStates" to emptyMap<String, Any>(),
                "traps" to emptyList<Any>(),
                "alliances" to emptyList<String>(),
                "bankPioux" to (BoardData.INITIAL_BANK_PIOUX - clampedPioux).coerceAtLeast(0L),
                "currentPlayerIndex" to 0,
                "activeTurnUid" to uid,
                "turnPhase" to TurnPhase.WAITING_TO_ROLL.name,
                "dice1" to 1,
                "dice2" to 1,
                "consecutiveDoubles" to 0,
                "rolledDoublesThisTurn" to false,
                "activeCardId" to 0,
                "pendingPurchaseTileId" to -1,
                "cardDeckOrder" to emptyList<Int>(),
                "deckCursor" to 0,
                "logs" to listOf("Salon #$createdCode créé par $cleanHostName"),
                "bannerMessage" to "En attente des joueurs ($createdCode)...",
                "winnerId" to -1,
                "stateVersion" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(createdCode).set(payload).await()
            Result.success(createdCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(
        rawCode: String,
        playerName: String,
        token: PlayerToken
    ): Result<String> {
        val code = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }.take(6)
        if (!code.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Code de salon invalide (6 caractères requis)."))
        }
        val docPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            val cleanName = playerName.trim().ifBlank { "Aventurier" }.take(40)
            val ref = db.collection("rooms").document(code)

            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val room = MultiplayerMapper.snapshotToRoom(snap)
                    ?: throw IllegalStateException("Salon #$code introuvable.")
                if (uid in room.memberUids) {
                    return@runTransaction
                }
                if (room.status != "waiting") {
                    throw IllegalStateException("La partie a déjà commencé dans ce salon.")
                }
                if (room.memberUids.size >= room.maxPlayers) {
                    throw IllegalStateException("Ce salon est complet (${room.maxPlayers}/${room.maxPlayers}).")
                }

                val newId = room.players.size
                val usedTokens = room.players.map { it.token }.toSet()
                val assignedToken = if (token !in usedTokens) token else {
                    PlayerToken.entries.firstOrNull { it !in usedTokens } ?: token
                }
                val newPlayer = Player(
                    id = newId,
                    uid = uid,
                    name = cleanName,
                    color = MultiplayerMapper.playerPalette[newId % MultiplayerMapper.playerPalette.size],
                    token = assignedToken,
                    isBot = false,
                    pioux = room.startingPioux,
                    position = 0,
                    trapStock = 2
                )
                val updatedPlayers = (room.players + newPlayer).map { MultiplayerMapper.playerToMap(it) }
                val updatedMembers = room.memberUids + uid

                tx.update(
                    ref,
                    mapOf(
                        "memberUids" to updatedMembers,
                        "players" to updatedPlayers,
                        "bannerMessage" to "$cleanName a rejoint le salon !",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLobbyToken(roomCode: String, token: PlayerToken): Result<Unit> {
        val docPath = "rooms/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rooms").document(roomCode)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val room = MultiplayerMapper.snapshotToRoom(snap) ?: return@runTransaction
                if (room.status != "waiting") return@runTransaction
                val updatedPlayers = room.players.map { p ->
                    if (p.uid == uid) p.copy(token = token) else p
                }.map { MultiplayerMapper.playerToMap(it) }
                tx.update(
                    ref,
                    mapOf(
                        "players" to updatedPlayers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveWaitingRoom(roomCode: String): Result<Unit> {
        val docPath = "rooms/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rooms").document(roomCode)
            val snap = ref.get().await()
            val room = MultiplayerMapper.snapshotToRoom(snap) ?: return Result.success(Unit)
            if (room.status != "waiting") return Result.success(Unit)

            if (room.hostUid == uid) {
                ref.delete().await()
            } else if (uid in room.memberUids) {
                val remainingMembers = room.memberUids.filter { it != uid }
                val remainingPlayers = room.players.filter { it.uid != uid }
                    .mapIndexed { idx, p ->
                        p.copy(id = idx, color = MultiplayerMapper.playerPalette[idx % MultiplayerMapper.playerPalette.size])
                    }
                    .map { MultiplayerMapper.playerToMap(it) }
                ref.update(
                    mapOf(
                        "memberUids" to remainingMembers,
                        "players" to remainingPlayers,
                        "bannerMessage" to "Un joueur a quitté le salon.",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateHostLobbySettings(
        roomCode: String,
        maxPlayers: Int,
        startingPioux: Long,
        visibility: String,
        fillWithBots: Boolean
    ): Result<Unit> {
        val docPath = "rooms/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rooms").document(roomCode)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val room = MultiplayerMapper.snapshotToRoom(snap) ?: return@runTransaction
                if (room.hostUid != uid || room.status != "waiting") return@runTransaction
                val safeMax = maxPlayers.coerceIn(room.memberUids.size.coerceAtLeast(2), 12)
                val safePioux = startingPioux.coerceIn(500_000L, 5_000_000L)
                val safeVis = if (visibility == "private") "private" else "public"
                val updatedPlayers = room.players.map {
                    it.copy(pioux = safePioux)
                }.map { MultiplayerMapper.playerToMap(it) }
                tx.update(
                    ref,
                    mapOf(
                        "maxPlayers" to safeMax,
                        "startingPioux" to safePioux,
                        "visibility" to safeVis,
                        "fillWithBots" to fillWithBots,
                        "players" to updatedPlayers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun startGame(roomCode: String): Result<Unit> {
        val docPath = "rooms/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rooms").document(roomCode)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val room = MultiplayerMapper.snapshotToRoom(snap)
                    ?: throw IllegalStateException("Salon introuvable.")
                if (room.hostUid != uid) throw IllegalStateException("Seul l'hôte peut lancer la partie.")
                if (room.status != "waiting") return@runTransaction

                val humans = room.players.filter { !it.isBot }.toMutableList()
                val usedTokens = humans.map { it.token }.toMutableSet()

                val allPlayers = humans.mapIndexed { idx, p ->
                    p.copy(
                        id = idx,
                        color = MultiplayerMapper.playerPalette[idx % MultiplayerMapper.playerPalette.size],
                        pioux = room.startingPioux,
                        position = 0,
                        trapStock = 2
                    )
                }.toMutableList()

                if (room.fillWithBots) {
                    while (allPlayers.size < room.maxPlayers) {
                        val idx = allPlayers.size
                        val token = PlayerToken.entries.firstOrNull { it !in usedTokens }
                            ?: PlayerToken.entries[idx % PlayerToken.entries.size]
                        usedTokens.add(token)
                        allPlayers.add(
                            Player(
                                id = idx,
                                uid = "BOT_$idx",
                                name = "${token.label} Bot",
                                color = MultiplayerMapper.playerPalette[idx % MultiplayerMapper.playerPalette.size],
                                token = token,
                                isBot = true,
                                pioux = room.startingPioux,
                                position = 0,
                                trapStock = 2
                            )
                        )
                    }
                }

                if (allPlayers.size < 2) {
                    throw IllegalStateException("Il faut au moins 2 joueurs (ou activer les Bots IA) pour démarrer.")
                }

                val totalAllocated = room.startingPioux * allPlayers.size
                val bankLeft = (BoardData.INITIAL_BANK_PIOUX - totalAllocated).coerceAtLeast(0L)
                val shuffledDeck = BoardData.all150Cards.map { it.id }.shuffled()
                val first = allPlayers.first()
                val activeTurnUid = if (first.isBot) room.hostUid else first.uid

                tx.update(
                    ref,
                    mapOf(
                        "status" to "playing",
                        "players" to allPlayers.map { MultiplayerMapper.playerToMap(it) },
                        "tileStates" to emptyMap<String, Any>(),
                        "traps" to emptyList<Any>(),
                        "alliances" to emptyList<String>(),
                        "bankPioux" to bankLeft,
                        "currentPlayerIndex" to 0,
                        "activeTurnUid" to activeTurnUid,
                        "turnPhase" to TurnPhase.WAITING_TO_ROLL.name,
                        "cardDeckOrder" to shuffledDeck,
                        "deckCursor" to 0,
                        "logs" to listOf("Partie en ligne lancée : ${allPlayers.size} joueurs, 101 cases, 150 cartes !"),
                        "bannerMessage" to "La chasse aux 100M Pioux commence ! À ${first.name} !",
                        "stateVersion" to 1,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun commitGameState(
        roomCode: String,
        expectedVersion: Int,
        stateFields: Map<String, Any>
    ): Result<Int> {
        val docPath = "rooms/$roomCode"
        return try {
            requireUserId()
            val ref = db.collection("rooms").document(roomCode)
            var nextVersion = expectedVersion + 1
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val currentVer = (snap.getLong("stateVersion") ?: 0L).toInt()
                val currentStatus = snap.getString("status") ?: "waiting"
                if (currentStatus == "finished") {
                    throw IllegalStateException("La partie est déjà terminée.")
                }
                if (currentVer != expectedVersion) {
                    throw IllegalStateException("Conflit de synchronisation (v$currentVer vs v$expectedVersion).")
                }
                nextVersion = currentVer + 1
                val payload = stateFields.toMutableMap()
                payload["stateVersion"] = nextVersion
                payload["updatedAt"] = FieldValue.serverTimestamp()
                tx.update(ref, payload)
            }.await()
            Result.success(nextVersion)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
