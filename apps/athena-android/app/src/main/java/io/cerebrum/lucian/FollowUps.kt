package io.cerebrum.lucian

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.time.temporal.ChronoUnit

internal data class CheckInPerson(val name: String, val lastContact: LocalDate?, val interval: Int?, val channel: String, val priority: String = "")
internal val firstSuggestionDay: LocalDate = LocalDate.of(2026, 12, 27)

internal fun suggestionDay(date: LocalDate): Boolean =
    !date.isBefore(firstSuggestionDay) && ChronoUnit.DAYS.between(firstSuggestionDay, date) % 2L == 0L

internal fun nextFollowUpTime(now: ZonedDateTime): ZonedDateTime {
    val today = now.toLocalDate().atTime(LocalTime.of(10, 0)).atZone(now.zone)
    return if (today.isAfter(now)) today else today.toLocalDate().plusDays(1).atTime(10, 0).atZone(now.zone)
}

internal fun contactDate(value: String): LocalDate? =
    listOf(DateTimeFormatter.ISO_LOCAL_DATE, DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT))
        .firstNotNullOfOrNull { format -> runCatching { LocalDate.parse(value.trim(), format) }.getOrNull() }

internal fun freshSource(checked: Instant, now: Instant): Boolean {
    val age = Duration.between(checked, now)
    return !age.isNegative && age <= Duration.ofHours(1)
}

internal fun shouldCheck(date: LocalDate, supported: Boolean, notified: String?): Boolean =
    suggestionDay(date) && supported && notified != date.toString()

internal fun selectPerson(
    people: List<CheckInPerson>, today: LocalDate, lastSuggestion: String?, outstanding: Set<String> = emptySet()
): CheckInPerson? {
    val eligible = people.filter { it.name.isNotBlank() && it.name !in outstanding }.distinctBy { it.name }
    val alternatives = eligible.filter { it.name != lastSuggestion }
    fun overdueDays(person: CheckInPerson): Long {
        val date = person.lastContact?.takeUnless { it.isAfter(today) } ?: return 0
        val interval = person.interval?.takeIf { it > 0 } ?: return 0
        return (ChronoUnit.DAYS.between(date, today) - interval).coerceAtLeast(0)
    }
    fun priority(person: CheckInPerson): Int = when (person.priority.trim().lowercase()) {
        "high" -> 3
        "medium" -> 2
        "low" -> 1
        else -> 0
    }
    return (alternatives.ifEmpty { eligible }).maxWithOrNull(
        compareBy<CheckInPerson> { overdueDays(it) > 0 }
            .thenBy { priority(it) }
            .thenBy { overdueDays(it) }
            .thenBy { it.lastContact?.takeUnless { date -> date.isAfter(today) }?.let { date -> ChronoUnit.DAYS.between(date, today) } ?: -1 }
    )
}

object FollowUps {
    private const val WORK = "athena-follow-ups"
    private const val CHANNEL = "gentle-follow-ups-v3"
    private const val NOTIFICATION = 7401
    private fun prefs(context: Context) = context.getSharedPreferences("follow_ups", Context.MODE_PRIVATE)

    fun setSupported(context: Context, supported: Boolean) {
        prefs(context).edit().putBoolean("supported", supported).apply()
    }

    fun schedule(context: Context, reset: Boolean = false, next: Boolean = false) {
        val now = ZonedDateTime.now()
        val target = nextFollowUpTime(now)
        val request = OneTimeWorkRequestBuilder<FollowUpWorker>()
            .setInitialDelay(Duration.between(now, target))
            .setInputData(workDataOf("date" to target.toLocalDate().toString()))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        val policy = if (reset) ExistingWorkPolicy.REPLACE else if (next) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP
        WorkManager.getInstance(context).enqueueUniqueWork(WORK, policy, request)
    }

    fun notify(context: Context, test: Boolean = false, name: String? = null): Boolean {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Gentle follow-ups", NotificationManager.IMPORTANCE_DEFAULT).apply {
            vibrationPattern = longArrayOf(0, 250, 300, 250)
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        })
        if (!manager.areNotificationsEnabled() || manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        val intent = Intent(context, MainActivity::class.java).setAction("io.cerebrum.lucian.OPEN_CHECKIN")
            .putExtra("route", "followups").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val notificationId = if (test) NOTIFICATION + 1 else NOTIFICATION
        val pending = PendingIntent.getActivity(context, notificationId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val publicVersion = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_sync)
            .setContentTitle("Athena Follow-Up")
            .setContentText("Open Athena for your suggestion.")
            .build()
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_sync)
            .setContentTitle(if (test) "Athena Test Reminder" else "A Gentle Check-In")
            .setContentText(when {
                name != null -> "Consider checking in with $name."
                test -> "Your follow-up notifications are working."
                else -> "There’s a connection you might like to revisit."
            })
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(pending).setAutoCancel(true).build()
        manager.notify(notificationId, notification)
        return true
    }

    fun refresh(context: Context, date: LocalDate, preview: Boolean = false): Boolean {
        val p = prefs(context)
        if (!preview && !shouldCheck(date, p.getBoolean("supported", false), p.getString("notified", null))) return true
        val endpoint = URL(BuildConfig.LUCIAN_SYNC_ENDPOINT)
        require(endpoint.protocol == "https")
        val connection = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 30000
            readTimeout = 30000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        val body = JSONObject().put("token", BuildConfig.LUCIAN_SYNC_TOKEN).put("operation", "followupsV1").toString()
        val response = try {
            connection.outputStream.use { it.write(body.toByteArray()) }
            if (connection.responseCode !in 200..299) return false
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally { connection.disconnect() }
        val data = response.optJSONObject("followupsV1") ?: return false
        if (!response.optBoolean("ok")) return false
        val checked = runCatching { Instant.parse(data.optString("checkedAt")) }.getOrNull() ?: return false
        if (!freshSource(checked, Instant.now())) return false
        val source = data.optString("sheetUrl")
        val uri = runCatching { java.net.URI(source) }.getOrNull() ?: return false
        if (uri.scheme != "https" || uri.host != "docs.google.com") return false
        val array = data.optJSONArray("people") ?: return false
        val people = (0 until array.length()).mapNotNull { index ->
            val row = array.optJSONObject(index) ?: return@mapNotNull null
            CheckInPerson(row.optString("name").take(120), contactDate(row.optString("lastContact")),
                row.optString("intervalDays").toIntOrNull()?.takeIf { it > 0 }, row.optString("channel").take(80), row.optString("priority"))
        }
        if (preview) p.edit().putBoolean("supported", true).apply()
        val person = selectPerson(people, date, p.getString("lastName", null))
        if (person == null) {
            p.edit().remove("detail").remove("source").apply()
            return !preview
        }
        val detail = JSONObject().put("name", person.name).put("date", person.lastContact?.toString() ?: "")
            .put("channel", person.channel).put("checkedAt", checked.toString())
        p.edit().putString("detail", detail.toString()).putString("source", source).commit()
        val posted = notify(context, test = preview, name = person.name)
        if (posted && !preview) p.edit().putString("notified", date.toString()).putString("lastName", person.name).commit()
        return if (preview) posted else true
    }

    fun detail(context: Context): Pair<JSONObject, String>? {
        val p = prefs(context)
        val detail = p.getString("detail", null) ?: return null
        return runCatching { JSONObject(detail) to p.getString("source", "").orEmpty() }.getOrNull()
    }
}

class FollowUpWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val date = runCatching { LocalDate.parse(inputData.getString("date")) }.getOrNull()
        val today = LocalDate.now()
        val ok = if (date == today) runCatching { FollowUps.refresh(applicationContext, today) }.getOrDefault(false) else true
        if (!ok && runAttemptCount < 2 && date == today) return Result.retry()
        FollowUps.schedule(applicationContext, next = true)
        return Result.success()
    }
}

class FollowUpClockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        FollowUps.schedule(context, reset = true)
    }
}

@Composable
fun FollowUpsScreen() {
    val context = LocalContext.current
    var status by remember { mutableStateOf("") }
    var version by remember { mutableStateOf(0) }
    var previewPending by remember { mutableStateOf(false) }
    var permissionForPreview by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun previewLive() {
        if (previewPending) return
        previewPending = true
        status = "Checking the live sheet…"
        scope.launch {
            val posted = withContext(Dispatchers.IO) {
                runCatching { FollowUps.refresh(context, LocalDate.now(), preview = true) }.getOrDefault(false)
            }
            version++
            previewPending = false
            status = if (posted) "Live reminder sent." else "Could not send a live reminder. Check notifications and the connector."
        }
    }
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && permissionForPreview) previewLive()
        else status = if (granted && FollowUps.notify(context, test = true)) "Test notification sent." else "Notifications are disabled."
    }
    Text("Gentle Follow-Ups", style = MaterialTheme.typography.headlineSmall)
    Text("Athena checks for suggestions around 10am on alternate days.")
    val detail = remember(version) { FollowUps.detail(context) }
    if (detail != null) {
        val (person, source) = detail
        val checked = runCatching { Instant.parse(person.optString("checkedAt")) }.getOrNull()
        val fresh = checked != null && !checked.isAfter(Instant.now()) && Duration.between(checked, Instant.now()) < Duration.ofDays(2)
        if (fresh) {
            Text("Consider checking in with ${person.optString("name")}.")
            if (person.optString("date").isNotBlank()) Text("Last contact: ${person.optString("date")}")
            if (person.optString("channel").isNotBlank()) Text("Preferred channel: ${person.optString("channel")}")
            Text("Sheet checked: $checked")
        } else Text("The previous suggestion is out of date.")
        SecondaryButton(onClick = {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(source)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { status = "Could not open the sheet." }
        }) { Text("Open Check-Ins Sheet") }
    } else Text("No current suggestion. The connector must support follow-ups and the sheet must be available.")
    Text("Corvus reply reminders need a verified source of outstanding replies. Gmail access is not enabled on this phone.")
    SecondaryButton(onClick = {
        permissionForPreview = true
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else previewLive()
    }, enabled = !previewPending) { Text("Send Live Check-In Preview") }
    SecondaryButton(onClick = {
        permissionForPreview = false
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else status = if (FollowUps.notify(context, test = true)) "Test notification sent." else "Notifications are disabled."
    }) { Text("Send Test Notification") }
    if (status.isNotEmpty()) Text(status)
}
