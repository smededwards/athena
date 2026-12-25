package io.cerebrum.lucian

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class MedicationReference(context: Context) {
    private val file = context.filesDir.resolve("medication-reference.json")
    private val prefs = context.getSharedPreferences("medication_reference", Context.MODE_PRIVATE)

    fun items(): List<JSONObject> {
        val raw = prefs.getString("items", null) ?: if (file.exists()) file.readText() else "[]"
        val array = JSONArray(raw)
        return (0 until array.length()).map { array.getJSONObject(it) }
    }

    fun update(items: List<JSONObject>) {
        val array = JSONArray()
        items.forEach { array.put(it) }
        check(prefs.edit().putString("items", array.toString()).commit()) { "Could not save reference" }
    }
}

internal fun medicationSlots(category: String, label: String): List<Pair<String, String>> =
    if (category == "medicine" && label.contains("twice a day", ignoreCase = true))
        listOf("morning" to "Morning", "evening" to "Evening")
    else listOf(if (category == "medicine") "daily" to "" else "taken" to "")

@Composable
fun MedicationCheckIn(context: Context, store: HealthEntries, onBack: () -> Unit, onDraftChanged: (Boolean) -> Unit) {
    val reference = remember { MedicationReference(context) }
    var version by remember { mutableStateOf(0) }
    val items = remember(version) { reference.items() }
    val today = LocalDate.now().toString()
    val logs = remember(version, today) {
        store.all().filter { it.optString("kind") == "dose" && it.optString("date") == today }
    }
    val slots = remember(items) {
        items.flatMap { item -> medicationSlots(item.optString("category"), item.optString("label")).map { (slot, label) ->
            Triple(item, slot, label)
        } }
    }
    fun key(item: JSONObject, slot: String) = item.optString("id") + ":" + slot
    val initial = remember(logs) {
        logs.filter { it.optString("status") == "taken" && it.optString("slot").isNotBlank() }
            .associate { it.optString("referenceId") + ":" + it.optString("slot") to it.optString("actualTime") }
    }
    val draft = remember(initial) { mutableStateMapOf<String, String>().apply { putAll(initial) } }
    val assigned = remember(initial) { mutableStateMapOf<String, JSONObject>() }
    var page by remember { mutableStateOf("medicine") }
    var editingReference by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var assignment by remember { mutableStateOf<Pair<JSONObject, String>?>(null) }
    var discard by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val dirty = draft.toMap() != initial
    TrackHealthDraft(dirty, onDraftChanged)

    fun goBack() {
        if (editingReference) editingReference = false
        else if (dirty) discard = true
        else onBack()
    }
    BackHandler { goBack() }

    fun mark(item: JSONObject, slot: String, checked: Boolean, previous: JSONObject? = null) {
        val id = key(item, slot)
        if (checked) {
            if (previous != null) assigned[id] = previous
            draft[id] = previous?.optString("actualTime")?.takeIf { it.isNotBlank() }
                ?: initial[id] ?: LocalTime.now().withSecond(0).withNano(0).toString()
        } else {
            draft.remove(id)
            assigned.remove(id)
        }
        message = ""
    }

    fun submit() {
        val changes = slots.mapNotNull { (item, slot, _) ->
            val id = key(item, slot)
            if (draft[id] == initial[id] && !assigned.containsKey(id)) return@mapNotNull null
            val previous = assigned[id] ?: logs.lastOrNull {
                it.optString("referenceId") == item.optString("id") && it.optString("slot") == slot &&
                    it.optString("status") == "taken"
            } ?: logs.lastOrNull {
                it.optString("referenceId") == item.optString("id") && it.optString("slot") == slot &&
                    it.optString("status") == "retracted"
            }
            (previous?.let { JSONObject(it.toString()) } ?: JSONObject()).apply {
                put("schemaVersion", 2)
                put("kind", "dose")
                put("referenceId", item.optString("id"))
                put("category", item.optString("category"))
                put("item", item.optString("name"))
                put("dose", item.optString("dose"))
                put("unit", item.optString("unit"))
                put("date", today)
                put("zone", ZoneId.systemDefault().id)
                put("slot", slot)
                if (draft.containsKey(id)) {
                    put("status", "taken")
                    put("actualTime", draft[id])
                } else {
                    put("status", "retracted")
                    remove("actualTime")
                }
            }
        }
        message = if (runCatching { store.saveAll(changes) }.isSuccess) {
            version++
            if (changes.isEmpty()) "No new doses to submit." else "Check-in saved."
        } else "Could not save. Check device storage and retry."
    }

    PageBack { goBack() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (editingReference) "Edit Reference" else "Medication Check-In",
            modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
        if (!editingReference) IconButton(onClick = { editingReference = true }, enabled = !dirty) {
            Icon(Icons.Default.Edit, contentDescription = "Edit Reference", tint = MaterialTheme.colorScheme.primary)
        }
    }
    if (editingReference) {
        items.filter { it.optString("category") == page }.forEach { item ->
            SecondaryButton(onClick = { editing = item }, modifier = Modifier.fillMaxWidth()) { Text(item.optString("name")) }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("medicine" to "Medication", "supplement" to "Supplements").forEach { (id, label) ->
                if (page == id) SolidButton(onClick = { page = id }) { Text(label) }
                else SecondaryButton(onClick = { page = id }) { Text(label) }
            }
        }
        items.filter { it.optString("category") == page }.forEach { item ->
            val itemSlots = slots.filter { it.first.optString("id") == item.optString("id") }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.optString("name"), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Column(horizontalAlignment = Alignment.End) {
                    itemSlots.forEach { (_, slot, label) ->
                        val id = key(item, slot)
                        val checked = draft.containsKey(id)
                        val change: (Boolean) -> Unit = { value ->
                            val legacy = logs.any { it.optString("referenceId") == item.optString("id") &&
                                it.optString("slot").isBlank() && it.optString("status") == "taken" &&
                                assigned.values.none { assignedLog -> assignedLog.optString("id") == it.optString("id") } }
                            if (value && legacy) assignment = item to slot else mark(item, slot, value)
                        }
                        Row(Modifier.heightIn(min = 48.dp)
                            .semantics { contentDescription = item.optString("name") + " " + label.ifBlank { "Taken" } }
                            .toggleable(checked, role = Role.Checkbox, onValueChange = change),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (label.isNotEmpty()) Text(label, style = MaterialTheme.typography.labelMedium)
                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                Checkbox(checked = checked, onCheckedChange = null, colors = CheckboxDefaults.colors(
                                    checkedColor = MaterialTheme.colorScheme.primary, checkmarkColor = MaterialTheme.colorScheme.onPrimary,
                                    uncheckedColor = MaterialTheme.colorScheme.primary,
                                ))
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surface)
        }
        if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
        SolidButton(onClick = ::submit, modifier = Modifier.fillMaxWidth()) { Text("Submit") }
    }

    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("Discard Changes?") },
        text = { Text("Your unsubmitted checkboxes will be discarded.") },
        confirmButton = { SolidButton(onClick = { discard = false; onBack() }) { Text("Discard") } },
        dismissButton = { SecondaryButton(onClick = { discard = false }) { Text("Cancel") } })

    assignment?.let { (item, slot) ->
        val previous = logs.firstOrNull { it.optString("referenceId") == item.optString("id") &&
            it.optString("slot").isBlank() && it.optString("status") == "taken" &&
            assigned.values.none { assignedLog -> assignedLog.optString("id") == it.optString("id") } }
        if (previous != null) AlertDialog(onDismissRequest = { assignment = null },
            title = { Text("Use Earlier Log?") },
            text = { Text("An earlier dose is already recorded. Use it for this checkbox or confirm a separate dose.") },
            confirmButton = { SolidButton(onClick = { mark(item, slot, true, previous); assignment = null }) { Text("Use Earlier Log") } },
            dismissButton = { SecondaryButton(onClick = { mark(item, slot, true); assignment = null }) { Text("Separate Dose") } })
    }
    editing?.let { item ->
        var name by remember(item) { mutableStateOf(item.optString("name")) }
        var dose by remember(item) { mutableStateOf(item.optString("dose")) }
        var unit by remember(item) { mutableStateOf(item.optString("unit")) }
        var label by remember(item) { mutableStateOf(item.optString("label")) }
        var error by remember(item) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Edit Reference") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") })
                    OutlinedTextField(dose, { dose = it }, label = { Text("Listed dose") })
                    OutlinedTextField(unit, { unit = it }, label = { Text("Unit") })
                    OutlinedTextField(label, { label = it }, label = { Text("Schedule or label notes") })
                    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = { SecondaryButton(onClick = {
                if (name.isBlank() || dose.isNotBlank() && unit.isBlank()) {
                    error = "Enter a name and a unit for any dose."
                } else {
                    val updated = JSONObject(item.toString()).apply {
                        put("name", name.trim()); put("dose", dose.trim()); put("unit", unit.trim()); put("label", label.trim())
                    }
                    if (runCatching { reference.update(items.map { if (it.optString("id") == item.optString("id")) updated else it }) }.isSuccess) {
                        version++; editing = null
                    } else error = "Could not save the reference."
                }
            }) { Text("Save") } },
            dismissButton = { SecondaryButton(onClick = { editing = null }) { Text("Cancel") } },
        )
    }
}
