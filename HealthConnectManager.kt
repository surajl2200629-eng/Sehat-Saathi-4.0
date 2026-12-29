package com.sehatsaathi.app.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.sehatsaathi.app.data.local.DailyHealthEntity
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Integrates Android Health Connect to pull real authorized health metrics
 * from Samsung Health and any compatible Android health provider.
 * Never fabricates data when unavailable or denied.
 */
class HealthConnectManager(private val context: Context) {

    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class)
    )

    fun isAvailable(): Boolean {
        return HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
    }

    private val client: HealthConnectClient?
        get() = if (isAvailable()) HealthConnectClient.getOrCreate(context) else null

    suspend fun hasAllPermissions(): Boolean {
        val hc = client ?: return false
        val granted = hc.permissionController.getGrantedPermissions()
        return granted.containsAll(requiredPermissions)
    }

    suspend fun syncLastNDays(days: Long = 30): List<DailyHealthEntity> {
        val hc = client ?: return emptyList()
        if (!hasAllPermissions()) return emptyList()

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val results = mutableListOf<DailyHealthEntity>()
        val syncedAt = Instant.now().toString()

        for (offset in 0 until days) {
            val date = today.minusDays(offset)
            val start = date.atStartOfDay(zone).toInstant()
            val end = date.plusDays(1).atStartOfDay(zone).toInstant()
            val range = TimeRangeFilter.between(start, end)

            val agg = hc.aggregate(
                AggregateRequest(
                    metrics = setOf(
                        StepsRecord.COUNT_TOTAL,
                        DistanceRecord.DISTANCE_TOTAL,
                        TotalCaloriesBurnedRecord.ENERGY_TOTAL,
                        HeartRateRecord.BPM_AVG
                    ),
                    timeRangeFilter = range
                )
            )

            val exercises = hc.readRecords(
                ReadRecordsRequest(ExerciseSessionRecord::class, timeRangeFilter = range)
            ).records

            val sleepSessions = hc.readRecords(
                ReadRecordsRequest(SleepSessionRecord::class, timeRangeFilter = range)
            ).records

            val totalDistanceKm = (agg[DistanceRecord.DISTANCE_TOTAL]?.inKilometers ?: 0.0)
            var runningMinutes = 0L
            var activeMinutes = 0L
            exercises.forEach { ex ->
                val mins = Duration.between(ex.startTime, ex.endTime).toMinutes().coerceAtLeast(0)
                activeMinutes += mins
                if (ex.exerciseType == ExerciseSessionRecord.EXERCISE_TYPE_RUNNING ||
                    ex.exerciseType == ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL
                ) {
                    runningMinutes += mins
                }
            }

            val runningRatio = if (activeMinutes > 0) {
                (runningMinutes.toDouble() / activeMinutes.toDouble()).coerceIn(0.0, 1.0)
            } else 0.0

            val runningKm = totalDistanceKm * runningRatio
            val walkingKm = (totalDistanceKm - runningKm).coerceAtLeast(0.0)

            val sleepMinutes = sleepSessions.sumOf {
                Duration.between(it.startTime, it.endTime).toMinutes().coerceAtLeast(0)
            }.toInt()

            val steps = agg[StepsRecord.COUNT_TOTAL] ?: 0L
            val calories = agg[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories?.toInt() ?: 0
            val avgHr = agg[HeartRateRecord.BPM_AVG]?.toInt()

            // Only store real days that actually have Health Connect data
            if (steps > 0 || totalDistanceKm > 0 || calories > 0 || sleepMinutes > 0 || avgHr != null) {
                results.add(
                    DailyHealthEntity(
                        id = "health_connect_$date",
                        date = date.toString(),
                        source = "health_connect",
                        steps = steps,
                        runningDistanceKm = runningKm,
                        walkingDistanceKm = walkingKm,
                        caloriesBurned = calories,
                        activeMinutes = activeMinutes.toInt(),
                        sleepMinutes = sleepMinutes,
                        avgHeartRateBpm = avgHr,
                        syncedAtIso = syncedAt
                    )
                )
            }
        }
        return results
    }
}
