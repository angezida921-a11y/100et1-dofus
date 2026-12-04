package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MultiplayerRepository
import com.example.model.MultiplayerRoom
import com.example.model.PlayerToken
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class MultiplayerLobbyViewModel(
    private val repository: MultiplayerRepository,
    private val currentUserId: String,
    private val defaultDisplayName: String
) : ViewModel() {

    private val _selectedLobbyRoomCode = MutableStateFlow<String?>(null)
    val selectedLobbyRoomCode: StateFlow<String?> = _selectedLobbyRoomCode.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Erreur profil Firestore"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val publicRooms: StateFlow<UiState<List<MultiplayerRoom>>> = repository.observePublicWaitingRooms()
        .map<List<MultiplayerRoom>, UiState<List<MultiplayerRoom>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing public rooms", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Erreur lecture des salons publics"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myRooms: StateFlow<UiState<List<MultiplayerRoom>>> = repository.observeMyRooms()
        .map<List<MultiplayerRoom>, UiState<List<MultiplayerRoom>>> { rooms ->
            UiState.Success(rooms.filter { it.status != "finished" })
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing my rooms", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Erreur lecture de vos salons"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activeLobbyRoom: StateFlow<MultiplayerRoom?> = _selectedLobbyRoomCode
        .flatMapLatest { code ->
            if (code == null) flowOf(null)
            else repository.observeRoom(code).catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(null)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(defaultDisplayName, PlayerToken.IOP)
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun selectToken(token: PlayerToken) {
        viewModelScope.launch {
            repository.updatePreferredToken(token)
            val code = _selectedLobbyRoomCode.value
            if (code != null) {
                repository.updateLobbyToken(code, token)
            }
        }
    }

    fun createRoom(
        hostName: String,
        hostToken: PlayerToken,
        maxPlayers: Int,
        startingPioux: Long,
        visibility: String,
        fillWithBots: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _feedbackMessage.value = null
            val res = repository.createRoom(
                hostName = hostName,
                hostToken = hostToken,
                maxPlayers = maxPlayers,
                startingPioux = startingPioux,
                visibility = visibility,
                fillWithBots = fillWithBots
            )
            res.onSuccess { code ->
                _selectedLobbyRoomCode.value = code
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Impossible de créer le salon."
            }
            _isBusy.value = false
        }
    }

    fun joinRoom(roomCode: String, playerName: String, token: PlayerToken) {
        viewModelScope.launch {
            _isBusy.value = true
            _feedbackMessage.value = null
            val res = repository.joinRoom(roomCode, playerName, token)
            res.onSuccess { code ->
                _selectedLobbyRoomCode.value = code
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Impossible de rejoindre le salon."
            }
            _isBusy.value = false
        }
    }

    fun openExistingRoom(roomCode: String) {
        _selectedLobbyRoomCode.value = roomCode
    }

    fun updateHostSettings(
        maxPlayers: Int,
        startingPioux: Long,
        visibility: String,
        fillWithBots: Boolean
    ) {
        val code = _selectedLobbyRoomCode.value ?: return
        viewModelScope.launch {
            repository.updateHostLobbySettings(code, maxPlayers, startingPioux, visibility, fillWithBots)
                .onFailure { _feedbackMessage.value = it.localizedMessage }
        }
    }

    fun startOnlineGame() {
        val code = _selectedLobbyRoomCode.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            _feedbackMessage.value = null
            repository.startGame(code).onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Impossible de démarrer la partie."
            }
            _isBusy.value = false
        }
    }

    fun leaveWaitingLobby() {
        val code = _selectedLobbyRoomCode.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.leaveWaitingRoom(code)
            _selectedLobbyRoomCode.value = null
            _isBusy.value = false
        }
    }

    fun clearSelectedLobby() {
        _selectedLobbyRoomCode.value = null
    }

    private companion object {
        const val TAG = "MultiplayerLobbyVM"
    }
}
