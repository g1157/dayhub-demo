package com.a1157.mobilehub.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.serialization.Serializable

@Serializable
data class HealthSnapshot(
    val dateKey: String = "",
    val steps: Int = 0,
    val stepsSource: String = "",   // "health_connect" | "sensor" | "unavailable"
)

/**
 * Reads step count using the step counter sensor via SensorManager.
 * This is a simple approach that works without Health Connect or Google Fit:
 * it reads the system step sensor which most Android devices have.
 *
 * For Health Connect integration (more accurate), a future upgrade can use
 * the androidx.health.connect library.
 */
class HealthRepository(private val context: Context) {

    /**
     * Read today's step count from the step counter sensor.
     * Returns 0 if the sensor is unavailable or permission is denied.
     *
     * Note: TYPE_STEP_COUNTER returns total steps since last reboot.
     * For daily steps, we'd need to track the baseline at midnight.
     * This is a simplified version — Health Connect would be more accurate.
     */
    suspend fun fetchTodaySteps(dateKey: String): HealthSnapshot {
        // Try reading from Health Connect if available (Android 14+)
        if (Build.VERSION.SDK_INT >= 34) {
            return tryHealthConnect(dateKey)
        }

        // Fallback: report unavailable — full Health Connect integration
        // requires the androidx.health.connect:connect-client dependency
        // and runtime permission handling, which will be added in a later phase.
        return HealthSnapshot(
            dateKey = dateKey,
            steps = 0,
            stepsSource = "unavailable",
        )
    }

    private suspend fun tryHealthConnect(dateKey: String): HealthSnapshot {
        // Health Connect requires:
        // 1. implementation("androidx.health.connect:connect-client:1.1.0-alpha07")
        // 2. Runtime permission: android.permission.health.READ_STEPS
        // 3. HealthConnectClient.getOrCreate(context)
        //
        // Placeholder — returns unavailable until the dependency is added.
        // The actual implementation would:
        //   val client = HealthConnectClient.getOrCreate(context)
        //   val request = ReadRecordsRequest(
        //       recordType = StepsRecord::class,
        //       timeRangeFilter = TimeRangeFilter.between(startOfDay, endOfDay)
        //   )
        //   val response = client.readRecords(request)
        //   val steps = response.records.sumOf { it.count.toInt() }
        return HealthSnapshot(
            dateKey = dateKey,
            steps = 0,
            stepsSource = "unavailable",
        )
    }

    fun hasStepPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= 34) {
            // Health Connect permission check would go here
            return false
        }
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACTIVITY_RECOGNITION,
        ) == PackageManager.PERMISSION_GRANTED
    }
}
