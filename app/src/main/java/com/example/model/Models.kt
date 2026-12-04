package com.example.model

import androidx.compose.ui.graphics.Color

enum class TileType {
    GO,
    PROPERTY,
    DONJON,
    ZAAP,
    CARD_EVENT,
    GAGE_TILE,
    TRAP_ZONE,
    STAR_BONUS,
    TAX,
    PRISON,
    GO_TO_PRISON,
    DOFUS_SANCTUARY
}

enum class TileShape(val label: String) {
    SQUARE("Carré"),
    TRIANGLE("Triangle"),
    CIRCLE("Cercle"),
    DIAMOND("Losange"),
    EXPLOSION("Explosion"),
    STAR("Étoile"),
    HEXAGON("Hexagone"),
    PENTAGON("Pentagone"),
    OCTAGON("Octogone"),
    SHIELD("Écusson")
}

enum class PlayerToken(val symbol: String, val label: String) {
    IOP("⚔️", "Iop"),
    CRA("🏹", "Crâ"),
    ECAFLIP("🎲", "Ecaflip"),
    ENUTROF("💰", "Enutrof"),
    ENIRIPSA("✨", "Eniripsa"),
    SRAM("🗡️", "Sram"),
    SACRIEUR("🩸", "Sacrieur"),
    SADIDA("🌿", "Sadida"),
    XELOR("⏳", "Xélor"),
    OSAMODAS("🐉", "Osamodas"),
    PANDAWA("🎋", "Pandawa"),
    FECA("🛡️", "Féca")
}

enum class TrapType(val label: String, val emoji: String, val cost: Long, val description: String) {
    PIOUX_AMBUSH("Piège à Pioux", "🪤", 80_000L, "Vole 180 000 Pioux à la victime qui marche sur cette case !"),
    ICE_PRISON("Piège de Glace", "❄️", 120_000L, "Envoie immédiatement la victime en Prison !"),
    EXPLOSIVE("Piège Explosif", "💥", 100_000L, "Fait reculer la victime de 6 cases et vous rapporte 120 000 Pioux !")
}

data class BoardTrap(
    val tileIndex: Int,
    val ownerId: Int,
    val type: TrapType
)

data class PropertyTile(
    val id: Int, // 0..100 (101 cases: Case 1..101)
    val name: String,
    val shortName: String,
    val type: TileType,
    val shape: TileShape = TileShape.SQUARE,
    val groupColor: Color = Color.Gray,
    val groupName: String = "",
    val price: Long = 0L,
    val rentBase: Long = 0L,
    val rent1House: Long = 0L,
    val rent2House: Long = 0L,
    val rent3House: Long = 0L,
    val rentHotel: Long = 0L,
    val houseCost: Long = 0L,
    val mortgageValue: Long = 0L,
    val ownerId: Int? = null,
    val houses: Int = 0, // 0..3 = Maisons/Tours, 4 = Citadelle
    val isMortgaged: Boolean = false
) {
    val displayNumber: Int get() = id + 1

    fun getRentForLevel(hasMonopoly: Boolean = false): Long {
        if (isMortgaged) return 0L
        return when (houses) {
            0 -> if (hasMonopoly) rentBase * 2 else rentBase
            1 -> rent1House
            2 -> rent2House
            3 -> rent3House
            else -> rentHotel
        }
    }
}

data class Player(
    val id: Int,
    val name: String,
    val color: Color,
    val token: PlayerToken,
    val isBot: Boolean,
    val uid: String = "",
    val pioux: Long = 500_000L,
    val position: Int = 0, // 0..100
    val inPrison: Boolean = false,
    val prisonTurns: Int = 0,
    val prisonKeys: Int = 0,
    val trapStock: Int = 2,
    val shieldTurns: Int = 0,
    val isBankrupt: Boolean = false
)

enum class CardCategory(val label: String, val emoji: String) {
    GAGE("Gage & Défi", "🎭"),
    PIEGE("Piège & Coup Bas", "🪤"),
    TRESOR("Trésor & Dofus", "🥚")
}

enum class CardActionType {
    GAGE_CHALLENGE,        // Player chooses: Do the Gage (+reward) OR Refuse (-fine)
    COLLECT_BANK,          // Bank pays player
    PAY_BANK,              // Player pays Bank
    STEAL_RICHEST,         // Steal Pioux from richest opponent
    STEAL_ALL,             // Collect Pioux from every non-allied player
    GRANT_FREE_TRAP,       // Receive free Trap(s)
    MOVE_STEPS,            // Move forward or backward N steps
    MOVE_TO,               // Teleport to specific tile
    GO_TO_PRISON,          // Send current player to Prison
    SEND_RIVAL_TO_PRISON,  // Send richest non-allied rival to Prison!
    GRANT_PRISON_KEY,      // Get Out of Prison Free key
    GRANT_SHIELD,          // Immune to traps for 2 turns
    TRIGGER_MINIGAME       // Launch Dofus Mini-Game
}

data class GameCard(
    val id: Int, // 1..150
    val category: CardCategory,
    val title: String,
    val description: String,
    val actionType: CardActionType,
    val value: Long = 0L,
    val secondaryValue: Long = 0L // e.g. fine on gage refusal or step count
)

enum class MiniGameType {
    VAULT_HACK,
    DICE_DUEL
}

enum class TurnPhase {
    WAITING_TO_ROLL,
    ROLLING,
    MOVING,
    AWAITING_PURCHASE,
    AUCTION,
    CARD_DIALOG,
    MINIGAME,
    TRADE_PENDING,
    ALLIANCE_PENDING,
    POST_ROLL,
    GAME_OVER
}

data class AuctionState(
    val tile: PropertyTile,
    val currentBid: Long,
    val highestBidderId: Int?,
    val activeBidderIds: List<Int>,
    val currentBidderIndex: Int
)

data class TradeOffer(
    val fromPlayerId: Int,
    val toPlayerId: Int,
    val offeredPioux: Long,
    val requestedPioux: Long,
    val offeredPropertyIds: Set<Int>,
    val requestedPropertyIds: Set<Int>
)

data class AllianceOffer(
    val fromPlayerId: Int,
    val toPlayerId: Int
)

data class GameLog(
    val id: Long = System.nanoTime(),
    val message: String
)

fun formatPioux(amount: Long): String {
    return when {
        kotlin.math.abs(amount) >= 1_000_000L -> {
            val millions = amount / 1_000_000.0
            String.format("%.2fM P", millions).replace(".00M", "M")
        }
        kotlin.math.abs(amount) >= 1_000L -> {
            val k = amount / 1_000L
            "${k}k P"
        }
        else -> "$amount P"
    }
}

fun formatExactPioux(amount: Long): String {
    val s = amount.toString()
    val neg = s.startsWith("-")
    val digits = if (neg) s.drop(1) else s
    val grouped = digits.reversed().chunked(3).joinToString(" ").reversed()
    return (if (neg) "-" else "") + grouped + " Pioux"
}
