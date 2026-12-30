package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.League
import com.example.model.LeagueStatus
import com.example.model.Player
import com.example.model.SetScoreEntry
import com.example.ui.components.EmptyArenaCard
import com.example.ui.components.PlayerAvatar
import com.example.ui.theme.LocalPingPongColors
import com.example.ui.viewmodel.LiveMatchState

@Composable
fun ScoreboardScreen(
    players: List<Player>,
    leagues: List<League>,
    liveMatch: LiveMatchState,
    onSelectPlayers: (Player?, Player?) -> Unit,
    onUpdateConfig: (Int, Int, String, String) -> Unit,
    onIncrementPoint: (Boolean) -> Unit,
    onUndoPoint: () -> Unit,
    onSwapSides: () -> Unit,
    onToggleServer: () -> Unit,
    onResetMatch: () -> Unit,
    onSaveLiveMatch: () -> Unit,
    onQuickRecordMatch: (Player, Player, List<SetScoreEntry>, League?, Int, Int) -> Unit,
    onOpenParticipants: () -> Unit
) {
    val activePlayers = remember(players) { players.filter { it.active } }
    val activeLeagues = remember(leagues) { leagues.filter { it.statusEnum() == LeagueStatus.ACTIVE } }

    var showConfigDialog by remember { mutableStateOf(false) }
    var showPlayerPickerFor by remember { mutableStateOf<Int?>(null) } // 1 or 2
    var showQuickRecordDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (activePlayers.size < 2) {
                EmptyArenaCard(
                    title = "Agrega participantes para jugar",
                    subtitle = "Registra al menos 2 jugadores en tu lista para iniciar partidos individuales, de liga y calcular el ranking.",
                    actionLabel = "Gestionar Participantes",
                    onAction = onOpenParticipants
                )
            } else {
                // Match context & rules bar
                MatchHeaderBar(
                    liveMatch = liveMatch,
                    onConfigure = { showConfigDialog = true },
                    onQuickRecord = { showQuickRecordDialog = true }
                )

                // Player selector strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerSelectChip(
                        label = "Jugador 1",
                        player = liveMatch.player1,
                        accent = LocalPingPongColors.current.player1Accent,
                        onClick = { showPlayerPickerFor = 1 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("select_player_1_button")
                    )

                    IconButton(
                        onClick = onSwapSides,
                        modifier = Modifier.testTag("swap_sides_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = "Intercambiar lados",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    PlayerSelectChip(
                        label = "Jugador 2",
                        player = liveMatch.player2,
                        accent = LocalPingPongColors.current.player2Accent,
                        onClick = { showPlayerPickerFor = 2 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("select_player_2_button")
                    )
                }

                // Completed sets + Match Sets score strip
                SetScoreStrip(liveMatch = liveMatch)

                // Big tactile Score Pads (responsive side-by-side)
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isCompact = maxWidth < 340.dp
                    if (isCompact) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ScoreTapPad(
                                player = liveMatch.player1,
                                points = liveMatch.p1Points,
                                setsWon = liveMatch.p1SetsWon,
                                isServing = liveMatch.currentServerIsP1,
                                isSetPoint = liveMatch.isSetPointP1,
                                accent = LocalPingPongColors.current.player1Accent,
                                enabled = liveMatch.player1 != null && liveMatch.player2 != null && !liveMatch.isMatchFinished,
                                onTap = { onIncrementPoint(true) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("score_pad_p1")
                            )
                            ScoreTapPad(
                                player = liveMatch.player2,
                                points = liveMatch.p2Points,
                                setsWon = liveMatch.p2SetsWon,
                                isServing = !liveMatch.currentServerIsP1,
                                isSetPoint = liveMatch.isSetPointP2,
                                accent = LocalPingPongColors.current.player2Accent,
                                enabled = liveMatch.player1 != null && liveMatch.player2 != null && !liveMatch.isMatchFinished,
                                onTap = { onIncrementPoint(false) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("score_pad_p2")
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ScoreTapPad(
                                player = liveMatch.player1,
                                points = liveMatch.p1Points,
                                setsWon = liveMatch.p1SetsWon,
                                isServing = liveMatch.currentServerIsP1,
                                isSetPoint = liveMatch.isSetPointP1,
                                accent = LocalPingPongColors.current.player1Accent,
                                enabled = liveMatch.player1 != null && liveMatch.player2 != null && !liveMatch.isMatchFinished,
                                onTap = { onIncrementPoint(true) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("score_pad_p1")
                            )
                            ScoreTapPad(
                                player = liveMatch.player2,
                                points = liveMatch.p2Points,
                                setsWon = liveMatch.p2SetsWon,
                                isServing = !liveMatch.currentServerIsP1,
                                isSetPoint = liveMatch.isSetPointP2,
                                accent = LocalPingPongColors.current.player2Accent,
                                enabled = liveMatch.player1 != null && liveMatch.player2 != null && !liveMatch.isMatchFinished,
                                onTap = { onIncrementPoint(false) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("score_pad_p2")
                            )
                        }
                    }
                }

                // Winner Banner if match finished
                AnimatedVisibility(visible = liveMatch.isMatchFinished) {
                    val winner = liveMatch.matchWinner
                    Surface(
                        color = LocalPingPongColors.current.goldLeader.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.5.dp,
                                LocalPingPongColors.current.goldLeader,
                                RoundedCornerShape(18.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = "Ganador",
                                tint = LocalPingPongColors.current.goldLeader,
                                modifier = Modifier.size(30.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "¡Victoria para ${winner?.name.orEmpty()}!",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Marcador final: ${liveMatch.p1SetsWon} - ${liveMatch.p2SetsWon}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Action controls row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onUndoPoint,
                        enabled = liveMatch.pointStack.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("undo_point_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Deshacer")
                    }

                    OutlinedButton(
                        onClick = onToggleServer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("toggle_server_button")
                    ) {
                        Icon(Icons.Filled.SportsTennis, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Saque")
                    }

                    OutlinedButton(
                        onClick = onResetMatch,
                        enabled = liveMatch.pointStack.isNotEmpty() || liveMatch.completedSets.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("reset_match_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reiniciar marcador", modifier = Modifier.size(18.dp))
                    }
                }

                val canSave = liveMatch.player1 != null &&
                    liveMatch.player2 != null &&
                    (liveMatch.isMatchFinished ||
                        (liveMatch.completedSets.isNotEmpty() && liveMatch.p1SetsWon != liveMatch.p2SetsWon))

                Button(
                    onClick = onSaveLiveMatch,
                    enabled = canSave && !liveMatch.isSaving,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (liveMatch.isMatchFinished) {
                            LocalPingPongColors.current.winPositive
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = if (liveMatch.isMatchFinished) {
                            Color(0xFF002116)
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_live_match_button")
                ) {
                    if (liveMatch.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (liveMatch.isMatchFinished) {
                                "Guardar Partido y Actualizar Ranking"
                            } else {
                                "Finalizar y Guardar Partido"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showPlayerPickerFor != null) {
        val pickingSlot = showPlayerPickerFor!!
        val excludedId = if (pickingSlot == 1) liveMatch.player2?.id else liveMatch.player1?.id
        PlayerPickerDialog(
            title = if (pickingSlot == 1) "Elegir Jugador 1" else "Elegir Jugador 2",
            players = activePlayers.filter { it.id != excludedId },
            onSelect = { chosen ->
                if (pickingSlot == 1) {
                    onSelectPlayers(chosen, liveMatch.player2)
                } else {
                    onSelectPlayers(liveMatch.player1, chosen)
                }
                showPlayerPickerFor = null
            },
            onDismiss = { showPlayerPickerFor = null }
        )
    }

    if (showConfigDialog) {
        MatchConfigDialog(
            currentBestOf = liveMatch.bestOfSets,
            currentPointsPerSet = liveMatch.pointsPerSet,
            currentLeagueId = liveMatch.leagueId,
            activeLeagues = activeLeagues,
            onConfirm = { bestOf, pts, league ->
                onUpdateConfig(bestOf, pts, league?.id.orEmpty(), league?.name.orEmpty())
                showConfigDialog = false
            },
            onDismiss = { showConfigDialog = false }
        )
    }

    if (showQuickRecordDialog) {
        QuickRecordMatchDialog(
            players = activePlayers,
            activeLeagues = activeLeagues,
            initialP1 = liveMatch.player1,
            initialP2 = liveMatch.player2,
            onSave = { p1, p2, sets, league, bestOf, pts ->
                onQuickRecordMatch(p1, p2, sets, league, bestOf, pts)
                showQuickRecordDialog = false
            },
            onDismiss = { showQuickRecordDialog = false }
        )
    }
}

@Composable
private fun MatchHeaderBar(
    liveMatch: LiveMatchState,
    onConfigure: () -> Unit,
    onQuickRecord: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (liveMatch.leagueName.isNotBlank()) "LIGA • ${liveMatch.leagueName}" else "PARTIDO INDIVIDUAL",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (liveMatch.leagueName.isNotBlank()) {
                        LocalPingPongColors.current.goldLeader
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Mejor de ${liveMatch.bestOfSets} sets • A ${liveMatch.pointsPerSet} pts",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = onQuickRecord,
                    modifier = Modifier.testTag("quick_record_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.EditNote,
                        contentDescription = "Registro rápido de sets",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(
                    onClick = onConfigure,
                    modifier = Modifier.testTag("match_config_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Configurar partido",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerSelectChip(
    label: String,
    player: Player?,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .height(58.dp)
            .border(
                1.dp,
                if (player != null) accent.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(16.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (player != null) {
                PlayerAvatar(name = player.name, colorIndex = player.colorIndex.toInt(), size = 34.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    Text(
                        text = player.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SetScoreStrip(liveMatch: LiveMatchState) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "SETS  ${liveMatch.p1SetsWon} - ${liveMatch.p2SetsWon}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (liveMatch.completedSets.isEmpty()) {
                Text(
                    text = "Set ${liveMatch.completedSets.size + 1} en curso",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = liveMatch.completedSets.joinToString("  |  ") { it.toFormattedString() },
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalPingPongColors.current.player2Accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ScoreTapPad(
    player: Player?,
    points: Int,
    setsWon: Int,
    isServing: Boolean,
    isSetPoint: Boolean,
    accent: Color,
    enabled: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onTap,
        enabled = enabled,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .height(216.dp)
            .border(
                width = if (isServing && enabled) 2.dp else 1.dp,
                color = if (isServing && enabled) accent else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(24.dp)
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = if (enabled) 0.14f else 0.04f),
                            Color.Transparent
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "SETS: $setsWon",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    if (isServing && enabled) {
                        Surface(
                            color = LocalPingPongColors.current.goldLeader.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(LocalPingPongColors.current.goldLeader)
                                )
                                Text(
                                    text = "SAQUE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalPingPongColors.current.goldLeader,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "$points",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 68.sp),
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (isSetPoint) {
                        Text(
                            text = "PUNTO DE SET",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = player?.name ?: "Selecciona jugador",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (enabled) "Toca para sumar +1" else "Elige jugadores arriba",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun PlayerPickerDialog(
    title: String,
    players: List<Player>,
    onSelect: (Player) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            if (players.isEmpty()) {
                Text(
                    "No hay más jugadores disponibles. Añade más participantes primero.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(players, key = { it.id }) { player ->
                        Surface(
                            onClick = { onSelect(player) },
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PlayerAvatar(name = player.name, colorIndex = player.colorIndex.toInt(), size = 36.dp)
                                Column {
                                    Text(player.name, style = MaterialTheme.typography.titleMedium)
                                    if (player.nickname.isNotBlank()) {
                                        Text(
                                            player.nickname,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
private fun MatchConfigDialog(
    currentBestOf: Int,
    currentPointsPerSet: Int,
    currentLeagueId: String,
    activeLeagues: List<League>,
    onConfirm: (Int, Int, League?) -> Unit,
    onDismiss: () -> Unit
) {
    var bestOf by remember { mutableIntStateOf(currentBestOf) }
    var ptsPerSet by remember { mutableIntStateOf(currentPointsPerSet) }
    var selectedLeague by remember {
        mutableStateOf(activeLeagues.firstOrNull { it.id == currentLeagueId })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configurar Partido", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Formato de sets (Mejor de):", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 3, 5, 7).forEach { count ->
                        FilterChip(
                            selected = bestOf == count,
                            onClick = { bestOf = count },
                            label = { Text("$count") }
                        )
                    }
                }

                Text("Puntos por set:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(11, 21).forEach { pts ->
                        FilterChip(
                            selected = ptsPerSet == pts,
                            onClick = { ptsPerSet = pts },
                            label = { Text("$pts pts") }
                        )
                    }
                }

                Text("Tipo de partido:", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedLeague == null,
                        onClick = { selectedLeague = null },
                        label = { Text("Partido Individual") }
                    )
                    activeLeagues.forEach { league ->
                        FilterChip(
                            selected = selectedLeague?.id == league.id,
                            onClick = {
                                selectedLeague = league
                                bestOf = league.bestOfSets.toInt()
                                ptsPerSet = league.pointsPerSet.toInt()
                            },
                            label = { Text("Liga: ${league.name}") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(bestOf, ptsPerSet, selectedLeague) }) {
                Text("Aplicar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun QuickRecordMatchDialog(
    players: List<Player>,
    activeLeagues: List<League>,
    initialP1: Player? = null,
    initialP2: Player? = null,
    lockedLeague: League? = null,
    onSave: (Player, Player, List<SetScoreEntry>, League?, Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var p1 by remember { mutableStateOf(initialP1 ?: players.firstOrNull()) }
    var p2 by remember { mutableStateOf(initialP2 ?: players.firstOrNull { it.id != p1?.id }) }
    var selectedLeague by remember { mutableStateOf(lockedLeague) }
    var bestOf by remember { mutableIntStateOf(lockedLeague?.bestOfSets?.toInt() ?: 3) }
    var ptsPerSet by remember { mutableIntStateOf(lockedLeague?.pointsPerSet?.toInt() ?: 11) }
    val setEntries = remember { mutableStateListOf(Pair("11", "7"), Pair("11", "8")) }
    var pickingSlot by remember { mutableStateOf<Int?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registro Rápido de Resultado", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { if (lockedLeague == null) pickingSlot = 1 },
                        enabled = lockedLeague == null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(p1?.name ?: "Jugador 1", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { if (lockedLeague == null) pickingSlot = 2 },
                        enabled = lockedLeague == null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(p2?.name ?: "Jugador 2", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (lockedLeague == null && activeLeagues.isNotEmpty()) {
                    Text("Asociar a:", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedLeague == null,
                            onClick = { selectedLeague = null },
                            label = { Text("Individual") }
                        )
                        activeLeagues.take(2).forEach { lg ->
                            FilterChip(
                                selected = selectedLeague?.id == lg.id,
                                onClick = {
                                    selectedLeague = lg
                                    bestOf = lg.bestOfSets.toInt()
                                    ptsPerSet = lg.pointsPerSet.toInt()
                                },
                                label = { Text(lg.name, maxLines = 1) }
                            )
                        }
                    }
                }

                Text("Marcador por sets:", style = MaterialTheme.typography.labelLarge)
                setEntries.forEachIndexed { idx, pair ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Set ${idx + 1}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(44.dp))
                        OutlinedTextField(
                            value = pair.first,
                            onValueChange = { v ->
                                setEntries[idx] = pair.copy(first = v.filter { it.isDigit() }.take(2))
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Text("-", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = pair.second,
                            onValueChange = { v ->
                                setEntries[idx] = pair.copy(second = v.filter { it.isDigit() }.take(2))
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (setEntries.size < 7) {
                        TextButton(onClick = { setEntries.add(Pair("11", "9")) }) {
                            Text("+ Añadir Set")
                        }
                    }
                    if (setEntries.size > 1) {
                        TextButton(onClick = { setEntries.removeAt(setEntries.lastIndex) }) {
                            Text("Quitar último")
                        }
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val fp1 = p1
                    val fp2 = p2
                    if (fp1 == null || fp2 == null || fp1.id == fp2.id) {
                        validationError = "Elige dos jugadores distintos."
                        return@Button
                    }
                    val parsed = setEntries.mapNotNull { (a, b) ->
                        val p1v = a.toIntOrNull()
                        val p2v = b.toIntOrNull()
                        if (p1v == null || p2v == null || p1v == p2v) null
                        else SetScoreEntry(p1v, p2v)
                    }
                    if (parsed.size != setEntries.size || parsed.isEmpty()) {
                        validationError = "Cada set debe tener puntajes válidos y distintos."
                        return@Button
                    }
                    val s1 = parsed.count { it.p1Points > it.p2Points }
                    val s2 = parsed.count { it.p2Points > it.p1Points }
                    if (s1 == s2) {
                        validationError = "El partido no puede terminar empatado en sets."
                        return@Button
                    }
                    onSave(fp1, fp2, parsed, selectedLeague, bestOf, ptsPerSet)
                },
                modifier = Modifier.testTag("confirm_quick_record_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )

    if (pickingSlot != null) {
        val exclude = if (pickingSlot == 1) p2?.id else p1?.id
        PlayerPickerDialog(
            title = if (pickingSlot == 1) "Jugador 1" else "Jugador 2",
            players = players.filter { it.id != exclude },
            onSelect = { chosen ->
                if (pickingSlot == 1) p1 = chosen else p2 = chosen
                pickingSlot = null
            },
            onDismiss = { pickingSlot = null }
        )
    }
}
