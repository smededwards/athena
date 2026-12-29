package io.cerebrum.lucian

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime
import java.time.ZonedDateTime

data class Reminder(val time: LocalTime, val names: String, val enabled: Boolean = true)

object MedicationReminders {
    private const val LIMIT = 8
    private const val CHANNEL = "medication_reminders_v2"

    fun read(context: Context): List<Reminder> {
        val raw = context.getSharedPreferences("medication_reminders", Context.MODE_PRIVATE).getString("items", "[]") ?: "[]"
        val array = JSONArray(raw)
        return (0 until minOf(array.length(), LIMIT)).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val time = runCatching { LocalTime.parse(item.optString("time")) }.getOrNull() ?: return@mapNotNull null
            item.optString("names").takeIf { it.isNotBlank() }?.let { Reminder(time, it, item.optBoolean("enabled", true)) }
        }
    }

    fun save(context: Context, items: List<Reminder>) {
        require(items.size <= LIMIT && items.all { it.names.isNotBlank() && it.names.length <= 200 })
        val array = JSONArray()
        items.forEach { array.put(JSONObject().put("time", it.time.toString()).put("names", it.names).put("enabled", it.enabled)) }
        check(context.getSharedPreferences("medication_reminders", Context.MODE_PRIVATE)
            .edit().putString("items", array.toString()).commit()) { "Could not save reminders" }
        schedule(context)
    }

    fun schedule(context: Context, onlyIndex: Int? = null) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val notifications = context.getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, "Medication reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 150, 250)
            }
        )
        val items = read(context)
        for (index in 0 until LIMIT) {
            if (onlyIndex != null && index != onlyIndex) continue
            val intent = Intent(context, MedicationAlarmReceiver::class.java).setAction("io.cerebrum.lucian.MEDICATION_ALARM")
                .putExtra("index", index)
            val pending = PendingIntent.getBroadcast(context, index, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            alarms.cancel(pending)
            val item = items.getOrNull(index) ?: continue
            if (!item.enabled) continue
            val now = ZonedDateTime.now()
            var next = now.toLocalDate().atTime(item.time).atZone(now.zone)
            if (!next.isAfter(now)) next = now.toLocalDate().plusDays(1).atTime(item.time).atZone(now.zone)
            if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms())
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), pending)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), pending)
        }
    }

    fun notify(context: Context, index: Int) {
        val item = read(context).getOrNull(index) ?: return
        if (!item.enabled) return
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val open = Intent(context, MainActivity::class.java).setAction("io.cerebrum.lucian.OPEN_CHECKIN")
            .putExtra("route", "meds").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(context, 100 + index, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_sync)
            .setContentTitle("Medication reminder")
            .setContentText(item.names)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(pending).setAutoCancel(true).build()
        context.getSystemService(NotificationManager::class.java).notify(index, notification)
    }

    fun exactAvailable(context: Context): Boolean = Build.VERSION.SDK_INT < 31 ||
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
}

class MedicationAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "io.cerebrum.lucian.MEDICATION_ALARM") {
            val index = intent.getIntExtra("index", -1)
            MedicationReminders.notify(context, index)
            MedicationReminders.schedule(context, index)
        } else MedicationReminders.schedule(context)
    }
}

@Composable
fun ReminderSettings(context: Context, onEnable: () -> Unit) {
    var items by remember { mutableStateOf(MedicationReminders.read(context)) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var message by remember { mutableStateOf("") }
    Text("Medication Reminders", style = MaterialTheme.typography.titleLarge)
    items.forEachIndexed { index, item ->
        SecondaryButton(onClick = { editing = index }, modifier = Modifier.fillMaxWidth()) {
            Text(item.time.toString() + " · " + item.names + if (item.enabled) "" else " (Off)")
        }
    }
    if (items.size < 8) SecondaryButton(onClick = { editing = items.size }) { Text("Add Reminder") }
    SolidButton(onClick = onEnable) { Text("Enable Notifications") }
    if (message.isNotEmpty()) Text(message)
    editing?.let { index ->
        val original = items.getOrNull(index)
        var time by remember(index) { mutableStateOf(original?.time?.toString() ?: "08:00") }
        var names by remember(index) { mutableStateOf(original?.names ?: "") }
        var enabled by remember(index) { mutableStateOf(original?.enabled ?: true) }
        var error by remember(index) { mutableStateOf("") }
        fun update(next: List<Reminder>) {
            if (runCatching { MedicationReminders.save(context, next) }.isSuccess) {
                items = next; editing = null; message = "Reminders saved."
            } else error = "Could not save reminders."
        }
        AlertDialog(onDismissRequest = { editing = null }, title = { Text("Edit Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(time, { time = it }, label = { Text("Time (HH:mm)") }, singleLine = true)
                    OutlinedTextField(names, { names = it }, label = { Text("Medication Names") })
                    Row { Checkbox(enabled, { enabled = it }); Text("Enabled") }
                    if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = { SolidButton(onClick = {
                val parsed = runCatching { LocalTime.parse(time) }.getOrNull()
                if (parsed == null || names.isBlank() || names.length > 200) error = "Enter a valid time and medication names."
                else update(items.toMutableList().apply {
                    val item = Reminder(parsed, names.trim(), enabled)
                    if (index == size) add(item) else set(index, item)
                })
            }) { Text("Save") } },
            dismissButton = { Row {
                if (original != null) SecondaryButton(onClick = { update(items.filterIndexed { i, _ -> i != index }) }) { Text("Remove") }
                SecondaryButton(onClick = { editing = null }) { Text("Cancel") }
            } })
    }
}
