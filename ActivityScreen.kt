package com.sehatsaathi.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sehatsaathi.app.SehatSaathiApp
import com.sehatsaathi.app.data.local.RunSessionEntity
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Composable
fun ActivityScreen(modifier: Modifier = Modifier) {
    val dao = (LocalContext.current.applicationContext as SehatSaathiApp).database.dao()
    val runs by dao.observeRuns().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var distanceInput by remember { mutableStateOf("1.6") }
    var minutesInput by remember { mutableStateOf("6") }
    var secondsInput by remember { mutableStateOf("00") }

    Column(modifier = modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Running Tracker & 1600m Goal", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = distanceInput, onValueChange = { distanceInput = it }, label = { Text("km") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = minutesInput, onValueChange = { minutesInput = it }, label = { Text("min") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = secondsInput, onValueChange = { secondsInput = it }, label = { Text("sec") }, modifier = Modifier.weight(1f))
        }
        Button(onClick = {
            val km = distanceInput.toDoubleOrNull() ?: return@Button
            val totalSec = ((minutesInput.toIntOrNull() ?: 0) * 60) + (secondsInput.toIntOrNull() ?: 0)
            if (km <= 0 || totalSec <= 0) return@Button
            scope.launch {
                dao.upsertRun(
                    RunSessionEntity(
                        id = UUID.randomUUID().toString(),
                        date = LocalDate.now().toString(),
                        startedAtIso = Instant.now().toString(),
                        distanceKm = km,
                        durationSeconds = totalSec,
                        avgPaceSecPerKm = (totalSec / km).toInt(),
                        category = if (kotlin.math.abs(km - 1.6) <= 0.08) "1600m" else if (km < 5) "short" else "long",
                        notes = "",
                        gpsRouteJson = "[]",
                        source = "manual"
                    )
                )
            }
        }, modifier = Modifier.fillMaxWidth()) {
            Text("Save Run Session")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(runs) { run ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("${run.distanceKm} km · ${run.category}", fontWeight = FontWeight.Bold)
                        Text("Time: ${run.durationSeconds / 60}m ${run.durationSeconds % 60}s · Pace: ${run.avgPaceSecPerKm / 60}:${String.format("%02d", run.avgPaceSecPerKm % 60)} /km")
                    }
                }
            }
        }
    }
}
