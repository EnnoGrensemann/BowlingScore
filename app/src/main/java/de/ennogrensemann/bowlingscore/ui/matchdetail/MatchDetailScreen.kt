package de.ennogrensemann.bowlingscore.ui.matchdetail

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ennogrensemann.bowlingscore.data.local.MatchDayWithScores
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerScoreEntity
import de.ennogrensemann.bowlingscore.domain.MatchCalculation
import de.ennogrensemann.bowlingscore.domain.RoundCalculation
import de.ennogrensemann.bowlingscore.export.SpielberichtExporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchDetailScreen(
    viewModel: MatchDetailViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0,1,2 = Runde 1..3, 3 = Spielbericht
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }

    val match = state.match
    val calc = state.calculation
    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY) }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                title = {
                    Column {
                        Text(
                            text = match?.matchDay?.opponentTeam ?: "Spieltag",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (match != null) {
                            Text(
                                text = "${dateFormat.format(Date(match.matchDay.dateMillis))} • Bahn ${match.matchDay.lane}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                actions = {
                    if (match != null) {
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Spieltag bearbeiten")
                        }
                        IconButton(onClick = { SpielberichtExporter.shareText(context, match) }) {
                            Icon(Icons.Default.Share, contentDescription = "Text teilen")
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Löschen")
                        }
                    }
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        if (match == null || calc == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Spieltag nicht gefunden.")
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (match.matchDay.isTraining) {
                val gameCount = match.matchDay.trainingGameCount.coerceIn(1, 10)
                val totalTrainingPins = state.ownScores.sumOf { it.totalForGames(gameCount) }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Training • $gameCount Spiele",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${state.ownScores.size} Spieler",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondary,
                            shape = MaterialTheme.shapes.large
                        ) {
                            Text(
                                text = "$totalTrainingPins Pins",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                val safeTab = selectedTab.coerceIn(0, gameCount)
                val tabs = (1..gameCount).map { "Spiel $it" } + "Übersicht"
                androidx.compose.material3.PrimaryScrollableTabRow(
                    selectedTabIndex = safeTab,
                    edgePadding = 8.dp
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = safeTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(title, maxLines = 1) }
                        )
                    }
                }

                if (safeTab < gameCount) {
                    val roundNumber = safeTab + 1
                    TrainingRoundEntryContent(
                        roundNumber = roundNumber,
                        scores = state.ownScores,
                        onScoreChange = { score, value ->
                            viewModel.updateRoundScore(score, roundNumber, value)
                        }
                    )
                } else {
                    TrainingSummaryContent(
                        gameCount = gameCount,
                        scores = state.ownScores,
                        onShareWhatsApp = { SpielberichtExporter.shareText(context, match) }
                    )
                }
            } else {
                LiveScoreboardBanner(
                    ownTeam = match.matchDay.ownTeamName,
                    oppTeam = match.matchDay.opponentTeam,
                    calc = calc
                )

                Surface(
                    color = if (match.matchDay.opponentAbsent) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Gegner nicht angetreten",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Eigene Ergebnisse zählen weiter (Wertung 8:0)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        androidx.compose.material3.Switch(
                            checked = match.matchDay.opponentAbsent,
                            onCheckedChange = viewModel::setOpponentAbsent
                        )
                    }
                }

                val safeTab = selectedTab.coerceIn(0, 3)
                val tabs = listOf("Runde 1", "Runde 2", "Runde 3", "Spielbericht")
                PrimaryTabRow(selectedTabIndex = safeTab) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = safeTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(title, maxLines = 1) }
                        )
                    }
                }

                if (safeTab in 0..2) {
                    val roundNumber = safeTab + 1
                    val roundCalc = calc.rounds[safeTab]
                    RoundEntryContent(
                        roundNumber = roundNumber,
                        roundCalc = roundCalc,
                        ownTeamName = match.matchDay.ownTeamName,
                        oppTeamName = match.matchDay.opponentTeam,
                        opponentAbsent = match.matchDay.opponentAbsent,
                        ownScores = state.ownScores,
                        oppScores = state.oppScores,
                        onScoreChange = { score, value ->
                            viewModel.updateRoundScore(score, roundNumber, value)
                        }
                    )
                } else {
                    SpielberichtSummaryContent(
                        match = match,
                        ownScores = state.ownScores,
                        oppScores = state.oppScores,
                        calc = calc,
                        onSharePdf = { SpielberichtExporter.sharePdf(context, match) },
                        onShareWhatsApp = { SpielberichtExporter.shareText(context, match) }
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Spieltag löschen?") },
            text = { Text("Möchtest du diesen Eintrag und alle eingetragenen Ergebnisse wirklich löschen?") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    viewModel.deleteMatch(onBack)
                }) {
                    Text("Löschen", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Abbrechen")
                }
            }
        )
    }

    if (showEditDialog && match != null) {
        if (match.matchDay.isTraining) {
            de.ennogrensemann.bowlingscore.ui.matches.CreateTrainingDialog(
                rosterPlayers = state.rosterPlayers,
                dialogTitle = "Training bearbeiten",
                initialDateMillis = match.matchDay.dateMillis,
                initialTitle = match.matchDay.opponentTeam,
                initialLane = match.matchDay.lane,
                initialGameCount = match.matchDay.trainingGameCount,
                initialPlayerNames = state.ownScores.map { it.playerName },
                onDismiss = { showEditDialog = false },
                onConfirm = { dateMillis, title, lane, gameCount, players ->
                    showEditDialog = false
                    viewModel.updateTrainingDetails(dateMillis, title, lane, gameCount, players)
                }
            )
        } else {
            de.ennogrensemann.bowlingscore.ui.matches.CreateMatchDialog(
                rosterPlayers = state.rosterPlayers,
                knownOpponents = state.knownOpponents,
                dialogTitle = "Spieltag bearbeiten",
                initialDateMillis = match.matchDay.dateMillis,
                initialOpponentTeam = match.matchDay.opponentTeam,
                initialLane = match.matchDay.lane,
                initialPlayerNames = state.ownScores.map { it.playerName },
                onDismiss = { showEditDialog = false },
                onConfirm = { dateMillis, opponent, lane, players ->
                    showEditDialog = false
                    viewModel.updateMatchDetails(dateMillis, opponent, lane, players)
                }
            )
        }
    }
}

@Composable
private fun LiveScoreboardBanner(
    ownTeam: String,
    oppTeam: String,
    calc: MatchCalculation
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ownTeam,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = "${calc.ownTotalPins} Pins",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = MaterialTheme.shapes.large
            ) {
                Text(
                    text = "${calc.ownTotalPoints} : ${calc.oppTotalPoints}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = oppTeam,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = "${calc.oppTotalPins} Pins",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoundEntryContent(
    roundNumber: Int,
    roundCalc: RoundCalculation,
    ownTeamName: String,
    oppTeamName: String,
    opponentAbsent: Boolean,
    ownScores: List<PlayerScoreEntity>,
    oppScores: List<PlayerScoreEntity>,
    onScoreChange: (PlayerScoreEntity, Int?) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ElevatedCard(
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Runde $roundNumber",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${roundCalc.ownPins} : ${roundCalc.oppPins}  (${roundCalc.ownPoints}:${roundCalc.oppPoints} Pkt)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            Text(
                text = ownTeamName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(ownScores, key = { "own_${roundNumber}_${it.id}" }) { score ->
            val currentVal = when (roundNumber) {
                1 -> score.round1
                2 -> score.round2
                else -> score.round3
            }
            val isDropped = roundCalc.ownDroppedSlot == score.slotIndex
            PlayerRoundInputCard(
                label = score.playerName,
                value = currentVal,
                isDropped = isDropped,
                onValueChange = { onScoreChange(score, it) }
            )
        }

        if (opponentAbsent) {
            item {
                ElevatedCard(
                    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    )
                ) {
                    Text(
                        text = "$oppTeamName ist nicht angetreten – diese Runde wird automatisch mit 2:0 Punkten für euer Team gewertet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = oppTeamName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            items(oppScores, key = { "opp_${roundNumber}_${it.id}" }) { score ->
                val currentVal = when (roundNumber) {
                    1 -> score.round1
                    2 -> score.round2
                    else -> score.round3
                }
                val isDropped = roundCalc.oppDroppedSlot == score.slotIndex
                PlayerRoundInputCard(
                    label = score.playerName,
                    value = currentVal,
                    isDropped = isDropped,
                    onValueChange = { onScoreChange(score, it) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlayerRoundInputCard(
    label: String,
    value: Int?,
    isDropped: Boolean,
    onValueChange: (Int?) -> Unit
) {
    var text by remember(value) { mutableStateOf(value?.toString() ?: "") }
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()

    ElevatedCard(
        elevation = CardDefaults.elevatedCardElevation(
            defaultElevation = if (isDropped) 0.dp else 2.dp
        ),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (isDropped) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        modifier = Modifier.bringIntoViewRequester(bringIntoViewRequester)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (isDropped) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (isDropped) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                if (isDropped) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = "Streichergebnis",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = text,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() }.take(3)
                    text = filtered
                    onValueChange(filtered.toIntOrNull())
                },
                placeholder = { Text("0") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (isDropped) TextDecoration.LineThrough else TextDecoration.None
                ),
                modifier = Modifier
                    .width(96.dp)
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            scope.launch {
                                bringIntoViewRequester.bringIntoView()
                            }
                        }
                    }
            )
        }
    }
}

@Composable
private fun SpielberichtSummaryContent(
    match: MatchDayWithScores,
    ownScores: List<PlayerScoreEntity>,
    oppScores: List<PlayerScoreEntity>,
    calc: MatchCalculation,
    onSharePdf: () -> Unit,
    onShareWhatsApp: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSharePdf,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("PDF-Bericht")
                }
                FilledTonalButton(
                    onClick = onShareWhatsApp,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("WhatsApp-Text")
                }
            }
        }

        item {
            TeamReportCard(
                title = "Mannschaft 1: ${match.matchDay.ownTeamName}",
                players = ownScores,
                calc = calc,
                isOpponent = false
            )
        }

        item {
            TeamReportCard(
                title = "Mannschaft 2: ${match.matchDay.opponentTeam}",
                players = oppScores,
                calc = calc,
                isOpponent = true
            )
        }
    }
}

@Composable
private fun TeamReportCard(
    title: String,
    players: List<PlayerScoreEntity>,
    calc: MatchCalculation,
    isOpponent: Boolean
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Table Header
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Spieler", modifier = Modifier.weight(1.8f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text("1.", modifier = Modifier.weight(0.7f), textAlign = TextAlign.End, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text("2.", modifier = Modifier.weight(0.7f), textAlign = TextAlign.End, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text("3.", modifier = Modifier.weight(0.7f), textAlign = TextAlign.End, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text("Ges", modifier = Modifier.weight(0.9f), textAlign = TextAlign.End, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            players.forEach { p ->
                val d1 = (if (isOpponent) calc.rounds[0].oppDroppedSlot else calc.rounds[0].ownDroppedSlot) == p.slotIndex
                val d2 = (if (isOpponent) calc.rounds[1].oppDroppedSlot else calc.rounds[1].ownDroppedSlot) == p.slotIndex
                val d3 = (if (isOpponent) calc.rounds[2].oppDroppedSlot else calc.rounds[2].ownDroppedSlot) == p.slotIndex
                val pTotal = (p.round1 ?: 0) + (p.round2 ?: 0) + (p.round3 ?: 0)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(p.playerName, modifier = Modifier.weight(1.8f), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    ScoreCell(p.round1, d1, Modifier.weight(0.7f))
                    ScoreCell(p.round2, d2, Modifier.weight(0.7f))
                    ScoreCell(p.round3, d3, Modifier.weight(0.7f))
                    Text(
                        text = if (pTotal > 0) pTotal.toString() else "-",
                        modifier = Modifier.weight(0.9f),
                        textAlign = TextAlign.End,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            // Pins row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(vertical = 4.dp)
            ) {
                Text("Pins (gew.)", modifier = Modifier.weight(1.8f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                calc.rounds.forEach { r ->
                    val pins = if (isOpponent) r.oppPins else r.ownPins
                    Text(pins.toString(), modifier = Modifier.weight(0.7f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
                val totalPins = if (isOpponent) calc.oppTotalPins else calc.ownTotalPins
                Text(totalPins.toString(), modifier = Modifier.weight(0.9f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }

            // Points row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Text("Punkte", modifier = Modifier.weight(1.8f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                calc.rounds.forEach { r ->
                    val pts = if (isOpponent) r.oppPoints else r.ownPoints
                    Text(pts.toString(), modifier = Modifier.weight(0.7f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                val totalPts = if (isOpponent) calc.oppTotalPoints else calc.ownTotalPoints
                Text(totalPts.toString(), modifier = Modifier.weight(0.9f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun ScoreCell(value: Int?, isDropped: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = value?.toString() ?: "-",
        modifier = modifier,
        textAlign = TextAlign.End,
        style = MaterialTheme.typography.bodyMedium,
        textDecoration = if (isDropped) TextDecoration.LineThrough else TextDecoration.None,
        color = if (isDropped) Color.Gray else MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun TrainingRoundEntryContent(
    roundNumber: Int,
    scores: List<PlayerScoreEntity>,
    onScoreChange: (PlayerScoreEntity, Int?) -> Unit
) {
    val roundTotal = scores.sumOf { it.getRoundScore(roundNumber) ?: 0 }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ElevatedCard(
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Spiel $roundNumber",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$roundTotal Pins",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        items(scores, key = { "train_${roundNumber}_${it.id}" }) { score ->
            PlayerRoundInputCard(
                label = score.playerName,
                value = score.getRoundScore(roundNumber),
                isDropped = false,
                onValueChange = { onScoreChange(score, it) }
            )
        }
    }
}

@Composable
private fun TrainingSummaryContent(
    gameCount: Int,
    scores: List<PlayerScoreEntity>,
    onShareWhatsApp: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FilledTonalButton(
                onClick = onShareWhatsApp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Ergebnisse teilen (WhatsApp / Text)")
            }
        }

        items(scores, key = { "train_sum_${it.id}" }) { p ->
            val total = p.totalForGames(gameCount)
            val played = p.playedCountForGames(gameCount)
            val avg = if (played > 0) total.toDouble() / played else 0.0

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = p.playerName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$total Pins (Ø ${String.format(Locale.GERMANY, "%.1f", avg)})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (r in 1..gameCount) {
                            val score = p.getRoundScore(r)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "S$r",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = score?.toString() ?: "-",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
