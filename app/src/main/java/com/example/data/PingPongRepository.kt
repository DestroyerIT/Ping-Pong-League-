package com.example.data

import android.content.Context
import com.example.R
import com.example.model.League
import com.example.model.LeagueFormat
import com.example.model.LeagueStatus
import com.example.model.MatchType
import com.example.model.PingPongMatch
import com.example.model.Player
import com.example.model.ProfileType
import com.example.model.SetScoreEntry
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class PingPongRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google antes de acceder a la comunidad.")
    }

    private val playersCol get() = db.collection("players")
    private val leaguesCol get() = db.collection("leagues")
    private val matchesCol get() = db.collection("matches")

    fun observeSharedPlayers(userId: String): Flow<List<Player>> = flow {
        require(userId.isNotBlank()) { "El ID de usuario no puede estar vacío." }
        val path = "players"
        emitAll(
            playersCol
                .whereEqualTo("visibility", VISIBILITY_SHARED)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Player::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<Player> { it.profileType == ProfileType.SELF.name }
                            .thenBy { it.name.lowercase() }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSharedLeagues(userId: String): Flow<List<League>> = flow {
        require(userId.isNotBlank()) { "El ID de usuario no puede estar vacío." }
        val path = "leagues"
        emitAll(
            leaguesCol
                .whereEqualTo("visibility", VISIBILITY_SHARED)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        League::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSharedMatches(userId: String): Flow<List<PingPongMatch>> = flow {
        require(userId.isNotBlank()) { "El ID de usuario no puede estar vacío." }
        val path = "matches"
        emitAll(
            matchesCol
                .whereEqualTo("visibility", VISIBILITY_SHARED)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PingPongMatch::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.playedAtEpochMs }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createOwnProfile(
        name: String,
        nickname: String,
        playStyle: String,
        colorIndex: Int
    ): Result<String> {
        var docPath = "players/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(40)
            val cleanNick = nickname.trim().take(30)
            val cleanStyle = playStyle.trim().take(40)
            require(cleanName.isNotEmpty()) { "Tu nombre es obligatorio." }

            val docRef = playersCol.document(uid)
            docPath = docRef.path
            val payload = mapOf(
                "ownerUid" to uid,
                "profileType" to ProfileType.SELF.name,
                "visibility" to VISIBILITY_SHARED,
                "name" to cleanName,
                "nickname" to cleanNick,
                "playStyle" to cleanStyle,
                "colorIndex" to colorIndex.coerceIn(0, 7).toLong(),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addGuestPlayer(
        name: String,
        nickname: String,
        playStyle: String,
        colorIndex: Int
    ): Result<String> {
        var docPath = "players"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(40)
            val cleanNick = nickname.trim().take(30)
            val cleanStyle = playStyle.trim().take(40)
            require(cleanName.isNotEmpty()) { "El nombre del participante es obligatorio." }

            val docRef = playersCol.document()
            docPath = docRef.path
            val payload = mapOf(
                "ownerUid" to uid,
                "profileType" to ProfileType.GUEST.name,
                "visibility" to VISIBILITY_SHARED,
                "name" to cleanName,
                "nickname" to cleanNick,
                "playStyle" to cleanStyle,
                "colorIndex" to colorIndex.coerceIn(0, 7).toLong(),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addGuestPlayersBulk(names: List<String>): Result<Int> {
        val batchPath = "players"
        return try {
            val uid = requireUserId()
            val cleanNames = names.map { it.trim().take(40) }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
            require(cleanNames.isNotEmpty()) { "Ingresa al menos un nombre válido." }

            val batch = db.batch()
            cleanNames.forEachIndexed { idx, playerName ->
                val docRef = playersCol.document()
                val payload = mapOf(
                    "ownerUid" to uid,
                    "profileType" to ProfileType.GUEST.name,
                    "visibility" to VISIBILITY_SHARED,
                    "name" to playerName,
                    "nickname" to "",
                    "playStyle" to "",
                    "colorIndex" to (idx % 8).toLong(),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(cleanNames.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, batchPath)
            Result.failure(e)
        }
    }

    suspend fun updatePlayer(
        playerId: String,
        name: String,
        nickname: String,
        playStyle: String,
        colorIndex: Int
    ): Result<Unit> {
        var docPath = "players/$playerId"
        return try {
            requireUserId()
            require(playerId.isNotBlank()) { "ID de jugador inválido." }
            val cleanName = name.trim().take(40)
            val cleanNick = nickname.trim().take(30)
            val cleanStyle = playStyle.trim().take(40)
            require(cleanName.isNotEmpty()) { "El nombre no puede estar vacío." }

            val docRef = playersCol.document(playerId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "nickname" to cleanNick,
                    "playStyle" to cleanStyle,
                    "colorIndex" to colorIndex.coerceIn(0, 7).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setPlayerActive(playerId: String, active: Boolean): Result<Unit> {
        var docPath = "players/$playerId"
        return try {
            requireUserId()
            require(playerId.isNotBlank()) { "ID de jugador inválido." }
            val docRef = playersCol.document(playerId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePlayer(playerId: String): Result<Unit> {
        var docPath = "players/$playerId"
        return try {
            requireUserId()
            require(playerId.isNotBlank()) { "ID de jugador inválido." }
            val docRef = playersCol.document(playerId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createLeague(
        name: String,
        format: LeagueFormat,
        bestOfSets: Int,
        pointsPerSet: Int,
        participantIds: List<String>
    ): Result<String> {
        var docPath = "leagues"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "El nombre de la liga es obligatorio." }
            val distinctIds = participantIds.distinct().take(32)
            require(distinctIds.size >= 2) { "Selecciona al menos 2 participantes para la liga." }
            val validBestOf = if (bestOfSets in listOf(1, 3, 5, 7)) bestOfSets.toLong() else 3L
            val validPts = if (pointsPerSet in listOf(11, 21)) pointsPerSet.toLong() else 11L

            val docRef = leaguesCol.document()
            docPath = docRef.path
            val payload = mapOf(
                "ownerUid" to uid,
                "visibility" to VISIBILITY_SHARED,
                "name" to cleanName,
                "format" to format.name,
                "bestOfSets" to validBestOf,
                "pointsPerSet" to validPts,
                "status" to LeagueStatus.ACTIVE.name,
                "participantIds" to distinctIds,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinLeague(league: League): Result<Unit> {
        var docPath = "leagues/${league.id}"
        return try {
            val uid = requireUserId()
            require(league.id.isNotBlank()) { "ID de liga inválido." }
            require(league.statusEnum() == LeagueStatus.ACTIVE) { "La liga ya ha finalizado." }
            require(!league.participantIds.contains(uid)) { "Ya participas en esta liga." }
            require(league.participantIds.size < 32) { "La liga alcanzó el límite de 32 participantes." }

            val updatedIds = league.participantIds + uid
            val docRef = leaguesCol.document(league.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "participantIds" to updatedIds,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLeagueParticipants(
        leagueId: String,
        name: String,
        participantIds: List<String>
    ): Result<Unit> {
        var docPath = "leagues/$leagueId"
        return try {
            requireUserId()
            require(leagueId.isNotBlank()) { "ID de liga inválido." }
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "El nombre de la liga es obligatorio." }
            val distinctIds = participantIds.distinct().take(32)
            require(distinctIds.size >= 2) { "La liga requiere al menos 2 participantes." }

            val docRef = leaguesCol.document(leagueId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "participantIds" to distinctIds,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun completeLeague(leagueId: String): Result<Unit> {
        var docPath = "leagues/$leagueId"
        return try {
            requireUserId()
            require(leagueId.isNotBlank()) { "ID de liga inválido." }
            val docRef = leaguesCol.document(leagueId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to LeagueStatus.COMPLETED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLeague(leagueId: String): Result<Unit> {
        var docPath = "leagues/$leagueId"
        return try {
            requireUserId()
            require(leagueId.isNotBlank()) { "ID de liga inválido." }
            val docRef = leaguesCol.document(leagueId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordMatch(
        player1: Player,
        player2: Player,
        sets: List<SetScoreEntry>,
        matchType: MatchType,
        leagueId: String,
        leagueName: String,
        bestOfSets: Int,
        pointsPerSet: Int
    ): Result<String> {
        var docPath = "matches"
        return try {
            val uid = requireUserId()
            require(player1.id != player2.id) { "Los jugadores deben ser distintos." }
            require(sets.isNotEmpty() && sets.size <= 7) { "Debe haber entre 1 y 7 sets." }

            val p1Sets = sets.count { it.p1Points > it.p2Points }
            val p2Sets = sets.count { it.p2Points > it.p1Points }
            require(p1Sets != p2Sets) { "El partido debe tener un ganador definido." }

            val winnerId = if (p1Sets > p2Sets) player1.id else player2.id
            val p1TotalPts = sets.sumOf { it.p1Points }.coerceIn(0, 500).toLong()
            val p2TotalPts = sets.sumOf { it.p2Points }.coerceIn(0, 500).toLong()
            val formattedSets = sets.map { it.toFormattedString() }

            val docRef = matchesCol.document()
            docPath = docRef.path
            val payload = mapOf(
                "createdByUid" to uid,
                "visibility" to VISIBILITY_SHARED,
                "player1Id" to player1.id,
                "player2Id" to player2.id,
                "player1Name" to player1.name.trim().take(40),
                "player2Name" to player2.name.trim().take(40),
                "winnerId" to winnerId,
                "player1Sets" to p1Sets.toLong(),
                "player2Sets" to p2Sets.toLong(),
                "setScores" to formattedSets,
                "player1TotalPoints" to p1TotalPts,
                "player2TotalPoints" to p2TotalPts,
                "matchType" to matchType.name,
                "leagueId" to leagueId.take(128),
                "leagueName" to leagueName.take(60),
                "bestOfSets" to (if (bestOfSets in listOf(1, 3, 5, 7)) bestOfSets else 3).toLong(),
                "pointsPerSet" to (if (pointsPerSet in listOf(11, 21)) pointsPerSet else 11).toLong(),
                "playedAtEpochMs" to System.currentTimeMillis(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMatch(matchId: String): Result<Unit> {
        var docPath = "matches/$matchId"
        return try {
            requireUserId()
            require(matchId.isNotBlank()) { "ID de partido inválido." }
            val docRef = matchesCol.document(matchId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private companion object {
        const val VISIBILITY_SHARED = "SHARED"
    }
}
