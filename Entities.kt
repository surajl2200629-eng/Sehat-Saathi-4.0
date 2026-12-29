package com.sehatsaathi.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_health")
data class DailyHealthEntity(
    @PrimaryKey val id: String, // e.g. "health_connect_2026-12-28" (prevents duplicates)
    val date: String,
    val source: String,
    val steps: Long,
    val runningDistanceKm: Double,
    val walkingDistanceKm: Double,
    val caloriesBurned: Int,
    val activeMinutes: Int,
    val sleepMinutes: Int,
    val avgHeartRateBpm: Int?,
    val syncedAtIso: String
)

@Entity(tableName = "run_sessions")
data class RunSessionEntity(
    @PrimaryKey val id: String,
    val date: String,
    val startedAtIso: String,
    val distanceKm: Double,
    val durationSeconds: Int,
    val avgPaceSecPerKm: Int,
    val category: String, // "1600m", "short", "long"
    val notes: String,
    val gpsRouteJson: String,
    val source: String,
    val pendingSync: Boolean = true
)

@Entity(tableName = "meal_entries")
data class MealEntryEntity(
    @PrimaryKey val id: String,
    val date: String,
    val category: String, // "breakfast", "lunch", "evening_snacks", "dinner"
    val rawInput: String,
    val itemsJson: String,
    val totalCalories: Int,
    val totalProteinG: Double,
    val totalCarbsG: Double,
    val totalFatG: Double,
    val totalFiberG: Double,
    val createdAtIso: String,
    val pendingSync: Boolean = true
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val role: String, // "user" | "assistant"
    val text: String,
    val language: String,
    val createdAtIso: String
)

@Entity(tableName = "pending_sync")
data class PendingSyncEntity(
    @PrimaryKey val id: String,
    val actionType: String,
    val payloadJson: String,
    val createdAtIso: String
)
