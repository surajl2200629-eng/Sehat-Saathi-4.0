package com.sehatsaathi.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.gson.Gson
import com.sehatsaathi.app.SehatSaathiApp
import com.sehatsaathi.app.data.local.MealEntryEntity
import com.sehatsaathi.app.data.remote.BackendClient
import com.sehatsaathi.app.data.remote.NutritionItemDto
import com.sehatsaathi.app.data.remote.NutritionParseRequest
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Composable
fun NutritionScreen(modifier: Modifier = Modifier) {
    val dao = (LocalContext.current.applicationContext as SehatSaathiApp).database.dao()
    val today = LocalDate.now().toString()
    val meals by dao.observeMealsForDate(today).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var foodText by remember { mutableStateOf("") }
    var draftItems by remember { mutableStateOf<List<NutritionItemDto>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Smart Nutrition Tracker", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = foodText,
            onValueChange = { foodText = it },
            label = { Text("Example: Maine 150g chawal, 1 bowl dal aur 2 roti khayi") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(enabled = !loading && foodText.isNotBlank(), onClick = {
            loading = true
            scope.launch {
                runCatching { BackendClient.api.parseNutrition(NutritionParseRequest(foodText)) }
                    .onSuccess { draftItems = it.items }
                loading = false
            }
        }) {
            Text(if (loading) "Estimate ho raha hai..." else "AI se Estimate karein")
        }
        if (draftItems.isNotEmpty()) {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Review karke confirm karein:")
                    draftItems.forEach { item ->
                        Text("${item.name} (${item.quantity}): ${item.calories} kcal · P ${item.proteinG}g · C ${item.carbsG}g · F ${item.fatG}g")
                    }
                    Button(onClick = {
                        scope.launch {
                            dao.upsertMeal(
                                MealEntryEntity(
                                    id = UUID.randomUUID().toString(),
                                    date = today,
                                    category = "lunch",
                                    rawInput = foodText,
                                    itemsJson = Gson().toJson(draftItems),
                                    totalCalories = draftItems.sumOf { it.calories },
                                    totalProteinG = draftItems.sumOf { it.proteinG },
                                    totalCarbsG = draftItems.sumOf { it.carbsG },
                                    totalFatG = draftItems.sumOf { it.fatG },
                                    totalFiberG = draftItems.sumOf { it.fiberG },
                                    createdAtIso = Instant.now().toString()
                                )
                            )
                            draftItems = emptyList()
                            foodText = ""
                        }
                    }) { Text("Confirm & Save") }
                }
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(meals) { meal ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text("${meal.category}: ${meal.rawInput} (${meal.totalCalories} kcal)", modifier = Modifier.padding(12.dp))
                }
            }
        }
    }
}
