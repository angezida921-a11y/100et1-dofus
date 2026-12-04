package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.*
import com.example.ui.theme.*
import com.example.viewmodel.GameViewModel

@Composable
fun MainBoardScreen(
    viewModel: GameViewModel,
    onOpenRules: () -> Unit,
    onBackToSetup: () -> Unit,
    onGameOver: () -> Unit
) {
    val players by viewModel.players.collectAsStateWithLifecycle()
    val tiles by viewModel.tiles.collectAsStateWithLifecycle()
    val traps by viewModel.traps.collectAsStateWithLifecycle()
    val alliances by viewModel.alliances.collectAsStateWithLifecycle()
    val bankPioux by viewModel.bankPioux.collectAsStateWithLifecycle()
    val cardsRemaining by viewModel.cardsRemaining.collectAsStateWithLifecycle()
    val currentIndex by viewModel.currentPlayerIndex.collectAsStateWithLifecycle()
    val turnPhase by viewModel.turnPhase.collectAsStateWithLifecycle()
    val dice by viewModel.diceResult.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val logs by viewModel.gameLogs.collectAsStateWithLifecycle()
    val pendingProperty by viewModel.pendingPropertyPurchase.collectAsStateWithLifecycle()
    val auctionState by viewModel.auctionState.collectAsStateWithLifecycle()
    val activeCard by viewModel.activeCardDialog.collectAsStateWithLifecycle()
    val activeMiniGame by viewModel.activeMiniGame.collectAsStateWithLifecycle()
    val pendingTrade by viewModel.pendingTradeOffer.collectAsStateWithLifecycle()
    val pendingAlliance by viewModel.pendingAllianceOffer.collectAsStateWithLifecycle()
    val winner by viewModel.winner.collectAsStateWithLifecycle()
    val onlineRoomCode by viewModel.onlineRoomCode.collectAsStateWithLifecycle()
    val onlineSyncError by viewModel.onlineSyncError.collectAsStateWithLifecycle()

    var inspectedTile by remember { mutableStateOf<PropertyTile?>(null) }
    var showMyProperties by remember { mutableStateOf(false) }
    var showTrapDialog by remember { mutableStateOf(false) }
    var showAllianceDialog by remember { mutableStateOf(false) }
    var showTradeDialog by remember { mutableStateOf(false) }
    var showLogsDialog by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }

    val currentPlayer = players.getOrNull(currentIndex)
    val isOnline = onlineRoomCode != null
    val isLocalPlayerTurn = currentPlayer != null && !currentPlayer.isBot && !currentPlayer.isBankrupt &&
        (!isOnline || currentPlayer.uid == viewModel.localUserId)

    BackHandler { showExitConfirm = true }

    LaunchedEffect(winner) {
        if (winner != null) onGameOver()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Top Bar: Mascot Help + Mode Badge + Logs
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenRules() }
                        .padding(end = 6.dp)
                        .testTag("board_mascot_help")
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_dofus_mascot),
                        contentDescription = "Règles avec Piouly",
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, GoldAccent, CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Column {
                        Text("Les 101 Cases du Dofus", style = MaterialTheme.typography.titleSmall, color = EmeraldPrimary)
                        Text(
                            text = if (isOnline) {
                                "En ligne • Salon #$onlineRoomCode • ${alliances.size} alliance(s)"
                            } else {
                                "Piouly = Règles • ${alliances.size} alliance(s)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOnline) EmeraldPrimary else MutedOlive
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = { showLogsDialog = true }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Default.History, contentDescription = "Journal")
                    }
                    IconButton(onClick = onOpenRules, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "Règles")
                    }
                }
            }

            if (onlineSyncError != null) {
                Surface(
                    color = CrimsonAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = onlineSyncError!!,
                        color = CrimsonAccent,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Players Strip (2 to 12 players)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                itemsIndexed(players) { idx, player ->
                    val isCurrent = idx == currentIndex
                    val isMe = isOnline && player.uid == viewModel.localUserId
                    val isAlliedWithCurrent = currentPlayer != null && player.id != currentPlayer.id &&
                        viewModel.areAllied(currentPlayer.id, player.id)

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = when {
                                player.isBankrupt -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                                isCurrent -> player.color.copy(alpha = 0.16f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .widthIn(min = 90.dp, max = 126.dp)
                            .border(
                                width = if (isCurrent) 2.dp else 1.dp,
                                color = if (isCurrent) player.color else if (isAlliedWithCurrent) EmeraldPrimary else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(18.dp).clip(CircleShape).background(player.color),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(player.token.symbol, style = MaterialTheme.typography.labelSmall)
                                }
                                Text(
                                    text = if (isMe) "${player.name} (Vous)" else player.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = if (player.isBankrupt) "FAILLITE" else formatPioux(player.pioux),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (player.pioux < 0 || player.isBankrupt) CrimsonAccent else EmeraldPrimary
                            )
                            Text(
                                text = buildString {
                                    append("C.${player.position + 1}")
                                    if (player.inPrison) append(" 🔒")
                                    if (isAlliedWithCurrent) append(" 🤝")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedOlive
                            )
                        }
                    }
                }
            }

            // 101-Case Dofus Board
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Dofus101Board(
                    tiles = tiles,
                    players = players,
                    traps = traps,
                    currentPlayer = currentPlayer,
                    diceResult = dice,
                    isRolling = turnPhase == TurnPhase.ROLLING,
                    bankPioux = bankPioux,
                    cardsRemaining = cardsRemaining,
                    bannerMessage = bannerMessage,
                    onTileClick = { tile -> inspectedTile = tile },
                    onDiceClick = { viewModel.rollDice() },
                    canRoll = isLocalPlayerTurn && turnPhase == TurnPhase.WAITING_TO_ROLL
                )
            }

            // Bottom Tactical Control Dock
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isLocalPlayerTurn && currentPlayer!!.inPrison && turnPhase == TurnPhase.WAITING_TO_ROLL) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.payPrisonBail() },
                                enabled = currentPlayer.pioux >= BoardData.PRISON_BAIL,
                                modifier = Modifier.weight(1f)
                            ) { Text("Caution ${formatPioux(BoardData.PRISON_BAIL)}") }
                            if (currentPlayer.prisonKeys > 0) {
                                Button(onClick = { viewModel.usePrisonKey() }, modifier = Modifier.weight(1f)) {
                                    Text("Clé Prison (${currentPlayer.prisonKeys})")
                                }
                            }
                        }
                    }

                    if (isLocalPlayerTurn && currentPlayer!!.pioux < 0L) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Dette : ${formatPioux(-currentPlayer.pioux)}",
                                color = CrimsonAccent,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Button(
                                onClick = { viewModel.declareBankruptcy(currentPlayer.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAccent)
                            ) { Text("Faillite") }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = { showTrapDialog = true },
                            enabled = isLocalPlayerTurn,
                            modifier = Modifier.height(44.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = CrimsonAccent.copy(alpha = 0.14f))
                        ) {
                            Text("🪤${currentPlayer?.trapStock ?: 0}", style = MaterialTheme.typography.labelMedium)
                        }

                        FilledTonalButton(
                            onClick = { showAllianceDialog = true },
                            enabled = isLocalPlayerTurn,
                            modifier = Modifier.height(44.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text("🤝", style = MaterialTheme.typography.titleSmall)
                        }

                        FilledTonalButton(
                            onClick = { showMyProperties = true },
                            enabled = isLocalPlayerTurn,
                            modifier = Modifier.height(44.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text("🏰", style = MaterialTheme.typography.titleSmall)
                        }

                        FilledTonalButton(
                            onClick = { showTradeDialog = true },
                            enabled = isLocalPlayerTurn,
                            modifier = Modifier.height(44.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text("⚖️", style = MaterialTheme.typography.titleSmall)
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        if (isLocalPlayerTurn && turnPhase == TurnPhase.POST_ROLL) {
                            Button(
                                onClick = { viewModel.endTurn() },
                                enabled = currentPlayer!!.pioux >= 0L,
                                modifier = Modifier.height(44.dp).testTag("end_turn_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = InkDark)
                            ) {
                                Text("Fin du tour", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = { viewModel.rollDice() },
                                enabled = isLocalPlayerTurn && turnPhase == TurnPhase.WAITING_TO_ROLL,
                                modifier = Modifier.height(44.dp).testTag("roll_dice_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                            ) {
                                Icon(Icons.Default.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = when {
                                        currentPlayer?.isBot == true -> "IA..."
                                        isOnline && !isLocalPlayerTurn -> currentPlayer?.name?.take(10) ?: "Attente..."
                                        turnPhase == TurnPhase.ROLLING -> "..."
                                        turnPhase == TurnPhase.MOVING -> "Avance"
                                        else -> "Lancer"
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    if (pendingProperty != null && currentPlayer != null && isLocalPlayerTurn) {
        PurchasePropertyDialog(
            tile = pendingProperty!!,
            player = currentPlayer,
            onBuy = { viewModel.buyProperty(currentPlayer.id, pendingProperty!!.id) },
            onAuction = { viewModel.declinePurchaseAndStartAuction() }
        )
    }

    if (auctionState != null) {
        AuctionDialog(
            auction = auctionState!!,
            players = players,
            canAct = viewModel.canLocalUserActOnAuction(),
            onBid = { inc -> viewModel.placeAuctionBid(inc) },
            onPass = { viewModel.passAuction() }
        )
    }

    if (activeCard != null) {
        EventCardDialog(
            card = activeCard!!,
            isBotTurn = currentPlayer?.isBot == true,
            canAct = isLocalPlayerTurn,
            onResolve = { success -> viewModel.resolveCardDialog(success) }
        )
    }

    if (activeMiniGame != null && isLocalPlayerTurn) {
        MiniGameDialog(
            type = activeMiniGame!!,
            onFinish = { reward -> viewModel.finishMiniGame(reward) }
        )
    }

    if (inspectedTile != null) {
        TileDetailsDialog(
            tile = tiles[inspectedTile!!.id],
            players = players,
            traps = traps,
            currentPlayer = currentPlayer,
            canControlTurn = isLocalPlayerTurn,
            viewModel = viewModel,
            onDismiss = { inspectedTile = null }
        )
    }

    if (showTrapDialog && currentPlayer != null && isLocalPlayerTurn) {
        TrapManagerDialog(
            currentPlayer = currentPlayer,
            tiles = tiles,
            traps = traps,
            onPlaceTrap = { idx, type -> viewModel.placeTrap(currentPlayer.id, idx, type) },
            onDismiss = { showTrapDialog = false }
        )
    }

    if (showAllianceDialog && currentPlayer != null && isLocalPlayerTurn) {
        AllianceManagerDialog(
            currentPlayer = currentPlayer,
            otherPlayers = players.filter { !it.isBankrupt && it.id != currentPlayer.id },
            viewModel = viewModel,
            onDismiss = { showAllianceDialog = false }
        )
    }

    if (pendingAlliance != null) {
        IncomingAllianceDialog(
            offer = pendingAlliance!!,
            players = players,
            canAct = viewModel.canLocalUserRespondToAlliance(),
            onAccept = { viewModel.acceptAlliance() },
            onDecline = { viewModel.declineAlliance() }
        )
    }

    if (showMyProperties && currentPlayer != null && isLocalPlayerTurn) {
        MyPropertiesDialog(
            player = currentPlayer,
            tiles = tiles,
            viewModel = viewModel,
            onDismiss = { showMyProperties = false }
        )
    }

    if (showTradeDialog && currentPlayer != null && isLocalPlayerTurn) {
        TradeDialog(
            currentPlayer = currentPlayer,
            otherPlayers = players.filter { !it.isBankrupt && it.id != currentPlayer.id },
            tiles = tiles,
            onProposeTrade = { offer -> viewModel.proposeTrade(offer) },
            onDismiss = { showTradeDialog = false }
        )
    }

    if (pendingTrade != null) {
        IncomingTradeDialog(
            offer = pendingTrade!!,
            players = players,
            tiles = tiles,
            canAct = viewModel.canLocalUserRespondToTrade(),
            onAccept = { viewModel.acceptPendingTrade() },
            onDecline = { viewModel.declinePendingTrade() }
        )
    }

    if (showLogsDialog) {
        Dialog(onDismissRequest = { showLogsDialog = false }) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ParchmentCream),
                modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("📜 Journal des 101 Cases", style = MaterialTheme.typography.titleLarge, color = EmeraldPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(logs) { log -> Text("• ${log.message}", style = MaterialTheme.typography.bodySmall) }
                    }
                    TextButton(onClick = { showLogsDialog = false }, modifier = Modifier.align(Alignment.End)) { Text("Fermer") }
                }
            }
        }
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Quitter l'aventure ?") },
            text = {
                Text(
                    if (isOnline) "Revenir à l'accueil ? Votre salon reste actif pour vous permettre de reprendre."
                    else "Revenir à la sélection des 2 à 12 joueurs ?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    showExitConfirm = false
                    viewModel.detachOnlineRoom()
                    onBackToSetup()
                }) { Text("Quitter") }
            },
            dismissButton = { OutlinedButton(onClick = { showExitConfirm = false }) { Text("Continuer") } }
        )
    }
}
