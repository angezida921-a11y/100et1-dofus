package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.*

private data class TutorialStep(
    val title: String,
    val speech: String,
    val tipBadge: String,
    val accentColors: List<Color>
)

@Composable
fun MascotTutorialDialog(
    onDismiss: () -> Unit
) {
    val steps = remember {
        listOf(
            TutorialStep(
                title = "Piou-piou ! Moi c'est Piouly 🐤",
                speech = "Bienvenue dans Les 101 Cases du Dofus ! De 2 à 12 aventuriers s'affrontent sur 101 cases colorées. Le but ? Être le plus riche en Pioux !",
                tipBadge = "La Banque ne contient que 100 000 000 de Pioux au total !",
                accentColors = listOf(EmeraldPrimary, GoldAccent, Color(0xFF29B6F6))
            ),
            TutorialStep(
                title = "Boucle Elliptique & 10 Formes 🎨",
                speech = "Les 101 cases forment une grande boucle elliptique hasardeuse ! Chaque case a sa forme : Carrés (très courants), Triangles, Cercles, Losanges, Explosions en piques pour les pièges, et de très rares Étoiles !",
                tipBadge = "La Banque ne contient que 100M Pioux : si elle atteint 0, le plus riche gagne !",
                accentColors = listOf(Color(0xFF66BB6A), Color(0xFF8D6E63), Color(0xFFD32F2F), Color(0xFFD4A017))
            ),
            TutorialStep(
                title = "150 Cartes, Gages & Prison 🎭🔒",
                speech = "Les cases Cartes et Gages tirent parmi 150 cartes uniques ! Réussis un Gage amusant pour gagner des Pioux de la Banque (ou refuse et paie l'amende). Gare aussi à la Prison d'Astrub !",
                tipBadge = "Astuce : Tu peux zoomer sur le plateau avec 2 doigts pour voir chaque case.",
                accentColors = listOf(Color(0xFF1565C0), Color(0xFF8E24AA), Color(0xFFE65100))
            ),
            TutorialStep(
                title = "Piéger les Autres Joueurs 🪤💥",
                speech = "Pose des Pièges (à Pioux, de Glace ou Explosifs) sur les cases du plateau ! Le prochain rival non-allié qui marche dessus perd des Pioux, recule ou file en Prison !",
                tipBadge = "Chaque joueur démarre avec 2 Pièges gratuits en poche !",
                accentColors = listOf(CrimsonAccent, Color(0xFFFB8C00), Color(0xFF3F51B5))
            ),
            TutorialStep(
                title = "Alliances, Domaines & Trahisons 🤝🗡️",
                speech = "Propose une Alliance pour ne plus payer de loyers ni déclencher vos pièges mutuels ! Mais méfie-toi : une alliance peut être rompue à tout moment par trahison pour gagner seul !",
                tipBadge = "Appuie sur moi en haut de l'écran si tu veux revoir les règles !",
                accentColors = listOf(EmeraldPrimary, GoldAccent, Color(0xFFEC407A))
            )
        )
    }

    var currentStep by remember { mutableStateOf(0) }
    val step = steps[currentStep]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .testTag("mascot_tutorial_dialog"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = ParchmentCream),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.BottomCenter) {
                    Image(
                        painter = painterResource(id = R.drawable.img_dofus_mascot),
                        contentDescription = "Piouly le Gardien des Pioux",
                        modifier = Modifier
                            .size(128.dp)
                            .clip(CircleShape)
                            .border(3.dp, GoldAccent, CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Surface(
                        color = EmeraldPrimary,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.offset(y = 8.dp)
                    ) {
                        Text(
                            text = "Piouly • Gardien du Dofus",
                            color = GoldSoft,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    step.accentColors.forEach { color ->
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(color))
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                AnimatedContent(targetState = step, label = "tutorial_step") { s ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = s.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = EmeraldDark,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(1.2.dp, BoardMint),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "« ${s.speech} »",
                                style = MaterialTheme.typography.bodyLarge,
                                color = InkDark,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(14.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            color = GoldSoft,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = s.tipBadge,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4E3900),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    steps.indices.forEach { i ->
                        Box(
                            modifier = Modifier
                                .size(if (i == currentStep) 10.dp else 7.dp)
                                .clip(CircleShape)
                                .background(if (i == currentStep) EmeraldPrimary else BoardMint)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStep > 0) {
                        OutlinedButton(onClick = { currentStep-- }, modifier = Modifier.height(48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Préc.")
                        }
                    } else {
                        TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                            Text("Passer")
                        }
                    }

                    if (currentStep < steps.lastIndex) {
                        Button(
                            onClick = { currentStep++ },
                            modifier = Modifier.height(48.dp).testTag("tutorial_next_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Text("Suivant")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    } else {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.height(48.dp).testTag("tutorial_finish_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = InkDark)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("C'est parti !", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
