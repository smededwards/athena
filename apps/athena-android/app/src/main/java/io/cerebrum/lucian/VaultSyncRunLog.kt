package io.cerebrum.lucian

import android.content.Context
import java.io.File
import java.time.Instant

/** Persists metadata-only outcomes for manual GitHub vault syncs. */
class VaultSyncRunLog(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences("vault_sync_state", Context.MODE_PRIVATE)
    private val logFile = File(appContext.filesDir, "vault-sync.log")

    fun started(action: String) {
        val now = System.currentTimeMillis()
        preferences.edit()
            .putLong(KEY_LAST_ATTEMPT, now)
            .putString(KEY_LAST_ACTION, action)
            .putString(KEY_LAST_OUTCOME, "Running")
            .remove(KEY_LAST_DETAIL)
            .apply()
        append("${Instant.ofEpochMilli(now)} | $action | STARTED")
    }

    fun succeeded(action: String, detail: String) {
        val now = System.currentTimeMillis()
        val safeDetail = sanitize(detail)
        preferences.edit()
            .putLong(KEY_LAST_ATTEMPT, now)
            .putLong(KEY_LAST_SUCCESS, now)
            .putString(KEY_LAST_ACTION, action)
            .putString(KEY_LAST_OUTCOME, "Succeeded")
            .putString(KEY_LAST_DETAIL, safeDetail)
            .remove("last_failure")
            .apply()
        append("${Instant.ofEpochMilli(now)} | $action | SUCCEEDED | $safeDetail")
    }

    fun failed(action: String, error: Throwable) {
        val now = System.currentTimeMillis()
        val detail = generateSequence(error) { it.cause }
            .map { cause ->
                val type = cause.javaClass.simpleName.ifBlank { "Error" }
                val message = cause.message.orEmpty()
                if (message.isBlank()) type else "$type: $message"
            }
            .joinToString("; ")
            .let(::sanitize)
        preferences.edit()
            .putLong(KEY_LAST_ATTEMPT, now)
            .putString(KEY_LAST_ACTION, action)
            .putString(KEY_LAST_OUTCOME, "Failed")
            .putString(KEY_LAST_DETAIL, detail)
            .putString("last_failure", detail)
            .apply()
        append("${Instant.ofEpochMilli(now)} | $action | FAILED | $detail")
    }

    fun summary(): String {
        val attempt = preferences.getLong(KEY_LAST_ATTEMPT, 0L)
        if (attempt == 0L) return "No pull yet."
        val action = preferences.getString(KEY_LAST_ACTION, "Pull") ?: "Pull"
        val outcome = preferences.getString(KEY_LAST_OUTCOME, "Unknown") ?: "Unknown"
        return "Last $action: ${format(attempt)} · $outcome"
    }

    fun history(): String {
        if (!logFile.exists()) return "No pulls yet."
        val entries = logFile.readLines().mapNotNull(::formatHistoryEntry).takeLast(MAX_HISTORY_ENTRIES)
        return entries.joinToString("\n").ifBlank { "No pulls yet." }
    }

    private fun formatHistoryEntry(line: String): String? {
        val fields = line.split(" | ", limit = 4)
        if (fields.size < 3 || fields[2] == "STARTED") return null
        val timestamp = runCatching { Instant.parse(fields[0]).toEpochMilli() }.getOrNull() ?: return null
        val action = fields[1]
        val outcome = when (fields[2]) {
            "SUCCEEDED" -> "succeeded"
            "FAILED" -> "failed"
            else -> return null
        }
        val detail = fields.getOrNull(3).orEmpty()
        val shortDetail = when {
            detail.contains("removed ") && detail.contains("generated conflict") ->
                Regex("removed (\\d+) generated conflict file\\(s\\)").find(detail)?.groupValues?.get(1)?.let { "$it conflict copies removed" }.orEmpty()
            detail.contains("with ") && detail.contains("conflict file(s) for review") ->
                Regex("with (\\d+) conflict file\\(s\\) for review").find(detail)?.groupValues?.get(1)?.let { "$it conflict copies created" }.orEmpty()
            detail.startsWith("Pulled the Cerebrum vault from GitHub") -> "vault updated"
            else -> detail.take(MAX_HISTORY_DETAIL)
        }
        val suffix = if (shortDetail.isBlank()) "" else " · $shortDetail"
        return "${format(timestamp)} · $action $outcome$suffix"
    }

    private fun format(timestamp: Long): String = Instant.ofEpochMilli(timestamp)
        .atZone(java.time.ZoneId.systemDefault())
        .format(java.time.format.DateTimeFormatter.ofPattern("d MMM, HH:mm", java.util.Locale.UK))

    private fun sanitize(value: String): String = value
        .replace(Regex("[\\r\\n|]"), " ")
        .take(MAX_DETAIL_LENGTH)

    private fun append(line: String) {
        runCatching {
            logFile.appendText("$line\n")
            if (logFile.length() > MAX_LOG_BYTES) {
                logFile.writeText(logFile.readLines().takeLast(MAX_LOG_LINES).joinToString("\n", postfix = "\n"))
            }
        }
    }

    companion object {
        const val KEY_LAST_ATTEMPT = "last_vault_attempt_at"
        const val KEY_LAST_SUCCESS = "last_vault_success_at"
        const val KEY_LAST_ACTION = "last_vault_action"
        const val KEY_LAST_OUTCOME = "last_vault_outcome"
        const val KEY_LAST_DETAIL = "last_vault_detail"
        private const val MAX_DETAIL_LENGTH = 300
        private const val MAX_HISTORY_DETAIL = 100
        private const val MAX_HISTORY_ENTRIES = 20
        private const val MAX_LOG_BYTES = 32 * 1024L
        private const val MAX_LOG_LINES = 100
    }
}
