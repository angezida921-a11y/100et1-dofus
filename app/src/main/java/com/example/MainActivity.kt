package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.MultiplayerRepository
import com.example.data.TutorialPreferences
import com.example.ui.*
import com.example.ui.theme.EmpireTycoonTheme
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.MultiplayerLobbyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EmpireTycoonTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedAppContent(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: "Aventurier"
            )
        }
    }
}

@Composable
private fun AuthenticatedAppContent(
    currentUserId: String,
    userDisplayName: String
) {
    val context = LocalContext.current
    val tutorialPrefs = remember { TutorialPreferences(context) }
    val credentialManager = remember { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    val lobbyViewModel: MultiplayerLobbyViewModel = viewModel(
        key = "lobby_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MultiplayerLobbyViewModel(
                    repository = MultiplayerRepository(db),
                    currentUserId = currentUserId,
                    defaultDisplayName = userDisplayName
                )
            }
        }
    )

    val gameViewModel: GameViewModel = viewModel(
        key = "game_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                GameViewModel(
                    multiplayerRepo = MultiplayerRepository(db),
                    localUserId = currentUserId
                )
            }
        }
    )

    var currentScreen by remember { mutableStateOf("setup") }
    var showTutorial by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val seen = tutorialPrefs.hasSeenTutorial.first()
        if (!seen) {
            showTutorial = true
        }
    }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentScreen) {
                "setup" -> GameSetupScreen(
                    viewModel = gameViewModel,
                    lobbyViewModel = lobbyViewModel,
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                    onOpenRules = { showTutorial = true },
                    onSignOut = {
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope,
                            onBeforeSignOut = { gameViewModel.detachOnlineRoom() }
                        )
                    },
                    onGameStarted = { currentScreen = "board" },
                    onOnlineGameStarted = { roomCode ->
                        lobbyViewModel.clearSelectedLobby()
                        gameViewModel.attachOnlineRoom(roomCode)
                        currentScreen = "board"
                    }
                )
                "board" -> MainBoardScreen(
                    viewModel = gameViewModel,
                    onOpenRules = { showTutorial = true },
                    onBackToSetup = {
                        gameViewModel.detachOnlineRoom()
                        currentScreen = "setup"
                    },
                    onGameOver = { currentScreen = "gameover" }
                )
                "gameover" -> GameOverScreen(
                    viewModel = gameViewModel,
                    onRestart = {
                        gameViewModel.detachOnlineRoom()
                        currentScreen = "setup"
                    }
                )
            }

            if (showTutorial) {
                MascotTutorialDialog(
                    onDismiss = {
                        showTutorial = false
                        scope.launch { tutorialPrefs.setTutorialSeen(true) }
                    }
                )
            }
        }
    }
}
