package com.example.viewmodel

import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MultiplayerRepository
import com.example.model.*
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

data class PlayerSetupConfig(
    val name: String,
    val isBot: Boolean,
    val token: PlayerToken
)

class GameViewModel(
    private val multiplayerRepo: MultiplayerRepository? = null,
    val localUserId: String = ""
) : ViewModel() {

    private val _players = MutableStateFlow<List<Player>>(emptyList())
    val players: StateFlow<List<Player>> = _players.asStateFlow()

    private val _tiles = MutableStateFlow<List<PropertyTile>>(BoardData.tiles)
    val tiles: StateFlow<List<PropertyTile>> = _tiles.asStateFlow()

    private val _traps = MutableStateFlow<List<BoardTrap>>(emptyList())
    val traps: StateFlow<List<BoardTrap>> = _traps.asStateFlow()

    private val _alliances = MutableStateFlow<Set<Pair<Int, Int>>>(emptySet())
    val alliances: StateFlow<Set<Pair<Int, Int>>> = _alliances.asStateFlow()

    private val _bankPioux = MutableStateFlow(BoardData.INITIAL_BANK_PIOUX)
    val bankPioux: StateFlow<Long> = _bankPioux.asStateFlow()

    private val _currentPlayerIndex = MutableStateFlow(0)
    val currentPlayerIndex: StateFlow<Int> = _currentPlayerIndex.asStateFlow()

    private val _turnPhase = MutableStateFlow(TurnPhase.WAITING_TO_ROLL)
    val turnPhase: StateFlow<TurnPhase> = _turnPhase.asStateFlow()

    private val _diceResult = MutableStateFlow(Pair(1, 1))
    val diceResult: StateFlow<Pair<Int, Int>> = _diceResult.asStateFlow()

    private val _consecutiveDoubles = MutableStateFlow(0)
    val consecutiveDoubles: StateFlow<Int> = _consecutiveDoubles.asStateFlow()

    private val _rolledDoublesThisTurn = MutableStateFlow(false)
    val rolledDoublesThisTurn: StateFlow<Boolean> = _rolledDoublesThisTurn.asStateFlow()

    private val _gameLogs = MutableStateFlow<List<GameLog>>(emptyList())
    val gameLogs: StateFlow<List<GameLog>> = _gameLogs.asStateFlow()

    private val _pendingPropertyPurchase = MutableStateFlow<PropertyTile?>(null)
    val pendingPropertyPurchase: StateFlow<PropertyTile?> = _pendingPropertyPurchase.asStateFlow()

    private val _auctionState = MutableStateFlow<AuctionState?>(null)
    val auctionState: StateFlow<AuctionState?> = _auctionState.asStateFlow()

    private val _activeCardDialog = MutableStateFlow<GameCard?>(null)
    val activeCardDialog: StateFlow<GameCard?> = _activeCardDialog.asStateFlow()

    private val _activeMiniGame = MutableStateFlow<MiniGameType?>(null)
    val activeMiniGame: StateFlow<MiniGameType?> = _activeMiniGame.asStateFlow()

    private val _pendingTradeOffer = MutableStateFlow<TradeOffer?>(null)
    val pendingTradeOffer: StateFlow<TradeOffer?> = _pendingTradeOffer.asStateFlow()

    private val _pendingAllianceOffer = MutableStateFlow<AllianceOffer?>(null)
    val pendingAllianceOffer: StateFlow<AllianceOffer?> = _pendingAllianceOffer.asStateFlow()

    private val _cardsRemaining = MutableStateFlow(150)
    val cardsRemaining: StateFlow<Int> = _cardsRemaining.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>("Bienvenue dans Les 101 Cases du Dofus !")
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _winner = MutableStateFlow<Player?>(null)
    val winner: StateFlow<Player?> = _winner.asStateFlow()

    private val _miniGamePlayedThisTurn = MutableStateFlow(false)
    val miniGamePlayedThisTurn: StateFlow<Boolean> = _miniGamePlayedThisTurn.asStateFlow()

    // Online Multiplayer Sync States
    private val _onlineRoomCode = MutableStateFlow<String?>(null)
    val onlineRoomCode: StateFlow<String?> = _onlineRoomCode.asStateFlow()

    private val _onlineHostUid = MutableStateFlow<String?>(null)
    val onlineHostUid: StateFlow<String?> = _onlineHostUid.asStateFlow()

    private val _onlineSyncError = MutableStateFlow<String?>(null)
    val onlineSyncError: StateFlow<String?> = _onlineSyncError.asStateFlow()

    private var cardDeck = BoardData.all150Cards.shuffled().toMutableList()
    private var onlineDeckOrder: List<Int> = emptyList()
    private var onlineDeckCursor: Int = 0
    private var lastAppliedVersion: Int = -1
    private var winnerRecordedForRoom: String? = null
    private var aiJob: Job? = null
    private var roomListenerJob: Job? = null

    val currentPlayer: Player?
        get() = _players.value.getOrNull(_currentPlayerIndex.value)

    val isOnlineMode: Boolean
        get() = _onlineRoomCode.value != null

    fun canLocalUserControlTurn(): Boolean {
        val player = currentPlayer ?: return false
        if (!isOnlineMode) return !player.isBot && !player.isBankrupt
        if (player.isBankrupt) return false
        if (player.isBot) return localUserId == _onlineHostUid.value
        return player.uid == localUserId
    }

    fun canLocalUserActOnAuction(): Boolean {
        val state = _auctionState.value ?: return false
        val bidderId = state.activeBidderIds.getOrNull(state.currentBidderIndex) ?: return false
        val bidder = _players.value.find { it.id == bidderId } ?: return false
        if (!isOnlineMode) return !bidder.isBot
        if (bidder.isBot) return false
        return bidder.uid == localUserId
    }

    fun canLocalUserRespondToTrade(): Boolean {
        val offer = _pendingTradeOffer.value ?: return false
        val toPlayer = _players.value.find { it.id == offer.toPlayerId } ?: return false
        if (!isOnlineMode) return !toPlayer.isBot
        return toPlayer.uid == localUserId
    }

    fun canLocalUserRespondToAlliance(): Boolean {
        val offer = _pendingAllianceOffer.value ?: return false
        val toPlayer = _players.value.find { it.id == offer.toPlayerId } ?: return false
        if (!isOnlineMode) return !toPlayer.isBot
        return toPlayer.uid == localUserId
    }

    fun attachOnlineRoom(roomCode: String) {
        val repo = multiplayerRepo ?: return
        if (_onlineRoomCode.value == roomCode && roomListenerJob?.isActive == true) return
        aiJob?.cancel()
        roomListenerJob?.cancel()
        _onlineRoomCode.value = roomCode
        _onlineSyncError.value = null
        lastAppliedVersion = -1
        winnerRecordedForRoom = null

        roomListenerJob = viewModelScope.launch {
            repo.observeRoom(roomCode)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    Log.w("GameViewModel", "Online room listener error", root)
                    _onlineSyncError.value = root.localizedMessage ?: "Erreur de synchronisation."
                }
                .collect { room ->
                    if (room != null) {
                        applyRemoteRoomState(room)
                    }
                }
        }
    }

    fun detachOnlineRoom() {
        roomListenerJob?.cancel()
        roomListenerJob = null
        aiJob?.cancel()
        _onlineRoomCode.value = null
        _onlineHostUid.value = null
        _onlineSyncError.value = null
        lastAppliedVersion = -1
    }

    private fun applyRemoteRoomState(room: MultiplayerRoom) {
        if (room.stateVersion <= lastAppliedVersion && lastAppliedVersion != -1) return
        lastAppliedVersion = room.stateVersion
        _onlineHostUid.value = room.hostUid
        onlineDeckOrder = room.cardDeckOrder
        onlineDeckCursor = room.deckCursor

        _players.value = room.players
        _tiles.value = BoardData.tiles.map { base ->
            val st = room.tileStates[base.id]
            if (st != null) {
                base.copy(ownerId = st.ownerId, houses = st.houses, isMortgaged = st.mortgaged)
            } else {
                base.copy(ownerId = null, houses = 0, isMortgaged = false)
            }
        }
        _traps.value = room.traps
        _alliances.value = room.alliances
        _bankPioux.value = room.bankPioux
        _currentPlayerIndex.value = room.currentPlayerIndex.coerceIn(0, (room.players.size - 1).coerceAtLeast(0))
        _turnPhase.value = room.turnPhase
        _diceResult.value = Pair(room.dice1, room.dice2)
        _consecutiveDoubles.value = room.consecutiveDoubles
        _rolledDoublesThisTurn.value = room.rolledDoublesThisTurn
        _activeCardDialog.value = if (room.activeCardId > 0) {
            BoardData.all150Cards.find { it.id == room.activeCardId }
        } else null
        _pendingPropertyPurchase.value = if (room.pendingPurchaseTileId >= 0) {
            _tiles.value.getOrNull(room.pendingPurchaseTileId)
        } else null
        _auctionState.value = room.auctionState
        _pendingTradeOffer.value = room.tradeOffer
        _pendingAllianceOffer.value = room.allianceOffer
        _cardsRemaining.value = (room.cardDeckOrder.size - (room.deckCursor % room.cardDeckOrder.size.coerceAtLeast(1))).coerceAtLeast(0)
        _gameLogs.value = room.logs.mapIndexed { idx, msg -> GameLog(id = idx.toLong(), message = msg) }
        _bannerMessage.value = room.bannerMessage

        if (room.winnerId >= 0 || room.status == "finished") {
            val winPlayer = room.players.find { it.id == room.winnerId } ?: room.players.maxByOrNull { calculateNetWorth(it) }
            _winner.value = winPlayer
            if (winnerRecordedForRoom != room.roomCode) {
                winnerRecordedForRoom = room.roomCode
                viewModelScope.launch {
                    multiplayerRepo?.recordGameOutcome(won = (winPlayer?.uid == localUserId))
                }
            }
            return
        } else {
            _winner.value = null
        }

        // Only the room host drives AI bot turns/decisions in online mode
        if (localUserId == room.hostUid) {
            when (room.turnPhase) {
                TurnPhase.WAITING_TO_ROLL -> scheduleAiTurnIfNeeded()
                TurnPhase.POST_ROLL -> scheduleAiPostRollIfNeeded()
                TurnPhase.AUCTION -> processNextAuctionStepIfBot()
                TurnPhase.CARD_DIALOG -> {
                    val active = currentPlayer
                    if (active != null && active.isBot && _activeCardDialog.value != null) {
                        aiJob?.cancel()
                        aiJob = viewModelScope.launch {
                            delay(1000)
                            resolveCardDialog(gageSucceeded = Random.nextFloat() < 0.72f)
                        }
                    }
                }
                else -> Unit
            }
        }
    }

    private fun syncOnlineIfActive() {
        val code = _onlineRoomCode.value ?: return
        val repo = multiplayerRepo ?: return
        val hostUid = _onlineHostUid.value ?: localUserId
        val expectedVer = lastAppliedVersion.coerceAtLeast(0)

        val tileStatesMap = mutableMapOf<String, Map<String, Any>>()
        _tiles.value.forEach { tile ->
            val ownerId = tile.ownerId
            if (ownerId != null) {
                tileStatesMap[tile.id.toString()] = mapOf(
                    "ownerId" to ownerId,
                    "houses" to tile.houses,
                    "mortgaged" to tile.isMortgaged
                )
            }
        }

        val activeTurnUid = when (_turnPhase.value) {
            TurnPhase.AUCTION -> {
                val st = _auctionState.value
                val bidderId = st?.activeBidderIds?.getOrNull(st.currentBidderIndex)
                val bidder = _players.value.find { it.id == bidderId }
                if (bidder != null && !bidder.isBot && bidder.uid.isNotBlank()) bidder.uid else hostUid
            }
            TurnPhase.TRADE_PENDING -> {
                val target = _players.value.find { it.id == _pendingTradeOffer.value?.toPlayerId }
                if (target != null && !target.isBot && target.uid.isNotBlank()) target.uid else hostUid
            }
            TurnPhase.ALLIANCE_PENDING -> {
                val target = _players.value.find { it.id == _pendingAllianceOffer.value?.toPlayerId }
                if (target != null && !target.isBot && target.uid.isNotBlank()) target.uid else hostUid
            }
            else -> {
                val cur = currentPlayer
                if (cur != null && !cur.isBot && cur.uid.isNotBlank()) cur.uid else hostUid
            }
        }

        val isFinished = _winner.value != null || _turnPhase.value == TurnPhase.GAME_OVER
        val fields = mutableMapOf<String, Any>(
            "status" to if (isFinished) "finished" else "playing",
            "players" to _players.value.map { MultiplayerMapper.playerToMap(it) },
            "tileStates" to tileStatesMap,
            "traps" to _traps.value.map { MultiplayerMapper.trapToMap(it) },
            "alliances" to _alliances.value.map { "${it.first}_${it.second}" },
            "bankPioux" to _bankPioux.value.coerceIn(0L, BoardData.INITIAL_BANK_PIOUX),
            "currentPlayerIndex" to _currentPlayerIndex.value,
            "activeTurnUid" to activeTurnUid,
            "turnPhase" to _turnPhase.value.name,
            "dice1" to _diceResult.value.first.coerceIn(1, 6),
            "dice2" to _diceResult.value.second.coerceIn(1, 6),
            "consecutiveDoubles" to _consecutiveDoubles.value.coerceIn(0, 5),
            "rolledDoublesThisTurn" to _rolledDoublesThisTurn.value,
            "activeCardId" to (_activeCardDialog.value?.id ?: 0),
            "pendingPurchaseTileId" to (_pendingPropertyPurchase.value?.id ?: -1),
            "deckCursor" to onlineDeckCursor.coerceIn(0, 150),
            "logs" to _gameLogs.value.take(25).map { it.message },
            "bannerMessage" to (_bannerMessage.value ?: "").take(240),
            "winnerId" to (_winner.value?.id ?: -1),
            "auctionData" to (_auctionState.value?.let { MultiplayerMapper.auctionToMap(it) } ?: FieldValue.delete()),
            "tradeData" to (_pendingTradeOffer.value?.let { MultiplayerMapper.tradeToMap(it) } ?: FieldValue.delete()),
            "allianceData" to (_pendingAllianceOffer.value?.let { MultiplayerMapper.allianceToMap(it) } ?: FieldValue.delete()),
            "winnerName" to (_winner.value?.name?.take(60) ?: FieldValue.delete())
        )

        viewModelScope.launch {
            repo.commitGameState(code, expectedVer, fields)
                .onSuccess { newVer ->
                    lastAppliedVersion = newVer
                    _onlineSyncError.value = null
                }
                .onFailure { err ->
                    _onlineSyncError.value = err.localizedMessage
                }
        }
    }

    fun initializeGame(playerConfigs: List<PlayerSetupConfig>, startingPioux: Long = 1_000_000L) {
        detachOnlineRoom()

        val totalAllocated = startingPioux * playerConfigs.size
        val initialBankRemaining = (BoardData.INITIAL_BANK_PIOUX - totalAllocated).coerceAtLeast(0L)

        val initializedPlayers = playerConfigs.mapIndexed { index, config ->
            Player(
                id = index,
                name = config.name.ifBlank { "Aventurier ${index + 1}" },
                color = MultiplayerMapper.playerPalette[index % MultiplayerMapper.playerPalette.size],
                token = config.token,
                isBot = config.isBot,
                uid = "",
                pioux = startingPioux,
                position = 0,
                trapStock = 2
            )
        }

        _players.value = initializedPlayers
        _tiles.value = BoardData.tiles.map { it.copy(ownerId = null, houses = 0, isMortgaged = false) }
        _traps.value = emptyList()
        _alliances.value = emptySet()
        _bankPioux.value = initialBankRemaining
        _currentPlayerIndex.value = 0
        _turnPhase.value = TurnPhase.WAITING_TO_ROLL
        _consecutiveDoubles.value = 0
        _rolledDoublesThisTurn.value = false
        _pendingPropertyPurchase.value = null
        _auctionState.value = null
        _activeCardDialog.value = null
        _activeMiniGame.value = null
        _pendingTradeOffer.value = null
        _pendingAllianceOffer.value = null
        _miniGamePlayedThisTurn.value = false
        _winner.value = null
        _gameLogs.value = emptyList()
        cardDeck = BoardData.all150Cards.shuffled().toMutableList()
        _cardsRemaining.value = cardDeck.size

        val first = initializedPlayers.firstOrNull()
        setBanner("La chasse aux 100M Pioux commence ! À ${first?.name ?: ""} !")
        addLog("Partie lancée : ${initializedPlayers.size} joueurs, 101 cases, 150 cartes, Banque restante : ${formatExactPioux(initialBankRemaining)}.")
        scheduleAiTurnIfNeeded()
    }

    private fun canonicalPair(a: Int, b: Int): Pair<Int, Int> = min(a, b) to max(a, b)

    fun areAllied(playerA: Int, playerB: Int): Boolean {
        if (playerA == playerB) return true
        return canonicalPair(playerA, playerB) in _alliances.value
    }

    fun getAlliesOf(playerId: Int): List<Player> {
        return _players.value.filter { !it.isBankrupt && it.id != playerId && areAllied(playerId, it.id) }
    }

    fun proposeAlliance(fromId: Int, toId: Int) {
        if (isOnlineMode && !canLocalUserControlTurn()) return
        if (fromId == toId || areAllied(fromId, toId)) return
        val from = _players.value.find { it.id == fromId } ?: return
        val to = _players.value.find { it.id == toId } ?: return
        if (to.isBankrupt) return

        if (to.isBot) {
            val botAllies = getAlliesOf(to.id).size
            val fromWorth = calculateNetWorth(from)
            val botWorth = calculateNetWorth(to).coerceAtLeast(1L)
            if (botAllies < 2 && fromWorth <= botWorth * 2) {
                _alliances.value = _alliances.value + canonicalPair(fromId, toId)
                addLog("🤝 ALLIANCE : ${from.name} et ${to.name} s'allient !")
                setBanner("Alliance forgée entre ${from.name} et ${to.name} !")
            } else {
                addLog("${to.name} décline l'alliance avec ${from.name}.")
                setBanner("${to.name} refuse votre alliance.")
            }
            syncOnlineIfActive()
        } else {
            _pendingAllianceOffer.value = AllianceOffer(fromId, toId)
            _turnPhase.value = TurnPhase.ALLIANCE_PENDING
            syncOnlineIfActive()
        }
    }

    fun acceptAlliance() {
        if (isOnlineMode && !canLocalUserRespondToAlliance()) return
        val offer = _pendingAllianceOffer.value ?: return
        _pendingAllianceOffer.value = null
        _alliances.value = _alliances.value + canonicalPair(offer.fromPlayerId, offer.toPlayerId)
        val from = _players.value.find { it.id == offer.fromPlayerId }
        val to = _players.value.find { it.id == offer.toPlayerId }
        addLog("🤝 ALLIANCE : ${from?.name} et ${to?.name} forment un pacte !")
        setBanner("Alliance scellée entre ${from?.name} et ${to?.name} !")
        _turnPhase.value = TurnPhase.POST_ROLL
        syncOnlineIfActive()
    }

    fun declineAlliance() {
        if (isOnlineMode && !canLocalUserRespondToAlliance()) return
        val offer = _pendingAllianceOffer.value ?: return
        _pendingAllianceOffer.value = null
        val to = _players.value.find { it.id == offer.toPlayerId }
        addLog("${to?.name ?: "Joueur"} refuse l'alliance.")
        _turnPhase.value = TurnPhase.POST_ROLL
        syncOnlineIfActive()
    }

    fun breakAlliance(playerA: Int, playerB: Int) {
        if (isOnlineMode && !canLocalUserControlTurn()) return
        val pair = canonicalPair(playerA, playerB)
        if (pair in _alliances.value) {
            _alliances.value = _alliances.value - pair
            val pA = _players.value.find { it.id == playerA }
            val pB = _players.value.find { it.id == playerB }
            addLog("🗡️ TRAHISON : ${pA?.name} rompt son alliance avec ${pB?.name} !")
            setBanner("Trahison ! ${pA?.name} a brisé le pacte avec ${pB?.name} !")
            syncOnlineIfActive()
        }
    }

    fun placeTrap(playerId: Int, tileIndex: Int, trapType: TrapType, fromAi: Boolean = false): Boolean {
        if (!fromAi && isOnlineMode && !canLocalUserControlTurn()) return false
        val player = _players.value.find { it.id == playerId } ?: return false
        val tile = _tiles.value.getOrNull(tileIndex) ?: return false
        if (tile.type == TileType.GO || tile.type == TileType.PRISON || tile.type == TileType.DOFUS_SANCTUARY) {
            setBanner("Impossible de piéger Départ, Prison ou Case 101 !")
            return false
        }
        if (_traps.value.any { it.tileIndex == tileIndex }) {
            setBanner("Cette case contient déjà un piège !")
            return false
        }

        if (player.trapStock > 0) {
            updatePlayer(playerId) { it.copy(trapStock = it.trapStock - 1) }
        } else if (player.pioux >= trapType.cost) {
            payToBank(playerId, trapType.cost)
        } else {
            setBanner("Pas assez de Pioux pour poser ce piège (${formatPioux(trapType.cost)}) !")
            return false
        }

        _traps.value = _traps.value + BoardTrap(tileIndex, playerId, trapType)
        addLog("${player.name} pose un ${trapType.emoji} ${trapType.label} sur la case ${tile.displayNumber} (${tile.shortName}) !")
        setBanner("${trapType.emoji} Piège posé sur la case ${tile.displayNumber} !")
        if (!fromAi) syncOnlineIfActive()
        return true
    }

    fun hasMonopoly(playerId: Int, groupName: String): Boolean {
        if (groupName.isBlank() || groupName == "Donjon" || groupName == "Zaap") return false
        val groupTiles = _tiles.value.filter { it.groupName == groupName }
        return groupTiles.isNotEmpty() && groupTiles.all { it.ownerId == playerId }
    }

    fun calculateRent(tile: PropertyTile, diceSum: Int = _diceResult.value.let { it.first + it.second }): Long {
        val ownerId = tile.ownerId ?: return 0L
        if (tile.isMortgaged) return 0L
        return when (tile.type) {
            TileType.PROPERTY -> tile.getRentForLevel(hasMonopoly(ownerId, tile.groupName))
            TileType.DONJON -> {
                val ownedCount = _tiles.value.count { it.type == TileType.DONJON && it.ownerId == ownerId && !it.isMortgaged }
                tile.rentBase * ownedCount.coerceAtLeast(1)
            }
            TileType.ZAAP -> {
                val ownedCount = _tiles.value.count { it.type == TileType.ZAAP && it.ownerId == ownerId && !it.isMortgaged }
                diceSum * (if (ownedCount >= 2) 15_000L else 7_500L)
            }
            else -> 0L
        }
    }

    fun calculateNetWorth(player: Player): Long {
        val ownedTiles = _tiles.value.filter { it.ownerId == player.id }
        val propertyValue = ownedTiles.sumOf { tile ->
            val base = if (tile.isMortgaged) tile.mortgageValue else tile.price
            base + tile.houses * (tile.houseCost / 2)
        }
        return player.pioux + propertyValue
    }

    private fun payFromBank(playerId: Int, requestedAmount: Long): Long {
        val available = _bankPioux.value
        val actual = requestedAmount.coerceAtMost(available).coerceAtLeast(0L)
        if (actual > 0L) {
            _bankPioux.value = available - actual
            updatePlayer(playerId) { it.copy(pioux = it.pioux + actual) }
        }
        if (_bankPioux.value <= 0L) {
            triggerBankDepletedVictory()
        }
        return actual
    }

    private fun payToBank(playerId: Int, amount: Long) {
        if (amount <= 0L) return
        updatePlayer(playerId) { it.copy(pioux = it.pioux - amount) }
        _bankPioux.value = (_bankPioux.value + amount).coerceAtMost(BoardData.INITIAL_BANK_PIOUX)
    }

    private fun triggerBankDepletedVictory() {
        val active = _players.value.filter { !it.isBankrupt }
        val richest = active.maxByOrNull { calculateNetWorth(it) }
        _winner.value = richest
        _turnPhase.value = TurnPhase.GAME_OVER
        addLog("🏦 BANQUE VIDE ! Les 100 000 000 Pioux sont épuisés ! ${richest?.name} est le plus riche et remporte la partie !")
        setBanner("Banque à sec ! ${richest?.name} gagne !")
    }

    fun payPrisonBail() {
        if (isOnlineMode && !canLocalUserControlTurn()) return
        val player = currentPlayer ?: return
        if (!player.inPrison || _turnPhase.value != TurnPhase.WAITING_TO_ROLL) return
        if (player.pioux < BoardData.PRISON_BAIL) {
            setBanner("Fonds insuffisants pour la caution (${formatPioux(BoardData.PRISON_BAIL)}) !")
            return
        }
        payToBank(player.id, BoardData.PRISON_BAIL)
        updatePlayer(player.id) { it.copy(inPrison = false, prisonTurns = 0) }
        addLog("${player.name} paie ${formatPioux(BoardData.PRISON_BAIL)} de caution et sort de Prison !")
        setBanner("${player.name} est libéré ! Lancez les dés.")
        syncOnlineIfActive()
    }

    fun usePrisonKey() {
        if (isOnlineMode && !canLocalUserControlTurn()) return
        val player = currentPlayer ?: return
        if (!player.inPrison || player.prisonKeys <= 0 || _turnPhase.value != TurnPhase.WAITING_TO_ROLL) return
        updatePlayer(player.id) {
            it.copy(prisonKeys = it.prisonKeys - 1, inPrison = false, prisonTurns = 0)
        }
        addLog("${player.name} utilise une Clé de Prison !")
        setBanner("${player.name} est libre ! Lancez les dés.")
        syncOnlineIfActive()
    }

    fun rollDice() {
        if (_turnPhase.value != TurnPhase.WAITING_TO_ROLL || _winner.value != null) return
        if (isOnlineMode && !canLocalUserControlTurn()) return
        val player = currentPlayer ?: return
        if (player.isBankrupt) {
            endTurn()
            return
        }

        viewModelScope.launch {
            _turnPhase.value = TurnPhase.ROLLING
            repeat(7) {
                _diceResult.value = Pair(Random.nextInt(1, 7), Random.nextInt(1, 7))
                delay(70)
            }
            val d1 = Random.nextInt(1, 7)
            val d2 = Random.nextInt(1, 7)
            _diceResult.value = Pair(d1, d2)
            val isDouble = d1 == d2
            val totalSteps = d1 + d2
            addLog("${player.name} lance les dés : $d1 + $d2 = $totalSteps${if (isDouble) " (DOUBLE !)" else ""}")

            if (player.shieldTurns > 0) {
                updatePlayer(player.id) { it.copy(shieldTurns = it.shieldTurns - 1) }
            }

            if (player.inPrison) {
                if (isDouble) {
                    updatePlayer(player.id) { it.copy(inPrison = false, prisonTurns = 0) }
                    _rolledDoublesThisTurn.value = false
                    addLog("${player.name} fait un double et s'évade de Prison !")
                    setBanner("Double ! ${player.name} sort de Prison !")
                    movePlayerAnimated(player.id, totalSteps)
                } else if (player.prisonTurns >= 2) {
                    payToBank(player.id, BoardData.PRISON_BAIL)
                    updatePlayer(player.id) { it.copy(inPrison = false, prisonTurns = 0) }
                    addLog("${player.name} paie ${formatPioux(BoardData.PRISON_BAIL)} au 3e tour et sort de Prison.")
                    setBanner("Caution payée : ${player.name} sort de Prison !")
                    movePlayerAnimated(player.id, totalSteps)
                } else {
                    updatePlayer(player.id) { it.copy(prisonTurns = it.prisonTurns + 1) }
                    addLog("${player.name} reste en Prison (${player.prisonTurns + 1}/3).")
                    setBanner("${player.name} reste en Prison.")
                    _rolledDoublesThisTurn.value = false
                    _turnPhase.value = TurnPhase.POST_ROLL
                    syncOnlineIfActive()
                    scheduleAiPostRollIfNeeded()
                }
                return@launch
            }

            if (isDouble) {
                val doublesCount = _consecutiveDoubles.value + 1
                _consecutiveDoubles.value = doublesCount
                if (doublesCount >= 3) {
                    addLog("${player.name} fait 3 doubles de suite : direction Prison d'Astrub !")
                    setBanner("3 doubles ! ${player.name} file en Prison !")
                    sendToPrison(player.id)
                    return@launch
                }
                _rolledDoublesThisTurn.value = true
            } else {
                _rolledDoublesThisTurn.value = false
            }

            movePlayerAnimated(player.id, totalSteps)
        }
    }

    private suspend fun movePlayerAnimated(playerId: Int, steps: Int) {
        _turnPhase.value = TurnPhase.MOVING
        val startPlayer = _players.value.find { it.id == playerId } ?: return
        var pos = startPlayer.position
        val dir = if (steps >= 0) 1 else -1
        val absSteps = kotlin.math.abs(steps)

        repeat(absSteps) {
            delay(85)
            pos = (pos + dir + 101) % 101
            val passedGo = dir > 0 && pos == 0
            updatePlayer(playerId) { it.copy(position = pos) }
            if (passedGo) {
                val paid = payFromBank(playerId, 300_000L)
                addLog("${startPlayer.name} passe la Porte d'Incarnam (+${formatPioux(paid)} de la Banque) !")
                setBanner("+${formatPioux(paid)} de la Banque au Départ !")
                if (_winner.value != null) {
                    syncOnlineIfActive()
                    return
                }
            }
        }
        handleLanding(playerId, pos)
    }

    private fun handleLanding(playerId: Int, tileIndex: Int) {
        if (_winner.value != null) {
            syncOnlineIfActive()
            return
        }
        val player = _players.value.find { it.id == playerId } ?: return
        val tile = _tiles.value[tileIndex]
        addLog("${player.name} arrive Case ${tile.displayNumber} : ${tile.name}.")

        // 1. Check Traps on this tile first!
        val trap = _traps.value.find { it.tileIndex == tileIndex }
        if (trap != null && trap.ownerId != player.id) {
            if (areAllied(player.id, trap.ownerId)) {
                addLog("🤝 ${player.name} évite le piège de son allié sur la case ${tile.displayNumber} !")
                setBanner("Alliance : vous évitez le piège allié !")
            } else if (player.shieldTurns > 0) {
                _traps.value = _traps.value.filterNot { it == trap }
                addLog("🛡️ Bouclier Féca ! ${player.name} détruit le piège sur la case ${tile.displayNumber} !")
                setBanner("Bouclier ! Piège neutralisé !")
            } else {
                _traps.value = _traps.value.filterNot { it == trap }
                val trapOwner = _players.value.find { it.id == trap.ownerId }
                when (trap.type) {
                    TrapType.PIOUX_AMBUSH -> {
                        val steal = 180_000L
                        updatePlayer(player.id) { it.copy(pioux = it.pioux - steal) }
                        if (trapOwner != null && !trapOwner.isBankrupt) {
                            updatePlayer(trapOwner.id) { it.copy(pioux = it.pioux + steal) }
                        }
                        addLog("🪤 PIÈGE ! ${player.name} tombe dans le piège de ${trapOwner?.name} et perd ${formatPioux(steal)} !")
                        setBanner("🪤 Piégé ! -${formatPioux(steal)} versés à ${trapOwner?.name} !")
                        resolveDebtOrContinue(player.id)
                        return
                    }
                    TrapType.ICE_PRISON -> {
                        addLog("❄️ PIÈGE DE GLACE de ${trapOwner?.name} ! ${player.name} est envoyé en Prison !")
                        setBanner("❄️ Piège de Glace ! Direction Prison !")
                        sendToPrison(player.id)
                        return
                    }
                    TrapType.EXPLOSIVE -> {
                        val dmg = 120_000L
                        val backPos = (tileIndex - 6 + 101) % 101
                        updatePlayer(player.id) { it.copy(pioux = it.pioux - dmg, position = backPos) }
                        if (trapOwner != null && !trapOwner.isBankrupt) {
                            updatePlayer(trapOwner.id) { it.copy(pioux = it.pioux + dmg) }
                        }
                        addLog("💥 PIÈGE EXPLOSIF de ${trapOwner?.name} ! ${player.name} perd ${formatPioux(dmg)} et recule à la case ${backPos + 1} !")
                        setBanner("💥 Boum ! -${formatPioux(dmg)} et recul de 6 cases !")
                        resolveDebtOrContinue(player.id)
                        return
                    }
                }
            }
        }

        // 2. Normal Tile Resolution
        when (tile.type) {
            TileType.PROPERTY, TileType.DONJON, TileType.ZAAP -> {
                val ownerId = tile.ownerId
                if (ownerId == null) {
                    if (player.isBot) {
                        if (player.pioux >= tile.price + 180_000L || (player.pioux >= tile.price && tile.price <= 280_000L)) {
                            buyProperty(player.id, tile.id, fromBot = true)
                        } else {
                            addLog("${player.name} passe et met ${tile.name} aux enchères.")
                            startAuction(tile)
                        }
                    } else {
                        _pendingPropertyPurchase.value = tile
                        _turnPhase.value = TurnPhase.AWAITING_PURCHASE
                        setBanner("${tile.name} disponible pour ${formatPioux(tile.price)} !")
                        syncOnlineIfActive()
                    }
                } else if (ownerId == player.id) {
                    setBanner("${player.name} est chez soi sur ${tile.shortName}.")
                    finishTileResolution(player.id)
                } else if (areAllied(player.id, ownerId)) {
                    val owner = _players.value.find { it.id == ownerId }
                    addLog("🤝 Alliance : ${player.name} est hébergé gratuitement chez ${owner?.name} !")
                    setBanner("Allié ${owner?.name} : 0 Pioux de loyer !")
                    finishTileResolution(player.id)
                } else {
                    payRent(player.id, tile)
                }
            }
            TileType.TAX -> {
                val taxAmount = tile.price
                payToBank(player.id, taxAmount)
                addLog("💸 ${player.name} verse ${formatPioux(taxAmount)} (${tile.name}) à la Banque.")
                setBanner("Taxe : -${formatPioux(taxAmount)} versés à la Banque !")
                resolveDebtOrContinue(player.id)
            }
            TileType.CARD_EVENT -> drawCardFrom150(player.id, forceCategory = null)
            TileType.GAGE_TILE -> drawCardFrom150(player.id, forceCategory = CardCategory.GAGE)
            TileType.TRAP_ZONE -> {
                addLog("💥 Zone d'Embûche (${tile.name}) ! Tirage d'une carte Piège !")
                drawCardFrom150(player.id, forceCategory = CardCategory.PIEGE)
            }
            TileType.STAR_BONUS -> {
                val paid = payFromBank(player.id, 550_000L)
                updatePlayer(player.id) { it.copy(trapStock = it.trapStock + 1) }
                addLog("⭐ CASE ÉTOILE RARE (${tile.name}) ! ${player.name} gagne ${formatPioux(paid)} + 1 Piège !")
                setBanner("⭐ Étoile Rare ! +${formatPioux(paid)} et +1 Piège !")
                finishTileResolution(player.id)
            }
            TileType.GO_TO_PRISON -> {
                addLog("👮 Milice ! ${player.name} est jeté en Prison d'Astrub !")
                setBanner("Milice ! Direction la Prison d'Astrub !")
                sendToPrison(player.id)
            }
            TileType.DOFUS_SANCTUARY -> {
                val paid = payFromBank(player.id, 1_000_000L)
                updatePlayer(player.id) { it.copy(trapStock = it.trapStock + 1) }
                addLog("🥚 ÉTOILE DES 6 DOFUS (Case 101) ! ${player.name} reçoit ${formatPioux(paid)} de la Banque + 1 Piège !")
                setBanner("⭐ Case 101 ! +${formatPioux(paid)} et +1 Piège offert !")
                finishTileResolution(player.id)
            }
            TileType.GO -> {
                val bonus = payFromBank(player.id, 150_000L)
                addLog("🏁 Arrivée pile sur Départ : +${formatPioux(bonus)} bonus de la Banque !")
                setBanner("Départ exact ! +${formatPioux(bonus)} bonus !")
                finishTileResolution(player.id)
            }
            TileType.PRISON -> {
                setBanner("${player.name} visite la Prison d'Astrub en touriste.")
                finishTileResolution(player.id)
            }
        }
    }

    private fun sendToPrison(playerId: Int) {
        updatePlayer(playerId) { it.copy(position = BoardData.PRISON_TILE_INDEX, inPrison = true, prisonTurns = 0) }
        _rolledDoublesThisTurn.value = false
        _consecutiveDoubles.value = 0
        _turnPhase.value = TurnPhase.POST_ROLL
        syncOnlineIfActive()
        scheduleAiPostRollIfNeeded()
    }

    fun buyProperty(playerId: Int, tileId: Int, fromBot: Boolean = false) {
        if (!fromBot && isOnlineMode && !canLocalUserControlTurn()) return
        val player = _players.value.find { it.id == playerId } ?: return
        val tile = _tiles.value.find { it.id == tileId } ?: return
        if (tile.ownerId == null && player.pioux >= tile.price) {
            payToBank(playerId, tile.price)
            updateTile(tileId) { it.copy(ownerId = playerId) }
            addLog("${player.name} achète ${tile.name} pour ${formatPioux(tile.price)} !")
            setBanner("${player.name} acquiert ${tile.shortName} !")
        }
        _pendingPropertyPurchase.value = null
        finishTileResolution(playerId)
    }

    fun declinePurchaseAndStartAuction() {
        if (isOnlineMode && !canLocalUserControlTurn()) return
        val tile = _pendingPropertyPurchase.value ?: return
        _pendingPropertyPurchase.value = null
        addLog("${currentPlayer?.name ?: "Le joueur"} refuse l'achat : ${tile.name} part aux enchères !")
        startAuction(tile)
    }

    private fun startAuction(tile: PropertyTile) {
        val activeBidders = _players.value.filter { !it.isBankrupt && it.pioux >= 20_000L }.map { it.id }
        if (activeBidders.isEmpty()) {
            addLog("Personne ne peut enchérir pour ${tile.name}.")
            finishTileResolution(currentPlayer?.id ?: 0)
            return
        }
        _auctionState.value = AuctionState(
            tile = tile,
            currentBid = (tile.price / 2).coerceAtLeast(20_000L),
            highestBidderId = null,
            activeBidderIds = activeBidders,
            currentBidderIndex = 0
        )
        _turnPhase.value = TurnPhase.AUCTION
        setBanner("Enchères pour ${tile.shortName} !")
        syncOnlineIfActive()
        processNextAuctionStepIfBot()
    }

    fun placeAuctionBid(increment: Long, fromBot: Boolean = false) {
        if (!fromBot && isOnlineMode && !canLocalUserActOnAuction()) return
        val state = _auctionState.value ?: return
        val bidderId = state.activeBidderIds.getOrNull(state.currentBidderIndex) ?: return
        val bidder = _players.value.find { it.id == bidderId } ?: return
        val newBid = if (state.highestBidderId == null) state.currentBid else state.currentBid + increment
        if (bidder.pioux < newBid) return

        addLog("${bidder.name} enchérit à ${formatPioux(newBid)} pour ${state.tile.shortName}.")
        val nextIdx = (state.currentBidderIndex + 1) % state.activeBidderIds.size
        _auctionState.value = state.copy(
            currentBid = newBid,
            highestBidderId = bidderId,
            currentBidderIndex = nextIdx
        )
        checkAuctionCompletionOrBot()
    }

    fun passAuction(fromBot: Boolean = false) {
        if (!fromBot && isOnlineMode && !canLocalUserActOnAuction()) return
        val state = _auctionState.value ?: return
        val bidderId = state.activeBidderIds.getOrNull(state.currentBidderIndex) ?: return
        val bidder = _players.value.find { it.id == bidderId }
        addLog("${bidder?.name ?: "Joueur"} quitte l'enchère.")
        val remaining = state.activeBidderIds.filter { it != bidderId }
        if (remaining.isEmpty()) {
            _auctionState.value = null
            finishTileResolution(currentPlayer?.id ?: 0)
            return
        }
        val nextIdx = state.currentBidderIndex % remaining.size
        _auctionState.value = state.copy(
            activeBidderIds = remaining,
            currentBidderIndex = nextIdx
        )
        checkAuctionCompletionOrBot()
    }

    private fun checkAuctionCompletionOrBot() {
        val state = _auctionState.value ?: return
        if (state.activeBidderIds.size == 1 && state.highestBidderId != null) {
            val winnerId = state.highestBidderId
            val winnerPlayer = _players.value.find { it.id == winnerId }
            payToBank(winnerId, state.currentBid)
            updateTile(state.tile.id) { it.copy(ownerId = winnerId) }
            addLog("🔨 ${winnerPlayer?.name} remporte ${state.tile.name} pour ${formatPioux(state.currentBid)} !")
            setBanner("${winnerPlayer?.name} remporte ${state.tile.shortName} !")
            _auctionState.value = null
            finishTileResolution(currentPlayer?.id ?: 0)
            return
        }
        syncOnlineIfActive()
        processNextAuctionStepIfBot()
    }

    private fun processNextAuctionStepIfBot() {
        if (isOnlineMode && localUserId != _onlineHostUid.value) return
        val state = _auctionState.value ?: return
        val bidderId = state.activeBidderIds.getOrNull(state.currentBidderIndex) ?: return
        val bidder = _players.value.find { it.id == bidderId } ?: return
        if (bidder.isBot) {
            viewModelScope.launch {
                delay(450)
                val maxWilling = (state.tile.price * 1.15).toLong().coerceAtMost(bidder.pioux - 120_000L)
                val step = 20_000L
                val nextBid = if (state.highestBidderId == null) state.currentBid else state.currentBid + step
                if (state.highestBidderId != bidderId && nextBid <= maxWilling && bidder.pioux >= nextBid) {
                    placeAuctionBid(if (state.highestBidderId == null) 0L else step, fromBot = true)
                } else {
                    passAuction(fromBot = true)
                }
            }
        }
    }

    private fun payRent(playerId: Int, tile: PropertyTile) {
        val ownerId = tile.ownerId ?: return
        val owner = _players.value.find { it.id == ownerId }
        val payer = _players.value.find { it.id == playerId } ?: return
        if (owner == null || owner.isBankrupt || tile.isMortgaged) {
            finishTileResolution(playerId)
            return
        }

        val rent = calculateRent(tile)
        updatePlayer(playerId) { it.copy(pioux = it.pioux - rent) }
        updatePlayer(ownerId) { it.copy(pioux = it.pioux + rent) }
        addLog("${payer.name} verse ${formatPioux(rent)} de péage à ${owner.name} (${tile.shortName}).")
        setBanner("Péage de ${formatPioux(rent)} versé à ${owner.name} !")
        resolveDebtOrContinue(playerId)
    }

    private fun drawCardFrom150(playerId: Int, forceCategory: CardCategory?) {
        val player = _players.value.find { it.id == playerId } ?: return
        val card: GameCard = if (isOnlineMode && onlineDeckOrder.isNotEmpty()) {
            val idx = onlineDeckCursor % onlineDeckOrder.size
            var chosenId = onlineDeckOrder[idx]
            if (forceCategory != null) {
                for (offset in 0 until onlineDeckOrder.size) {
                    val candidateId = onlineDeckOrder[(onlineDeckCursor + offset) % onlineDeckOrder.size]
                    val candidateCard = BoardData.all150Cards.find { it.id == candidateId }
                    if (candidateCard?.category == forceCategory) {
                        chosenId = candidateId
                        onlineDeckCursor = (onlineDeckCursor + offset + 1) % onlineDeckOrder.size
                        break
                    }
                }
            } else {
                onlineDeckCursor = (onlineDeckCursor + 1) % onlineDeckOrder.size
            }
            _cardsRemaining.value = (onlineDeckOrder.size - onlineDeckCursor).coerceAtLeast(0)
            BoardData.all150Cards.find { it.id == chosenId } ?: BoardData.all150Cards.first()
        } else {
            if (cardDeck.isEmpty()) {
                cardDeck = BoardData.all150Cards.shuffled().toMutableList()
            }
            val cardIndex = if (forceCategory == null) 0 else cardDeck.indexOfFirst { it.category == forceCategory }.takeIf { it >= 0 } ?: 0
            val drawn = cardDeck.removeAt(cardIndex)
            _cardsRemaining.value = cardDeck.size
            drawn
        }

        addLog("🃏 ${player.name} tire la carte #${card.id}/150 (${card.category.label}) : ${card.title}")
        _activeCardDialog.value = card
        _turnPhase.value = TurnPhase.CARD_DIALOG
        syncOnlineIfActive()

        if (player.isBot && (!isOnlineMode || localUserId == _onlineHostUid.value)) {
            viewModelScope.launch {
                delay(1100)
                val botCompletesGage = Random.nextFloat() < 0.72f
                resolveCardDialog(gageSucceeded = botCompletesGage)
            }
        }
    }

    fun resolveCardDialog(gageSucceeded: Boolean = true) {
        if (isOnlineMode && !canLocalUserControlTurn()) return
        val card = _activeCardDialog.value ?: return
        val player = currentPlayer ?: return
        _activeCardDialog.value = null

        when (card.actionType) {
            CardActionType.GAGE_CHALLENGE -> {
                if (gageSucceeded) {
                    val paid = payFromBank(player.id, card.value)
                    addLog("🎭 Gage réussi par ${player.name} ! +${formatPioux(paid)} de la Banque !")
                    setBanner("Gage réussi ! +${formatPioux(paid)} !")
                    finishTileResolution(player.id)
                } else {
                    payToBank(player.id, card.secondaryValue)
                    addLog("🎭 Gage refusé par ${player.name} : -${formatPioux(card.secondaryValue)} à la Banque.")
                    setBanner("Gage refusé : -${formatPioux(card.secondaryValue)} !")
                    resolveDebtOrContinue(player.id)
                }
            }
            CardActionType.COLLECT_BANK -> {
                val paid = payFromBank(player.id, card.value)
                setBanner("${player.name} reçoit +${formatPioux(paid)} de la Banque !")
                finishTileResolution(player.id)
            }
            CardActionType.PAY_BANK -> {
                payToBank(player.id, card.value)
                setBanner("${player.name} verse ${formatPioux(card.value)} à la Banque.")
                resolveDebtOrContinue(player.id)
            }
            CardActionType.STEAL_RICHEST -> {
                val richest = _players.value
                    .filter { !it.isBankrupt && it.id != player.id && !areAllied(player.id, it.id) }
                    .maxByOrNull { it.pioux }
                if (richest != null) {
                    val stolen = card.value.coerceAtMost(richest.pioux.coerceAtLeast(0L))
                    updatePlayer(richest.id) { it.copy(pioux = it.pioux - stolen) }
                    updatePlayer(player.id) { it.copy(pioux = it.pioux + stolen) }
                    addLog("💰 ${player.name} vole ${formatPioux(stolen)} à ${richest.name} !")
                    setBanner("Vol réussi : +${formatPioux(stolen)} pris à ${richest.name} !")
                } else {
                    setBanner("Aucune cible non-alliée à voler !")
                }
                finishTileResolution(player.id)
            }
            CardActionType.STEAL_ALL -> {
                val targets = _players.value.filter { !it.isBankrupt && it.id != player.id && !areAllied(player.id, it.id) }
                var total = 0L
                targets.forEach { t ->
                    val amount = card.value.coerceAtMost(t.pioux.coerceAtLeast(0L))
                    updatePlayer(t.id) { it.copy(pioux = it.pioux - amount) }
                    total += amount
                }
                updatePlayer(player.id) { it.copy(pioux = it.pioux + total) }
                addLog("🏴‍☠️ ${player.name} soutire ${formatPioux(total)} aux adversaires non-alliés !")
                setBanner("Raflé : +${formatPioux(total)} !")
                finishTileResolution(player.id)
            }
            CardActionType.GRANT_FREE_TRAP -> {
                updatePlayer(player.id) { it.copy(trapStock = it.trapStock + card.value.toInt()) }
                addLog("🪤 ${player.name} obtient +${card.value} Piège(s) gratuit(s) !")
                setBanner("+${card.value} Piège(s) ajouté(s) à votre arsenal !")
                finishTileResolution(player.id)
            }
            CardActionType.GRANT_PRISON_KEY -> {
                updatePlayer(player.id) { it.copy(prisonKeys = it.prisonKeys + 1) }
                setBanner("🔑 Vous recevez une Clé de Prison !")
                finishTileResolution(player.id)
            }
            CardActionType.GRANT_SHIELD -> {
                updatePlayer(player.id) { it.copy(shieldTurns = it.shieldTurns + card.value.toInt()) }
                setBanner("🛡️ Bouclier Anti-Piège actif pour ${card.value} tours !")
                finishTileResolution(player.id)
            }
            CardActionType.GO_TO_PRISON -> sendToPrison(player.id)
            CardActionType.SEND_RIVAL_TO_PRISON -> {
                val target = _players.value
                    .filter { !it.isBankrupt && it.id != player.id && !areAllied(player.id, it.id) && !it.inPrison }
                    .maxByOrNull { calculateNetWorth(it) }
                if (target != null) {
                    updatePlayer(target.id) { it.copy(position = BoardData.PRISON_TILE_INDEX, inPrison = true, prisonTurns = 0) }
                    addLog("👮 ${player.name} fait arrêter ${target.name} et l'envoie en Prison !")
                    setBanner("${target.name} est envoyé en Prison !")
                }
                finishTileResolution(player.id)
            }
            CardActionType.MOVE_STEPS -> {
                viewModelScope.launch {
                    movePlayerAnimated(player.id, card.value.toInt())
                }
            }
            CardActionType.MOVE_TO -> {
                val targetPos = card.value.toInt().coerceIn(0, 100)
                if (targetPos == 0) {
                    val paid = payFromBank(player.id, 300_000L)
                    updatePlayer(player.id) { it.copy(position = 0) }
                    setBanner("Téléporté au Départ ! +${formatPioux(paid)} !")
                    finishTileResolution(player.id)
                } else {
                    updatePlayer(player.id) { it.copy(position = targetPos) }
                    handleLanding(player.id, targetPos)
                }
            }
            CardActionType.TRIGGER_MINIGAME -> {
                val type = if (card.value == 0L) MiniGameType.VAULT_HACK else MiniGameType.DICE_DUEL
                launchMiniGame(type)
            }
        }
    }

    fun launchMiniGame(type: MiniGameType) {
        val player = currentPlayer ?: return
        if (player.isBot) {
            val botReward = if (Random.nextBoolean()) 250_000L else 0L
            if (botReward > 0) {
                val paid = payFromBank(player.id, botReward)
                addLog("🎰 ${player.name} gagne ${formatPioux(paid)} au mini-jeu !")
            }
            finishTileResolution(player.id)
            return
        }
        _miniGamePlayedThisTurn.value = true
        _activeMiniGame.value = type
        _turnPhase.value = TurnPhase.MINIGAME
        syncOnlineIfActive()
    }

    fun finishMiniGame(rewardPioux: Long) {
        if (isOnlineMode && !canLocalUserControlTurn()) return
        val player = currentPlayer
        if (player != null && rewardPioux > 0L) {
            val paid = payFromBank(player.id, rewardPioux)
            addLog("🎰 ${player.name} remporte ${formatPioux(paid)} de la Banque !")
            setBanner("Mini-Jeu : +${formatPioux(paid)} pour ${player.name} !")
        }
        _activeMiniGame.value = null
        if (player != null) {
            finishTileResolution(player.id)
        }
    }

    fun upgradeProperty(playerId: Int, tileId: Int, fromAi: Boolean = false) {
        if (!fromAi && isOnlineMode && !canLocalUserControlTurn()) return
        val tile = _tiles.value.find { it.id == tileId } ?: return
        val player = _players.value.find { it.id == playerId } ?: return
        if (tile.ownerId != playerId || tile.isMortgaged || tile.type != TileType.PROPERTY) return
        if (!hasMonopoly(playerId, tile.groupName)) {
            setBanner("Possédez toute la zone ${tile.groupName} pour fortifier !")
            return
        }
        if (tile.houses < 4 && player.pioux >= tile.houseCost) {
            payToBank(playerId, tile.houseCost)
            updateTile(tileId) { it.copy(houses = it.houses + 1) }
            val label = if (tile.houses + 1 == 4) "une Citadelle" else "${tile.houses + 1} Tour(s)"
            addLog("🏰 ${player.name} bâtit $label sur ${tile.shortName} !")
            setBanner("Construction : $label sur ${tile.shortName} !")
            if (!fromAi) syncOnlineIfActive()
        }
    }

    fun sellHouse(playerId: Int, tileId: Int) {
        if (isOnlineMode && !canLocalUserControlTurn()) return
        val tile = _tiles.value.find { it.id == tileId } ?: return
        if (tile.ownerId == playerId && tile.houses > 0) {
            val refund = tile.houseCost / 2
            payFromBank(playerId, refund)
            updateTile(tileId) { it.copy(houses = it.houses - 1) }
            addLog("Vente de bâtiment sur ${tile.shortName} (+${formatPioux(refund)}).")
            syncOnlineIfActive()
        }
    }

    fun toggleMortgage(playerId: Int, tileId: Int, fromAi: Boolean = false) {
        if (!fromAi && isOnlineMode && !canLocalUserControlTurn()) return
        val tile = _tiles.value.find { it.id == tileId } ?: return
        val player = _players.value.find { it.id == playerId } ?: return
        if (tile.ownerId != playerId || tile.houses > 0) return

        if (!tile.isMortgaged) {
            payFromBank(playerId, tile.mortgageValue)
            updateTile(tileId) { it.copy(isMortgaged = true) }
            addLog("${player.name} hypothèque ${tile.shortName} (+${formatPioux(tile.mortgageValue)}).")
            if (!fromAi) syncOnlineIfActive()
        } else {
            val cost = (tile.mortgageValue * 1.1).toLong()
            if (player.pioux >= cost) {
                payToBank(playerId, cost)
                updateTile(tileId) { it.copy(isMortgaged = false) }
                addLog("${player.name} lève l'hypothèque de ${tile.shortName} (-${formatPioux(cost)}).")
                if (!fromAi) syncOnlineIfActive()
            }
        }
    }

    fun proposeTrade(offer: TradeOffer) {
        if (isOnlineMode && !canLocalUserControlTurn()) return
        val toPlayer = _players.value.find { it.id == offer.toPlayerId } ?: return
        if (toPlayer.isBot) {
            val offeredVal = offer.offeredPioux + offer.offeredPropertyIds.sumOf { id -> _tiles.value.find { it.id == id }?.price ?: 0L }
            val requestedVal = offer.requestedPioux + offer.requestedPropertyIds.sumOf { id -> _tiles.value.find { it.id == id }?.price ?: 0L }
            if (offeredVal >= (requestedVal * 1.05).toLong() && toPlayer.pioux >= offer.requestedPioux) {
                executeTrade(offer)
                setBanner("${toPlayer.name} accepte l'échange !")
            } else {
                addLog("${toPlayer.name} refuse l'offre d'échange.")
                setBanner("${toPlayer.name} refuse cet échange.")
            }
            syncOnlineIfActive()
        } else {
            _pendingTradeOffer.value = offer
            _turnPhase.value = TurnPhase.TRADE_PENDING
            syncOnlineIfActive()
        }
    }

    fun acceptPendingTrade() {
        if (isOnlineMode && !canLocalUserRespondToTrade()) return
        val offer = _pendingTradeOffer.value ?: return
        _pendingTradeOffer.value = null
        executeTrade(offer)
        _turnPhase.value = TurnPhase.POST_ROLL
        syncOnlineIfActive()
    }

    fun declinePendingTrade() {
        if (isOnlineMode && !canLocalUserRespondToTrade()) return
        val offer = _pendingTradeOffer.value ?: return
        val to = _players.value.find { it.id == offer.toPlayerId }
        _pendingTradeOffer.value = null
        addLog("${to?.name ?: "Joueur"} refuse l'échange.")
        _turnPhase.value = TurnPhase.POST_ROLL
        syncOnlineIfActive()
    }

    private fun executeTrade(offer: TradeOffer) {
        val from = _players.value.find { it.id == offer.fromPlayerId } ?: return
        val to = _players.value.find { it.id == offer.toPlayerId } ?: return
        updatePlayer(from.id) { it.copy(pioux = it.pioux - offer.offeredPioux + offer.requestedPioux) }
        updatePlayer(to.id) { it.copy(pioux = it.pioux + offer.offeredPioux - offer.requestedPioux) }
        offer.offeredPropertyIds.forEach { propId -> updateTile(propId) { it.copy(ownerId = to.id) } }
        offer.requestedPropertyIds.forEach { propId -> updateTile(propId) { it.copy(ownerId = from.id) } }
        addLog("🤝 Échange conclu entre ${from.name} et ${to.name} !")
        setBanner("Échange réussi !")
    }

    private fun resolveDebtOrContinue(playerId: Int) {
        val player = _players.value.find { it.id == playerId } ?: return
        if (player.pioux < 0L && player.isBot) {
            val unmortgaged = _tiles.value.filter { it.ownerId == playerId && !it.isMortgaged && it.houses == 0 }
            for (tile in unmortgaged) {
                if ((_players.value.find { it.id == playerId }?.pioux ?: 0L) >= 0L) break
                toggleMortgage(playerId, tile.id, fromAi = true)
            }
            val updated = _players.value.find { it.id == playerId }
            if (updated != null && updated.pioux < 0L) {
                declareBankruptcy(playerId, fromAi = true)
                return
            }
        } else if (player.pioux < 0L) {
            setBanner("Dette de ${formatPioux(-player.pioux)} ! Hypothéquez ou déclarez faillite.")
        }
        finishTileResolution(playerId)
    }

    fun declareBankruptcy(playerId: Int, fromAi: Boolean = false) {
        if (!fromAi && isOnlineMode && !canLocalUserControlTurn()) return
        val player = _players.value.find { it.id == playerId } ?: return
        updatePlayer(playerId) { it.copy(isBankrupt = true, pioux = 0L) }
        _tiles.value = _tiles.value.map {
            if (it.ownerId == playerId) it.copy(ownerId = null, houses = 0, isMortgaged = false) else it
        }
        _traps.value = _traps.value.filterNot { it.ownerId == playerId }
        _alliances.value = _alliances.value.filterNot { it.first == playerId || it.second == playerId }.toSet()
        addLog("💀 ${player.name} est ruiné (Faillite) !")
        setBanner("${player.name} est éliminé !")
        _rolledDoublesThisTurn.value = false

        val active = _players.value.filter { !it.isBankrupt }
        if (active.size == 1) {
            _winner.value = active.first()
            _turnPhase.value = TurnPhase.GAME_OVER
            addLog("🏆 VICTOIRE : ${active.first().name} règne sur Les 101 Cases du Dofus !")
            syncOnlineIfActive()
        } else {
            endTurn(fromAi = true)
        }
    }

    private fun finishTileResolution(playerId: Int) {
        val player = _players.value.find { it.id == playerId } ?: return
        if (_winner.value != null) {
            syncOnlineIfActive()
            return
        }

        if (_rolledDoublesThisTurn.value && !player.inPrison && player.pioux >= 0L) {
            _turnPhase.value = TurnPhase.WAITING_TO_ROLL
            setBanner("DOUBLE ! ${player.name} rejoue !")
            syncOnlineIfActive()
            scheduleAiTurnIfNeeded()
        } else {
            _turnPhase.value = TurnPhase.POST_ROLL
            syncOnlineIfActive()
            scheduleAiPostRollIfNeeded()
        }
    }

    fun endTurn(fromAi: Boolean = false) {
        if (_winner.value != null) return
        if (!fromAi && isOnlineMode && !canLocalUserControlTurn()) return
        val current = currentPlayer
        if (current != null && current.pioux < 0L && !current.isBankrupt) {
            setBanner("Réglez votre dette (${formatPioux(-current.pioux)}) ou déclarez faillite !")
            return
        }

        _rolledDoublesThisTurn.value = false
        _consecutiveDoubles.value = 0
        _miniGamePlayedThisTurn.value = false

        var nextIndex = (_currentPlayerIndex.value + 1) % _players.value.size
        var safety = 0
        while (_players.value[nextIndex].isBankrupt && safety < _players.value.size) {
            nextIndex = (nextIndex + 1) % _players.value.size
            safety++
        }
        _currentPlayerIndex.value = nextIndex
        _turnPhase.value = TurnPhase.WAITING_TO_ROLL
        val nextPlayer = _players.value[nextIndex]
        setBanner("Tour de ${nextPlayer.token.symbol} ${nextPlayer.name}")
        syncOnlineIfActive()
        scheduleAiTurnIfNeeded()
    }

    private fun scheduleAiTurnIfNeeded() {
        val player = currentPlayer ?: return
        if (!player.isBot || player.isBankrupt || _winner.value != null) return
        if (isOnlineMode && localUserId != _onlineHostUid.value) return
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            delay(750)
            if (player.inPrison && player.prisonKeys > 0) {
                usePrisonKey()
                delay(350)
            } else if (player.inPrison && player.pioux > 400_000L) {
                payPrisonBail()
                delay(350)
            }
            rollDice()
        }
    }

    private fun scheduleAiPostRollIfNeeded() {
        val player = currentPlayer ?: return
        if (!player.isBot || player.isBankrupt || _winner.value != null) return
        if (isOnlineMode && localUserId != _onlineHostUid.value) return
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            delay(650)
            val monopolies = _tiles.value.filter {
                it.ownerId == player.id && it.type == TileType.PROPERTY && !it.isMortgaged &&
                    hasMonopoly(player.id, it.groupName) && it.houses < 4
            }
            for (tile in monopolies) {
                val fresh = _players.value.find { it.id == player.id } ?: break
                if (fresh.pioux >= tile.houseCost + 300_000L) {
                    upgradeProperty(player.id, tile.id, fromAi = true)
                    delay(200)
                }
            }
            val freshAfterBuild = _players.value.find { it.id == player.id }
            if (freshAfterBuild != null && freshAfterBuild.trapStock > 0 && Random.nextFloat() < 0.45f) {
                val candidate = (1..99).filter { idx ->
                    val t = _tiles.value[idx]
                    t.type != TileType.GO && t.type != TileType.PRISON && _traps.value.none { it.tileIndex == idx }
                }.randomOrNull()
                if (candidate != null) {
                    val trapType = TrapType.entries.random()
                    placeTrap(player.id, candidate, trapType, fromAi = true)
                    delay(200)
                }
            }
            delay(350)
            endTurn(fromAi = true)
        }
    }

    private fun updatePlayer(playerId: Int, transform: (Player) -> Player) {
        _players.value = _players.value.map { if (it.id == playerId) transform(it) else it }
    }

    private fun updateTile(tileId: Int, transform: (PropertyTile) -> PropertyTile) {
        _tiles.value = _tiles.value.map { if (it.id == tileId) transform(it) else it }
    }

    private fun setBanner(msg: String) {
        _bannerMessage.value = msg
    }

    private fun addLog(message: String) {
        _gameLogs.value = listOf(GameLog(message = message)) + _gameLogs.value.take(79)
    }

    override fun onCleared() {
        super.onCleared()
        roomListenerJob?.cancel()
        aiJob?.cancel()
    }
}
