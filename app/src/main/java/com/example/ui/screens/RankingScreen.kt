package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.PlayerStats
import com.example.ui.components.EmptyArenaCard
import com.example.ui.components.FormDotRow
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.RankBadge
import com.example.ui.theme.LocalPingPongColors
import kotlin.math.roundToInt

enum class RankingSort(val label: String) {
    ELO("Rating ELO"),
    WIN_RATE("% Victorias"),
    WINS("Ganados"),
    SET_DIFF("Dif. Sets")
}

@Composable
fun RankingScreen(
    playerStats: List<PlayerStats>,
    onPlayerClick: (String) -> Unit,
    onOpenParticipants: () -> Unit
) {
    var sortMode by remember { mutableStateOf(RankingSort.ELO) }

    val sortedStats = remember(playerStats, sortMode) {
        val list = when (sortMode) {
            RankingSort.ELO -> playerStats.sortedByDescending { if (it.matchesPlayed > 0) it.elo else -1 }
            RankingSort.WIN_RATE -> playerStats.sortedWith(
                compareByDescending<PlayerStats> { it.matchesPlayed > 0 }
                    .thenByDescending { it.winRate }
                    .thenByDescending { it.wins }
            )
            RankingSort.WINS -> playerStats.sortedByDescending { it.wins }
            RankingSort.SET_DIFF -> playerStats.sortedWith(
                compareByDescending<PlayerStats> { it.matchesPlayed > 0 }
                    .thenByDescending { it.setDiff }
                    .thenByDescending { it.pointDiff }
            )
        }
        list.mapIndexed { idx, s -> s.copy(rank = idx + 1) }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ranking General",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${playerStats.size} participantes registrados",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenParticipants,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("manage_participants_button")
                    ) {
                        Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Participantes")
                    }
                }
            }

            if (playerStats.isEmpty()) {
                item {
                    EmptyArenaCard(
                        title = "Tu ranking está esperando",
                        subtitle = "Agrega los nombres de tus participantes en la lista y juega partidos para generar el ranking automático.",
                        actionLabel = "Agregar Participantes",
                        onAction = onOpenParticipants
                    )
                }
            } else {
                // Sort Chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RankingSort.entries.forEach { option ->
                            FilterChip(
                                selected = sortMode == option,
                                onClick = { sortMode = option },
                                label = { Text(option.label) },
                                modifier = Modifier.testTag("sort_${option.name.lowercase()}")
                            )
                        }
                    }
                }

                // Leader highlight card if at least 1 match played
                val leader = sortedStats.firstOrNull { it.matchesPlayed > 0 }
                if (leader != null) {
                    item {
                        LeaderPodiumCard(
                            stats = leader,
                            onClick = { onPlayerClick(leader.player.id) }
                        )
                    }
                }

                items(sortedStats, key = { it.player.id }) { stats ->
                    RankingPlayerRow(
                        stats = stats,
                        onClick = { onPlayerClick(stats.player.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LeaderPodiumCard(
    stats: PlayerStats,
    onClick: () -> Unit
) {
    val gold = LocalPingPongColors.current.goldLeader
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, gold.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
            .testTag("leader_podium_card")
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(gold.copy(alpha = 0.16f), Color.Transparent)
                    )
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PlayerAvatar(
                name = stats.player.name,
                colorIndex = stats.player.colorIndex.toInt(),
                size = 56.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = "Líder actual",
                        tint = gold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "LÍDER DEL RANKING",
                        style = MaterialTheme.typography.labelSmall,
                        color = gold,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = stats.player.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${stats.wins}G - ${stats.losses}P • ${(stats.winRate * 100).roundToInt()}% victorias • Dif. sets ${if (stats.setDiff >= 0) "+${stats.setDiff}" else stats.setDiff}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${stats.elo}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = gold,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "ELO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RankingPlayerRow(
    stats: PlayerStats,
    onClick: () -> Unit
) {
    val pingPongColors = LocalPingPongColors.current
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .testTag("ranking_player_${stats.player.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RankBadge(rank = stats.rank)

            PlayerAvatar(
                name = stats.player.name,
                colorIndex = stats.player.colorIndex.toInt(),
                size = 42.dp
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stats.player.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (stats.currentStreak >= 2) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(pingPongColors.player1Accent.copy(alpha = 0.16f))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = "Racha",
                                tint = pingPongColors.player1Accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "${stats.currentStreak}",
                                style = MaterialTheme.typography.labelSmall,
                                color = pingPongColors.player1Accent
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stats.wins}G-${stats.losses}P",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FormDotRow(recentForm = stats.recentForm)
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${stats.elo}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = pingPongColors.player2Accent
                )
                Text(
                    text = "Sets ${if (stats.setDiff >= 0) "+${stats.setDiff}" else stats.setDiff}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
