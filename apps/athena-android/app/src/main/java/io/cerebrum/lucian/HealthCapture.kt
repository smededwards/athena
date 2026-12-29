package io.cerebrum.lucian

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.request.ReadRecordsRequest
import java.time.Instant
import java.time.Duration
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CancellationException
import kotlin.reflect.KClass

data class HealthCapture(
    val periodStart: Instant,
    val periodEnd: Instant,
    val steps: Long,
    val heartRateSamples: Int,
    val averageHeartRate: Double?,
    val sleepHours: Double,
    val latestWeightKg: Double?,
)

class HealthCaptureReader(context: Context) {
    private val client = HealthConnectClient.getOrCreate(context)

    suspend fun grantedPermissions(): Set<String> = client.permissionController.getGrantedPermissions()

    fun backgroundReadAvailable(): Boolean = client.features.getFeatureStatus(
        HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND,
    ) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE

    fun requiredPermissions(): Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
    )

    suspend fun readLastSevenDays(now: Instant = Instant.now()): HealthCapture {
        val start = now.minus(7, ChronoUnit.DAYS)
        val range = TimeRangeFilter.between(start, now)
        val steps = read(StepsRecord::class, range).sumOf { it.count }
        val heartRate = read(HeartRateRecord::class, range)
            .flatMap { it.samples }
            .map { it.beatsPerMinute.toDouble() }
        val sleepHours = read(SleepSessionRecord::class, range).sumOf {
            val sessionStart = maxOf(it.startTime, start)
            val sessionEnd = minOf(it.endTime, now)
            Duration.between(sessionStart, sessionEnd).toMinutes().coerceAtLeast(0) / 60.0
        }
        val latestWeight = read(WeightRecord::class, range)
            .maxByOrNull { it.time }
            ?.weight
            ?.inKilograms

        return HealthCapture(
            periodStart = start,
            periodEnd = now,
            steps = steps,
            heartRateSamples = heartRate.size,
            averageHeartRate = heartRate.average().takeUnless { heartRate.isEmpty() },
            sleepHours = sleepHours,
            latestWeightKg = latestWeight,
        )
    }

    private suspend fun <T : Record> read(
        recordType: KClass<T>,
        range: TimeRangeFilter,
    ): List<T> {
        val records = mutableListOf<T>()
        var pageToken: String? = null
        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = recordType,
                    timeRangeFilter = range,
                    pageSize = 1000,
                    pageToken = pageToken,
                ),
            )
            records += response.records
            pageToken = nextHealthPageToken(pageToken, response.pageToken)
        } while (pageToken != null)
        return records
    }
}

data class HealthReadResult(
    val capture: HealthCapture?,
    val warning: String? = null,
)

suspend fun readHealthForSync(context: Context, background: Boolean): HealthReadResult = try {
    readHealthForSyncAvailable(context, background)
} catch (error: CancellationException) {
    throw error
} catch (error: Exception) {
    HealthReadResult(null, "Health Connect unavailable (${error.javaClass.simpleName}); phone data can still sync.")
}

private suspend fun readHealthForSyncAvailable(context: Context, background: Boolean): HealthReadResult {
    val reader = HealthCaptureReader(context)
    val granted = reader.grantedPermissions()
    val missing = reader.requiredPermissions() - granted
    if (missing.isNotEmpty()) {
        val labels = mapOf(
            HealthPermission.getReadPermission(StepsRecord::class) to "steps",
            HealthPermission.getReadPermission(HeartRateRecord::class) to "heart rate",
            HealthPermission.getReadPermission(SleepSessionRecord::class) to "sleep",
            HealthPermission.getReadPermission(WeightRecord::class) to "weight",
        )
        return HealthReadResult(
            capture = null,
            warning = "Grant Health Connect access for ${missing.mapNotNull(labels::get).sorted().joinToString(", ")}; phone data can still sync.",
        )
    }
    if (background) {
        if (!reader.backgroundReadAvailable()) {
            return HealthReadResult(
                capture = null,
                warning = "This Health Connect provider does not support background reads; run sync while Athena is open to include health data.",
            )
        }
        if (HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND !in granted) {
            return HealthReadResult(
                capture = null,
                warning = "Allow Health Connect background access in Athena Settings; phone data can still sync.",
            )
        }
    }
    return try {
        HealthReadResult(capture = reader.readLastSevenDays())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        val type = error.javaClass.simpleName.ifBlank { "Health read error" }
        val detail = error.message.orEmpty().replace(Regex("[\\r\\n|]"), " ").take(180)
        HealthReadResult(capture = null, warning = if (detail.isBlank()) type else "$type: $detail")
    }
}
