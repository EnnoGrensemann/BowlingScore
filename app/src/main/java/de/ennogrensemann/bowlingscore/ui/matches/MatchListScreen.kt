package de.ennogrensemann.bowlingscore.ui.matches

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchListScreen(
    viewModel: MatchListViewModel,
    onMatchClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }
    var showCreateTrainingDialog by remember { mutableStateOf(false) }
    var showTypeChooser by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }

    val dateFormatter = remember { SimpleDateFormat("dd. MMM yyyy", Locale.GERMANY) }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Column {
                        Text(
                            text = "BowlingScore",
                            fontWeight = FontWeight.Bold
                        )
                        val league = if (state.selectedSeason != "ALLE" && state.selectedSeason != "TRAINING") {
                            state.settings.leagueClassForSeason(state.selectedSeason)
                        } else ""
                        if (league.isNotBlank()) {
                            Text(
                                text = "Saison ${state.selectedSeason} • $league",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = {
                        showSearch = !showSearch
                        if (!showSearch) viewModel.onSearchQueryChange("")
                    }) {
                        Icon(
                            imageVector = if (showSearch) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "Suchen"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            Box {
                FloatingActionButton(
                    onClick = { showTypeChooser = true },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Neu anlegen")
                }
                androidx.compose.material3.DropdownMenu(
                    expanded = showTypeChooser,
                    onDismissRequest = { showTypeChooser = false }
                ) {
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Ligaspiel (Saison)") },
                        onClick = {
                            showTypeChooser = false
                            showCreateDialog = true
                        }
                    )
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Training (Freies Spiel)") },
                        onClick = {
                            showTypeChooser = false
                            showCreateTrainingDialog = true
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.availableSeasons.forEach { season ->
                    FilterChip(
                        selected = state.selectedSeason == season,
                        onClick = { viewModel.onSelectSeason(season) },
                        label = { Text("Saison $season") }
                    )
                }
                FilterChip(
                    selected = state.selectedSeason == "TRAINING",
                    onClick = { viewModel.onSelectSeason("TRAINING") },
                    label = { Text("Training") }
                )
                FilterChip(
                    selected = state.selectedSeason == "ALLE",
                    onClick = { viewModel.onSelectSeason("ALLE") },
                    label = { Text("Alle") }
                )
            }

            if (showSearch) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::onSearchQueryChange,
                    placeholder = { Text("Gegnerteam suchen…") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            if (state.matches.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SportsScore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Noch keine Spieltage",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tippe auf + um einen neuen Spieltag anzulegen, oder importiere ein Google Sheet unter Einstellungen → Export & Backup.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val grouped = state.matches.groupBy { dateFormatter.format(Date(it.dateMillis)) }
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    grouped.forEach { (dateLabel, dayMatches) ->
                        item(key = "header_$dateLabel") {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                            )
                        }
                        items(dayMatches, key = { it.matchId }) { item ->
                            MatchDayCard(
                                item = item,
                                onClick = { onMatchClick(item.matchId) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateMatchDialog(
            rosterPlayers = state.rosterPlayers,
            knownOpponents = state.knownOpponents,
            onDismiss = { showCreateDialog = false },
            onConfirm = { dateMillis, opponent, lane, players ->
                showCreateDialog = false
                viewModel.createMatchDay(
                    dateMillis = dateMillis,
                    opponentTeam = opponent,
                    lane = lane,
                    ownPlayerNames = players,
                    onCreated = onMatchClick
                )
            }
        )
    }

    if (showCreateTrainingDialog) {
        CreateTrainingDialog(
            rosterPlayers = state.rosterPlayers,
            onDismiss = { showCreateTrainingDialog = false },
            onConfirm = { dateMillis, title, lane, gameCount, players ->
                showCreateTrainingDialog = false
                viewModel.createTrainingSession(
                    dateMillis = dateMillis,
                    title = title,
                    lane = lane,
                    gameCount = gameCount,
                    playerNames = players,
                    onCreated = onMatchClick
                )
            }
        )
    }
}

@Composable
private fun MatchDayCard(
    item: MatchListItemUi,
    onClick: () -> Unit
) {
    val calc = item.calculation
    val isWin = calc.isMatchEvaluated && calc.ownTotalPoints > calc.oppTotalPoints
    val isLoss = calc.isMatchEvaluated && calc.ownTotalPoints < calc.oppTotalPoints

    val badgeContainer = when {
        item.isTraining -> MaterialTheme.colorScheme.secondaryContainer
        !calc.isMatchEvaluated -> MaterialTheme.colorScheme.surfaceVariant
        isWin -> MaterialTheme.colorScheme.primaryContainer
        isLoss -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val badgeContent = when {
        item.isTraining -> MaterialTheme.colorScheme.onSecondaryContainer
        !calc.isMatchEvaluated -> MaterialTheme.colorScheme.onSurfaceVariant
        isWin -> MaterialTheme.colorScheme.onPrimaryContainer
        isLoss -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onTertiaryContainer
    }

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (item.isTraining) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "B${item.lane}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (item.isTraining) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.opponentTeam,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when {
                        item.isTraining -> "${item.trainingPlayerCount} Spieler • ${item.trainingGameCount} Spiele • ${item.trainingTotalPins} Pins"
                        item.opponentAbsent -> "Gegner nicht angetreten • ${calc.ownTotalPins} Pins"
                        calc.isMatchEvaluated -> "Pins: ${calc.ownTotalPins} : ${calc.oppTotalPins}"
                        else -> "Noch keine Ergebnisse"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                color = badgeContainer,
                shape = MaterialTheme.shapes.medium
            ) {
                Text(
                    text = if (item.isTraining) "Training" else "${calc.ownTotalPoints} : ${calc.oppTotalPoints}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeContent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}
