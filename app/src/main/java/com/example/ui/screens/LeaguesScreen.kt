package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.StatsEngine
import com.example.model.League
import com.example.model.LeagueFixture
import com.example.model.LeagueFormat
import com.example.model.LeagueStandingRow
import com.example.model.LeagueStatus
import com.example.model.PingPongMatch
import com.example.model.Player
import com.example.model.SetScoreEntry
import com.example.ui.components.EmptyArenaCard
import com.example.ui.components.MatchSummaryCard
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.RankBadge
import com.example.ui.theme.LocalPingPongColors

@Composable
fun LeaguesScreen(
    currentUserId: String,
    leagues: List<League>,
    players: List<Player>,
    matches: List<PingPongMatch>,
    onCreateLeague: (String, LeagueFormat, Int, Int, List<String>) -> Unit,
    onJoinLeague: (League) -> Unit,
    onOpenLeague: (String) -> Unit,
    onOpenParticipants: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (players.size >= 2) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("create_league_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Nueva liga")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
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
                    Column {
                        Text(
                            text = "Ligas y Torneos",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Ligas compartidas en vivo: únete o crea una nueva",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (players.size < 2) {
                    item {
                        EmptyArenaCard(
                            title = "Faltan participantes",
                            subtitle = "Necesitas al menos 2 jugadores en el club (pueden ser perfiles o invitados) para crear una liga.",
                            actionLabel = "Gestionar Jugadores",
                            onAction = onOpenParticipants
                        )
                    }
                } else if (leagues.isEmpty()) {
                    item {
                        EmptyArenaCard(
                            title = "Sin ligas creadas",
                            subtitle = "Organiza una liga todos contra todos, ida y vuelta o liga abierta para todo el club.",
                            actionLabel = "Crear Primera Liga",
                            onAction = { showCreateDialog = true }
                        )
                    }
                } else {
                    items(leagues, key = { it.id }) { league ->
                        val leagueMatches = matches.filter { it.leagueId == league.id }
                        val canJoin = league.statusEnum() == LeagueStatus.ACTIVE &&
                            !league.participantIds.contains(currentUserId) &&
                            league.participantIds.size < 32
                        LeagueCard(
                            league = league,
                            playedCount = leagueMatches.size,
                            canJoin = canJoin,
                            onJoin = { onJoinLeague(league) },
                            onClick = { onOpenLeague(league.id) }
                        )
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    if (showCreateDialog) {
        CreateLeagueDialog(
            players = players.filter { it.active },
            onCreate = { name, format, bestOf, pts, ids ->
                onCreateLeague(name, format, bestOf, pts, ids)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }
}

@Composable
private fun LeagueCard(
    league: League,
    playedCount: Int,
    canJoin: Boolean,
    onJoin: () -> Unit,
    onClick: () -> Unit
) {
    val pingPongColors = LocalPingPongColors.current
    val isActive = league.statusEnum() == LeagueStatus.ACTIVE

    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .testTag("league_card_${league.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            if (isActive) pingPongColors.goldLeader.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = if (isActive) pingPongColors.goldLeader else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = league.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = if (isActive) pingPongColors.winPositive.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = league.statusEnum().label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isActive) pingPongColors.winPositive else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${league.formatEnum().label} • ${league.participantIds.size} jugadores • $playedCount partidos",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Mejor de ${league.bestOfSets} sets • ${league.pointsPerSet} pts",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (canJoin) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onJoin,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("join_league_${league.id}")
                ) {
                    Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Unirme con mi perfil")
                }
            }
        }
    }
}

@Composable
fun LeagueDetailScreen(
    currentUserId: String,
    league: League,
    players: List<Player>,
    matches: List<PingPongMatch>,
    onBack: () -> Unit,
    onJoinLeague: (League) -> Unit,
    onPlayFixtureLive: (Player, Player, League) -> Unit,
    onQuickRecordFixture: (Player, Player, List<SetScoreEntry>, League) -> Unit,
    onCompleteLeague: (String) -> Unit,
    onDeleteLeague: (String) -> Unit,
    onDeleteMatch: (String) -> Unit,
    onPlayerClick: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var quickRecordPair by remember { mutableStateOf<Pair<Player, Player>?>(null) }

    val standings = remember(league, players, matches) {
        StatsEngine.computeLeagueStandings(league, players, matches)
    }
    val fixtures = remember(league, players, matches) {
        StatsEngine.generateRoundRobinFixtures(league, players, matches)
    }
    val leagueMatches = remember(league, matches) {
        matches.filter { it.leagueId == league.id }.sortedByDescending { it.playedAtEpochMs }
    }
    val isActive = league.statusEnum() == LeagueStatus.ACTIVE
    val isOrganizer = league.ownerUid == currentUserId
    val canJoin = isActive && !league.participantIds.contains(currentUserId) && league.participantIds.size < 32

    val tabs = if (league.formatEnum() == LeagueFormat.OPEN) {
        listOf("Tabla", "Partidos (${leagueMatches.size})")
    } else {
        listOf("Tabla", "Jornadas (${fixtures.count { it.completedMatch == null }} pend.)", "Historial")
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("league_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                    Column {
                        Text(
                            text = league.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${league.formatEnum().label} • Mejor de ${league.bestOfSets}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    if (canJoin) {
                        Button(
                            onClick = { onJoinLeague(league) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            Text("Unirme")
                        }
                    }
                    if (isOrganizer && isActive) {
                        IconButton(
                            onClick = { onCompleteLeague(league.id) },
                            modifier = Modifier.testTag("complete_league_button")
                        ) {
                            Icon(
                                Icons.Filled.Flag,
                                contentDescription = "Finalizar liga",
                                tint = LocalPingPongColors.current.goldLeader
                            )
                        }
                    }
                    if (isOrganizer) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("delete_league_button")
                        ) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Eliminar liga",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }

            when {
                selectedTab == 0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Text(
                                text = "2 pts por victoria • 1 pt por partido jugado",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(standings, key = { it.player.id }) { row ->
                            LeagueStandingItem(
                                row = row,
                                onClick = { onPlayerClick(row.player.id) }
                            )
                        }
                    }
                }
                selectedTab == 1 && league.formatEnum() != LeagueFormat.OPEN -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(fixtures, key = { "${it.roundNumber}_${it.player1.id}_${it.player2.id}" }) { fixture ->
                            FixtureCard(
                                fixture = fixture,
                                canPlay = isActive,
                                onPlayLive = { onPlayFixtureLive(fixture.player1, fixture.player2, league) },
                                onQuickRecord = { quickRecordPair = fixture.player1 to fixture.player2 }
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (leagueMatches.isEmpty()) {
                            item {
                                Text(
                                    text = "Aún no hay partidos jugados en esta liga.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 24.dp)
                                )
                            }
                        } else {
                            items(leagueMatches, key = { it.id }) { match ->
                                MatchSummaryCard(
                                    match = match,
                                    onDelete = if (match.createdByUid == currentUserId) {
                                        { onDeleteMatch(match.id) }
                                    } else null
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminar Liga") },
            text = { Text("¿Eliminar \"${league.name}\"? Los partidos ya jugados permanecerán en el historial general.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteLeague(league.id)
                    }
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") }
            }
        )
    }

    if (quickRecordPair != null) {
        val (fp1, fp2) = quickRecordPair!!
        QuickRecordMatchDialog(
            players = players,
            activeLeagues = listOf(league),
            initialP1 = fp1,
            initialP2 = fp2,
            lockedLeague = league,
            onSave = { p1, p2, sets, _, _, _ ->
                onQuickRecordFixture(p1, p2, sets, league)
                quickRecordPair = null
            },
            onDismiss = { quickRecordPair = null }
        )
    }
}

@Composable
private fun LeagueStandingItem(
    row: LeagueStandingRow,
    onClick: () -> Unit
) {
    val pingPongColors = LocalPingPongColors.current
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RankBadge(rank = row.position)
            PlayerAvatar(name = row.player.name, colorIndex = row.player.colorIndex.toInt(), size = 38.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.player.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "PJ ${row.played} • ${row.wins}G-${row.losses}P • Sets ${row.setsWon}-${row.setsLost}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${row.leaguePoints} pts",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = pingPongColors.goldLeader
                )
                Text(
                    text = "Dif. pts ${if (row.pointDiff >= 0) "+${row.pointDiff}" else row.pointDiff}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FixtureCard(
    fixture: LeagueFixture,
    canPlay: Boolean,
    onPlayLive: () -> Unit,
    onQuickRecord: () -> Unit
) {
    val done = fixture.completedMatch
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "JORNADA ${fixture.roundNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (done != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = "Completado",
                            tint = LocalPingPongColors.current.winPositive,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${done.player1Sets} - ${done.player2Sets}",
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalPingPongColors.current.winPositive
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = "${fixture.player1.name}  vs  ${fixture.player2.name}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (done != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Sets: ${done.setScores.joinToString(" • ")}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (canPlay) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onPlayLive,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Jugar")
                    }
                    OutlinedButton(
                        onClick = onQuickRecord,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Anotar")
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateLeagueDialog(
    players: List<Player>,
    onCreate: (String, LeagueFormat, Int, Int, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var format by remember { mutableStateOf(LeagueFormat.SINGLE_ROUND_ROBIN) }
    var bestOf by remember { mutableIntStateOf(3) }
    var ptsPerSet by remember { mutableIntStateOf(11) }
    val selectedIds = remember { mutableStateListOf<String>().apply { addAll(players.map { it.id }) } }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva Liga", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Nombre de la liga") },
                    placeholder = { Text("Ej. Liga Viernes") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("league_name_input")
                )

                Text("Formato:", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LeagueFormat.entries.forEach { f ->
                        FilterChip(
                            selected = format == f,
                            onClick = { format = f },
                            label = { Text(f.label) }
                        )
                    }
                }

                Text("Sets (Mejor de):", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 3, 5).forEach { count ->
                        FilterChip(
                            selected = bestOf == count,
                            onClick = { bestOf = count },
                            label = { Text("$count") }
                        )
                    }
                }

                Text("Puntos por set:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(11, 21).forEach { pts ->
                        FilterChip(
                            selected = ptsPerSet == pts,
                            onClick = { ptsPerSet = pts },
                            label = { Text("$pts") }
                        )
                    }
                }

                Text("Participantes (${selectedIds.size} seleccionados):", style = MaterialTheme.typography.labelLarge)
                players.forEach { p ->
                    val checked = selectedIds.contains(p.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (checked) selectedIds.remove(p.id) else selectedIds.add(p.id)
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                if (isChecked) {
                                    if (!selectedIds.contains(p.id)) selectedIds.add(p.id)
                                } else {
                                    selectedIds.remove(p.id)
                                }
                            }
                        )
                        Text(p.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }

                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = name.trim()
                    if (clean.isEmpty()) {
                        errorText = "Escribe un nombre para la liga."
                        return@Button
                    }
                    if (selectedIds.size < 2) {
                        errorText = "Selecciona al menos 2 participantes."
                        return@Button
                    }
                    onCreate(clean, format, bestOf, ptsPerSet, selectedIds.toList())
                },
                modifier = Modifier.testTag("confirm_create_league_button")
            ) {
                Text("Crear Liga")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
