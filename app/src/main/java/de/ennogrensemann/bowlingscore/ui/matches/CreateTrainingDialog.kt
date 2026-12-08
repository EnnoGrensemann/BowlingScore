package de.ennogrensemann.bowlingscore.ui.matches

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateTrainingDialog(
    rosterPlayers: List<PlayerEntity>,
    dialogTitle: String = "Neues Training",
    initialDateMillis: Long = System.currentTimeMillis(),
    initialTitle: String = "Training",
    initialLane: Int = 1,
    initialGameCount: Int = 3,
    initialPlayerNames: List<String> = listOf("", "", "", "", "", ""),
    onDismiss: () -> Unit,
    onConfirm: (dateMillis: Long, title: String, lane: Int, gameCount: Int, playerNames: List<String>) -> Unit
) {
    var dateMillis by remember { mutableLongStateOf(initialDateMillis) }
    var showDatePicker by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(initialTitle) }
    var lane by remember { mutableIntStateOf(initialLane) }
    var gameCount by remember { mutableIntStateOf(initialGameCount.coerceIn(1, 10)) }

    val selectedPlayers = remember {
        mutableStateListOf<String>().apply {
            repeat(6) { idx ->
                add(initialPlayerNames.getOrNull(idx).orEmpty())
            }
        }
    }

    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = dateFormat.format(Date(dateMillis)),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Datum *") },
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Default.CalendarToday, contentDescription = "Datum wählen")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Bezeichnung") },
                    placeholder = { Text("z.B. Training") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Bahn", style = MaterialTheme.typography.titleSmall)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FilledTonalIconButton(onClick = { if (lane > 1) lane-- }) {
                            Icon(Icons.Default.Remove, contentDescription = "Bahn minus")
                        }
                        Text(
                            text = lane.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FilledTonalIconButton(onClick = { lane++ }) {
                            Icon(Icons.Default.Add, contentDescription = "Bahn plus")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Anzahl Spiele", style = MaterialTheme.typography.titleSmall)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FilledTonalIconButton(onClick = { if (gameCount > 1) gameCount-- }) {
                            Icon(Icons.Default.Remove, contentDescription = "Spiele minus")
                        }
                        Text(
                            text = gameCount.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FilledTonalIconButton(onClick = { if (gameCount < 10) gameCount++ }) {
                            Icon(Icons.Default.Add, contentDescription = "Spiele plus")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Spieler (1–6)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                if (rosterPlayers.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rosterPlayers.forEach { p ->
                            val isSelected = selectedPlayers.any { it.equals(p.name, ignoreCase = true) }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (isSelected) {
                                        val idx = selectedPlayers.indexOfFirst { it.equals(p.name, ignoreCase = true) }
                                        if (idx >= 0) selectedPlayers[idx] = ""
                                    } else {
                                        val emptyIdx = selectedPlayers.indexOfFirst { it.isBlank() }
                                        if (emptyIdx >= 0) selectedPlayers[emptyIdx] = p.name
                                    }
                                },
                                label = { Text(p.name) }
                            )
                        }
                    }
                }

                for (i in 0 until 6) {
                    OutlinedTextField(
                        value = selectedPlayers[i],
                        onValueChange = { selectedPlayers[i] = it },
                        label = { Text("Spieler ${i + 1}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedPlayers.any { it.isNotBlank() },
                onClick = {
                    onConfirm(dateMillis, title, lane, gameCount, selectedPlayers.toList())
                }
            ) {
                Text("Speichern", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { dateMillis = it }
                    showDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Abbrechen")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
