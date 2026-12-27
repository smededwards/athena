package io.cerebrum.lucian

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** Private, durable drafts. Acknowledgements only apply to the exact revision sent. */
class HealthEntries(context: Context) {
    private val prefs = context.getSharedPreferences("health_entries", Context.MODE_PRIVATE)

    fun all(): List<JSONObject> = synchronized(lock) {
        val raw = prefs.getString("entries", "[]") ?: "[]"
        val array = JSONArray(raw)
        (0 until array.length()).map { array.getJSONObject(it) }
    }

    fun save(entry: JSONObject): JSONObject = saveAll(listOf(entry)).first()

    fun saveAll(changes: List<JSONObject>): List<JSONObject> = synchronized(lock) {
        val entries = all().toMutableList()
        val updated = changes.map { entry ->
            val id = entry.optString("id").ifBlank { UUID.randomUUID().toString() }
            val index = entries.indexOfFirst { it.optString("id") == id }
            val record = JSONObject(entry.toString()).apply {
                put("id", id)
                put("revision", UUID.randomUUID().toString())
                put("updatedAt", Instant.now().toString())
                remove("syncedRevision")
            }
            if (index < 0) entries.add(record) else entries[index] = record
            record
        }
        if (updated.isNotEmpty()) persist(entries)
        updated
    }

    fun acknowledge(accepted: JSONArray) = synchronized(lock) {
        val revisions = (0 until accepted.length()).mapNotNull {
            accepted.optJSONObject(it)?.let { item -> item.optString("id") to item.optString("revision") }
        }.toSet()
        val entries = all().map { entry ->
            if ((entry.optString("id") to entry.optString("revision")) in revisions) {
                entry.put("syncedRevision", entry.optString("revision"))
            }
            entry
        }
        persist(entries)
    }

    fun pending(): List<JSONObject> = all().filter { it.optString("revision") != it.optString("syncedRevision") }

    fun supportsMoodHabits(): Boolean = prefs.getBoolean("mood_habits_v1", false)

    fun setSupportsMoodHabits(supported: Boolean) {
        check(prefs.edit().putBoolean("mood_habits_v1", supported).commit()) { "Could not save sync capability" }
    }

    fun supportsSync(): Boolean = prefs.getBoolean("supports_v2", false)

    fun setSupportsSync(supported: Boolean) {
        check(prefs.edit().putBoolean("supports_v2", supported).commit()) { "Could not save sync capability" }
    }

    private fun persist(entries: List<JSONObject>) {
        val array = JSONArray()
        entries.forEach { array.put(it) }
        check(prefs.edit().putString("entries", array.toString()).commit()) { "Could not save health entry" }
    }

    companion object {
        private val lock = Any()

        fun checkInId(date: LocalDate) = "checkin:$date"
    }
}
