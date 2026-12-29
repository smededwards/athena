package io.cerebrum.lucian

import androidx.compose.foundation.layout.Arrangement
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

@Composable
fun HealthScreen(
    store: HealthEntries, onCheckDevice: () -> Unit, deviceStatus: String, deviceBusy: Boolean,
    exerciseReady: Boolean, onAllowExercise: () -> Unit, scroll: ScrollState, onDraftChanged: (Boolean) -> Unit,
    route: Pair<String, Long>?, onRouteHandled: () -> Unit, onEnableReminders: () -> Unit,
) {
    val context = LocalContext.current
    var widgetMessage by remember { mutableStateOf("") }
    var version by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var kind by remember { mutableStateOf("") }
    var saveError by remember { mutableStateOf("") }
    val entries = remember(version) { store.all().sortedByDescending { it.optString("updatedAt") } }
    LaunchedEffect(kind) { scroll.scrollTo(0) }
    BackHandler(enabled = kind.isNotEmpty()) { kind = ""; editing = null; version++ }

    LaunchedEffect(route) {
        if (route != null) {
            val target = route.first
            if (target in setOf("checkin", "meds", "habits", "heart", "followups")) {
                editing = if (target == "checkin") entries.find { it.optString("id") == HealthEntries.checkInId(LocalDate.now()) } else null
                saveError = ""
                kind = target
            }
            onRouteHandled()
        }
    }

    fun open(type: String, existing: JSONObject? = null) {
        saveError = ""
        editing = existing
        kind = type
    }
    if (kind == "followups") {
        PageBack { kind = "" }
        FollowUpsScreen()
        return
    }
    if (kind == "reminders") {
        PageBack { kind = "" }
        ReminderSettings(LocalContext.current, onEnableReminders)
        return
    }
    if (kind == "habits") {
        HabitCheckIn(store, onBack = { kind = ""; version++ }, onDraftChanged = onDraftChanged)
        return
    }
    if (kind == "meds") {
        MedicationCheckIn(LocalContext.current, store, onBack = { kind = ""; version++ }, onDraftChanged = onDraftChanged)
        return
    }
    fun saveEntry(entry: JSONObject) {
        if (runCatching { store.save(entry) }.isSuccess) {
            version++
            kind = ""
            editing = null
        } else saveError = "Could not save. Your form is still open; check device storage and retry."
    }
    fun closeEditor() { kind = ""; editing = null; saveError = "" }
    if (kind == "checkin") {
        MoodCheckIn(editing, onBack = ::closeEditor, onSave = ::saveEntry, onDraftChanged = onDraftChanged)
        if (saveError.isNotEmpty()) Text(saveError, color = MaterialTheme.colorScheme.error)
        return
    }
    if (kind.isNotEmpty()) {
        HealthEditor(kind, editing, onCancel = ::closeEditor, onSave = ::saveEntry, onDraftChanged = onDraftChanged)
        if (saveError.isNotEmpty()) Text(saveError, color = MaterialTheme.colorScheme.error)
        return
    }

    Text("Health", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
    Text("Daily check-ins and personal logs are stored privately on this phone.")
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SolidButton(onClick = onCheckDevice, enabled = !deviceBusy, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(20.dp))
                androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
                Text(if (deviceBusy) "Reading Health Connect…" else "Check Daily Device Data")
            }
            if (!exerciseReady) SecondaryButton(onClick = onAllowExercise) { Text("Allow Optional Exercise Data") }
            if (deviceStatus.isNotBlank()) Text(deviceStatus, style = MaterialTheme.typography.bodySmall)
            val today = LocalDate.now()
            SolidButton(onClick = {
                val existing = entries.find { it.optString("id") == HealthEntries.checkInId(today) }
                open("checkin", existing)
            }, modifier = Modifier.fillMaxWidth()) { Text("Today's Mood Check-In") }
            SecondaryButton(onClick = { open("meds") }, modifier = Modifier.fillMaxWidth()) { Text("Medication Check-In") }
            SecondaryButton(onClick = { open("habits") }, modifier = Modifier.fillMaxWidth()) { Text("Habit Check-In") }
            SecondaryButton(onClick = { open("followups") }, modifier = Modifier.fillMaxWidth()) { Text("Gentle Follow-Ups") }
            SecondaryButton(onClick = { open("reminders") }, modifier = Modifier.fillMaxWidth()) { Text("Medication Reminders") }
            SecondaryButton(onClick = { open("heart") }, modifier = Modifier.fillMaxWidth()) { Text("Log Heart Symptoms") }
            SecondaryButton(onClick = {
                val manager = android.appwidget.AppWidgetManager.getInstance(context)
                widgetMessage = if (android.os.Build.VERSION.SDK_INT >= 26 && manager.isRequestPinAppWidgetSupported) {
                    val requested = manager.requestPinAppWidget(android.content.ComponentName(context, CheckInWidget::class.java), null, null)
                    if (requested) "Confirm the widget on your home screen." else "Could not request the widget."
                } else "Add Athena Check-Ins from your launcher’s widget picker."
            }, modifier = Modifier.fillMaxWidth()) { Text("Add Home Screen Widget") }
            if (widgetMessage.isNotEmpty()) Text(widgetMessage, style = MaterialTheme.typography.bodySmall)
            if (!store.supportsMoodHabits()) Text("Mood and habit entries remain on this phone until the updated connector is enabled.", style = MaterialTheme.typography.bodySmall)
            if (!store.supportsSync()) Text("New logs remain on this phone until the connector supports health sync.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun TrackHealthDraft(dirty: Boolean, onChanged: (Boolean) -> Unit) {
    androidx.compose.runtime.LaunchedEffect(dirty) { onChanged(dirty) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { onChanged(false) } }
}

@Composable
private fun HealthEditor(kind: String, existing: JSONObject?, onCancel: () -> Unit, onSave: (JSONObject) -> Unit,
                         onDraftChanged: (Boolean) -> Unit) {
    fun initial(key: String, fallback: String = "") = existing?.optString(key)?.takeUnless { it == "null" } ?: fallback
    var date by remember { mutableStateOf(initial("date", LocalDate.now().toString())) }
    var time by remember { mutableStateOf(initial(if (kind == "dose") "actualTime" else "time",
        if (kind == "heart") LocalDateTime.now().toLocalTime().withSecond(0).withNano(0).toString() else "")) }
    var item by remember { mutableStateOf(initial("item")) }
    var dose by remember { mutableStateOf(initial("dose")) }
    var unit by remember { mutableStateOf(initial("unit")) }
    var status by remember { mutableStateOf(initial("status", "taken")) }
    var category by remember { mutableStateOf(initial("category", "medicine")) }
    var note by remember { mutableStateOf(initial("note")) }
    var duration by remember { mutableStateOf(initial("duration")) }
    var pulse by remember { mutableStateOf(initial("pulse")) }
    var ecg by remember { mutableStateOf(initial("ecg")) }
    var followUp by remember { mutableStateOf(initial("followUp")) }
    var error by remember { mutableStateOf("") }
    val draft = listOf(date, time, item, dose, unit, status, category, note, duration, pulse, ecg, followUp)
    val initialDraft = remember { draft }
    val dirty = draft != initialDraft
    var discard by remember { mutableStateOf(false) }
    TrackHealthDraft(dirty, onDraftChanged)
    fun back() { if (dirty) discard = true else onCancel() }
    BackHandler { back() }
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("Discard Changes?") },
        text = { Text("Your unsubmitted health entry will be discarded.") },
        confirmButton = { SolidButton(onClick = onCancel) { Text("Discard") } },
        dismissButton = { SecondaryButton(onClick = { discard = false }) { Text("Cancel") } })

    PageBack { back() }
    Text(if (kind == "dose") "Medicine or Supplement" else "Heart Symptoms", style = MaterialTheme.typography.headlineSmall)
    Field("Date (YYYY-MM-DD)", date, { date = it })
    if (kind == "dose") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("medicine", "supplement").forEach {
                if (category == it) SolidButton(onClick = { category = it }) { Text(buttonTitle(it)) }
                else SecondaryButton(onClick = { category = it }) { Text(buttonTitle(it)) }
            }
        }
        Field("Medicine or supplement name", item, { item = it })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("taken", "skipped", "unknown").forEach {
                if (status == it) SolidButton(onClick = { status = it }) { Text(buttonTitle(it)) }
                else SecondaryButton(onClick = { status = it }) { Text(buttonTitle(it)) }
            }
        }
        Field("Dose (optional)", dose, { dose = it })
        Field("Unit (e.g. mg)", unit, { unit = it })
        if (status == "taken") Field("Actual time (HH:mm, optional)", time, { time = it })
        Field("Benefit or side effects (optional)", note, { note = it })
    } else {
        Text("If you have chest pain, severe breathlessness or fainting, seek urgent medical help.")
        Field("Onset time (HH:mm)", time, { time = it })
        Field("Symptoms and activity", item, { item = it })
        Field("Duration in minutes (optional)", duration, { duration = it })
        Field("Measured pulse (optional)", pulse, { pulse = it })
        Field("ECG reference (optional)", ecg, { ecg = it })
        Field("Follow-up (optional)", followUp, { followUp = it })
    }
    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
    SolidButton(onClick = {
        val validDate = runCatching { LocalDate.parse(date) }.isSuccess
        val validTime = kind == "dose" && status != "taken" || time.isBlank() ||
            runCatching { java.time.LocalTime.parse(time) }.isSuccess
        val countValid = listOf(duration, pulse).all { it.isBlank() || (it.toIntOrNull()?.let { n -> n >= 0 } == true) }
        val doseValid = dose.isBlank() || (dose.toDoubleOrNull()?.let { it > 0 && it.isFinite() } == true && unit.isNotBlank())
        error = when {
            !validDate || !validTime -> "Enter a valid date and time."
            !countValid -> "Enter non-negative whole numbers for measurements."
            kind == "dose" && (item.isBlank() || !doseValid) -> "Enter an item and a valid dose with its unit if known."
            kind == "heart" && (item.isBlank() || time.isBlank()) -> "Enter the onset time and symptoms."
            else -> ""
        }
        if (error.isEmpty()) {
            val entry = existing?.let { JSONObject(it.toString()) } ?: JSONObject()
            entry.apply {
                put("schemaVersion", 2)
                put("kind", kind)
                put("date", date)
                put("zone", ZoneId.systemDefault().id)
                if (kind == "dose") {
                    put("item", item.trim()); put("category", category); put("dose", dose); put("unit", unit)
                    put("status", status); put("note", note)
                    if (status == "taken" && time.isNotBlank()) put("actualTime", time) else remove("actualTime")
                } else {
                    put("item", item.trim()); put("time", time); put("duration", duration)
                    put("pulse", pulse); put("ecg", ecg); put("followUp", followUp)
                }
            }
            onSave(entry)
        }
    }, modifier = Modifier.fillMaxWidth()) { Text("Save") }
}

@Composable
private fun Field(label: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = change, label = { Text(label) },
        modifier = Modifier.fillMaxWidth(), singleLine = true)
}
