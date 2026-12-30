package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.StatsEngine
import com.example.model.MatchType
import com.example.model.PingPongMatch
import com.example.model.Player
import com.example.ui.components.EmptyArenaCard
import com.example.ui.components.MatchSummaryCard
import com.example.ui.components.PlayerAvatar
import com.example.ui.theme.LocalPingPongColors

enum class HistoryFilter(val label: String) {
    ALL("Todos"),
    INDIVIDUAL("Individuales"),
    LEAGUE("De Liga")
}

@Composable
fun HistoryAndH2HScreen(
    currentUserId: String,
    matches: List<PingPongMatch>,
    players: List<Player>,
    onDeleteMatch: (String) -> Unit,
    onGoToScorer: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var filterMode by remember { mutableStateOf(HistoryFilter.ALL) }
    var selectedPlayerId by remember { mutableStateOf<String?>(null) }
    var matchToDelete by remember { mutableStateOf<PingPongMatch?>(null) }

    val filteredMatches = remember(matches, filterMode, selectedPlayerId) {
        matches.filter { m ->
            val typeOk = when (filterMode) {
                HistoryFilter.ALL -> true
                HistoryFilter.INDIVIDUAL -> m.matchTypeEnum() == MatchType.INDIVIDUAL
                HistoryFilter.LEAGUE -> m.matchTypeEnum() == MatchType.LEAGUE
            }
            val playerOk = selectedPlayerId == null ||
                m.player1Id == selectedPlayerId ||
                m.player2Id == selectedPlayerId
            typeOk && playerOk
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "Historial & Cara a Cara",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${matches.size} enfrentamientos registrados",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Enfrentamientos") },
                    modifier = Modifier.testTag("history_tab_matches")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Cara a Cara (H2H)") },
                    modifier = Modifier.testTag("history_tab_h2h")
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HistoryFilter.entries.forEach { f ->
                                FilterChip(
                                    selected = filterMode == f,
                                    onClick = { filterMode = f },
                                    label = { Text(f.label) }
                                )
                            }
                        }
                    }

                    if (players.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedPlayerId == null,
                                    onClick = { selectedPlayerId = null },
                                    label = { Text("Todos los jugadores") }
                                )
                                players.forEach { p ->
                                    FilterChip(
                                        selected = selectedPlayerId == p.id,
                                        onClick = {
                                            selectedPlayerId = if (selectedPlayerId == p.id) null else p.id
                                        },
                                        label = { Text(p.name) }
                                    )
                                }
                            }
                        }
                    }

                    if (filteredMatches.isEmpty()) {
                        item {
                            EmptyArenaCard(
                                title = "Sin enfrentamientos aquí",
                                subtitle = "Cuando registres partidos individuales o de liga aparecerán aquí con el detalle de cada set.",
                                actionLabel = "Ir al Marcador",
                                onAction = onGoToScorer
                            )
                        }
                    } else {
                        items(filteredMatches, key = { it.id }) { match ->
                            MatchSummaryCard(
                                match = match,
                                onDelete = if (match.createdByUid == currentUserId) {
                                    { matchToDelete = match }
                                } else null
                            )
                        }
                    }
                }
            } else {
                HeadToHeadTab(
                    players = players,
                    matches = matches,
                    onGoToScorer = onGoToScorer
                )
            }
        }
    }

    if (matchToDelete != null) {
        val target = matchToDelete!!
        AlertDialog(
            onDismissRequest = { matchToDelete = null },
            title = { Text("Eliminar Partido") },
            text = {
                Text("¿Eliminar ${target.player1Name} vs ${target.player2Name} (${target.player1Sets}-${target.player2Sets})? El ranking ELO se recalculará automáticamente.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMatch(target.id)
                        matchToDelete = null
                    }
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { matchToDelete = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun HeadToHeadTab(
    players: List<Player>,
    matches: List<PingPongMatch>,
    onGoToScorer: () -> Unit
) {
    var p1Id by remember(players) { mutableStateOf(players.getOrNull(0)?.id) }
    var p2Id by remember(players) { mutableStateOf(players.getOrNull(1)?.id) }
    var pickingSlot by remember { mutableStateOf<Int?>(null) }

    val p1 = players.firstOrNull { it.id == p1Id } ?: players.getOrNull(0)
    val p2 = players.firstOrNull { it.id == p2Id && it.id != p1?.id }
        ?: players.firstOrNull { it.id != p1?.id }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (players.size < 2 || p1 == null || p2 == null) {
            item {
                EmptyArenaCard(
                    title = "Necesitas 2 jugadores",
                    subtitle = "Registra al menos 2 participantes y juega partidos para comparar su historial cara a cara.",
                    actionLabel = "Ir al Marcador",
                    onAction = onGoToScorer
                )
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { pickingSlot = 1 },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("h2h_pick_p1")
                    ) {
                        Text(p1.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                        contentDescription = "Versus",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    OutlinedButton(
                        onClick = { pickingSlot = 2 },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("h2h_pick_p2")
                    ) {
                        Text(p2.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            val summary = StatsEngine.computeHeadToHead(p1, p2, matches)

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                PlayerAvatar(name = p1.name, colorIndex = p1.colorIndex.toInt(), size = 48.dp)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    p1.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Text(
                                    text = "${summary.player1Wins} - ${summary.player2Wins}",
                                    style = MaterialTheme.typography.displayMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = LocalPingPongColors.current.goldLeader
                                )
                                Text(
                                    text = "${summary.matches.size} partidos",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                PlayerAvatar(name = p2.name, colorIndex = p2.colorIndex.toInt(), size = 48.dp)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    p2.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            H2HMetric("Sets", "${summary.player1Sets} - ${summary.player2Sets}")
                            H2HMetric("Puntos", "${summary.player1Points} - ${summary.player2Points}")
                        }
                    }
                }
            }

            if (summary.matches.isEmpty()) {
                item {
                    Text(
                        text = "${p1.name} y ${p2.name} aún no se han enfrentado.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp)
                    )
                }
            } else {
                items(summary.matches, key = { it.id }) { m ->
                    MatchSummaryCard(match = m)
                }
            }
        }
    }

    if (pickingSlot != null) {
        val exclude = if (pickingSlot == 1) p2?.id else p1?.id
        PlayerPickerDialog(
            title = if (pickingSlot == 1) "Elegir Jugador A" else "Elegir Jugador B",
            players = players.filter { it.id != exclude },
            onSelect = { chosen ->
                if (pickingSlot == 1) p1Id = chosen.id else p2Id = chosen.id
                pickingSlot = null
            },
            onDismiss = { pickingSlot = null }
        )
    }
}

@Composable
private fun H2HMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
