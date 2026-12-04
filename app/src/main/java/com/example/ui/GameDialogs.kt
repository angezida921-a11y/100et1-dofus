package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.model.*
import com.example.ui.theme.*
import com.example.viewmodel.GameViewModel
import kotlin.random.Random

@Composable
fun PurchasePropertyDialog(
    tile: PropertyTile,
    player: Player,
    onBuy: () -> Unit,
    onAuction: () -> Unit
) {
    Dialog(onDismissRequest = {}) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ParchmentCream)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tile.groupColor)
                        .border(1.dp, BoardBorder, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Case ${tile.displayNumber} • ${tile.name}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Prix : ${formatExactPioux(tile.price)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkDark
                )
                Text(
                    text = "Votre bourse : ${formatExactPioux(player.pioux)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedOlive
                )

                if (tile.type == TileType.PROPERTY) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            RentRow("Péage de base", formatPioux(tile.rentBase))
                            RentRow("Avec 1 Tour", formatPioux(tile.rent1House))
                            RentRow("Avec 2 Tours", formatPioux(tile.rent2House))
                            RentRow("Avec 3 Tours", formatPioux(tile.rent3House))
                            RentRow("Avec Citadelle", formatPioux(tile.rentHotel))
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            RentRow("Coût d'une Tour", formatPioux(tile.houseCost))
                            RentRow("Hypothèque", formatPioux(tile.mortgageValue))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onAuction,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Enchères")
                    }
                    Button(
                        onClick = onBuy,
                        enabled = player.pioux >= tile.price,
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                    ) {
                        Text("Acheter")
                    }
                }
            }
        }
    }
}

@Composable
private fun RentRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MutedOlive)
        Text(text = value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = InkDark)
    }
}

@Composable
fun AuctionDialog(
    auction: AuctionState,
    players: List<Player>,
    canAct: Boolean = true,
    onBid: (Long) -> Unit,
    onPass: () -> Unit
) {
    val activeBidderId = auction.activeBidderIds.getOrNull(auction.currentBidderIndex)
    val currentBidder = players.find { it.id == activeBidderId }
    val highestBidder = players.find { it.id == auction.highestBidderId }
    val nextMinBid = if (auction.highestBidderId == null) auction.currentBid else auction.currentBid + 20_000L

    Dialog(onDismissRequest = {}) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ParchmentCream)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("🔨 Enchères des Douze", style = MaterialTheme.typography.titleLarge, color = CrimsonAccent)
                Surface(
                    color = auction.tile.groupColor.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${auction.tile.name} (Valeur : ${formatPioux(auction.tile.price)})",
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Text(
                    text = "Offre : ${formatExactPioux(auction.currentBid)}",
                    style = MaterialTheme.typography.titleLarge,
                    color = EmeraldPrimary
                )
                Text(
                    text = if (highestBidder != null) "Meneur : ${highestBidder.token.symbol} ${highestBidder.name}" else "Aucune enchère",
                    style = MaterialTheme.typography.bodyMedium
                )

                HorizontalDivider()

                if (currentBidder != null) {
                    Text(
                        text = "Tour de : ${currentBidder.token.symbol} ${currentBidder.name} (${formatPioux(currentBidder.pioux)})",
                        style = MaterialTheme.typography.titleSmall,
                        color = currentBidder.color
                    )
                    if (currentBidder.isBot) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text("L'IA réfléchit...", style = MaterialTheme.typography.bodySmall)
                    } else if (!canAct) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text("En attente de ${currentBidder.name}...", style = MaterialTheme.typography.bodySmall, color = MutedOlive)
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(onClick = onPass, modifier = Modifier.weight(1f).height(48.dp)) {
                                Text("Passer")
                            }
                            Button(
                                onClick = { onBid(if (auction.highestBidderId == null) 0L else 20_000L) },
                                enabled = currentBidder.pioux >= nextMinBid,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("+20k")
                            }
                            Button(
                                onClick = { onBid(if (auction.highestBidderId == null) 80_000L else 100_000L) },
                                enabled = currentBidder.pioux >= (auction.currentBid + 100_000L),
                                modifier = Modifier.weight(1f).height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = InkDark)
                            ) {
                                Text("+100k")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EventCardDialog(
    card: GameCard,
    isBotTurn: Boolean,
    canAct: Boolean = true,
    onResolve: (Boolean) -> Unit
) {
    val headerColor = when (card.category) {
        CardCategory.GAGE -> Color(0xFF8E24AA)
        CardCategory.PIEGE -> CrimsonAccent
        CardCategory.TRESOR -> EmeraldPrimary
    }

    Dialog(onDismissRequest = {}) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ParchmentCream)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = headerColor,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${card.category.emoji} ${card.category.label.uppercase()} • #${card.id}/150",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Image(
                    painter = painterResource(id = R.drawable.img_dofus_mascot),
                    contentDescription = "Piouly",
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .border(2.dp, headerColor, CircleShape),
                    contentScale = ContentScale.Crop
                )

                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = InkDark,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = card.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MutedOlive,
                    textAlign = TextAlign.Center
                )

                if (!isBotTurn && canAct) {
                    if (card.actionType == CardActionType.GAGE_CHALLENGE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onResolve(false) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Refuser")
                            }
                            Button(
                                onClick = { onResolve(true) },
                                modifier = Modifier.weight(1f).height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = headerColor)
                            ) {
                                Text("Gage Réussi !")
                            }
                        }
                    } else {
                        Button(
                            onClick = { onResolve(true) },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = headerColor)
                        ) {
                            Text("Continuer")
                        }
                    }
                } else if (!isBotTurn && !canAct) {
                    Text(
                        text = "En attente de la résolution par le joueur actif...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedOlive,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun MiniGameDialog(
    type: MiniGameType,
    onFinish: (Long) -> Unit
) {
    var rolledA by remember { mutableStateOf<Int?>(null) }
    var rolledB by remember { mutableStateOf<Int?>(null) }
    var reward by remember { mutableStateOf(0L) }
    var resultText by remember { mutableStateOf("") }

    Dialog(onDismissRequest = {}) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = ParchmentCream)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (type == MiniGameType.VAULT_HACK) "🔐 Coffre-Fort des Pioux" else "🎲 Duel de Dés avec Piouly",
                    style = MaterialTheme.typography.titleLarge,
                    color = EmeraldPrimary,
                    textAlign = TextAlign.Center
                )

                if (type == MiniGameType.VAULT_HACK) {
                    Text(
                        text = "Devinez le tirage du coffre (2 à 12) : Bas (2-6), 7 Exact (+500k Pioux !) ou Haut (8-12).",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    if (rolledA == null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                val r = Random.nextInt(2, 13)
                                rolledA = r
                                reward = if (r <= 6) 300_000L else 0L
                                resultText = if (reward > 0) "Tirage : $r ! +300 000 Pioux !" else "Tirage : $r ! Coffre verrouillé."
                            }) { Text("Bas") }

                            Button(
                                onClick = {
                                    val r = Random.nextInt(2, 13)
                                    rolledA = r
                                    reward = if (r == 7) 500_000L else 0L
                                    resultText = if (reward > 0) "JACKPOT 7 ! +500 000 Pioux !" else "Tirage : $r ! Raté."
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = InkDark)
                            ) { Text("7 (500k)") }

                            Button(onClick = {
                                val r = Random.nextInt(2, 13)
                                rolledA = r
                                reward = if (r >= 8) 300_000L else 0L
                                resultText = if (reward > 0) "Tirage : $r ! +300 000 Pioux !" else "Tirage : $r ! Coffre verrouillé."
                            }) { Text("Haut") }
                        }
                    }
                } else {
                    Text(
                        text = "Affrontez Piouly aux dés ! Victoire : +400 000 Pioux • Égalité : +150 000 Pioux.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    if (rolledA == null) {
                        Button(
                            onClick = {
                                val pRoll = Random.nextInt(1, 7)
                                val bRoll = Random.nextInt(1, 7)
                                rolledA = pRoll
                                rolledB = bRoll
                                reward = when {
                                    pRoll > bRoll -> 400_000L
                                    pRoll == bRoll -> 150_000L
                                    else -> 0L
                                }
                                resultText = "Vous : $pRoll vs Piouly : $bRoll\n" + when {
                                    reward == 400_000L -> "Victoire ! +400 000 Pioux !"
                                    reward == 150_000L -> "Égalité ! +150 000 Pioux !"
                                    else -> "Piouly gagne cette manche !"
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) { Text("Lancer le dé !") }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Vous", style = MaterialTheme.typography.labelSmall)
                                DiceFace(value = rolledA!!, isRolling = false, size = 44.dp)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Piouly", style = MaterialTheme.typography.labelSmall)
                                DiceFace(value = rolledB ?: 1, isRolling = false, size = 44.dp)
                            }
                        }
                    }
                }

                if (rolledA != null) {
                    Text(
                        text = resultText,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (reward > 0) EmeraldPrimary else CrimsonAccent,
                        textAlign = TextAlign.Center
                    )
                    Button(onClick = { onFinish(reward) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text(if (reward > 0) "Encaisser +${formatPioux(reward)}" else "Continuer")
                    }
                }
            }
        }
    }
}

@Composable
fun TileDetailsDialog(
    tile: PropertyTile,
    players: List<Player>,
    traps: List<BoardTrap>,
    currentPlayer: Player?,
    canControlTurn: Boolean = true,
    viewModel: GameViewModel,
    onDismiss: () -> Unit
) {
    val owner = players.find { it.id == tile.ownerId }
    val occupants = players.filter { !it.isBankrupt && it.position == tile.id }
    val trapOnTile = traps.find { it.tileIndex == tile.id }
    val isOwnedByCurrent = canControlTurn && currentPlayer != null && tile.ownerId == currentPlayer.id && !currentPlayer.isBot
    val hasMonopoly = owner != null && viewModel.hasMonopoly(owner.id, tile.groupName)
    val canTrapTile = canControlTurn && currentPlayer != null && !currentPlayer.isBot &&
        trapOnTile == null &&
        tile.type != TileType.GO && tile.type != TileType.PRISON && tile.type != TileType.DOFUS_SANCTUARY

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ParchmentCream)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (tile.groupColor != Color.Gray) tile.groupColor else EmeraldPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Case ${tile.displayNumber} (${tile.shape.label}) • ${tile.name}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (owner != null) {
                    Text(
                        text = "Propriétaire : ${owner.token.symbol} ${owner.name}" + if (tile.isMortgaged) " (Hypothéqué)" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Péage actuel : ${formatExactPioux(viewModel.calculateRent(tile))}" +
                            if (hasMonopoly && tile.houses == 0) " (Monopole x2)" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmeraldPrimary
                    )
                } else if (tile.price > 0) {
                    Text("Prix : ${formatExactPioux(tile.price)}", style = MaterialTheme.typography.bodyMedium)
                }

                if (trapOnTile != null) {
                    val trapOwner = players.find { it.id == trapOnTile.ownerId }
                    Surface(color = CrimsonAccent.copy(alpha = 0.14f), shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = "${trapOnTile.type.emoji} ${trapOnTile.type.label} posé par ${trapOwner?.name ?: "un rival"} !",
                            color = CrimsonAccent,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                if (occupants.isNotEmpty()) {
                    Text(
                        text = "Sur cette case : " + occupants.joinToString(", ") { "${it.token.symbol} ${it.name}" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedOlive
                    )
                }

                if (isOwnedByCurrent) {
                    if (tile.type == TileType.PROPERTY && hasMonopoly && !tile.isMortgaged && tile.houses < 4) {
                        Button(
                            onClick = { viewModel.upgradeProperty(currentPlayer!!.id, tile.id) },
                            enabled = currentPlayer!!.pioux >= tile.houseCost,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (tile.houses == 3) "Bâtir Citadelle (${formatPioux(tile.houseCost)})" else "Bâtir Tour (${formatPioux(tile.houseCost)})")
                        }
                    }
                    if (tile.houses > 0) {
                        OutlinedButton(onClick = { viewModel.sellHouse(currentPlayer!!.id, tile.id) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Vendre bâtiment (+${formatPioux(tile.houseCost / 2)})")
                        }
                    }
                    if (tile.houses == 0 && tile.mortgageValue > 0) {
                        OutlinedButton(onClick = { viewModel.toggleMortgage(currentPlayer!!.id, tile.id) }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (tile.isMortgaged) "Lever hypothèque" else "Hypothéquer (+${formatPioux(tile.mortgageValue)})")
                        }
                    }
                }

                if (canTrapTile) {
                    HorizontalDivider()
                    Text(
                        text = if (currentPlayer!!.trapStock > 0) "Poser un Piège (Gratuit : ${currentPlayer.trapStock} en poche)"
                        else "Acheter & Poser un Piège sur cette case",
                        style = MaterialTheme.typography.labelMedium,
                        color = CrimsonAccent
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TrapType.entries.forEach { tt ->
                            FilledTonalButton(
                                onClick = {
                                    viewModel.placeTrap(currentPlayer.id, tile.id, tt)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = "${tt.emoji}\n${if (currentPlayer.trapStock > 0) "Gratuit" else formatPioux(tt.cost)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Fermer")
                }
            }
        }
    }
}

@Composable
fun TrapManagerDialog(
    currentPlayer: Player,
    tiles: List<PropertyTile>,
    traps: List<BoardTrap>,
    onPlaceTrap: (Int, TrapType) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(TrapType.PIOUX_AMBUSH) }
    val validTargets = remember(tiles, traps) {
        tiles.filter { tile ->
            tile.type != TileType.GO && tile.type != TileType.PRISON && tile.type != TileType.DOFUS_SANCTUARY &&
                traps.none { it.tileIndex == tile.id }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ParchmentCream),
            modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🪤 Piéger une Case", style = MaterialTheme.typography.titleLarge, color = CrimsonAccent)
                Text(
                    text = if (currentPlayer.trapStock > 0) "Pièges gratuits en poche : ${currentPlayer.trapStock}"
                    else "Pas de piège gratuit : coût prélevé vers la Banque.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedOlive
                )

                TrapType.entries.forEach { tt ->
                    val selected = selectedType == tt
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) CrimsonAccent.copy(alpha = 0.12f) else Color.White,
                        border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, if (selected) CrimsonAccent else BoardMint),
                        modifier = Modifier.fillMaxWidth().clickable { selectedType = tt }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "${tt.emoji} ${tt.label} (${if (currentPlayer.trapStock > 0) "Gratuit" else formatPioux(tt.cost)})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(tt.description, style = MaterialTheme.typography.bodySmall, color = MutedOlive)
                        }
                    }
                }

                Text("Choisissez la case cible :", style = MaterialTheme.typography.labelMedium)
                LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(validTargets) { tile ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White,
                            modifier = Modifier.fillMaxWidth().clickable {
                                onPlaceTrap(tile.id, selectedType)
                                onDismiss()
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Case ${tile.displayNumber} : ${tile.name}", style = MaterialTheme.typography.bodySmall)
                                Text("Poser", color = CrimsonAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Fermer") }
            }
        }
    }
}

@Composable
fun AllianceManagerDialog(
    currentPlayer: Player,
    otherPlayers: List<Player>,
    viewModel: GameViewModel,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ParchmentCream),
            modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🤝 Alliances & Trahisons", style = MaterialTheme.typography.titleLarge, color = EmeraldPrimary)
                Text(
                    text = "Les alliés ne paient aucun loyer entre eux et évitent mutuellement leurs pièges !",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedOlive
                )

                LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(otherPlayers) { other ->
                        val allied = viewModel.areAllied(currentPlayer.id, other.id)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (allied) BoardMint else Color.White,
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (allied) EmeraldPrimary else Color.LightGray)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${other.token.symbol} ${other.name}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${formatPioux(other.pioux)} • " + if (allied) "ALLIÉ ACTIF 🤝" else "Rival",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (allied) EmeraldPrimary else MutedOlive
                                    )
                                }
                                if (allied) {
                                    OutlinedButton(
                                        onClick = { viewModel.breakAlliance(currentPlayer.id, other.id) },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAccent)
                                    ) {
                                        Text("Trahir 🗡️")
                                    }
                                } else {
                                    Button(
                                        onClick = { viewModel.proposeAlliance(currentPlayer.id, other.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                                    ) {
                                        Text("Allier")
                                    }
                                }
                            }
                        }
                    }
                }

                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Fermer") }
            }
        }
    }
}

@Composable
fun IncomingAllianceDialog(
    offer: AllianceOffer,
    players: List<Player>,
    canAct: Boolean = true,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val from = players.find { it.id == offer.fromPlayerId }
    val to = players.find { it.id == offer.toPlayerId }
    Dialog(onDismissRequest = {}) {
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = ParchmentCream)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("🤝 Pacte d'Alliance pour ${to?.name ?: ""}", style = MaterialTheme.typography.titleLarge, color = EmeraldPrimary)
                Text("${from?.token?.symbol} ${from?.name} vous propose une Alliance ! Vous ne paierez plus de loyer ni ne déclencherez vos pièges mutuels.")
                if (canAct) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDecline, modifier = Modifier.weight(1f)) { Text("Refuser") }
                        Button(onClick = onAccept, modifier = Modifier.weight(1f)) { Text("Accepter") }
                    }
                } else {
                    Text("En attente de la réponse de ${to?.name ?: "l'adversaire"}...", style = MaterialTheme.typography.bodySmall, color = MutedOlive)
                }
            }
        }
    }
}

@Composable
fun MyPropertiesDialog(
    player: Player,
    tiles: List<PropertyTile>,
    viewModel: GameViewModel,
    onDismiss: () -> Unit
) {
    val owned = tiles.filter { it.ownerId == player.id }
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ParchmentCream),
            modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("🏰 Domaines de ${player.token.symbol} ${player.name}", style = MaterialTheme.typography.titleLarge, color = EmeraldPrimary)
                Text("Bourse : ${formatExactPioux(player.pioux)}", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(10.dp))

                if (owned.isEmpty()) {
                    Text("Aucun domaine possédé pour l'instant.", style = MaterialTheme.typography.bodyMedium, color = MutedOlive)
                } else {
                    LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(owned) { tile ->
                            val monopoly = viewModel.hasMonopoly(player.id, tile.groupName)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                border = androidx.compose.foundation.BorderStroke(1.dp, tile.groupColor)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(tile.groupColor))
                                        Column {
                                            Text("C.${tile.displayNumber} ${tile.shortName}", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = "Péage: ${formatPioux(viewModel.calculateRent(tile))}" +
                                                    (if (tile.houses > 0) " • ${if (tile.houses == 4) "Citadelle" else "${tile.houses}T"}" else "") +
                                                    (if (tile.isMortgaged) " • HYP" else ""),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MutedOlive
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (tile.type == TileType.PROPERTY && monopoly && !tile.isMortgaged && tile.houses < 4) {
                                            FilledTonalButton(
                                                onClick = { viewModel.upgradeProperty(player.id, tile.id) },
                                                enabled = player.pioux >= tile.houseCost,
                                                contentPadding = PaddingValues(horizontal = 8.dp)
                                            ) { Text("+🏰", style = MaterialTheme.typography.labelSmall) }
                                        }
                                        if (tile.houses == 0) {
                                            OutlinedButton(
                                                onClick = { viewModel.toggleMortgage(player.id, tile.id) },
                                                contentPadding = PaddingValues(horizontal = 8.dp)
                                            ) { Text(if (tile.isMortgaged) "Lever" else "Hyp.", style = MaterialTheme.typography.labelSmall) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Fermer") }
            }
        }
    }
}

@Composable
fun TradeDialog(
    currentPlayer: Player,
    otherPlayers: List<Player>,
    tiles: List<PropertyTile>,
    onProposeTrade: (TradeOffer) -> Unit,
    onDismiss: () -> Unit
) {
    if (otherPlayers.isEmpty()) return
    var targetPlayer by remember { mutableStateOf(otherPlayers.first()) }
    var offeredPioux by remember { mutableStateOf(0f) }
    var requestedPioux by remember { mutableStateOf(0f) }
    var offeredProps by remember { mutableStateOf(setOf<Int>()) }
    var requestedProps by remember { mutableStateOf(setOf<Int>()) }

    val myTiles = tiles.filter { it.ownerId == currentPlayer.id && it.houses == 0 }
    val theirTiles = tiles.filter { it.ownerId == targetPlayer.id && it.houses == 0 }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ParchmentCream),
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("⚖️ Échanger avec un joueur", style = MaterialTheme.typography.titleLarge, color = EmeraldPrimary)
                LazyRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(otherPlayers) { op ->
                        FilterChip(
                            selected = targetPlayer.id == op.id,
                            onClick = {
                                targetPlayer = op
                                requestedProps = emptySet()
                            },
                            label = { Text("${op.token.symbol} ${op.name}", maxLines = 1) }
                        )
                    }
                }

                LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Text("Vous offrez (${formatPioux(offeredPioux.toLong())})", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = offeredPioux,
                            onValueChange = { offeredPioux = it },
                            valueRange = 0f..currentPlayer.pioux.coerceAtLeast(1L).toFloat()
                        )
                        myTiles.forEach { tile ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    offeredProps = if (tile.id in offeredProps) offeredProps - tile.id else offeredProps + tile.id
                                },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = tile.id in offeredProps, onCheckedChange = {
                                    offeredProps = if (tile.id in offeredProps) offeredProps - tile.id else offeredProps + tile.id
                                })
                                Text("C.${tile.displayNumber} ${tile.shortName}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    item {
                        HorizontalDivider()
                        Text("Vous demandez (${formatPioux(requestedPioux.toLong())})", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = requestedPioux,
                            onValueChange = { requestedPioux = it },
                            valueRange = 0f..targetPlayer.pioux.coerceAtLeast(1L).toFloat()
                        )
                        theirTiles.forEach { tile ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    requestedProps = if (tile.id in requestedProps) requestedProps - tile.id else requestedProps + tile.id
                                },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = tile.id in requestedProps, onCheckedChange = {
                                    requestedProps = if (tile.id in requestedProps) requestedProps - tile.id else requestedProps + tile.id
                                })
                                Text("C.${tile.displayNumber} ${tile.shortName}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Annuler") }
                    Button(
                        onClick = {
                            onProposeTrade(
                                TradeOffer(
                                    fromPlayerId = currentPlayer.id,
                                    toPlayerId = targetPlayer.id,
                                    offeredPioux = offeredPioux.toLong(),
                                    requestedPioux = requestedPioux.toLong(),
                                    offeredPropertyIds = offeredProps,
                                    requestedPropertyIds = requestedProps
                                )
                            )
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Envoyer") }
                }
            }
        }
    }
}

@Composable
fun IncomingTradeDialog(
    offer: TradeOffer,
    players: List<Player>,
    tiles: List<PropertyTile>,
    canAct: Boolean = true,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val from = players.find { it.id == offer.fromPlayerId }
    val to = players.find { it.id == offer.toPlayerId }
    val offeredNames = offer.offeredPropertyIds.mapNotNull { id -> tiles.find { it.id == id }?.shortName }
    val requestedNames = offer.requestedPropertyIds.mapNotNull { id -> tiles.find { it.id == id }?.shortName }

    Dialog(onDismissRequest = {}) {
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = ParchmentCream)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("⚖️ Échange pour ${to?.name ?: ""}", style = MaterialTheme.typography.titleLarge)
                Text("${from?.name ?: ""} offre : ${formatPioux(offer.offeredPioux)} + ${offeredNames.ifEmpty { listOf("Aucun bien") }.joinToString(", ")}")
                Text("Contre : ${formatPioux(offer.requestedPioux)} + ${requestedNames.ifEmpty { listOf("Aucun bien") }.joinToString(", ")}")
                if (canAct) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDecline, modifier = Modifier.weight(1f)) { Text("Refuser") }
                        Button(onClick = onAccept, modifier = Modifier.weight(1f)) { Text("Accepter") }
                    }
                } else {
                    Text("En attente de la réponse de ${to?.name ?: "l'adversaire"}...", style = MaterialTheme.typography.bodySmall, color = MutedOlive)
                }
            }
        }
    }
}
