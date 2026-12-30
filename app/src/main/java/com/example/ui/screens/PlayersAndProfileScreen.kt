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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.PingPongMatch
import com.example.model.Player
import com.example.model.PlayerStats
import com.example.model.ProfileType
import com.example.ui.components.EloTrendLineChart
import com.example.ui.components.EmptyArenaCard
import com.example.ui.components.FormDotRow
import com.example.ui.components.MatchSummaryCard
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.PointDiffBarChart
import com.example.ui.components.RankBadge
import com.example.ui.components.WinSetDonutChart
import com.example.ui.theme.LocalPingPongColors
import com.example.ui.theme.PlayerAvatarColors
import kotlin.math.roundToInt

@Composable
fun PlayersScreen(
    currentUserId: String,
    players: List<Player>,
    playerStats: List<PlayerStats>,
    onBack: () -> Unit,
    onAddGuestPlayer: (String, String, String, Int) -> Unit,
    onBulkAddGuests: (String) -> Unit,
    onUpdatePlayer: (String, String, String, String, Int) -> Unit,
    onToggleActive: (Player) -> Unit,
    onDeletePlayer: (String) -> Unit,
    onPlayerClick: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var showAddDialog by remember { mutableStateOf(false) }
    var showBulkDialog by remember { mutableStateOf(false) }
    var editingPlayer by remember { mutableStateOf<Player?>(null) }
    var deletingPlayer by remember { mutableStateOf<Player?>(null) }
    val statsById = remember(playerStats) { playerStats.associateBy { it.player.id } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_player_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Agregar invitado")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("players_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                        }
                        Column {
                            Text(
                                text = "Jugadores del Club",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "${players.size} perfiles compartidos",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showBulkDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("bulk_add_players_button")
                    ) {
                        Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Importar invitados")
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (players.isEmpty()) {
                        item {
                            EmptyArenaCard(
                                title = "Lista de participantes vacía",
                                subtitle = "Agrega invitados o espera a que otros usuarios creen su perfil en el club.",
                                actionLabel = "Importar Nombres",
                                onAction = { showBulkDialog = true }
                            )
                        }
                    } else {
                        items(players, key = { it.id }) { player ->
                            val stats = statsById[player.id]
                            val isMine = player.ownerUid == currentUserId
                            val isMySelf = player.id == currentUserId
                            val badgeLabel = when {
                                isMySelf -> "TÚ"
                                player.profileTypeEnum() == ProfileType.SELF -> "PERFIL"
                                else -> "INVITADO"
                            }
                            Surface(
                                onClick = { onPlayerClick(player.id) },
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = if (isMySelf) 1.5.dp else 1.dp,
                                        color = if (isMySelf) LocalPingPongColors.current.player2Accent.copy(alpha = 0.7f)
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .testTag("player_item_${player.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    PlayerAvatar(
                                        name = player.name,
                                        colorIndex = player.colorIndex.toInt(),
                                        size = 44.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = player.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                color = if (isMySelf) {
                                                    LocalPingPongColors.current.player2Accent.copy(alpha = 0.2f)
                                                } else if (player.profileTypeEnum() == ProfileType.SELF) {
                                                    LocalPingPongColors.current.goldLeader.copy(alpha = 0.16f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                                },
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = badgeLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isMySelf) {
                                                        LocalPingPongColors.current.player2Accent
                                                    } else if (player.profileTypeEnum() == ProfileType.SELF) {
                                                        LocalPingPongColors.current.goldLeader
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        val nick = if (player.nickname.isNotBlank()) "${player.nickname} • " else ""
                                        Text(
                                            text = "${nick}ELO ${stats?.elo ?: 1000} • ${stats?.matchesPlayed ?: 0} PJ",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isMine) {
                                        Switch(
                                            checked = player.active,
                                            onCheckedChange = { onToggleActive(player) }
                                        )
                                        IconButton(onClick = { editingPlayer = player }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Editar jugador")
                                        }
                                        if (!isMySelf) {
                                            IconButton(onClick = { deletingPlayer = player }) {
                                                Icon(
                                                    Icons.Filled.DeleteOutline,
                                                    contentDescription = "Eliminar jugador",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }

    if (showAddDialog) {
        PlayerEditorDialog(
            title = "Nuevo Invitado",
            initialName = "",
            initialNick = "",
            initialStyle = "",
            initialColor = players.size % PlayerAvatarColors.size,
            onSave = { name, nick, style, color ->
                onAddGuestPlayer(name, nick, style, color)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    if (editingPlayer != null) {
        val target = editingPlayer!!
        PlayerEditorDialog(
            title = if (target.id == currentUserId) "Editar Mi Perfil" else "Editar Invitado",
            initialName = target.name,
            initialNick = target.nickname,
            initialStyle = target.playStyle,
            initialColor = target.colorIndex.toInt(),
            onSave = { name, nick, style, color ->
                onUpdatePlayer(target.id, name, nick, style, color)
                editingPlayer = null
            },
            onDismiss = { editingPlayer = null }
        )
    }

    if (showBulkDialog) {
        BulkAddPlayersDialog(
            onImport = { raw ->
                onBulkAddGuests(raw)
                showBulkDialog = false
            },
            onDismiss = { showBulkDialog = false }
        )
    }

    if (deletingPlayer != null) {
        val target = deletingPlayer!!
        AlertDialog(
            onDismissRequest = { deletingPlayer = null },
            title = { Text("Eliminar Invitado") },
            text = { Text("¿Eliminar a ${target.name} de la lista compartida?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePlayer(target.id)
                        deletingPlayer = null
                    }
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { deletingPlayer = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
fun PlayerDetailScreen(
    currentUserId: String,
    stats: PlayerStats,
    allMatches: List<PingPongMatch>,
    onUpdateProfile: (String, String, String, String, Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val pingPongColors = LocalPingPongColors.current
    val isOwner = stats.player.ownerUid == currentUserId
    var showEditDialog by remember { mutableStateOf(false) }

    val playerMatches = remember(stats.player.id, allMatches) {
        allMatches.filter {
            it.player1Id == stats.player.id || it.player2Id == stats.player.id
        }.sortedByDescending { it.playedAtEpochMs }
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("player_detail_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                    PlayerAvatar(
                        name = stats.player.name,
                        colorIndex = stats.player.colorIndex.toInt(),
                        size = 54.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stats.player.name,
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RankBadge(rank = stats.rank)
                            Text(
                                text = "Rating ${stats.elo} (Máx ${stats.peakElo})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = pingPongColors.player2Accent
                            )
                        }
                        if (stats.player.playStyle.isNotBlank() || stats.player.nickname.isNotBlank()) {
                            val meta = listOfNotNull(
                                stats.player.nickname.takeIf { it.isNotBlank() }?.let { "\"$it\"" },
                                stats.player.playStyle.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (isOwner) {
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("edit_own_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Editar perfil"
                            )
                        }
                    }
                }
            }

            // KPI Grid (2 rows of 3)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiStatTile("Partidos", "${stats.matchesPlayed}", "${stats.wins}G - ${stats.losses}P", Modifier.weight(1f))
                        KpiStatTile(
                            "Efectividad",
                            "${(stats.winRate * 100).roundToInt()}%",
                            "Racha: ${if (stats.currentStreak >= 0) "+${stats.currentStreak}" else stats.currentStreak}",
                            Modifier.weight(1f)
                        )
                        KpiStatTile(
                            "Mejor Racha",
                            "${stats.bestWinStreak}",
                            "Victorias seguidas",
                            Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiStatTile(
                            "Dif. Sets",
                            if (stats.setDiff >= 0) "+${stats.setDiff}" else "${stats.setDiff}",
                            "${stats.setsWon}G / ${stats.setsLost}P",
                            Modifier.weight(1f)
                        )
                        KpiStatTile(
                            "Dif. Puntos",
                            if (stats.pointDiff >= 0) "+${stats.pointDiff}" else "${stats.pointDiff}",
                            "${stats.pointsFor} - ${stats.pointsAgainst}",
                            Modifier.weight(1f)
                        )
                        KpiStatTile(
                            "Deuce (10+)",
                            "${stats.deuceSetsWon}/${stats.deuceSetsPlayed}",
                            "Sets ajustados",
                            Modifier.weight(1f)
                        )
                    }
                }
            }

            // Form Strip
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Forma reciente",
                            style = MaterialTheme.typography.titleMedium
                        )
                        FormDotRow(recentForm = stats.recentForm)
                    }
                }
            }

            item { EloTrendLineChart(points = stats.eloHistory) }
            item { PointDiffBarChart(diffs = stats.recentPointDiffs) }
            item {
                WinSetDonutChart(
                    wins = stats.wins,
                    losses = stats.losses,
                    setsWon = stats.setsWon,
                    setsLost = stats.setsLost
                )
            }

            if (stats.opponentBreakdowns.isNotEmpty()) {
                item {
                    Text(
                        text = "Balance contra Rivales",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(stats.opponentBreakdowns, key = { it.opponentId }) { opp ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PlayerAvatar(
                                name = opp.opponentName,
                                colorIndex = opp.opponentColorIndex,
                                size = 38.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(opp.opponentName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${opp.played} partidos • Sets ${opp.setsWon}-${opp.setsLost}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${opp.wins}G - ${opp.losses}P",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (opp.wins >= opp.losses) pingPongColors.winPositive else pingPongColors.lossNegative
                            )
                        }
                    }
                }
            }

            if (playerMatches.isNotEmpty()) {
                item {
                    Text(
                        text = "Historial de ${stats.player.name}",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(playerMatches, key = { it.id }) { m ->
                    MatchSummaryCard(match = m)
                }
            }
        }
    }

    if (showEditDialog) {
        PlayerEditorDialog(
            title = "Editar Mi Perfil",
            initialName = stats.player.name,
            initialNick = stats.player.nickname,
            initialStyle = stats.player.playStyle,
            initialColor = stats.player.colorIndex.toInt(),
            onSave = { name, nick, style, color ->
                onUpdateProfile(stats.player.id, name, nick, style, color)
                showEditDialog = false
            },
            onDismiss = { showEditDialog = false }
        )
    }
}

@Composable
private fun KpiStatTile(
    label: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PlayerEditorDialog(
    title: String,
    initialName: String,
    initialNick: String,
    initialStyle: String,
    initialColor: Int,
    onSave: (String, String, String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var nick by remember { mutableStateOf(initialNick) }
    var style by remember { mutableStateOf(initialStyle) }
    var colorIdx by remember { mutableIntStateOf(initialColor.coerceIn(0, PlayerAvatarColors.lastIndex)) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Nombre del participante") },
                    placeholder = { Text("Ej. Sofía Méndez") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_name_input")
                )
                OutlinedTextField(
                    value = nick,
                    onValueChange = { nick = it.take(30) },
                    label = { Text("Apodo (opcional)") },
                    placeholder = { Text("Ej. TopSpin") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = style,
                    onValueChange = { style = it.take(40) },
                    label = { Text("Estilo de juego (opcional)") },
                    placeholder = { Text("Ej. Diestro • Ofensivo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Color de ficha:", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    PlayerAvatarColors.forEachIndexed { idx, color ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (idx == colorIdx) 2.5.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape
                                )
                                .clickable { colorIdx = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            if (idx == colorIdx) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = "Color seleccionado",
                                    tint = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                if (err != null) {
                    Text(err.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = name.trim()
                    if (clean.isEmpty()) {
                        err = "Escribe el nombre del participante."
                        return@Button
                    }
                    onSave(clean, nick.trim(), style.trim(), colorIdx)
                },
                modifier = Modifier.testTag("save_player_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun BulkAddPlayersDialog(
    onImport: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var rawText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Importar Invitados") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Agrega invitados sin cuenta separados por comas o líneas; todos los verán en el club:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Nombres") },
                    placeholder = { Text("Ana, Carlos, Mateo, Lucía") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bulk_players_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(rawText) },
                enabled = rawText.isNotBlank(),
                modifier = Modifier.testTag("confirm_bulk_players_button")
            ) {
                Text("Agregar Todos")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
