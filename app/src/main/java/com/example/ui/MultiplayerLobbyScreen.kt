package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.MultiplayerRoom
import com.example.model.PlayerToken
import com.example.model.formatPioux
import com.example.ui.theme.*
import com.example.viewmodel.MultiplayerLobbyViewModel
import com.example.viewmodel.UiState

@Composable
fun MultiplayerLobbyContent(
    lobbyViewModel: MultiplayerLobbyViewModel,
    currentUserId: String,
    fallbackName: String,
    onEnterOnlineGame: (String) -> Unit
) {
    val profileState by lobbyViewModel.userProfile.collectAsStateWithLifecycle()
    val publicRoomsState by lobbyViewModel.publicRooms.collectAsStateWithLifecycle()
    val myRoomsState by lobbyViewModel.myRooms.collectAsStateWithLifecycle()
    val activeRoom by lobbyViewModel.activeLobbyRoom.collectAsStateWithLifecycle()
    val isBusy by lobbyViewModel.isBusy.collectAsStateWithLifecycle()
    val feedback by lobbyViewModel.feedbackMessage.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val displayName = profile?.displayName?.ifBlank { fallbackName } ?: fallbackName
    val preferredToken = remember(profile) {
        enumValues<PlayerToken>().firstOrNull { it.name == profile?.preferredToken } ?: PlayerToken.IOP
    }

    // Automatically launch board screen as soon as room transitions to "playing"
    LaunchedEffect(activeRoom?.roomCode, activeRoom?.status) {
        val room = activeRoom
        if (room != null && room.status == "playing") {
            onEnterOnlineGame(room.roomCode)
        }
    }

    if (activeRoom != null && activeRoom?.status == "waiting") {
        WaitingRoomView(
            room = activeRoom!!,
            currentUserId = currentUserId,
            isBusy = isBusy,
            feedback = feedback,
            onSelectToken = { lobbyViewModel.selectToken(it) },
            onUpdateSettings = { maxP, pioux, vis, bots ->
                lobbyViewModel.updateHostSettings(maxP, pioux, vis, bots)
            },
            onStartGame = { lobbyViewModel.startOnlineGame() },
            onLeave = { lobbyViewModel.leaveWaitingLobby() }
        )
    } else {
        LobbyBrowserView(
            displayName = displayName,
            preferredToken = preferredToken,
            gamesPlayed = profile?.gamesPlayed ?: 0L,
            gamesWon = profile?.gamesWon ?: 0L,
            publicRoomsState = publicRoomsState,
            myRoomsState = myRoomsState,
            isBusy = isBusy,
            feedback = feedback,
            onClearFeedback = { lobbyViewModel.clearFeedback() },
            onSelectToken = { lobbyViewModel.selectToken(it) },
            onCreateRoom = { maxP, pioux, vis, bots ->
                lobbyViewModel.createRoom(displayName, preferredToken, maxP, pioux, vis, bots)
            },
            onJoinCode = { code -> lobbyViewModel.joinRoom(code, displayName, preferredToken) },
            onResumeRoom = { room ->
                if (room.status == "playing") {
                    onEnterOnlineGame(room.roomCode)
                } else {
                    lobbyViewModel.openExistingRoom(room.roomCode)
                }
            }
        )
    }
}

@Composable
private fun LobbyBrowserView(
    displayName: String,
    preferredToken: PlayerToken,
    gamesPlayed: Long,
    gamesWon: Long,
    publicRoomsState: UiState<List<MultiplayerRoom>>,
    myRoomsState: UiState<List<MultiplayerRoom>>,
    isBusy: Boolean,
    feedback: String?,
    onClearFeedback: () -> Unit,
    onSelectToken: (PlayerToken) -> Unit,
    onCreateRoom: (Int, Long, String, Boolean) -> Unit,
    onJoinCode: (String) -> Unit,
    onResumeRoom: (MultiplayerRoom) -> Unit
) {
    var joinCodeInput by remember { mutableStateOf("") }
    var maxPlayers by remember { mutableStateOf(6) }
    var startingPioux by remember { mutableStateOf(1_000_000L) }
    var isPublic by remember { mutableStateOf(true) }
    var fillWithBots by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            // Player Profile & Token Picker
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "$gamesPlayed partie(s) • $gamesWon victoire(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedOlive
                            )
                        }
                        AssistChip(
                            onClick = {},
                            label = { Text("${preferredToken.symbol} ${preferredToken.label}") }
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PlayerToken.entries) { token ->
                            val selected = token == preferredToken
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectToken(token) },
                                label = { Text("${token.symbol} ${token.label}") }
                            )
                        }
                    }
                }
            }
        }

        if (feedback != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CrimsonAccent.copy(alpha = 0.14f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(feedback, color = CrimsonAccent, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = onClearFeedback, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Fermer", tint = CrimsonAccent)
                        }
                    }
                }
            }
        }

        item {
            // Join by 6-char room code
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Rejoindre un salon par code", style = MaterialTheme.typography.titleSmall, color = EmeraldPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = joinCodeInput,
                            onValueChange = { joinCodeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6) },
                            label = { Text("Code (ex: DOFUS7)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("join_room_code_input")
                        )
                        Button(
                            onClick = { onJoinCode(joinCodeInput) },
                            enabled = !isBusy && joinCodeInput.length == 6,
                            modifier = Modifier.height(52.dp).testTag("join_room_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Text("Rejoindre")
                        }
                    }
                }
            }
        }

        item {
            // Create Online Room
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ParchmentCream)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Créer un salon multijoueur", style = MaterialTheme.typography.titleMedium, color = EmeraldPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Places max : $maxPlayers / 12", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(500_000L, 1_000_000L, 2_000_000L).forEach { amount ->
                                FilterChip(
                                    selected = startingPioux == amount,
                                    onClick = { startingPioux = amount },
                                    label = { Text(formatPioux(amount)) }
                                )
                            }
                        }
                    }
                    Slider(
                        value = maxPlayers.toFloat(),
                        onValueChange = { maxPlayers = it.toInt() },
                        valueRange = 2f..12f,
                        steps = 9
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = isPublic,
                            onClick = { isPublic = !isPublic },
                            label = { Text(if (isPublic) "Salon Public" else "Salon Privé") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isPublic) Icons.Default.Public else Icons.Default.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                        FilterChip(
                            selected = fillWithBots,
                            onClick = { fillWithBots = !fillWithBots },
                            label = { Text("Compléter avec Bots IA") },
                            leadingIcon = {
                                Icon(Icons.Default.SmartToy, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                    Button(
                        onClick = {
                            onCreateRoom(
                                maxPlayers,
                                startingPioux,
                                if (isPublic) "public" else "private",
                                fillWithBots
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_room_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = InkDark)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = InkDark, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.AddCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Créer le salon en ligne", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // My Active Rooms
        val myRooms = (myRoomsState as? UiState.Success)?.data.orEmpty()
        if (myRooms.isNotEmpty()) {
            item {
                Text(
                    text = "Mes salons actifs",
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentCream,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(myRooms, key = { "my_${it.roomCode}" }) { room ->
                RoomListCard(
                    room = room,
                    actionLabel = if (room.status == "playing") "Reprendre" else "Ouvrir",
                    onClick = { onResumeRoom(room) }
                )
            }
        }

        // Open Public Rooms
        item {
            Text(
                text = "Salons publics ouverts",
                style = MaterialTheme.typography.titleSmall,
                color = ParchmentCream,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        when (publicRoomsState) {
            is UiState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = GoldAccent)
                }
            }
            is UiState.Error -> item {
                Text(publicRoomsState.message, color = CrimsonAccent, style = MaterialTheme.typography.bodySmall)
            }
            is UiState.Success -> {
                val rooms = publicRoomsState.data.filter { it.memberUids.size < it.maxPlayers }
                if (rooms.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                        ) {
                            Text(
                                text = "Aucun salon public ouvert pour l'instant. Créez-en un ci-dessus !",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedOlive,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(rooms, key = { "pub_${it.roomCode}" }) { room ->
                        RoomListCard(
                            room = room,
                            actionLabel = "Rejoindre",
                            onClick = { onJoinCode(room.roomCode) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomListCard(
    room: MultiplayerRoom,
    actionLabel: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Salon #${room.roomCode} • ${room.hostName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${room.players.size}/${room.maxPlayers} joueurs • ${formatPioux(room.startingPioux)}" +
                        if (room.fillWithBots) " • +Bots IA" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedOlive
                )
            }
            FilledTonalButton(onClick = onClick) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun WaitingRoomView(
    room: MultiplayerRoom,
    currentUserId: String,
    isBusy: Boolean,
    feedback: String?,
    onSelectToken: (PlayerToken) -> Unit,
    onUpdateSettings: (Int, Long, String, Boolean) -> Unit,
    onStartGame: () -> Unit,
    onLeave: () -> Unit
) {
    val isHost = room.hostUid == currentUserId
    val me = room.players.find { it.uid == currentUserId }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = ParchmentCream)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Salon #${room.roomCode}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Partagez ce code • ${room.players.size}/${room.maxPlayers} joueurs prêts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedOlive
                        )
                    }
                    OutlinedButton(onClick = onLeave, enabled = !isBusy) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isHost) "Fermer" else "Quitter")
                    }
                }

                if (isHost) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = room.visibility == "public",
                            onClick = {
                                val nextVis = if (room.visibility == "public") "private" else "public"
                                onUpdateSettings(room.maxPlayers, room.startingPioux, nextVis, room.fillWithBots)
                            },
                            label = { Text(if (room.visibility == "public") "Public" else "Privé") }
                        )
                        FilterChip(
                            selected = room.fillWithBots,
                            onClick = {
                                onUpdateSettings(room.maxPlayers, room.startingPioux, room.visibility, !room.fillWithBots)
                            },
                            label = { Text(if (room.fillWithBots) "Bots IA : OUI" else "Bots IA : NON") }
                        )
                    }
                }
            }
        }

        if (feedback != null) {
            Card(colors = CardDefaults.cardColors(containerColor = CrimsonAccent.copy(alpha = 0.14f))) {
                Text(feedback, color = CrimsonAccent, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
        }

        // Choose my Dofus class token in lobby
        if (me != null) {
            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Votre classe Dofus :", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PlayerToken.entries) { token ->
                            val takenByOther = room.players.any { it.uid != currentUserId && it.token == token }
                            FilterChip(
                                selected = me.token == token,
                                enabled = !takenByOther,
                                onClick = { onSelectToken(token) },
                                label = { Text("${token.symbol} ${token.label}") }
                            )
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(room.players, key = { it.uid.ifEmpty { it.id.toString() } }) { player ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(CircleShape).background(player.color),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(player.token.symbol, style = MaterialTheme.typography.titleMedium)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(player.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(player.token.label, style = MaterialTheme.typography.bodySmall, color = MutedOlive)
                        }
                        if (player.uid == room.hostUid) {
                            AssistChip(onClick = {}, label = { Text("Hôte") })
                        } else if (player.uid == currentUserId) {
                            AssistChip(onClick = {}, label = { Text("Vous") })
                        }
                    }
                }
            }
        }

        if (isHost) {
            val canStart = room.players.size >= 2 || room.fillWithBots
            Button(
                onClick = onStartGame,
                enabled = !isBusy && canStart,
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("start_online_game_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = InkDark)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (room.fillWithBots) {
                        "Lancer la partie (${room.players.size} humains + bots -> ${room.maxPlayers})"
                    } else {
                        "Lancer la partie (${room.players.size} joueurs)"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = ParchmentCream)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = EmeraldPrimary, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("En attente que ${room.hostName} lance la partie...", color = EmeraldPrimary)
                }
            }
        }
    }
}
