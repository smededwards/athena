package io.cerebrum.lucian

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.roundToInt

internal val moodRatings = listOf(
    "mood" to "Mood",
    "focus" to "Focus",
    "starting" to "Starting Tasks",
    "distractibility" to "Staying on Task",
    "energy" to "Managing Energy",
    "overwhelm" to "Managing Overwhelm",
)

internal fun positiveRating(key: String, value: Int, scale: String): Int =
    if (value !in 1..5) 0
    else if (scale != "positive-v1" && key in setOf("starting", "distractibility", "overwhelm")) 6 - value
    else value

private val ratingLabels = listOf("Not Answered", "Difficult", "Hard", "Okay", "Manageable", "Easy")

@Composable
fun MoodCheckIn(existing: JSONObject?, onBack: () -> Unit, onSave: (JSONObject) -> Unit, onDraftChanged: (Boolean) -> Unit) {
    val date = existing?.optString("date")?.takeIf { it.isNotBlank() } ?: LocalDate.now().toString()
    val initial = remember {
        moodRatings.associate { (key, _) ->
            key to positiveRating(key, existing?.optInt(key) ?: 0, existing?.optString("ratingScale") ?: "")
        }
    }
    val scores = remember(initial) { mutableStateMapOf<String, Int>().apply { putAll(initial) } }
    val dirty = scores.toMap() != initial
    var discard by remember { mutableStateOf(false) }
    TrackHealthDraft(dirty, onDraftChanged)
    BackHandler(enabled = dirty) { discard = true }
    PageBack { if (dirty) discard = true else onBack() }
    Text("Mood Check-In", style = MaterialTheme.typography.headlineSmall)
    Text(date, style = MaterialTheme.typography.bodySmall)
    Text("0 = Not Answered · 1 = Difficult · 5 = Easy")
    moodRatings.forEach { (key, label) ->
        val value = scores[key] ?: 0
        Text("$label · $value — ${ratingLabels[value]}", style = MaterialTheme.typography.titleMedium)
        Slider(
            value = value.toFloat(),
            onValueChange = { scores[key] = it.roundToInt().coerceIn(0, 5) },
            valueRange = 0f..5f,
            steps = 4,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
    SolidButton(onClick = {
        val entry = existing?.let { JSONObject(it.toString()) } ?: JSONObject()
        entry.apply {
            put("schemaVersion", 2)
            put("kind", "mood")
            put("id", existing?.optString("id")?.takeIf { it.isNotBlank() } ?: HealthEntries.checkInId(LocalDate.parse(date)))
            put("date", date)
            put("zone", java.time.ZoneId.systemDefault().id)
            put("ratingScale", "positive-v1")
            put("status", if (scores.values.any { it > 0 }) "recorded" else "skipped")
            moodRatings.forEach { (key, _) ->
                val value = scores[key] ?: 0
                if (value == 0) remove(key) else put(key, value)
            }
        }
        onSave(entry)
    }, modifier = Modifier.fillMaxWidth()) { Text("Save Check-In") }
    if (discard) AlertDialog(
        onDismissRequest = { discard = false },
        title = { Text("Discard Changes?") },
        text = { Text("Your unsubmitted ratings will be discarded.") },
        confirmButton = { SolidButton(onClick = { discard = false; onBack() }) { Text("Discard") } },
        dismissButton = { SecondaryButton(onClick = { discard = false }) { Text("Cancel") } },
    )
}
