package com.example.domain

import com.example.model.EloPoint
import com.example.model.HeadToHeadSummary
import com.example.model.League
import com.example.model.LeagueFixture
import com.example.model.LeagueFormat
import com.example.model.LeagueStandingRow
import com.example.model.MatchDeltaPoint
import com.example.model.OpponentBreakdown
import com.example.model.PingPongMatch
import com.example.model.Player
import com.example.model.PlayerStats
import kotlin.math.pow
import kotlin.math.roundToInt

object StatsEngine {

    private const val INITIAL_ELO = 1000
    private const val K_FACTOR = 32.0

    fun computePlayerStatsMap(
        players: List<Player>,
        matches: List<PingPongMatch>
    ): List<PlayerStats> {
        val sortedMatches = matches.sortedWith(
            compareBy<PingPongMatch> { it.playedAtEpochMs }
                .thenBy { it.createdAt?.seconds ?: 0L }
                .thenBy { it.id }
        )

        val playerById = players.associateBy { it.id }
        val eloMap = mutableMapOf<String, Int>()
        val peakEloMap = mutableMapOf<String, Int>()
        val winsMap = mutableMapOf<String, Int>()
        val lossesMap = mutableMapOf<String, Int>()
        val setsWonMap = mutableMapOf<String, Int>()
        val setsLostMap = mutableMapOf<String, Int>()
        val ptsForMap = mutableMapOf<String, Int>()
        val ptsAgainstMap = mutableMapOf<String, Int>()
        val streakMap = mutableMapOf<String, Int>()
        val bestStreakMap = mutableMapOf<String, Int>()
        val deuceWonMap = mutableMapOf<String, Int>()
        val deucePlayedMap = mutableMapOf<String, Int>()
        val eloHistoryMap = mutableMapOf<String, MutableList<EloPoint>>()
        val diffHistoryMap = mutableMapOf<String, MutableList<MatchDeltaPoint>>()
        val formMap = mutableMapOf<String, MutableList<Boolean>>()
        val h2hNested = mutableMapOf<String, MutableMap<String, MutableList<PingPongMatch>>>()

        players.forEach { p ->
            eloMap[p.id] = INITIAL_ELO
            peakEloMap[p.id] = INITIAL_ELO
            eloHistoryMap[p.id] = mutableListOf(
                EloPoint(
                    matchIndex = 0,
                    matchId = "init",
                    eloAfter = INITIAL_ELO,
                    delta = 0,
                    won = true,
                    opponentName = "Inicio",
                    setScoreLabel = "1000",
                    playedAtEpochMs = p.createdAt?.toDate()?.time ?: 0L
                )
            )
        }

        sortedMatches.forEach { m ->
            val p1Id = m.player1Id
            val p2Id = m.player2Id
            val p1Won = m.winnerId == p1Id
            val p2Won = m.winnerId == p2Id

            val elo1 = eloMap.getOrPut(p1Id) { INITIAL_ELO }
            val elo2 = eloMap.getOrPut(p2Id) { INITIAL_ELO }

            val expected1 = 1.0 / (1.0 + 10.0.pow((elo2 - elo1) / 400.0))
            val expected2 = 1.0 - expected1
            val score1 = if (p1Won) 1.0 else 0.0
            val score2 = if (p2Won) 1.0 else 0.0

            val delta1 = (K_FACTOR * (score1 - expected1)).roundToInt()
            val delta2 = (K_FACTOR * (score2 - expected2)).roundToInt()

            val newElo1 = (elo1 + delta1).coerceAtLeast(400)
            val newElo2 = (elo2 + delta2).coerceAtLeast(400)

            eloMap[p1Id] = newElo1
            eloMap[p2Id] = newElo2
            peakEloMap[p1Id] = maxOf(peakEloMap[p1Id] ?: INITIAL_ELO, newElo1)
            peakEloMap[p2Id] = maxOf(peakEloMap[p2Id] ?: INITIAL_ELO, newElo2)

            if (p1Won) {
                winsMap[p1Id] = (winsMap[p1Id] ?: 0) + 1
                lossesMap[p2Id] = (lossesMap[p2Id] ?: 0) + 1
            } else {
                winsMap[p2Id] = (winsMap[p2Id] ?: 0) + 1
                lossesMap[p1Id] = (lossesMap[p1Id] ?: 0) + 1
            }

            val s1 = m.player1Sets.toInt()
            val s2 = m.player2Sets.toInt()
            setsWonMap[p1Id] = (setsWonMap[p1Id] ?: 0) + s1
            setsLostMap[p1Id] = (setsLostMap[p1Id] ?: 0) + s2
            setsWonMap[p2Id] = (setsWonMap[p2Id] ?: 0) + s2
            setsLostMap[p2Id] = (setsLostMap[p2Id] ?: 0) + s1

            val pts1 = m.player1TotalPoints.toInt()
            val pts2 = m.player2TotalPoints.toInt()
            ptsForMap[p1Id] = (ptsForMap[p1Id] ?: 0) + pts1
            ptsAgainstMap[p1Id] = (ptsAgainstMap[p1Id] ?: 0) + pts2
            ptsForMap[p2Id] = (ptsForMap[p2Id] ?: 0) + pts2
            ptsAgainstMap[p2Id] = (ptsAgainstMap[p2Id] ?: 0) + pts1

            // Streaks
            val cur1 = streakMap[p1Id] ?: 0
            val next1 = if (p1Won) (if (cur1 > 0) cur1 + 1 else 1) else (if (cur1 < 0) cur1 - 1 else -1)
            streakMap[p1Id] = next1
            if (next1 > (bestStreakMap[p1Id] ?: 0)) bestStreakMap[p1Id] = next1

            val cur2 = streakMap[p2Id] ?: 0
            val next2 = if (p2Won) (if (cur2 > 0) cur2 + 1 else 1) else (if (cur2 < 0) cur2 - 1 else -1)
            streakMap[p2Id] = next2
            if (next2 > (bestStreakMap[p2Id] ?: 0)) bestStreakMap[p2Id] = next2

            // Deuce sets analysis
            val targetPts = m.pointsPerSet.toInt().coerceAtLeast(11)
            m.setScores.forEach { scoreStr ->
                val parts = scoreStr.split("-")
                if (parts.size == 2) {
                    val a = parts[0].trim().toIntOrNull() ?: 0
                    val b = parts[1].trim().toIntOrNull() ?: 0
                    if (a >= targetPts - 1 && b >= targetPts - 1 && maxOf(a, b) > targetPts) {
                        deucePlayedMap[p1Id] = (deucePlayedMap[p1Id] ?: 0) + 1
                        deucePlayedMap[p2Id] = (deucePlayedMap[p2Id] ?: 0) + 1
                        if (a > b) {
                            deuceWonMap[p1Id] = (deuceWonMap[p1Id] ?: 0) + 1
                        } else if (b > a) {
                            deuceWonMap[p2Id] = (deuceWonMap[p2Id] ?: 0) + 1
                        }
                    }
                }
            }

            val list1 = eloHistoryMap.getOrPut(p1Id) { mutableListOf() }
            list1.add(
                EloPoint(
                    matchIndex = list1.size,
                    matchId = m.id,
                    eloAfter = newElo1,
                    delta = delta1,
                    won = p1Won,
                    opponentName = m.player2Name,
                    setScoreLabel = "$s1-$s2",
                    playedAtEpochMs = m.playedAtEpochMs
                )
            )

            val list2 = eloHistoryMap.getOrPut(p2Id) { mutableListOf() }
            list2.add(
                EloPoint(
                    matchIndex = list2.size,
                    matchId = m.id,
                    eloAfter = newElo2,
                    delta = delta2,
                    won = p2Won,
                    opponentName = m.player1Name,
                    setScoreLabel = "$s2-$s1",
                    playedAtEpochMs = m.playedAtEpochMs
                )
            )

            diffHistoryMap.getOrPut(p1Id) { mutableListOf() }.add(
                MatchDeltaPoint(
                    matchId = m.id,
                    pointDiff = pts1 - pts2,
                    won = p1Won,
                    opponentName = m.player2Name,
                    setScoreLabel = "$s1-$s2"
                )
            )
            diffHistoryMap.getOrPut(p2Id) { mutableListOf() }.add(
                MatchDeltaPoint(
                    matchId = m.id,
                    pointDiff = pts2 - pts1,
                    won = p2Won,
                    opponentName = m.player1Name,
                    setScoreLabel = "$s2-$s1"
                )
            )

            formMap.getOrPut(p1Id) { mutableListOf() }.add(p1Won)
            formMap.getOrPut(p2Id) { mutableListOf() }.add(p2Won)

            h2hNested.getOrPut(p1Id) { mutableMapOf() }.getOrPut(p2Id) { mutableListOf() }.add(m)
            h2hNested.getOrPut(p2Id) { mutableMapOf() }.getOrPut(p1Id) { mutableListOf() }.add(m)
        }

        val rawStats = players.map { player ->
            val pid = player.id
            val wins = winsMap[pid] ?: 0
            val losses = lossesMap[pid] ?: 0
            val played = wins + losses
            val winRate = if (played == 0) 0f else wins.toFloat() / played.toFloat()

            val opponents = h2hNested[pid]?.map { (oppId, vsMatches) ->
                val opp = playerById[oppId]
                var w = 0
                var l = 0
                var sw = 0
                var sl = 0
                vsMatches.forEach { vm ->
                    if (vm.winnerId == pid) w++ else l++
                    if (vm.player1Id == pid) {
                        sw += vm.player1Sets.toInt()
                        sl += vm.player2Sets.toInt()
                    } else {
                        sw += vm.player2Sets.toInt()
                        sl += vm.player1Sets.toInt()
                    }
                }
                OpponentBreakdown(
                    opponentId = oppId,
                    opponentName = opp?.name ?: vsMatches.firstOrNull()?.let {
                        if (it.player1Id == pid) it.player2Name else it.player1Name
                    } ?: "Jugador",
                    opponentColorIndex = (opp?.colorIndex ?: 0L).toInt(),
                    played = vsMatches.size,
                    wins = w,
                    losses = l,
                    setsWon = sw,
                    setsLost = sl
                )
            }?.sortedByDescending { it.played } ?: emptyList()

            PlayerStats(
                player = player,
                rank = 0,
                elo = eloMap[pid] ?: INITIAL_ELO,
                peakElo = peakEloMap[pid] ?: INITIAL_ELO,
                matchesPlayed = played,
                wins = wins,
                losses = losses,
                winRate = winRate,
                setsWon = setsWonMap[pid] ?: 0,
                setsLost = setsLostMap[pid] ?: 0,
                pointsFor = ptsForMap[pid] ?: 0,
                pointsAgainst = ptsAgainstMap[pid] ?: 0,
                currentStreak = streakMap[pid] ?: 0,
                bestWinStreak = bestStreakMap[pid] ?: 0,
                deuceSetsWon = deuceWonMap[pid] ?: 0,
                deuceSetsPlayed = deucePlayedMap[pid] ?: 0,
                eloHistory = eloHistoryMap[pid] ?: emptyList(),
                recentPointDiffs = (diffHistoryMap[pid] ?: emptyList()).takeLast(12),
                recentForm = (formMap[pid] ?: emptyList()).takeLast(5),
                opponentBreakdowns = opponents
            )
        }

        val sorted = rawStats.sortedWith(
            compareByDescending<PlayerStats> { it.matchesPlayed > 0 }
                .thenByDescending { it.elo }
                .thenByDescending { it.wins }
                .thenByDescending { it.setDiff }
                .thenByDescending { it.pointDiff }
                .thenBy { it.player.name.lowercase() }
        )

        return sorted.mapIndexed { index, stats -> stats.copy(rank = index + 1) }
    }

    fun computeLeagueStandings(
        league: League,
        players: List<Player>,
        allMatches: List<PingPongMatch>
    ): List<LeagueStandingRow> {
        val playerMap = players.associateBy { it.id }
        val participants = league.participantIds.mapNotNull { playerMap[it] }
        val leagueMatches = allMatches
            .filter { it.leagueId == league.id }
            .sortedBy { it.playedAtEpochMs }

        val rows = participants.map { player ->
            val pid = player.id
            var wins = 0
            var losses = 0
            var setsWon = 0
            var setsLost = 0
            var ptsFor = 0
            var ptsAgainst = 0
            val form = mutableListOf<Boolean>()

            leagueMatches.forEach { m ->
                if (m.player1Id == pid || m.player2Id == pid) {
                    val won = m.winnerId == pid
                    if (won) wins++ else losses++
                    form.add(won)
                    if (m.player1Id == pid) {
                        setsWon += m.player1Sets.toInt()
                        setsLost += m.player2Sets.toInt()
                        ptsFor += m.player1TotalPoints.toInt()
                        ptsAgainst += m.player2TotalPoints.toInt()
                    } else {
                        setsWon += m.player2Sets.toInt()
                        setsLost += m.player1Sets.toInt()
                        ptsFor += m.player2TotalPoints.toInt()
                        ptsAgainst += m.player1TotalPoints.toInt()
                    }
                }
            }

            val played = wins + losses
            // Standard table tennis league scoring: 2 points per win, 1 point per loss
            val leaguePoints = (wins * 2) + losses
            LeagueStandingRow(
                position = 0,
                player = player,
                leaguePoints = leaguePoints,
                played = played,
                wins = wins,
                losses = losses,
                setsWon = setsWon,
                setsLost = setsLost,
                pointsFor = ptsFor,
                pointsAgainst = ptsAgainst,
                winRate = if (played == 0) 0f else wins.toFloat() / played,
                recentForm = form.takeLast(5)
            )
        }

        val sorted = rows.sortedWith(
            compareByDescending<LeagueStandingRow> { it.leaguePoints }
                .thenByDescending { it.wins }
                .thenByDescending { it.setDiff }
                .thenByDescending { it.pointDiff }
                .thenBy { it.player.name.lowercase() }
        )

        return sorted.mapIndexed { index, row -> row.copy(position = index + 1) }
    }

    fun generateRoundRobinFixtures(
        league: League,
        players: List<Player>,
        allMatches: List<PingPongMatch>
    ): List<LeagueFixture> {
        val format = league.formatEnum()
        if (format == LeagueFormat.OPEN) return emptyList()

        val playerMap = players.associateBy { it.id }
        val participants = league.participantIds.mapNotNull { playerMap[it] }
        if (participants.size < 2) return emptyList()

        val leagueMatches = allMatches
            .filter { it.leagueId == league.id }
            .sortedBy { it.playedAtEpochMs }
            .toMutableList()

        // Circle method for round-robin scheduling
        val roster = participants.toMutableList<Player?>()
        if (roster.size % 2 != 0) roster.add(null) // Bye

        val n = roster.size
        val rounds = n - 1
        val baseFixtures = mutableListOf<Triple<Int, Player, Player>>()

        val rotating = roster.drop(1).toMutableList()
        val fixed = roster.first()

        for (round in 1..rounds) {
            val currentRoundOrder = listOf(fixed) + rotating
            for (i in 0 until n / 2) {
                val p1 = currentRoundOrder[i]
                val p2 = currentRoundOrder[n - 1 - i]
                if (p1 != null && p2 != null) {
                    baseFixtures.add(Triple(round, p1, p2))
                }
            }
            val last = rotating.removeAt(rotating.lastIndex)
            rotating.add(0, last)
        }

        val allScheduled = if (format == LeagueFormat.DOUBLE_ROUND_ROBIN) {
            val secondLeg = baseFixtures.map { (round, p1, p2) ->
                Triple(round + rounds, p2, p1)
            }
            baseFixtures + secondLeg
        } else {
            baseFixtures
        }

        return allScheduled.map { (round, p1, p2) ->
            val matchIdx = leagueMatches.indexOfFirst { m ->
                (m.player1Id == p1.id && m.player2Id == p2.id) ||
                    (m.player1Id == p2.id && m.player2Id == p1.id)
            }
            val matched = if (matchIdx >= 0) leagueMatches.removeAt(matchIdx) else null
            LeagueFixture(
                roundNumber = round,
                player1 = p1,
                player2 = p2,
                completedMatch = matched
            )
        }
    }

    fun computeHeadToHead(
        player1: Player,
        player2: Player,
        allMatches: List<PingPongMatch>
    ): HeadToHeadSummary {
        val directMatches = allMatches
            .filter {
                (it.player1Id == player1.id && it.player2Id == player2.id) ||
                    (it.player1Id == player2.id && it.player2Id == player1.id)
            }
            .sortedByDescending { it.playedAtEpochMs }

        var p1Wins = 0
        var p2Wins = 0
        var p1Sets = 0
        var p2Sets = 0
        var p1Pts = 0
        var p2Pts = 0

        directMatches.forEach { m ->
            if (m.winnerId == player1.id) p1Wins++ else p2Wins++
            if (m.player1Id == player1.id) {
                p1Sets += m.player1Sets.toInt()
                p2Sets += m.player2Sets.toInt()
                p1Pts += m.player1TotalPoints.toInt()
                p2Pts += m.player2TotalPoints.toInt()
            } else {
                p1Sets += m.player2Sets.toInt()
                p2Sets += m.player1Sets.toInt()
                p1Pts += m.player2TotalPoints.toInt()
                p2Pts += m.player1TotalPoints.toInt()
            }
        }

        return HeadToHeadSummary(
            player1 = player1,
            player2 = player2,
            player1Wins = p1Wins,
            player2Wins = p2Wins,
            player1Sets = p1Sets,
            player2Sets = p2Sets,
            player1Points = p1Pts,
            player2Points = p2Pts,
            matches = directMatches
        )
    }
}
