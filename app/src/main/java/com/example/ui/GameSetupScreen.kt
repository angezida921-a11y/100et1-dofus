package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PlayerToken
import com.example.model.formatPioux
import com.example.ui.theme.*
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.MultiplayerLobbyViewModel
import com.example.viewmodel.PlayerSetupConfig

@Composable
fun GameSetupScreen(
    viewModel: GameViewModel,
    lobbyViewModel: MultiplayerLobbyViewModel,
    currentUserId: String,
    userDisplayName: String,
    onOpenRules: () -> Unit,
    onSignOut: () -> Unit,
    onGameStarted: () -> Unit,
    onOnlineGameStarted: (String) -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) } // 0 = Multijoueur en ligne, 1 = Solo / Local
    var playerCount by remember { mutableStateOf(12) }
    var startingPioux by remember { mutableStateOf(1_000_000L) }
    val allTokens = PlayerToken.entries
    val playerNames = remember(userDisplayName) {
        mutableStateOf(
            List(12) { i ->
                if (i == 0) userDisplayName.ifBlank { "Aventurier 1" }
                else "${allTokens[i].label} Bot"
            }
        )
    }
    val playerIsBot = remember { mutableStateOf(List(12) { i -> i != 0 }) }
    val playerTokens = remember { mutableStateOf(List(12) { i -> allTokens[i % allTokens.size] }) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(EmeraldPrimary, EmeraldDark, MaterialTheme.colorScheme.background)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.Center)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ParchmentCream),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_dofus_mascot),
                        contentDescription = "Piouly le Gardien",
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .border(2.dp, GoldAccent, CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Les 101 Cases du Dofus",
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "101 cases • 150 cartes • Banque 100M Pioux",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedOlive
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onOpenRules,
                        modifier = Modifier.size(44.dp).testTag("setup_rules_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "Règles")
                    }
                    FilledTonalIconButton(
                        onClick = onSignOut,
                        modifier = Modifier.size(44.dp).testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Déconnexion")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("tab_online_multiplayer")
                ) {
                    Text("Multijoueur en ligne")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("tab_local_solo")
                ) {
                    Text("Solo / Local (2–12)")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedTab == 0) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    MultiplayerLobbyContent(
                        lobbyViewModel = lobbyViewModel,
                        currentUserId = currentUserId,
                        fallbackName = userDisplayName.ifBlank { "Aventurier" },
                        onEnterOnlineGame = onOnlineGameStarted
                    )
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Joueurs : $playerCount / 12",
                                style = MaterialTheme.typography.titleMedium
                            )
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
                            value = playerCount.toFloat(),
                            onValueChange = { playerCount = it.toInt() },
                            valueRange = 2f..12f,
                            steps = 9,
                            modifier = Modifier.testTag("player_count_slider")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(playerNames.value.take(playerCount)) { index, name ->
                        val isBot = playerIsBot.value[index]
                        val token = playerTokens.value[index]

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = GoldSoft,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clickable {
                                            val nextIdx = (allTokens.indexOf(token) + 1) % allTokens.size
                                            val updated = playerTokens.value.toMutableList()
                                            updated[index] = allTokens[nextIdx]
                                            playerTokens.value = updated
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(text = token.symbol, style = MaterialTheme.typography.titleLarge)
                                    }
                                }

                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { newName ->
                                        val list = playerNames.value.toMutableList()
                                        list[index] = newName
                                        playerNames.value = list
                                    },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("Joueur ${index + 1} (${token.label})") },
                                    singleLine = true
                                )

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Switch(
                                        checked = isBot,
                                        onCheckedChange = { checked ->
                                            val list = playerIsBot.value.toMutableList()
                                            list[index] = checked
                                            playerIsBot.value = list
                                        },
                                        thumbContent = {
                                            Icon(
                                                imageVector = if (isBot) Icons.Default.SmartToy else Icons.Default.Person,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    )
                                    Text(
                                        text = if (isBot) "IA" else "Humain",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        val configs = (0 until playerCount).map { i ->
                            PlayerSetupConfig(
                                name = playerNames.value[i],
                                isBot = playerIsBot.value[i],
                                token = playerTokens.value[i]
                            )
                        }
                        viewModel.initializeGame(configs, startingPioux)
                        onGameStarted()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("start_game_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = InkDark)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Lancer en Solo / Local ($playerCount joueurs)",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}
