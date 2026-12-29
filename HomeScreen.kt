package com.sehatsaathi.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sehatsaathi.app.SehatSaathiApp
import java.time.LocalDate

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    onRequestHealthPermissions: () -> Unit,
    onSyncNow: () -> Unit
) {
    val dao = (LocalContext.current.applicationContext as SehatSaathiApp).database.dao()
    val records by dao.observeRecentHealth().collectAsState(initial = emptyList())
    val today = LocalDate.now().toString()
    val todayRec = records.firstOrNull { it.date == today }
    val steps = todayRec?.steps ?: 0L
    val goal = 10000f
    val progress = (steps.toFloat() / goal).coerceIn(0f, 1f)
    val accent = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant

    Column(
        modifier = modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Namaste Suraj Chauhan", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(220.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round)
                drawArc(color = track, startAngle = -90f, sweepAngle = 360f, useCenter = false, style = stroke)
                drawArc(color = accent, startAngle = -90f, sweepAngle = 360f * progress, useCenter = false, style = stroke)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$steps", fontSize = 42.sp, fontWeight = FontWeight.ExtraBold)
                Text("KADAM AAJ", style = MaterialTheme.typography.labelMedium)
            }
        }
        Text(
            if (todayRec != null) "Last synced: ${todayRec.syncedAtIso}"
            else "Abhi tak real Health Connect data sync nahi hua hai."
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onRequestHealthPermissions) { Text("Health Permissions") }
            OutlinedButton(onClick = onSyncNow) { Text("Sync Now") }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(Modifier.weight(1f), "Distance", if (todayRec != null) String.format("%.2f km", todayRec.runningDistanceKm + todayRec.walkingDistanceKm) else "—")
            MetricCard(Modifier.weight(1f), "Calories", if (todayRec != null) "${todayRec.caloriesBurned} kcal" else "—")
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(Modifier.weight(1f), "Sleep", if (todayRec != null && todayRec.sleepMinutes > 0) "${todayRec.sleepMinutes / 60}h ${todayRec.sleepMinutes % 60}m" else "—")
            MetricCard(Modifier.weight(1f), "Heart Rate", if (todayRec?.avgHeartRateBpm != null) "${todayRec.avgHeartRateBpm} bpm" else "—")
        }
    }
}

@Composable
private fun MetricCard(modifier: Modifier, label: String, value: String) {
    ElevatedCard(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}
