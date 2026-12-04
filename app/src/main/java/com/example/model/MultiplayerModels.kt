package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val preferredToken: String = PlayerToken.IOP.name,
    val gamesPlayed: Long = 0L,
    val gamesWon: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class RoomTileState(
    val ownerId: Int,
    val houses: Int,
    val mortgaged: Boolean
)

data class MultiplayerRoom(
    val roomCode: String,
    val hostUid: String,
    val hostName: String,
    val status: String, // "waiting", "playing", "finished"
    val visibility: String, // "public", "private"
    val maxPlayers: Int,
    val startingPioux: Long,
    val fillWithBots: Boolean,
    val memberUids: List<String>,
    val players: List<Player>,
    val tileStates: Map<Int, RoomTileState>,
    val traps: List<BoardTrap>,
    val alliances: Set<Pair<Int, Int>>,
    val bankPioux: Long,
    val currentPlayerIndex: Int,
    val activeTurnUid: String,
    val turnPhase: TurnPhase,
    val dice1: Int,
    val dice2: Int,
    val consecutiveDoubles: Int,
    val rolledDoublesThisTurn: Boolean,
    val activeCardId: Int,
    val pendingPurchaseTileId: Int,
    val auctionState: AuctionState?,
    val tradeOffer: TradeOffer?,
    val allianceOffer: AllianceOffer?,
    val cardDeckOrder: List<Int>,
    val deckCursor: Int,
    val logs: List<String>,
    val bannerMessage: String,
    val winnerName: String?,
    val winnerId: Int,
    val stateVersion: Int
)

object MultiplayerMapper {
    val playerPalette = listOf(
        Color(0xFFD32F2F), Color(0xFF1976D2), Color(0xFF2E7D32), Color(0xFFF57C00),
        Color(0xFF7B1FA2), Color(0xFF00838F), Color(0xFFC2185B), Color(0xFF303F9F),
        Color(0xFF558B2F), Color(0xFFE64A19), Color(0xFF455A64), Color(0xFF00796B)
    )

    fun playerToMap(player: Player): Map<String, Any> = mapOf(
        "id" to player.id,
        "uid" to player.uid,
        "name" to player.name.take(40),
        "token" to player.token.name,
        "isBot" to player.isBot,
        "pioux" to player.pioux,
        "position" to player.position,
        "inPrison" to player.inPrison,
        "prisonTurns" to player.prisonTurns,
        "prisonKeys" to player.prisonKeys,
        "trapStock" to player.trapStock,
        "shieldTurns" to player.shieldTurns,
        "isBankrupt" to player.isBankrupt
    )

    @Suppress("UNCHECKED_CAST")
    fun mapToPlayer(map: Map<String, Any?>, fallbackIndex: Int): Player {
        val id = (map["id"] as? Number)?.toInt() ?: fallbackIndex
        val tokenName = map["token"] as? String ?: PlayerToken.IOP.name
        val token = enumValues<PlayerToken>().firstOrNull { it.name == tokenName }
            ?: PlayerToken.entries[id % PlayerToken.entries.size]
        return Player(
            id = id,
            uid = map["uid"] as? String ?: "",
            name = map["name"] as? String ?: "Aventurier ${id + 1}",
            color = playerPalette[id % playerPalette.size],
            token = token,
            isBot = map["isBot"] as? Boolean ?: false,
            pioux = (map["pioux"] as? Number)?.toLong() ?: 1_000_000L,
            position = ((map["position"] as? Number)?.toInt() ?: 0).coerceIn(0, 100),
            inPrison = map["inPrison"] as? Boolean ?: false,
            prisonTurns = (map["prisonTurns"] as? Number)?.toInt() ?: 0,
            prisonKeys = (map["prisonKeys"] as? Number)?.toInt() ?: 0,
            trapStock = (map["trapStock"] as? Number)?.toInt() ?: 2,
            shieldTurns = (map["shieldTurns"] as? Number)?.toInt() ?: 0,
            isBankrupt = map["isBankrupt"] as? Boolean ?: false
        )
    }

    fun trapToMap(trap: BoardTrap): Map<String, Any> = mapOf(
        "tileIndex" to trap.tileIndex,
        "ownerId" to trap.ownerId,
        "type" to trap.type.name
    )

    fun mapToTrap(map: Map<String, Any?>): BoardTrap? {
        val tileIndex = (map["tileIndex"] as? Number)?.toInt() ?: return null
        val ownerId = (map["ownerId"] as? Number)?.toInt() ?: return null
        val typeName = map["type"] as? String ?: return null
        val type = enumValues<TrapType>().firstOrNull { it.name == typeName } ?: TrapType.PIOUX_AMBUSH
        return BoardTrap(tileIndex = tileIndex.coerceIn(0, 100), ownerId = ownerId, type = type)
    }

    fun auctionToMap(auction: AuctionState): Map<String, Any> {
        val result = mutableMapOf<String, Any>(
            "tileId" to auction.tile.id,
            "currentBid" to auction.currentBid,
            "activeBidderIds" to auction.activeBidderIds,
            "currentBidderIndex" to auction.currentBidderIndex
        )
        auction.highestBidderId?.let { result["highestBidderId"] = it }
        return result
    }

    @Suppress("UNCHECKED_CAST")
    fun mapToAuction(map: Map<String, Any?>, allTiles: List<PropertyTile>): AuctionState? {
        val tileId = (map["tileId"] as? Number)?.toInt() ?: return null
        val tile = allTiles.getOrNull(tileId) ?: return null
        val currentBid = (map["currentBid"] as? Number)?.toLong() ?: tile.price / 2
        val highestBidderId = (map["highestBidderId"] as? Number)?.toInt()
        val biddersRaw = map["activeBidderIds"] as? List<*> ?: emptyList<Any>()
        val bidders = biddersRaw.mapNotNull { (it as? Number)?.toInt() }
        val bidderIdx = (map["currentBidderIndex"] as? Number)?.toInt() ?: 0
        return AuctionState(
            tile = tile,
            currentBid = currentBid,
            highestBidderId = highestBidderId,
            activeBidderIds = bidders,
            currentBidderIndex = bidderIdx
        )
    }

    fun tradeToMap(offer: TradeOffer): Map<String, Any> = mapOf(
        "fromPlayerId" to offer.fromPlayerId,
        "toPlayerId" to offer.toPlayerId,
        "offeredPioux" to offer.offeredPioux,
        "requestedPioux" to offer.requestedPioux,
        "offeredPropertyIds" to offer.offeredPropertyIds.toList(),
        "requestedPropertyIds" to offer.requestedPropertyIds.toList()
    )

    fun mapToTrade(map: Map<String, Any?>): TradeOffer? {
        val fromId = (map["fromPlayerId"] as? Number)?.toInt() ?: return null
        val toId = (map["toPlayerId"] as? Number)?.toInt() ?: return null
        val offeredPioux = (map["offeredPioux"] as? Number)?.toLong() ?: 0L
        val requestedPioux = (map["requestedPioux"] as? Number)?.toLong() ?: 0L
        val offeredProps = (map["offeredPropertyIds"] as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }?.toSet() ?: emptySet()
        val requestedProps = (map["requestedPropertyIds"] as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }?.toSet() ?: emptySet()
        return TradeOffer(
            fromPlayerId = fromId,
            toPlayerId = toId,
            offeredPioux = offeredPioux,
            requestedPioux = requestedPioux,
            offeredPropertyIds = offeredProps,
            requestedPropertyIds = requestedProps
        )
    }

    fun allianceToMap(offer: AllianceOffer): Map<String, Any> = mapOf(
        "fromPlayerId" to offer.fromPlayerId,
        "toPlayerId" to offer.toPlayerId
    )

    fun mapToAlliance(map: Map<String, Any?>): AllianceOffer? {
        val fromId = (map["fromPlayerId"] as? Number)?.toInt() ?: return null
        val toId = (map["toPlayerId"] as? Number)?.toInt() ?: return null
        return AllianceOffer(fromPlayerId = fromId, toPlayerId = toId)
    }

    @Suppress("UNCHECKED_CAST")
    fun snapshotToRoom(snapshot: DocumentSnapshot): MultiplayerRoom? {
        if (!snapshot.exists()) return null
        val data = snapshot.data ?: return null
        val roomCode = data["roomCode"] as? String ?: snapshot.id
        val hostUid = data["hostUid"] as? String ?: return null
        val hostName = data["hostName"] as? String ?: "Hôte"
        val status = data["status"] as? String ?: "waiting"
        val visibility = data["visibility"] as? String ?: "public"
        val maxPlayers = (data["maxPlayers"] as? Number)?.toInt() ?: 4
        val startingPioux = (data["startingPioux"] as? Number)?.toLong() ?: 1_000_000L
        val fillWithBots = data["fillWithBots"] as? Boolean ?: true
        val memberUids = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

        val rawPlayers = data["players"] as? List<*> ?: emptyList<Any>()
        val players = rawPlayers.mapIndexedNotNull { idx, item ->
            (item as? Map<String, Any?>)?.let { mapToPlayer(it, idx) }
        }

        val rawTileStates = data["tileStates"] as? Map<String, Any?> ?: emptyMap()
        val tileStates = mutableMapOf<Int, RoomTileState>()
        rawTileStates.forEach { (key, value) ->
            val tileId = key.toIntOrNull() ?: return@forEach
            val tileMap = value as? Map<String, Any?> ?: return@forEach
            val ownerId = (tileMap["ownerId"] as? Number)?.toInt() ?: return@forEach
            val houses = (tileMap["houses"] as? Number)?.toInt() ?: 0
            val mortgaged = tileMap["mortgaged"] as? Boolean ?: false
            tileStates[tileId] = RoomTileState(ownerId = ownerId, houses = houses, mortgaged = mortgaged)
        }

        val rawTraps = data["traps"] as? List<*> ?: emptyList<Any>()
        val traps = rawTraps.mapNotNull { (it as? Map<String, Any?>)?.let(::mapToTrap) }

        val rawAlliances = data["alliances"] as? List<*> ?: emptyList<Any>()
        val alliances = rawAlliances.mapNotNull { item ->
            val parts = (item as? String)?.split("_") ?: return@mapNotNull null
            if (parts.size != 2) return@mapNotNull null
            val a = parts[0].toIntOrNull() ?: return@mapNotNull null
            val b = parts[1].toIntOrNull() ?: return@mapNotNull null
            minOf(a, b) to maxOf(a, b)
        }.toSet()

        val bankPioux = (data["bankPioux"] as? Number)?.toLong() ?: BoardData.INITIAL_BANK_PIOUX
        val currentPlayerIndex = (data["currentPlayerIndex"] as? Number)?.toInt() ?: 0
        val activeTurnUid = data["activeTurnUid"] as? String ?: hostUid
        val turnPhaseStr = data["turnPhase"] as? String ?: TurnPhase.WAITING_TO_ROLL.name
        val turnPhase = enumValues<TurnPhase>().firstOrNull { it.name == turnPhaseStr } ?: TurnPhase.WAITING_TO_ROLL

        val dice1 = (data["dice1"] as? Number)?.toInt() ?: 1
        val dice2 = (data["dice2"] as? Number)?.toInt() ?: 1
        val consecutiveDoubles = (data["consecutiveDoubles"] as? Number)?.toInt() ?: 0
        val rolledDoubles = data["rolledDoublesThisTurn"] as? Boolean ?: false
        val activeCardId = (data["activeCardId"] as? Number)?.toInt() ?: 0
        val pendingPurchaseTileId = (data["pendingPurchaseTileId"] as? Number)?.toInt() ?: -1

        val auctionMap = data["auctionData"] as? Map<String, Any?>
        val auctionState = auctionMap?.let { mapToAuction(it, BoardData.tiles) }

        val tradeMap = data["tradeData"] as? Map<String, Any?>
        val tradeOffer = tradeMap?.let(::mapToTrade)

        val allianceMap = data["allianceData"] as? Map<String, Any?>
        val allianceOffer = allianceMap?.let(::mapToAlliance)

        val cardDeckOrder = (data["cardDeckOrder"] as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList()
        val deckCursor = (data["deckCursor"] as? Number)?.toInt() ?: 0
        val logs = (data["logs"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val bannerMessage = data["bannerMessage"] as? String ?: ""
        val winnerName = data["winnerName"] as? String
        val winnerId = (data["winnerId"] as? Number)?.toInt() ?: -1
        val stateVersion = (data["stateVersion"] as? Number)?.toInt() ?: 0

        return MultiplayerRoom(
            roomCode = roomCode,
            hostUid = hostUid,
            hostName = hostName,
            status = status,
            visibility = visibility,
            maxPlayers = maxPlayers,
            startingPioux = startingPioux,
            fillWithBots = fillWithBots,
            memberUids = memberUids,
            players = players,
            tileStates = tileStates,
            traps = traps,
            alliances = alliances,
            bankPioux = bankPioux,
            currentPlayerIndex = currentPlayerIndex,
            activeTurnUid = activeTurnUid,
            turnPhase = turnPhase,
            dice1 = dice1,
            dice2 = dice2,
            consecutiveDoubles = consecutiveDoubles,
            rolledDoublesThisTurn = rolledDoubles,
            activeCardId = activeCardId,
            pendingPurchaseTileId = pendingPurchaseTileId,
            auctionState = auctionState,
            tradeOffer = tradeOffer,
            allianceOffer = allianceOffer,
            cardDeckOrder = cardDeckOrder,
            deckCursor = deckCursor,
            logs = logs,
            bannerMessage = bannerMessage,
            winnerName = winnerName,
            winnerId = winnerId,
            stateVersion = stateVersion
        )
    }
}
