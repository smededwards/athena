package io.cerebrum.lucian

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.reflect.KClass

data class SleepCoverage(val seconds: Long, val overlapping: Boolean)

internal fun nextHealthPageToken(previous: String?, next: String?): String? {
    val token = next?.takeIf { it.isNotEmpty() }
    check(token == null || token != previous) { "Health Connect repeated a page token" }
    return token
}

internal fun sleepCoverage(intervals: List<Pair<Instant, Instant>>, start: Instant, end: Instant): SleepCoverage {
    val clipped = intervals.map { maxOf(it.first, start) to minOf(it.second, end) }
        .filter { it.first < it.second }.sortedBy { it.first }
    var lastEnd: Instant? = null
    var seconds = 0L
    var overlapping = false
    for ((from, to) in clipped) {
        val previous = lastEnd
        if (previous != null && from < previous) overlapping = true
        val uncovered = if (previous == null) from else maxOf(from, previous)
        if (to > uncovered) seconds += Duration.between(uncovered, to).seconds
        lastEnd = if (previous == null) to else maxOf(previous, to)
    }
    return SleepCoverage(seconds, overlapping)
}

class DailyHealthReader(context: Context) {
    private val client = HealthConnectClient.getOrCreate(context)

    private suspend fun <T : Record> read(type: KClass<T>, range: TimeRangeFilter): List<T> {
        val records = mutableListOf<T>()
        var token: String? = null
        do {
            val page = client.readRecords(ReadRecordsRequest(type, range, pageSize = 1000, pageToken = token))
            records.addAll(page.records)
            token = nextHealthPageToken(token, page.pageToken)
        } while (token != null)
        return records
    }

    suspend fun lastSevenDays(
        now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault(),
        background: Boolean = false, onStage: (String) -> Unit = {},
    ): JSONArray {
        onStage("permissions")
        val granted = client.permissionController.getGrantedPermissions()
        if (background && HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND !in granted) return JSONArray()
        val today = now.atZone(zone).toLocalDate()
        val result = JSONArray()
        val first = today.minusDays(6).atStartOfDay(zone).toInstant()
        // Include sessions that began before midnight and continued into the first day.
        val window = TimeRangeFilter.between(first.minus(Duration.ofDays(1)), now)
        onStage("sleep sessions")
        val sleep = if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) read(SleepSessionRecord::class, window) else emptyList()
        onStage("heart rate samples")
        val heart = if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
            try {
                withTimeoutOrNull(8_000) { read(HeartRateRecord::class, window) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
        } else emptyList()
        onStage("weight")
        val weights = if (HealthPermission.getReadPermission(WeightRecord::class) in granted) read(WeightRecord::class, window) else emptyList()
        onStage("exercise")
        val exercise = if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted) read(ExerciseSessionRecord::class, window) else emptyList()
        for (offset in 6 downTo 0) {
            val date = today.minusDays(offset.toLong())
            val start = date.atStartOfDay(zone).toInstant()
            val end = minOf(date.plusDays(1).atStartOfDay(zone).toInstant(), now)
            if (end <= start) continue
            val range = TimeRangeFilter.between(start, end)
            val sources = JSONObject()
            fun origins(field: String, records: List<Record>) {
                if (records.isNotEmpty()) sources.put(field, JSONArray(records.map { it.metadata.dataOrigin.packageName }.distinct().sorted()))
            }
            fun overlaps(from: Instant, to: Instant) = from < end && to > start
            val row = JSONObject().apply {
                put("schemaVersion", 2)
                put("id", "device:$zone:$date")
                put("kind", "dailyHealth")
                put("date", date.toString())
                put("zone", zone.id)
                put("periodStart", start.toString())
                put("periodEnd", end.toString())
                put("capturedAt", now.toString())
            }
            if (HealthPermission.getReadPermission(StepsRecord::class) in granted) {
                onStage("step totals")
                // Health Connect applies its source priority to cumulative totals.
                val aggregate = client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), range))
                val total = aggregate[StepsRecord.COUNT_TOTAL]
                if (aggregate.dataOrigins.isNotEmpty()) sources.put("steps", JSONArray(aggregate.dataOrigins.map { it.packageName }.sorted()))
                row.put("steps", total ?: JSONObject.NULL)
            }
            if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
                if (heart == null) {
                    row.put("warnings", JSONArray().put("Heart rate unavailable or timed out"))
                } else {
                    val records = heart.filter { overlaps(it.startTime, it.endTime) }
                    origins("heartRate", records)
                    val samples = records.flatMap { it.samples }.filter { it.time >= start && it.time < end }
                    row.put("heartRateSamples", samples.size)
                    row.put("averageHeartRateBpm", if (samples.isEmpty()) JSONObject.NULL else samples.map { it.beatsPerMinute }.average())
                }
            }
            if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
                val records = sleep.filter { overlaps(it.startTime, it.endTime) }
                origins("sleep", records)
                val coverage = sleepCoverage(records.map { it.startTime to it.endTime }, start, end)
                row.put("sleepSeconds", if (coverage.seconds == 0L) JSONObject.NULL else coverage.seconds)
                row.put("sleepOverlap", coverage.overlapping)
            }
            if (HealthPermission.getReadPermission(WeightRecord::class) in granted) {
                val records = weights.filter { it.time >= start && it.time < end }
                origins("weight", records)
                val latest = records.maxByOrNull { it.time }
                row.put("weightKg", latest?.weight?.inKilograms ?: JSONObject.NULL)
                row.put("weightMeasuredAt", latest?.time?.toString() ?: JSONObject.NULL)
            }
            if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted) {
                val records = exercise.filter { overlaps(it.startTime, it.endTime) }
                origins("exercise", records)
                val coverage = sleepCoverage(records.map { it.startTime to it.endTime }, start, end)
                row.put("exerciseSeconds", if (coverage.seconds == 0L) JSONObject.NULL else coverage.seconds)
                row.put("exerciseTypes", JSONArray(records.map { it.exerciseType }.distinct()))
            }
            row.put("sourceCandidates", sources)
            if (sources.length() > 0 || row.has("warnings")) result.put(row)
        }
        return result
    }
}
