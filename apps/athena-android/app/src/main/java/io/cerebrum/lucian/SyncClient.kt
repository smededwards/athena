package io.cerebrum.lucian

import org.json.JSONArray
import org.json.JSONObject
import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.temporal.ChronoUnit

class SyncClient(private val context: Context) {
    companion object {
        private const val TAG = "LucianSync"
    }

    suspend fun postWeeklyCapture(local: LocalCapture, health: HealthCapture?, background: Boolean = false): SyncResult {
        val entries = HealthEntries(context)
        var dailyWarning: String? = null
        val healthV2 = if (entries.supportsSync()) {
            val daily = try {
                if (background && health == null) JSONArray()
                else kotlinx.coroutines.withTimeoutOrNull(45_000) {
                    DailyHealthReader(context).lastSevenDays(background = background)
                } ?: throw IOException("Daily health read timed out")
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                dailyWarning = "Daily health read failed; existing sync can continue."
                JSONArray()
            }
            JSONObject().apply {
                put("schemaVersion", 2)
                put("daily", daily)
                put("entries", JSONArray().apply { entries.pending().filter {
                    entries.supportsMoodHabits() || it.optString("kind") !in setOf("mood", "habit")
                }.take(100).forEach { put(it) } })
            }
        } else null
        val connection = (URL(BuildConfig.LUCIAN_SYNC_ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            instanceFollowRedirects = true
            connectTimeout = 30_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        val payload = payload(local, health, healthV2).toString()
        return try {
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val responseCode = connection.responseCode
            val responseBody = (if (responseCode in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()
            if (responseCode !in 200..299) {
                Log.e(TAG, "Connector returned HTTP $responseCode")
                throw IOException("Connector returned HTTP $responseCode")
            }
            val response = JSONObject(responseBody)
            if (!response.optBoolean("ok")) {
                Log.e(TAG, "Connector rejected the capture")
                throw IOException("Connector rejected the capture")
            }
            val capabilities = response.optJSONArray("capabilities")
            val captureIds = capabilities != null && (0 until capabilities.length()).any {
                capabilities.optString(it) == "capture-ids-v1"
            }
            context.getSharedPreferences("sync_state", Context.MODE_PRIVATE).edit()
                .putBoolean("capture_ids_v1", captureIds).apply()
            val supportsV2 = capabilities != null && (0 until capabilities.length()).any {
                capabilities.optString(it) == "health-v2"
            }
            if (healthV2 != null) response.optJSONArray("acceptedHealthRecords")?.let(entries::acknowledge)
            FollowUps.setSupported(context, capabilities != null && (0 until capabilities.length()).any {
                capabilities.optString(it) == "followups-v1"
            })
            entries.setSupportsSync(supportsV2)
            entries.setSupportsMoodHabits(capabilities != null && (0 until capabilities.length()).any {
                capabilities.optString(it) == "mood-habits-v1"
            })
            SyncResult(
                callsAdded = response.optJSONObject("calls")?.optInt("added", 0) ?: 0,
                smsAdded = response.optJSONObject("sms")?.optInt("added", 0) ?: 0,
                healthAdded = response.optJSONObject("health")?.optInt("added", 0) ?: 0,
                dailyWarning = dailyWarning,
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun payload(local: LocalCapture, health: HealthCapture?, healthV2: JSONObject?): JSONObject = JSONObject().apply {
        val captureIds = context.getSharedPreferences("sync_state", Context.MODE_PRIVATE)
            .getBoolean("capture_ids_v1", false)
        val periodEnd = health?.periodEnd ?: Instant.now()
        val periodStart = health?.periodStart ?: periodEnd.minus(7, ChronoUnit.DAYS)
        put("token", BuildConfig.LUCIAN_SYNC_TOKEN)
        put("capturedAt", Instant.now().toString())
        put("periodStart", periodStart.toString())
        put("periodEnd", periodEnd.toString())
        put("calls", JSONArray().apply {
            local.calls.forEach { call ->
                put(JSONObject().apply {
                    put("recordId", if (captureIds) call.recordId else call.legacyRecordId)
                    put("occurredAt", Instant.ofEpochMilli(call.occurredAt).toString())
                    put("fromNumber", logNumber(call.number))
                    put("contactName", call.contactName ?: JSONObject.NULL)
                    put("callLength", call.durationSeconds)
                    put("direction", call.direction)
                })
            }
        })
        put("sms", JSONArray().apply {
            local.messages.forEach { message ->
                put(JSONObject().apply {
                    put("recordId", if (captureIds) message.recordId else message.legacyRecordId)
                    put("occurredAt", Instant.ofEpochMilli(message.occurredAt).toString())
                    put("fromNumber", logNumber(message.address))
                    put("contactName", message.contactName ?: JSONObject.NULL)
                    put("text", message.body)
                    put("direction", message.direction)
                })
            }
        })
        put("health", JSONArray().put(JSONObject().apply {
            put("capturedAt", Instant.now().toString())
            put("periodStart", periodStart.toString())
            put("periodEnd", periodEnd.toString())
            put("steps", health?.steps ?: JSONObject.NULL)
            put("heartRateSamples", health?.heartRateSamples ?: JSONObject.NULL)
            put("averageHeartRate", health?.averageHeartRate ?: JSONObject.NULL)
            put("sleepHours", health?.sleepHours ?: JSONObject.NULL)
            put("latestWeightKg", health?.latestWeightKg ?: JSONObject.NULL)
            put("source", "Lucian / Health Connect")
            put("syncStatus", if (health == null) "Unavailable" else "Received")
            put("notes", when {
                health == null -> "Health data unavailable; phone records were still synced."
                health.latestWeightKg == null -> "No weight reading returned for this seven-day window."
                else -> ""
            })
        }))
        if (healthV2 != null) put("healthV2", healthV2)
    }
}

internal fun logNumber(number: String): String {
    val compact = number.trim().replace(Regex("[ ()-]"), "")
    return when {
        compact.matches(Regex("\\+44[1-9]\\d{9}")) -> "0" + compact.substring(3)
        compact.matches(Regex("0044[1-9]\\d{9}")) -> "0" + compact.substring(4)
        compact.startsWith("+") && compact.drop(1).all(Char::isDigit) -> compact
        compact.startsWith("0") && compact.all(Char::isDigit) -> compact
        else -> number
    }
}

data class SyncResult(
    val callsAdded: Int,
    val smsAdded: Int,
    val healthAdded: Int,
    val dailyWarning: String? = null,
)
