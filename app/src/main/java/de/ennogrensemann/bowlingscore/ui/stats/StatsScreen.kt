package de.ennogrensemann.bowlingscore.ui.stats

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = { Text("Statistik & Auswertung", fontWeight = FontWeight.Bold) },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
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
                    selected = state.selectedSeason == "ALLE",
                    onClick = { viewModel.onSelectSeason("ALLE") },
                    label = { Text("Alle") }
                )
            }

            if (state.totalMatches == 0 && state.playerStats.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Keine ausgewerteten Spieltage in dieser Auswahl.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        TeamOverviewCard(state)
                    }

                    if (state.trendPoints.size >= 2) {
                        item {
                            TeamTrendChartCard(state.trendPoints)
                        }
                    }

                    item {
                        Text(
                            text = "Spieler-Bestenliste",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    items(state.playerStats, key = { it.name }) { player ->
                        PlayerStatCard(player)
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamOverviewCard(state: StatsUiState) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Team-Bilanz (${state.totalMatches} Spieltage)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatMetric("S / U / N", "${state.wins} / ${state.draws} / ${state.losses}")
                StatMetric("Punkte", "${state.totalPointsFor} : ${state.totalPointsAgainst}")
                StatMetric(
                    "Ø Pins/Tag",
                    String.format(Locale.GERMANY, "%.0f", state.avgTeamMatchPins)
                )
            }
        }
    }
}

@Composable
private fun StatMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TeamTrendChartCard(points: List<TeamTrendPoint>) {
    val lineColor = MaterialTheme.colorScheme.primary
    val oppColor = MaterialTheme.colorScheme.outline

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Pins-Verlauf (letzte ${points.size} Spiele)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))

            val minVal = points.minOf { minOf(it.ownTotalPins, it.oppTotalPins) }.toFloat() - 50f
            val maxVal = points.maxOf { maxOf(it.ownTotalPins, it.oppTotalPins) }.toFloat() + 50f
            val range = (maxVal - minVal).coerceAtLeast(1f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val stepX = if (points.size > 1) size.width / (points.size - 1) else size.width

                val oppPath = Path()
                val ownPath = Path()

                points.forEachIndexed { idx, pt ->
                    val x = idx * stepX
                    val yOwn = size.height - ((pt.ownTotalPins - minVal) / range) * size.height
                    val yOpp = size.height - ((pt.oppTotalPins - minVal) / range) * size.height

                    if (idx == 0) {
                        ownPath.moveTo(x, yOwn)
                        oppPath.moveTo(x, yOpp)
                    } else {
                        ownPath.lineTo(x, yOwn)
                        oppPath.lineTo(x, yOpp)
                    }
                }

                drawPath(oppPath, color = oppColor, style = Stroke(width = 3f, cap = StrokeCap.Round))
                drawPath(ownPath, color = lineColor, style = Stroke(width = 6f, cap = StrokeCap.Round))

                points.forEachIndexed { idx, pt ->
                    val x = idx * stepX
                    val yOwn = size.height - ((pt.ownTotalPins - minVal) / range) * size.height
                    drawCircle(color = lineColor, radius = 7f, center = Offset(x, yOwn))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Blau: Unser Team", style = MaterialTheme.typography.labelSmall, color = lineColor)
                Text("Grau: Gegner", style = MaterialTheme.typography.labelSmall, color = oppColor)
            }
        }
    }
}

@Composable
private fun PlayerStatCard(player: PlayerStatsUi) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = player.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Ø ${String.format(Locale.GERMANY, "%.1f", player.averagePins)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SmallStat("Spiele", player.gamesPlayed.toString())
                SmallStat("Bestes Spiel", player.highGame.toString())
                SmallStat("Beste 3er", if (player.bestSeries > 0) player.bestSeries.toString() else "-")
                SmallStat("Streich", player.droppedCount.toString())
            }
        }
    }
}

@Composable
private fun SmallStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
