package io.cerebrum.lucian

import org.json.JSONArray
import org.json.JSONObject
import android.util.Log
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.temporal.ChronoUnit

class SyncClient {
    companion object {
        private const val TAG = "LucianSync"
    }

    fun postWeeklyCapture(local: LocalCapture, health: HealthCapture?): SyncResult {
        val connection = (URL(BuildConfig.LUCIAN_SYNC_ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            instanceFollowRedirects = true
            connectTimeout = 30_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        val payload = payload(local, health).toString()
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
            SyncResult(
                callsAdded = response.optJSONObject("calls")?.optInt("added", 0) ?: 0,
                smsAdded = response.optJSONObject("sms")?.optInt("added", 0) ?: 0,
                healthAdded = response.optJSONObject("health")?.optInt("added", 0) ?: 0,
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun payload(local: LocalCapture, health: HealthCapture?): JSONObject = JSONObject().apply {
        val periodEnd = health?.periodEnd ?: Instant.now()
        val periodStart = health?.periodStart ?: periodEnd.minus(7, ChronoUnit.DAYS)
        put("token", BuildConfig.LUCIAN_SYNC_TOKEN)
        put("capturedAt", Instant.now().toString())
        put("periodStart", periodStart.toString())
        put("periodEnd", periodEnd.toString())
        put("calls", JSONArray().apply {
            local.calls.forEach { call ->
                put(JSONObject().apply {
                    put("recordId", call.recordId)
                    put("occurredAt", Instant.ofEpochMilli(call.occurredAt).toString())
                    put("fromNumber", call.number)
                    put("contactName", call.contactName ?: JSONObject.NULL)
                    put("callLength", call.durationSeconds)
                    put("direction", call.direction)
                })
            }
        })
        put("sms", JSONArray().apply {
            local.messages.forEach { message ->
                put(JSONObject().apply {
                    put("recordId", message.recordId)
                    put("occurredAt", Instant.ofEpochMilli(message.occurredAt).toString())
                    put("fromNumber", message.address)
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
    }
}

data class SyncResult(
    val callsAdded: Int,
    val smsAdded: Int,
    val healthAdded: Int,
)
