package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ProfileType(val label: String) {
    SELF("Perfil"),
    GUEST("Invitado");

    companion object {
        fun fromRaw(raw: String): ProfileType =
            entries.firstOrNull { it.name == raw } ?: GUEST
    }
}

enum class LeagueFormat(val label: String, val subtitle: String) {
    SINGLE_ROUND_ROBIN("Todos contra todos", "1 partido por pareja"),
    DOUBLE_ROUND_ROBIN("Ida y vuelta", "2 partidos por pareja"),
    OPEN("Liga abierta", "Partidos libres dentro de la liga");

    companion object {
        fun fromRaw(raw: String): LeagueFormat =
            entries.firstOrNull { it.name == raw } ?: SINGLE_ROUND_ROBIN
    }
}

enum class LeagueStatus(val label: String) {
    ACTIVE("En curso"),
    COMPLETED("Finalizada");

    companion object {
        fun fromRaw(raw: String): LeagueStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class MatchType(val label: String) {
    INDIVIDUAL("Individual"),
    LEAGUE("Liga");

    companion object {
        fun fromRaw(raw: String): MatchType =
            entries.firstOrNull { it.name == raw } ?: INDIVIDUAL
    }
}

@Keep
@IgnoreExtraProperties
data class Player(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val profileType: String = ProfileType.GUEST.name,
    val visibility: String = "SHARED",
    val name: String = "",
    val nickname: String = "",
    val playStyle: String = "",
    val colorIndex: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun profileTypeEnum(): ProfileType = ProfileType.fromRaw(profileType)
}

@Keep
@IgnoreExtraProperties
data class League(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val visibility: String = "SHARED",
    val name: String = "",
    val format: String = LeagueFormat.SINGLE_ROUND_ROBIN.name,
    val bestOfSets: Long = 3L,
    val pointsPerSet: Long = 11L,
    val status: String = LeagueStatus.ACTIVE.name,
    val participantIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formatEnum(): LeagueFormat = LeagueFormat.fromRaw(format)
    fun statusEnum(): LeagueStatus = LeagueStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PingPongMatch(
    @DocumentId val id: String = "",
    val createdByUid: String = "",
    val visibility: String = "SHARED",
    val player1Id: String = "",
    val player2Id: String = "",
    val player1Name: String = "",
    val player2Name: String = "",
    val winnerId: String = "",
    val player1Sets: Long = 0L,
    val player2Sets: Long = 0L,
    val setScores: List<String> = emptyList(),
    val player1TotalPoints: Long = 0L,
    val player2TotalPoints: Long = 0L,
    val matchType: String = MatchType.INDIVIDUAL.name,
    val leagueId: String = "",
    val leagueName: String = "",
    val bestOfSets: Long = 3L,
    val pointsPerSet: Long = 11L,
    val playedAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun matchTypeEnum(): MatchType = MatchType.fromRaw(matchType)
}

// Computed domain stats models

data class EloPoint(
    val matchIndex: Int,
    val matchId: String,
    val eloAfter: Int,
    val delta: Int,
    val won: Boolean,
    val opponentName: String,
    val setScoreLabel: String,
    val playedAtEpochMs: Long
)

data class MatchDeltaPoint(
    val matchId: String,
    val pointDiff: Int,
    val won: Boolean,
    val opponentName: String,
    val setScoreLabel: String
)

data class OpponentBreakdown(
    val opponentId: String,
    val opponentName: String,
    val opponentColorIndex: Int,
    val played: Int,
    val wins: Int,
    val losses: Int,
    val setsWon: Int,
    val setsLost: Int
)

data class PlayerStats(
    val player: Player,
    val rank: Int,
    val elo: Int,
    val peakElo: Int,
    val matchesPlayed: Int,
    val wins: Int,
    val losses: Int,
    val winRate: Float,
    val setsWon: Int,
    val setsLost: Int,
    val pointsFor: Int,
    val pointsAgainst: Int,
    val currentStreak: Int,
    val bestWinStreak: Int,
    val deuceSetsWon: Int,
    val deuceSetsPlayed: Int,
    val eloHistory: List<EloPoint>,
    val recentPointDiffs: List<MatchDeltaPoint>,
    val recentForm: List<Boolean>,
    val opponentBreakdowns: List<OpponentBreakdown>
) {
    val setDiff: Int get() = setsWon - setsLost
    val pointDiff: Int get() = pointsFor - pointsAgainst
    val avgPointsPerMatch: Float get() = if (matchesPlayed == 0) 0f else pointsFor.toFloat() / matchesPlayed
}

data class LeagueStandingRow(
    val position: Int,
    val player: Player,
    val leaguePoints: Int,
    val played: Int,
    val wins: Int,
    val losses: Int,
    val setsWon: Int,
    val setsLost: Int,
    val pointsFor: Int,
    val pointsAgainst: Int,
    val winRate: Float,
    val recentForm: List<Boolean>
) {
    val setDiff: Int get() = setsWon - setsLost
    val pointDiff: Int get() = pointsFor - pointsAgainst
}

data class LeagueFixture(
    val roundNumber: Int,
    val player1: Player,
    val player2: Player,
    val completedMatch: PingPongMatch? = null
)

data class HeadToHeadSummary(
    val player1: Player,
    val player2: Player,
    val player1Wins: Int,
    val player2Wins: Int,
    val player1Sets: Int,
    val player2Sets: Int,
    val player1Points: Int,
    val player2Points: Int,
    val matches: List<PingPongMatch>
)

data class SetScoreEntry(
    val p1Points: Int,
    val p2Points: Int
) {
    fun toFormattedString(): String = "$p1Points-$p2Points"
}
