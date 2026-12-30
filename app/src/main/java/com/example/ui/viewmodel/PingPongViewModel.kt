package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PingPongRepository
import com.example.domain.StatsEngine
import com.example.model.League
import com.example.model.LeagueFormat
import com.example.model.MatchType
import com.example.model.PingPongMatch
import com.example.model.Player
import com.example.model.PlayerStats
import com.example.model.ProfileType
import com.example.model.SetScoreEntry
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PingPongUiState {
    data object Loading : PingPongUiState
    data class Ready(
        val currentUserId: String,
        val myProfile: Player?,
        val players: List<Player>,
        val leagues: List<League>,
        val matches: List<PingPongMatch>,
        val playerStats: List<PlayerStats>
    ) : PingPongUiState
    data class Error(val message: String) : PingPongUiState
}

data class PointAction(
    val scoredByP1: Boolean
)

data class LiveMatchState(
    val player1: Player? = null,
    val player2: Player? = null,
    val bestOfSets: Int = 3,
    val pointsPerSet: Int = 11,
    val leagueId: String = "",
    val leagueName: String = "",
    val p1Points: Int = 0,
    val p2Points: Int = 0,
    val completedSets: List<SetScoreEntry> = emptyList(),
    val initialServerIsP1: Boolean = true,
    val pointStack: List<PointAction> = emptyList(),
    val isSaving: Boolean = false
) {
    val setsNeededToWin: Int get() = (bestOfSets / 2) + 1
    val p1SetsWon: Int get() = completedSets.count { it.p1Points > it.p2Points }
    val p2SetsWon: Int get() = completedSets.count { it.p2Points > it.p1Points }
    val isMatchFinished: Boolean
        get() = player1 != null && player2 != null &&
            (p1SetsWon >= setsNeededToWin || p2SetsWon >= setsNeededToWin)

    val matchWinner: Player?
        get() = when {
            !isMatchFinished -> null
            p1SetsWon > p2SetsWon -> player1
            else -> player2
        }

    val isSetPointP1: Boolean
        get() = !isMatchFinished &&
            p1Points >= pointsPerSet - 1 &&
            p1Points >= p2Points + 1

    val isSetPointP2: Boolean
        get() = !isMatchFinished &&
            p2Points >= pointsPerSet - 1 &&
            p2Points >= p1Points + 1

    val currentServerIsP1: Boolean
        get() {
            val totalPoints = p1Points + p2Points
            val deuceThreshold = (pointsPerSet - 1) * 2
            val isDeuce = p1Points >= pointsPerSet - 1 && p2Points >= pointsPerSet - 1
            val flips = if (isDeuce) {
                (deuceThreshold / 2) + (totalPoints - deuceThreshold)
            } else {
                totalPoints / 2
            }
            val setStarterIsP1 = if (completedSets.size % 2 == 0) initialServerIsP1 else !initialServerIsP1
            return if (flips % 2 == 0) setStarterIsP1 else !setStarterIsP1
        }
}

class PingPongViewModel(
    private val repository: PingPongRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _liveMatch = MutableStateFlow(LiveMatchState())
    val liveMatch: StateFlow<LiveMatchState> = _liveMatch.asStateFlow()

    private val _isCreatingProfile = MutableStateFlow(false)
    val isCreatingProfile: StateFlow<Boolean> = _isCreatingProfile.asStateFlow()

    val uiState: StateFlow<PingPongUiState> = combine(
        repository.observeSharedPlayers(currentUserId),
        repository.observeSharedLeagues(currentUserId),
        repository.observeSharedMatches(currentUserId)
    ) { players, leagues, matches ->
        val stats = StatsEngine.computePlayerStatsMap(players, matches)
        val myProfile = players.firstOrNull {
            it.id == currentUserId || (it.ownerUid == currentUserId && it.profileType == ProfileType.SELF.name)
        }
        if (myProfile != null && _liveMatch.value.player1 == null) {
            _liveMatch.update { current ->
                if (current.player1 == null) current.copy(player1 = myProfile) else current
            }
        }
        PingPongUiState.Ready(
            currentUserId = currentUserId,
            myProfile = myProfile,
            players = players,
            leagues = leagues,
            matches = matches,
            playerStats = stats
        ) as PingPongUiState
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing shared club data", rootError)
        emit(PingPongUiState.Error(rootError.message ?: "No se pudieron cargar los datos compartidos."))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = PingPongUiState.Loading
    )

    // --- Profile ---

    fun createOwnProfile(
        name: String,
        nickname: String,
        playStyle: String,
        colorIndex: Int
    ) {
        _isCreatingProfile.value = true
        viewModelScope.launch {
            val result = repository.createOwnProfile(name, nickname, playStyle, colorIndex)
            _isCreatingProfile.value = false
            result.onSuccess {
                emitMessage("¡Perfil creado! Ya estás conectado al club.")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "No se pudo crear tu perfil.")
            }
        }
    }

    // --- Live Match Controls ---

    fun setupLiveMatch(
        player1: Player?,
        player2: Player?,
        bestOfSets: Int = 3,
        pointsPerSet: Int = 11,
        leagueId: String = "",
        leagueName: String = ""
    ) {
        _liveMatch.value = LiveMatchState(
            player1 = player1,
            player2 = player2,
            bestOfSets = bestOfSets,
            pointsPerSet = pointsPerSet,
            leagueId = leagueId,
            leagueName = leagueName
        )
    }

    fun selectLivePlayers(player1: Player?, player2: Player?) {
        _liveMatch.update { state ->
            state.copy(
                player1 = player1,
                player2 = player2,
                p1Points = 0,
                p2Points = 0,
                completedSets = emptyList(),
                pointStack = emptyList()
            )
        }
    }

    fun updateLiveMatchConfig(bestOfSets: Int, pointsPerSet: Int, leagueId: String, leagueName: String) {
        _liveMatch.update { state ->
            state.copy(
                bestOfSets = bestOfSets,
                pointsPerSet = pointsPerSet,
                leagueId = leagueId,
                leagueName = leagueName
            )
        }
    }

    fun toggleInitialServer() {
        _liveMatch.update { it.copy(initialServerIsP1 = !it.initialServerIsP1) }
    }

    fun swapSides() {
        _liveMatch.update { state ->
            state.copy(
                player1 = state.player2,
                player2 = state.player1,
                p1Points = state.p2Points,
                p2Points = state.p1Points,
                completedSets = state.completedSets.map { SetScoreEntry(it.p2Points, it.p1Points) },
                initialServerIsP1 = !state.initialServerIsP1,
                pointStack = state.pointStack.map { PointAction(!it.scoredByP1) }
            )
        }
    }

    fun incrementPoint(forPlayer1: Boolean) {
        _liveMatch.update { state ->
            if (state.player1 == null || state.player2 == null || state.isMatchFinished) {
                return@update state
            }
            val newP1 = state.p1Points + if (forPlayer1) 1 else 0
            val newP2 = state.p2Points + if (!forPlayer1) 1 else 0
            val newStack = state.pointStack + PointAction(forPlayer1)

            val target = state.pointsPerSet
            val p1WinsSet = newP1 >= target && (newP1 - newP2) >= 2
            val p2WinsSet = newP2 >= target && (newP2 - newP1) >= 2

            if (p1WinsSet || p2WinsSet) {
                val finishedSet = SetScoreEntry(newP1, newP2)
                state.copy(
                    p1Points = 0,
                    p2Points = 0,
                    completedSets = state.completedSets + finishedSet,
                    pointStack = newStack
                )
            } else {
                state.copy(
                    p1Points = newP1,
                    p2Points = newP2,
                    pointStack = newStack
                )
            }
        }
    }

    fun undoLastPoint() {
        _liveMatch.update { state ->
            if (state.pointStack.isEmpty()) return@update state
            val lastAction = state.pointStack.last()
            val remainingStack = state.pointStack.dropLast(1)

            if (state.p1Points == 0 && state.p2Points == 0 && state.completedSets.isNotEmpty()) {
                val lastSet = state.completedSets.last()
                val revertedP1 = (lastSet.p1Points - if (lastAction.scoredByP1) 1 else 0).coerceAtLeast(0)
                val revertedP2 = (lastSet.p2Points - if (!lastAction.scoredByP1) 1 else 0).coerceAtLeast(0)
                state.copy(
                    p1Points = revertedP1,
                    p2Points = revertedP2,
                    completedSets = state.completedSets.dropLast(1),
                    pointStack = remainingStack
                )
            } else {
                state.copy(
                    p1Points = (state.p1Points - if (lastAction.scoredByP1) 1 else 0).coerceAtLeast(0),
                    p2Points = (state.p2Points - if (!lastAction.scoredByP1) 1 else 0).coerceAtLeast(0),
                    pointStack = remainingStack
                )
            }
        }
    }

    fun resetLiveMatch() {
        _liveMatch.update { state ->
            state.copy(
                p1Points = 0,
                p2Points = 0,
                completedSets = emptyList(),
                pointStack = emptyList(),
                isSaving = false
            )
        }
    }

    fun saveLiveMatch(onSaved: () -> Unit = {}) {
        val state = _liveMatch.value
        val p1 = state.player1
        val p2 = state.player2
        if (p1 == null || p2 == null) {
            emitMessage("Selecciona ambos jugadores antes de guardar.")
            return
        }
        val finalSets = state.completedSets.toMutableList()
        if (!state.isMatchFinished && (state.p1Points > 0 || state.p2Points > 0) && state.p1Points != state.p2Points) {
            finalSets.add(SetScoreEntry(state.p1Points, state.p2Points))
        }
        if (finalSets.isEmpty()) {
            emitMessage("Anota al menos un set terminado para guardar el partido.")
            return
        }
        val p1Sets = finalSets.count { it.p1Points > it.p2Points }
        val p2Sets = finalSets.count { it.p2Points > it.p1Points }
        if (p1Sets == p2Sets) {
            emitMessage("El partido está empatado en sets. Completa un set decisivo.")
            return
        }

        _liveMatch.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val result = repository.recordMatch(
                player1 = p1,
                player2 = p2,
                sets = finalSets,
                matchType = if (state.leagueId.isNotBlank()) MatchType.LEAGUE else MatchType.INDIVIDUAL,
                leagueId = state.leagueId,
                leagueName = state.leagueName,
                bestOfSets = state.bestOfSets,
                pointsPerSet = state.pointsPerSet
            )
            _liveMatch.update { it.copy(isSaving = false) }
            result.onSuccess {
                resetLiveMatch()
                emitMessage("¡Partido compartido y ranking actualizado para todos!")
                onSaved()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "No se pudo guardar el partido.")
            }
        }
    }

    fun quickRecordMatch(
        player1: Player,
        player2: Player,
        sets: List<SetScoreEntry>,
        league: League?,
        bestOfSets: Int,
        pointsPerSet: Int,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.recordMatch(
                player1 = player1,
                player2 = player2,
                sets = sets,
                matchType = if (league != null) MatchType.LEAGUE else MatchType.INDIVIDUAL,
                leagueId = league?.id.orEmpty(),
                leagueName = league?.name.orEmpty(),
                bestOfSets = bestOfSets,
                pointsPerSet = pointsPerSet
            )
            result.onSuccess {
                emitMessage("Resultado publicado en tiempo real.")
                onComplete()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Error al registrar el partido.")
            }
        }
    }

    // --- Players CRUD ---

    fun addGuestPlayer(name: String, nickname: String, playStyle: String, colorIndex: Int, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.addGuestPlayer(name, nickname, playStyle, colorIndex)
                .onSuccess {
                    emitMessage("Invitado \"$name\" añadido al club.")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "No se pudo añadir el jugador.") }
        }
    }

    fun addGuestPlayersBulk(rawInput: String, onDone: () -> Unit = {}) {
        val names = rawInput.split(",", "\n", ";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (names.isEmpty()) {
            emitMessage("Escribe al menos un nombre separado por coma o línea.")
            return
        }
        viewModelScope.launch {
            repository.addGuestPlayersBulk(names)
                .onSuccess { count ->
                    emitMessage("Se añadieron $count invitados al club.")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Error al importar lista.") }
        }
    }

    fun updatePlayer(playerId: String, name: String, nickname: String, playStyle: String, colorIndex: Int, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updatePlayer(playerId, name, nickname, playStyle, colorIndex)
                .onSuccess {
                    emitMessage("Perfil actualizado para todos.")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Error al actualizar.") }
        }
    }

    fun togglePlayerActive(player: Player) {
        viewModelScope.launch {
            repository.setPlayerActive(player.id, !player.active)
                .onFailure { emitMessage(it.localizedMessage ?: "Error al cambiar estado.") }
        }
    }

    fun deletePlayer(playerId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deletePlayer(playerId)
                .onSuccess {
                    emitMessage("Jugador eliminado.")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Error al eliminar.") }
        }
    }

    // --- Leagues CRUD ---

    fun createLeague(
        name: String,
        format: LeagueFormat,
        bestOfSets: Int,
        pointsPerSet: Int,
        participantIds: List<String>,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.createLeague(name, format, bestOfSets, pointsPerSet, participantIds)
                .onSuccess { id ->
                    emitMessage("Liga \"$name\" publicada para todos.")
                    onCreated(id)
                }
                .onFailure { emitMessage(it.localizedMessage ?: "No se pudo crear la liga.") }
        }
    }

    fun joinLeague(league: League) {
        viewModelScope.launch {
            repository.joinLeague(league)
                .onSuccess { emitMessage("¡Te uniste a \"${league.name}\"!") }
                .onFailure { emitMessage(it.localizedMessage ?: "No te pudiste unir a la liga.") }
        }
    }

    fun updateLeagueParticipants(leagueId: String, name: String, participantIds: List<String>, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateLeagueParticipants(leagueId, name, participantIds)
                .onSuccess {
                    emitMessage("Liga actualizada.")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Error al actualizar la liga.") }
        }
    }

    fun completeLeague(leagueId: String) {
        viewModelScope.launch {
            repository.completeLeague(leagueId)
                .onSuccess { emitMessage("Liga marcada como finalizada.") }
                .onFailure { emitMessage(it.localizedMessage ?: "No se pudo finalizar la liga.") }
        }
    }

    fun deleteLeague(leagueId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteLeague(leagueId)
                .onSuccess {
                    emitMessage("Liga eliminada.")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Error al eliminar la liga.") }
        }
    }

    fun deleteMatch(matchId: String) {
        viewModelScope.launch {
            repository.deleteMatch(matchId)
                .onSuccess { emitMessage("Partido eliminado del historial.") }
                .onFailure { emitMessage(it.localizedMessage ?: "Error al eliminar el partido.") }
        }
    }

    private fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    private companion object {
        const val TAG = "PingPongVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
