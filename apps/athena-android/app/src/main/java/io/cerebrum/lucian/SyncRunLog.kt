package io.cerebrum.lucian

import android.content.Context
import java.io.File
import java.time.Instant

/** Stores metadata-only sync outcomes so failures remain visible after WorkManager exits. */
class SyncRunLog(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences("sync_state", Context.MODE_PRIVATE)
    private val logFile = File(appContext.filesDir, "sync-errors.log")

    fun started() {
        preferences.edit()
            .putLong(KEY_LAST_ATTEMPT, System.currentTimeMillis())
            .putString(KEY_LAST_OUTCOME, "Running")
            .remove(KEY_LAST_ERROR)
            .apply()
    }

    fun succeeded(result: SyncResult, healthWarning: String? = null, context: String = "sync") {
        val now = System.currentTimeMillis()
        val outcome = if (healthWarning == null) "Succeeded" else "Partial"
        val safeWarning = healthWarning?.replace(Regex("[\\r\\n|]"), " ")?.take(240)
        preferences.edit()
            .putLong("last_synced_at", now)
            .putLong(KEY_LAST_ATTEMPT, now)
            .putString(KEY_LAST_OUTCOME, outcome)
            .putInt(KEY_CALLS_ADDED, result.callsAdded)
            .putInt(KEY_SMS_ADDED, result.smsAdded)
            .putInt(KEY_HEALTH_ADDED, result.healthAdded)
            .apply {
                if (safeWarning == null) remove(KEY_LAST_ERROR)
                else putString(KEY_LAST_ERROR, "Health data unavailable: $safeWarning")
            }
            .apply()
        if (safeWarning != null) {
            appendError("${Instant.ofEpochMilli(now)} | $context | Health unavailable: $safeWarning")
        }
    }

    fun failed(error: Throwable, context: String) {
        val now = System.currentTimeMillis()
        val safeDetail = safeError(error)
        preferences.edit()
            .putLong(KEY_LAST_ATTEMPT, now)
            .putString(KEY_LAST_OUTCOME, "Failed")
            .putString(KEY_LAST_ERROR, safeDetail)
            .apply()
        appendError("${Instant.ofEpochMilli(now)} | $context | $safeDetail")
    }

    fun failed(message: String, context: String) {
        val now = System.currentTimeMillis()
        val safeDetail = message.replace(Regex("[\\r\\n|]"), " ").take(240)
        preferences.edit()
            .putLong(KEY_LAST_ATTEMPT, now)
            .putString(KEY_LAST_OUTCOME, "Failed")
            .putString(KEY_LAST_ERROR, safeDetail)
            .apply()
        appendError("${Instant.ofEpochMilli(now)} | $context | $safeDetail")
    }

    private fun safeError(error: Throwable): String {
        // SyncClient excludes response bodies, so the bounded message helps diagnose network
        // and connector failures without recording captured call, message, or health content.
        val type = error.javaClass.simpleName.ifBlank { "Unknown error" }
        val detail = error.message.orEmpty().replace(Regex("[\\r\\n|]"), " ").take(180)
        return if (detail.isBlank()) type else "$type: $detail"
    }

    private fun appendError(line: String) {
        runCatching {
            logFile.appendText("$line\n")
            if (logFile.length() > MAX_LOG_BYTES) {
                val recent = logFile.readLines().takeLast(MAX_LOG_LINES)
                logFile.writeText(recent.joinToString("\n", postfix = "\n"))
            }
        }
    }

    companion object {
        const val KEY_LAST_ATTEMPT = "last_attempt_at"
        const val KEY_LAST_OUTCOME = "last_outcome"
        const val KEY_LAST_ERROR = "last_error"
        const val KEY_CALLS_ADDED = "last_calls_added"
        const val KEY_SMS_ADDED = "last_sms_added"
        const val KEY_HEALTH_ADDED = "last_health_added"
        private const val MAX_LOG_BYTES = 32 * 1024L
        private const val MAX_LOG_LINES = 200
    }
}
