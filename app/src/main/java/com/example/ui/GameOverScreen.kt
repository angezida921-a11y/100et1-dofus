package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.formatExactPioux
import com.example.ui.theme.*
import com.example.viewmodel.GameViewModel

@Composable
fun GameOverScreen(viewModel: GameViewModel, onRestart: () -> Unit) {
    val players by viewModel.players.collectAsStateWithLifecycle()
    val winner by viewModel.winner.collectAsStateWithLifecycle()
    val bankPioux by viewModel.bankPioux.collectAsStateWithLifecycle()

    val sortedPlayers = players.sortedByDescending {
        if (it.isBankrupt) -1L else viewModel.calculateNetWorth(it)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_dofus_mascot),
                contentDescription = "Piouly célèbre le vainqueur",
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .border(3.dp, GoldAccent, CircleShape),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.height(10.dp))
            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(44.dp))
            Text("Les 101 Cases Conquises !", style = MaterialTheme.typography.headlineMedium, color = EmeraldPrimary)
            Text(
                text = "Maître des Pioux : ${winner?.token?.symbol ?: ""} ${winner?.name ?: "Aucun"} 🎉",
                style = MaterialTheme.typography.titleLarge,
                color = InkDark
            )
            Text(
                text = "Banque restante : ${formatExactPioux(bankPioux)}",
                style = MaterialTheme.typography.bodySmall,
                color = MutedOlive
            )

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(sortedPlayers) { index, player ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (player.isBankrupt) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("#${index + 1} ${player.token.symbol} ${player.name}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (player.isBankrupt) "FAILLITE" else formatExactPioux(viewModel.calculateNetWorth(player)),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onRestart,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Nouvelle Partie", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
