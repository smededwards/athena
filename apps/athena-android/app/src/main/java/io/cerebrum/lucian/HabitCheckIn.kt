package io.cerebrum.lucian

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

internal data class Habit(val id: String, val category: String, val name: String, val weekly: Boolean = false)

internal val habits = listOf(
    Habit("stoic", "Reading", "Daily Stoic"),
    Habit("dad", "Reading", "Daily Dad"),
    Habit("pages", "Reading", "Read 10 Pages"),
    Habit("journal", "Reflection", "Journal Entry"),
    Habit("teeth_am", "Hygiene", "Brush Teeth · Morning"),
    Habit("teeth_pm", "Hygiene", "Brush Teeth · Evening"),
    Habit("shower", "Hygiene", "Shower"),
    Habit("walk", "Activity", "Walk 10 Minutes"),
    Habit("water", "Health", "Drink Enough Water"),
    Habit("meals", "Health", "Eat Regular Meals"),
    Habit("bedtime", "Sleep", "Consistent Bedtime"),
    Habit("tidy", "Home", "10-Minute Tidy"),
    Habit("priorities", "Planning", "Review Today's Priorities"),
    Habit("outside", "Wellbeing", "Get Outside"),
    Habit("social", "Social", "Connect With Someone"),
    Habit("strength", "Activity", "Strength Training", weekly = true),
)

internal fun habitDate(date: LocalDate, weekly: Boolean): LocalDate =
    if (weekly) date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) else date

@Composable
fun HabitCheckIn(store: HealthEntries, onBack: () -> Unit, onDraftChanged: (Boolean) -> Unit) {
    val today = LocalDate.now()
    fun id(habit: Habit) = "habit:" + habitDate(today, habit.weekly) + ":" + habit.id
    val initial = remember(today) {
        val records = store.all().filter { it.optString("kind") == "habit" }.associateBy { it.optString("id") }
        habits.associate { it.id to (records[id(it)]?.optString("status") == "complete") }
    }
    val checked = remember(initial) { mutableStateMapOf<String, Boolean>().apply { putAll(initial) } }
    var saved by remember { mutableStateOf<Map<String, Boolean>>(initial) }
    var message by remember { mutableStateOf("") }
    var discard by remember { mutableStateOf(false) }
    val dirty = checked.toMap() != saved
    TrackHealthDraft(dirty, onDraftChanged)
    fun back() { if (dirty) discard = true else onBack() }
    BackHandler { back() }
    PageBack { back() }
    Text("Habit Check-In", style = MaterialTheme.typography.headlineSmall)
    listOf(false, true).forEach { weekly ->
        Text(if (weekly) "Weekly" else "Daily", style = MaterialTheme.typography.titleLarge)
        habits.filter { it.weekly == weekly }.groupBy { it.category }.forEach { (category, items) ->
            Text(category, style = MaterialTheme.typography.titleMedium)
            items.forEach { habit ->
                val value = checked[habit.id] == true
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .toggleable(value, role = Role.Checkbox) { checked[habit.id] = it; message = "" },
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(habit.name, Modifier.weight(1f))
                    Checkbox(value, onCheckedChange = null)
                }
            }
        }
    }
    if (message.isNotEmpty()) Text(message)
    SolidButton(onClick = {
        val changes = habits.filter { checked[it.id] != saved[it.id] }.map { habit ->
            JSONObject().apply {
                put("schemaVersion", 2); put("kind", "habit"); put("id", id(habit))
                put("date", habitDate(today, habit.weekly).toString())
                put("zone", java.time.ZoneId.systemDefault().id)
                put("habit", habit.name); put("category", habit.category)
                put("frequency", if (habit.weekly) "weekly" else "daily")
                put("status", if (checked[habit.id] == true) "complete" else "incomplete")
            }
        }
        message = if (runCatching { store.saveAll(changes) }.isSuccess) {
            saved = checked.toMap()
            if (changes.isEmpty()) "No changes to save." else "Habits saved."
        } else "Could not save. Check device storage and retry."
    }, modifier = Modifier.fillMaxWidth()) { Text("Save Habits") }
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("Discard Changes?") },
        confirmButton = { SolidButton(onClick = { discard = false; onBack() }) { Text("Discard") } },
        dismissButton = { SecondaryButton(onClick = { discard = false }) { Text("Cancel") } })
}
