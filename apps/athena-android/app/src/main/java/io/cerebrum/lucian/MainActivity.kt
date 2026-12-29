package io.cerebrum.lucian

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val LucianNavy = Color(0xFF0B1F3A)
private val LucianDeep = Color(0xFF08162B)
private val LucianBlue = Color(0xFF8AB4F8)
private val LucianSurface = Color(0xFF132B49)

private val LucianColors = darkColorScheme(
    primary = LucianBlue,
    onPrimary = Color(0xFF08213F),
    secondary = Color(0xFFB5CFF8),
    background = LucianDeep,
    onBackground = Color(0xFFE7EDF6),
    surface = LucianSurface,
    onSurface = Color(0xFFE7EDF6),
    surfaceVariant = Color(0xFF203B5D),
    onSurfaceVariant = Color(0xFFC1D0E3),
)

class MainActivity : ComponentActivity() {
    private var requestedRoute by mutableStateOf<Pair<String, Long>?>(null)
    private var activeRoute by mutableStateOf<Pair<String, Long>?>(null)
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) requestExactAlarms()
    }

    private fun requestExactAlarms() {
        if (android.os.Build.VERSION.SDK_INT >= 31 && !MedicationReminders.exactAvailable(this)) {
            startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:$packageName")))
        } else MedicationReminders.schedule(this)
    }

    private fun enableReminders() {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else requestExactAlarms()
    }

    private fun handleCheckInIntent(intent: Intent) {
        if (intent.action == "io.cerebrum.lucian.OPEN_CHECKIN") {
            intent.getStringExtra("route")?.takeIf { it in setOf("checkin", "meds", "habits", "heart", "followups") }
                ?.let { requestedRoute = it to System.nanoTime() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCheckInIntent(intent)
    }

    private var vaultUri: Uri? = null
    private val vaultSync by lazy { VaultGitSync(this) }
    private val tokenStore by lazy { VaultTokenStore(this) }
    private val healthReader by lazy { HealthCaptureReader(this) }
    private val capturePermissions = arrayOf(
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.READ_SMS,
        Manifest.permission.READ_CONTACTS,
    )

    private var statusMessage by mutableStateOf("")
    private var toolsMessage by mutableStateOf("")
    private var lastSynced by mutableStateOf("No successful sync yet.")
    private var vaultMessage by mutableStateOf("")
    private var lastVaultSync by mutableStateOf("No vault sync recorded yet.")
    private var vaultToken by mutableStateOf("")
    private var hasSavedVaultToken by mutableStateOf(false)
    private var vaultError by mutableStateOf(false)
    private var vaultFolderAvailable by mutableStateOf(false)
    private var vaultBusy by mutableStateOf(false)
    private var captureBusy by mutableStateOf(false)
    private var healthBusy by mutableStateOf(false)
    private var syncBusy by mutableStateOf(false)
    private var phoneReady by mutableStateOf(false)
    private var healthReady by mutableStateOf(false)
    private var healthBackgroundAvailable by mutableStateOf(false)
    private var healthBackgroundReady by mutableStateOf(false)
    private var dailyHealthBusy by mutableStateOf(false)
    private var dailyHealthStatus by mutableStateOf("")
    private var exerciseReady by mutableStateOf(false)
    private var pendingVaultAction by mutableStateOf<String?>(null)

    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            getPreferences(MODE_PRIVATE).edit().putString("vault_uri", uri.toString()).apply()
            vaultUri = uri
            vaultFolderAvailable = true
            vaultError = false
            getSharedPreferences("vault_sync_state", MODE_PRIVATE).edit().remove("last_failure").apply()
            vaultMessage = "Folder selected."
        }
    }

    private val capturePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        phoneReady = capturePermissions.all { grants[it] == true || checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
        toolsMessage = if (phoneReady) "Phone access ready."
        else "${grants.count { it.value }} of ${capturePermissions.size} permissions granted."
    }

    private val healthPermissionLauncher = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) {
        refreshState()
        toolsMessage = "Health Connect permissions updated."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        handleCheckInIntent(intent)
        MedicationReminders.schedule(this)
        FollowUps.schedule(this)
        vaultUri = getPreferences(MODE_PRIVATE).getString("vault_uri", null)?.let(Uri::parse)
        hasSavedVaultToken = tokenStore.hasToken()
        lastVaultSync = VaultSyncRunLog(this).summary()
        val savedVaultError = getSharedPreferences("vault_sync_state", MODE_PRIVATE).getString("last_failure", null)
        vaultError = savedVaultError != null
        vaultMessage = savedVaultError ?: if (vaultUri == null) "Choose a folder." else ""
        WeeklySyncScheduler.schedule(this)
        if (intent.action == "io.cerebrum.lucian.SCHEDULE_1800_TEST") {
            WeeklySyncScheduler.scheduleOneOffAt(this, LocalTime.of(18, 0))
        }
        refreshState()
        refreshVaultAccess()
        setContent {
            MaterialTheme(colorScheme = LucianColors) {
                LucianApp(
                    statusMessage = statusMessage,
                    lastSynced = lastSynced,
                    toolsMessage = toolsMessage,
                    vaultMessage = vaultMessage,
                    vaultError = vaultError,
                    vaultBusy = vaultBusy,
                    vaultFolderAvailable = vaultFolderAvailable,
                    hasSavedVaultToken = hasSavedVaultToken,
                    vaultToken = vaultToken,
                    phoneReady = phoneReady,
                    healthReady = healthReady,
                    healthBackgroundAvailable = healthBackgroundAvailable,
                    healthBackgroundReady = healthBackgroundReady,
                    captureBusy = captureBusy,
                    healthBusy = healthBusy,
                    dailyHealthBusy = dailyHealthBusy,
                    dailyHealthStatus = dailyHealthStatus,
                    onCheckDailyHealth = ::checkDailyHealth,
                    exerciseReady = exerciseReady,
                    onAllowExercise = ::requestExercisePermission,
                    syncBusy = syncBusy,
                    pendingVaultAction = pendingVaultAction,
                    onSync = ::runWeeklySync,
                    onRequestPhone = ::requestCapturePermissions,
                    onCapturePhone = ::runLocalCapture,
                    onRequestHealth = ::requestHealthPermissions,
                    onCaptureHealth = ::runHealthCapture,
                    onChooseVault = { folderPicker.launch(null) },
                    onVaultTokenChange = { vaultToken = it },
                    onSaveVaultToken = ::saveVaultToken,
                    onPullVault = { pendingVaultAction = "Pull from GitHub" },
                    onCancelVaultAction = { pendingVaultAction = null },
                    onConfirmVaultAction = { action ->
                        pendingVaultAction = null
                        confirmVaultAction(action)
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        MedicationReminders.schedule(this)
        refreshState()
        refreshVaultAccess()
    }

    private fun refreshVaultAccess() {
        val uri = vaultUri ?: return
        lifecycleScope.launch(Dispatchers.IO) {
            val available = runCatching {
                val folder = androidx.documentfile.provider.DocumentFile.fromTreeUri(this@MainActivity, uri)
                folder != null && folder.isDirectory && folder.canRead() && folder.canWrite()
            }.getOrDefault(false)
            withContext(Dispatchers.Main) {
                vaultFolderAvailable = available
                if (!vaultBusy && !available) {
                    vaultError = true
                    vaultMessage = "Folder access lost. Choose the folder again. The GitHub pull may not have reached Obsidian."
                    getSharedPreferences("vault_sync_state", MODE_PRIVATE).edit().putString("last_failure", vaultMessage).apply()
                }
            }
        }
    }

    private fun refreshState() {
        lastSynced = lastSyncedLabel()
        phoneReady = capturePermissions.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
        lifecycleScope.launch {
            runCatching {
                val granted = healthReader.grantedPermissions()
                exerciseReady = HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted
                healthReady = granted.containsAll(healthReader.requiredPermissions())
                healthBackgroundAvailable = healthReader.backgroundReadAvailable()
                healthBackgroundReady = healthBackgroundAvailable &&
                    HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND in granted
            }.onFailure {
                healthReady = false
                exerciseReady = false
                healthBackgroundAvailable = false
                healthBackgroundReady = false
            }
        }
    }

    private fun requestCapturePermissions() {
        val missing = capturePermissions.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) {
            phoneReady = true
            runLocalCapture()
        } else capturePermissionLauncher.launch(missing.toTypedArray())
    }

    private fun runLocalCapture() {
        captureBusy = true
        toolsMessage = "Checking phone data…"
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { LocalCaptureReader(this@MainActivity).read() }
                .onSuccess { result ->
                    writeCaptureFiles(result)
                    withContext(Dispatchers.Main) {
                        captureBusy = false
                        toolsMessage = "${result.calls.size} calls · ${result.messages.size} texts checked."
                    }
                }
                .onFailure { error -> withContext(Dispatchers.Main) {
                    captureBusy = false
                    toolsMessage = "Phone check failed. See History."
                } }
        }
    }

    private fun requestHealthPermissions() {
        when (HealthConnectClient.getSdkStatus(this)) {
            HealthConnectClient.SDK_AVAILABLE -> {
                lifecycleScope.launch {
                    runCatching {
                        val granted = healthReader.grantedPermissions()
                        val missing = (healthReader.requiredPermissions() - granted).toMutableSet()
                        if (healthReader.backgroundReadAvailable()) {
                            if (HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND !in granted) {
                                missing += HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND
                            }
                        } else if (missing.isEmpty()) {
                            toolsMessage = "Background health reads are unavailable on this device. Run a health check while Athena is open."
                            return@launch
                        }
                        healthPermissionLauncher.launch(missing)
                    }.onFailure {
                        toolsMessage = "Could not open Health Connect permissions. Check Android Settings."
                    }
                }
            }
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> toolsMessage = "Update Health Connect to use health data."
            else -> toolsMessage = "Health Connect unavailable."
        }
    }

    private fun requestExercisePermission() {
        if (HealthConnectClient.getSdkStatus(this) != HealthConnectClient.SDK_AVAILABLE) {
            dailyHealthStatus = "Health Connect is unavailable or needs an update."
            return
        }
        healthPermissionLauncher.launch(setOf(HealthPermission.getReadPermission(ExerciseSessionRecord::class)))
    }

    private fun runHealthCapture() {
        healthBusy = true
        toolsMessage = "Checking health data…"
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { healthReader.readLastSevenDays() }
                .onSuccess { result -> withContext(Dispatchers.Main) {
                    healthBusy = false
                    val average = result.averageHeartRate?.let { "%.1f bpm".format(it) } ?: "No heart-rate data"
                    val weight = result.latestWeightKg?.let { "%.1f kg".format(it) } ?: "No weight data"
                    toolsMessage = "7 days · ${result.steps} steps · $average · ${"%.1f".format(result.sleepHours)}h sleep · $weight"
                } }
                .onFailure { error -> withContext(Dispatchers.Main) {
                    healthBusy = false
                    toolsMessage = "Health check failed. See History."
                } }
        }
    }

    private fun runWeeklySync() {
        if (capturePermissions.any { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }) {
            SyncRunLog(this).failed("Required phone, message, or contact permission is missing", "manual")
            lastSynced = lastSyncedLabel()
            statusMessage = "Allow phone access in Settings."
            return
        }
        SyncRunLog(this).started()
        syncBusy = true
        statusMessage = "Syncing…"
        lastSynced = lastSyncedLabel()
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val local = LocalCaptureReader(this@MainActivity).readRecent()
                val health = readHealthForSync(this@MainActivity, background = false)
                writeCaptureFiles(local)
                val result = SyncClient(this@MainActivity).postWeeklyCapture(local, health.capture)
                result to listOfNotNull(health.warning, result.dailyWarning).joinToString("; ").ifBlank { null }
            }.onSuccess { (result, healthWarning) -> withContext(Dispatchers.Main) {
                SyncRunLog(this@MainActivity).succeeded(result, healthWarning, "manual")
                syncBusy = false
                lastSynced = lastSyncedLabel()
                statusMessage = if (healthWarning == null) {
                    val healthLabel = when {
                        result.healthAdded == 1 -> "+1 health row"
                        result.healthAdded > 1 -> "+${result.healthAdded} health rows"
                        else -> "Health checked · no new row reported"
                    }
                    "+${result.callsAdded} calls · +${result.smsAdded} texts · $healthLabel"
                } else {
                    "+${result.callsAdded} calls · +${result.smsAdded} texts · $healthWarning"
                }
            } }.onFailure { error -> withContext(Dispatchers.Main) {
                SyncRunLog(this@MainActivity).failed(error, "manual")
                syncBusy = false
                lastSynced = lastSyncedLabel()
                statusMessage = "Sync failed. See History."
            } }
        }
    }

    private fun checkDailyHealth() {
        dailyHealthBusy = true
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                var stage = "initialisation"
                try {
                    val rows = kotlinx.coroutines.withTimeoutOrNull(30_000) {
                        DailyHealthReader(this@MainActivity).lastSevenDays(onStage = { stage = it })
                    }
                    if (rows == null) return@withContext "Health Connect timed out while reading $stage."
                    (0 until rows.length()).joinToString("\n") { index ->
                        val row = rows.getJSONObject(index)
                        fun metric(key: String, unit: String): String =
                            if (row.isNull(key)) "—" else "${row.optString(key)} $unit"
                        val sleep = if (row.isNull("sleepSeconds")) "—" else "%.1f h".format(Locale.UK, row.optLong("sleepSeconds") / 3600.0)
                        "${row.optString("date")} · ${metric("steps", "steps")} · $sleep sleep" +
                            (if (row.optBoolean("sleepOverlap")) " (overlap)" else "") +
                            "\nHeart rate: ${metric("averageHeartRateBpm", "bpm")} · Weight: ${metric("weightKg", "kg")}" +
                            (if (!row.isNull("exerciseSeconds")) "\nExercise: ${row.optLong("exerciseSeconds") / 60} min" else "") +
                            (row.optJSONArray("warnings")?.let { "\n${it.optString(0)}" } ?: "")
                    }.ifBlank { "No device records found. Check Health Connect permissions and source apps." }
                } catch (error: kotlinx.coroutines.CancellationException) {
                    throw error
                } catch (error: Exception) {
                    "Could not read $stage (${error.javaClass.simpleName}). Check permissions in Settings."
                }
            }
            dailyHealthStatus = result
            dailyHealthBusy = false
        }
    }

    private fun confirmVaultAction(action: String) {
        val uri = vaultUri
        if (uri == null) {
            vaultMessage = "Choose a folder first."
            return
        }
        val token = vaultToken.ifBlank { tokenStore.read() }
        if (token.isBlank()) {
            vaultError = true
            vaultMessage = "Add your GitHub token."
            return
        }
        if (vaultToken.isNotBlank()) {
            tokenStore.save(vaultToken)
            hasSavedVaultToken = true
            vaultToken = ""
        }
        vaultError = false
        vaultBusy = true
        val syncAction = "Pull"
        val vaultSyncLog = VaultSyncRunLog(this)
        vaultSyncLog.started(syncAction)
        lastVaultSync = vaultSyncLog.summary()
        vaultMessage = "Pulling…"
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                vaultSync.pull(uri, token)
            }.onSuccess { message -> withContext(Dispatchers.Main) {
                vaultBusy = false
                vaultError = false
                vaultMessage = ""
                vaultSyncLog.succeeded(syncAction, message)
                lastVaultSync = vaultSyncLog.summary()
                getSharedPreferences("vault_sync_state", MODE_PRIVATE).edit().remove("last_failure").apply()
            } }.onFailure { error -> withContext(Dispatchers.Main) {
                vaultSyncLog.failed(syncAction, error)
                vaultBusy = false
                vaultError = true
                vaultMessage = vaultFailureMessage(error)
                lastVaultSync = vaultSyncLog.summary()
            } }
        }
    }

    private fun saveVaultToken() {
        if (vaultToken.isBlank()) {
            vaultError = true
            vaultMessage = "Enter a token."
            return
        }
        tokenStore.save(vaultToken)
        hasSavedVaultToken = true
        vaultToken = ""
        vaultError = false
        vaultMessage = "Token saved."
    }

    private fun vaultFailureMessage(error: Throwable): String {
        val detail = generateSequence(error) { it.cause }
            .mapNotNull { it.message }
            .joinToString(" ")
        val normalized = detail.lowercase(Locale.UK)
        return when {
            normalized.contains("selected vault folder is no longer available") ||
                normalized.contains("could not create the vault folder") ||
                normalized.contains("cannot write to the selected vault folder") ->
                "Can't access the folder. Choose it again. Pull may not have completed."
            normalized.contains("authentication") || normalized.contains("not authorized") ||
                normalized.contains("invalid credentials") || normalized.contains("http 401") || normalized.contains("http 403") ->
                "GitHub rejected the token. Replace it and retry."
            else -> "Pull failed. Check internet and folder access. See History."
        }
    }

    private fun writeCaptureFiles(result: LocalCapture) {
        val exportDirectory = getExternalFilesDir(null) ?: filesDir
        writeCsv(File(exportDirectory, "lucian-calls.csv"), "Record ID,Occurred At,From Number,Contact Name,Call Length,Direction") {
            result.calls.forEach { call ->
                it.appendLine(csv(call.recordId, Instant.ofEpochMilli(call.occurredAt).toString(), call.number, call.contactName.orEmpty(), call.durationSeconds.toString(), call.direction))
            }
        }
        writeCsv(File(exportDirectory, "lucian-sms.csv"), "Record ID,Occurred At,From Number,Contact Name,Text,Direction") {
            result.messages.forEach { message ->
                it.appendLine(csv(message.recordId, Instant.ofEpochMilli(message.occurredAt).toString(), message.address, message.contactName.orEmpty(), message.body, message.direction))
            }
        }
    }

    private fun writeCsv(file: File, header: String, rows: (StringBuilder) -> Unit) {
        val content = StringBuilder().appendLine(header)
        rows(content)
        file.writeText(content.toString())
    }

    private fun csv(vararg values: String): String = values.joinToString(",") { value ->
        "\"${value.replace("\"", "\"\"")}\""
    }

    private fun lastSyncedLabel(): String {
        val preferences = getSharedPreferences("sync_state", MODE_PRIVATE)
        fun formatTimestamp(key: String): String {
            val timestamp = preferences.getLong(key, 0L)
            if (timestamp == 0L) return "never"
            return Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.UK))
        }
        val outcome = preferences.getString(SyncRunLog.KEY_LAST_OUTCOME, "Not run")
        val attemptAt = preferences.getLong(SyncRunLog.KEY_LAST_ATTEMPT, 0L)
        val successAt = preferences.getLong("last_synced_at", 0L)
        val attempt = formatTimestamp(SyncRunLog.KEY_LAST_ATTEMPT)
        val success = formatTimestamp("last_synced_at")
        return when {
            successAt == 0L -> "Never synced · Attempt $attempt · $outcome"
            attemptAt == successAt -> "Last sync $success · $outcome"
            else -> "Last success $success · Attempt $attempt · $outcome"
        }
    }

    private fun phoneHealthSyncErrors(): String {
        val otherLog = File(filesDir, "sync-errors.log")
        if (!otherLog.exists()) return "No errors recorded."
        return otherLog.readLines().mapNotNull { line ->
            val fields = line.split(" | ", limit = 3)
            if (fields.size < 3) return@mapNotNull null
            val timestamp = runCatching {
                Instant.parse(fields[0]).atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.UK))
            }.getOrNull() ?: return@mapNotNull null
            val error = fields[2]
            val summary = when {
                error.contains("background access", ignoreCase = true) -> "Health background access needed"
                error.contains("Grant Health Connect access", ignoreCase = true) -> "Health data permission missing"
                error.contains("health.connect", ignoreCase = true) -> "Health read failed"
                else -> error.substringBefore(':').take(48)
            }
            "$timestamp · $summary"
        }.takeLast(20).joinToString("\n").ifBlank { "No errors recorded." }
    }

    @Composable
    private fun LucianApp(
        statusMessage: String,
        lastSynced: String,
        toolsMessage: String,
        vaultMessage: String,
        vaultError: Boolean,
        vaultBusy: Boolean,
        vaultFolderAvailable: Boolean,
        hasSavedVaultToken: Boolean,
        vaultToken: String,
        phoneReady: Boolean,
        healthReady: Boolean,
        healthBackgroundAvailable: Boolean,
        healthBackgroundReady: Boolean,
        captureBusy: Boolean,
        healthBusy: Boolean,
        dailyHealthBusy: Boolean,
        dailyHealthStatus: String,
        onCheckDailyHealth: () -> Unit,
        exerciseReady: Boolean,
        onAllowExercise: () -> Unit,
        syncBusy: Boolean,
        pendingVaultAction: String?,
        onSync: () -> Unit,
        onRequestPhone: () -> Unit,
        onCapturePhone: () -> Unit,
        onRequestHealth: () -> Unit,
        onCaptureHealth: () -> Unit,
        onChooseVault: () -> Unit,
        onVaultTokenChange: (String) -> Unit,
        onSaveVaultToken: () -> Unit,
        onPullVault: () -> Unit,
        onCancelVaultAction: () -> Unit,
        onConfirmVaultAction: (String) -> Unit,
    ) {
        var selected by remember { mutableStateOf(3) }
        var healthDraftDirty by remember { mutableStateOf(false) }
        var pendingNavigation by remember { mutableStateOf<Int?>(null) }
        var pendingRoute by remember { mutableStateOf<Pair<String, Long>?>(null) }
        LaunchedEffect(requestedRoute) {
            requestedRoute?.let {
                if (healthDraftDirty) pendingRoute = it
                else { selected = 3; activeRoute = it }
                requestedRoute = null
            }
        }
        fun navigate(index: Int) {
            if (healthDraftDirty && index != selected) pendingNavigation = index else selected = index
        }
        val screenScroll = rememberScrollState()
        LaunchedEffect(selected) { screenScroll.scrollTo(0) }
        val snackbarHostState = remember { SnackbarHostState() }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = { LucianTopBar() },
        ) { padding ->
            BoxWithConstraints(Modifier.fillMaxSize().padding(padding).imePadding()) {
                val expanded = maxWidth >= 600.dp
                val navItems = listOf("Sync", "Vault", "Settings", "Health")
                val navOrder = listOf(3, 0, 1, 2)
                val navIcons = listOf(R.drawable.ic_sync, R.drawable.ic_folder, null, null)
                val content: @Composable (Modifier) -> Unit = { contentModifier ->
                    Column(
                        contentModifier.fillMaxSize().verticalScroll(screenScroll)
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        when (selected) {
                            0 -> SyncScreen(statusMessage, lastSynced, syncBusy, onSync)
                            1 -> VaultScreen(
                                vaultMessage, lastVaultSync, vaultError, vaultBusy, vaultFolderAvailable,
                                hasSavedVaultToken, vaultToken, onChooseVault,
                                onVaultTokenChange, onSaveVaultToken, onPullVault,
                            )
                            2 -> SettingsScreen(
                                toolsMessage, phoneReady, healthReady, healthBackgroundAvailable,
                                healthBackgroundReady, captureBusy, healthBusy,
                                onRequestPhone, onCapturePhone, onRequestHealth, onCaptureHealth,
                            ) { selected = 4 }
                            3 -> HealthScreen(
                                remember { HealthEntries(this@MainActivity) },
                                onCheckDailyHealth, dailyHealthStatus, dailyHealthBusy, exerciseReady, onAllowExercise, screenScroll,
                                onDraftChanged = { healthDraftDirty = it },
                                route = activeRoute, onRouteHandled = { activeRoute = null },
                                onEnableReminders = ::enableReminders,
                            )
                            else -> HistoryScreen(
                                VaultSyncRunLog(this@MainActivity).history(),
                                phoneHealthSyncErrors(),
                            )
                        }
                    }
                }
                if (expanded) {
                    Row(Modifier.fillMaxSize()) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            navOrder.forEach { index ->
                                val label = navItems[index]
                                NavigationRailItem(
                                    selected = if (index == 2) selected == 2 || selected == 4 else selected == index,
                                    onClick = { navigate(index) },
                                    icon = {
                                        val tint = if (selected == index || index == 2 && selected == 4) LucianNavy else MaterialTheme.colorScheme.onSurfaceVariant
                                        val drawable = navIcons[index]
                                        if (drawable == null) Icon(if (index == 3) Icons.Default.Favorite else Icons.Default.Settings, contentDescription = null, tint = tint)
                                        else Image(painterResource(drawable), contentDescription = null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(tint))
                                    },
                                    label = { Text(label) },
                                    alwaysShowLabel = true,
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = LucianNavy,
                                        selectedTextColor = LucianNavy,
                                        indicatorColor = LucianBlue,
                                    ),
                                )
                            }
                        }
                        content(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        content(Modifier.weight(1f))
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            navOrder.forEach { index ->
                                val label = navItems[index]
                                val itemSelected = if (index == 2) selected == 2 || selected == 4 else selected == index
                                val tint = if (itemSelected) LucianNavy else MaterialTheme.colorScheme.onSurfaceVariant
                                Column(
                                    modifier = Modifier.weight(1f).height(80.dp)
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(if (itemSelected) LucianBlue else Color.Transparent)
                                        .clickable { navigate(index) }
                                        .padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    val drawable = navIcons[index]
                                    if (drawable == null) Icon(if (index == 3) Icons.Default.Favorite else Icons.Default.Settings, contentDescription = null, tint = tint)
                                    else Image(painterResource(drawable), contentDescription = null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(tint))
                                    Spacer(Modifier.size(4.dp))
                                    Text(label, color = tint, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
        pendingRoute?.let { route ->
            AlertDialog(onDismissRequest = { pendingRoute = null }, title = { Text("Discard Changes?") },
                text = { Text("Your unsubmitted health check-in will be discarded.") },
                confirmButton = { SolidButton(onClick = {
                    healthDraftDirty = false
                    selected = 3
                    activeRoute = route
                    pendingRoute = null
                }) { Text("Discard") } },
                dismissButton = { SecondaryButton(onClick = { pendingRoute = null }) { Text("Cancel") } })
        }
        pendingNavigation?.let { destination ->
            AlertDialog(
                onDismissRequest = { pendingNavigation = null },
                title = { Text("Discard Changes?") },
                text = { Text("Your unsubmitted health check-in will be discarded.") },
                confirmButton = { SolidButton(onClick = { healthDraftDirty = false; selected = destination; pendingNavigation = null }) { Text("Discard") } },
                dismissButton = { SecondaryButton(onClick = { pendingNavigation = null }) { Text("Cancel") } },
            )
        }
        if (pendingVaultAction != null) {
            AlertDialog(
                onDismissRequest = onCancelVaultAction,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Image(
                            painterResource(R.drawable.ic_github),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            colorFilter = ColorFilter.tint(LocalContentColor.current),
                        )
                        Text(pendingVaultAction)
                    }
                },
                text = { Text("Updates this phone from GitHub. Pull stops if a matching vault file has local changes.") },
                confirmButton = { SecondaryButton(onClick = { onConfirmVaultAction(pendingVaultAction) }) { Text("Continue") } },
                dismissButton = { SecondaryButton(onClick = onCancelVaultAction) { Text("Cancel") } },
            )
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun LucianTopBar() {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(color = LucianNavy, shape = MaterialTheme.shapes.medium) {
                        Image(painterResource(R.drawable.lucian_icon_foreground), "Athena italic alpha icon", Modifier.size(38.dp).padding(5.dp))
                    }
                    Column {
                        Text("Athena", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text("Personal sync", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(containerColor = LucianDeep),
        )
    }

    @Composable
    private fun SyncScreen(status: String, lastSynced: String, busy: Boolean, onSync: () -> Unit) {
        Text("Daily Sync", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text("Calls · texts · health", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(colors = CardDefaults.cardColors(containerColor = LucianSurface)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(painterResource(R.drawable.ic_sync), contentDescription = null, modifier = Modifier.size(24.dp), colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary))
                    Text("Daily · 06:00", style = MaterialTheme.typography.titleMedium)
                }
                Text(lastSynced, style = MaterialTheme.typography.bodyMedium)
                if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SolidButton(onClick = onSync, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Image(
                        painterResource(R.drawable.ic_sync),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        colorFilter = ColorFilter.tint(LocalContentColor.current),
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(if (busy) "Syncing" else "Sync Now")
                }
            }
        }
    }

    @Composable
    private fun HistoryScreen(vaultHistory: String, otherHistory: String) {
        Text("History", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Card(colors = CardDefaults.cardColors(containerColor = LucianSurface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Vault", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(vaultHistory, style = MaterialTheme.typography.bodySmall)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = LucianSurface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Phone + Health Errors", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(otherHistory, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    @Composable
    private fun VaultScreen(
        message: String,
        lastVaultSync: String,
        isError: Boolean,
        busy: Boolean,
        folderSelected: Boolean,
        hasSavedToken: Boolean,
        token: String,
        onChoose: () -> Unit,
        onTokenChange: (String) -> Unit,
        onSaveToken: () -> Unit,
        onPull: () -> Unit,
    ) {
        var editingToken by remember(hasSavedToken) { mutableStateOf(!hasSavedToken) }
        Text("Vault", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        if (isError) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(
                    Modifier.fillMaxWidth().padding(18.dp).semantics { liveRegion = LiveRegionMode.Assertive },
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Sync issue", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                    Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (message.contains("folder", ignoreCase = true)) {
                        SolidButton(onClick = onChoose) { Text("Choose Folder") }
                    }
                    if (message.contains("token", ignoreCase = true)) {
                        SecondaryButton(onClick = { editingToken = true }) { Text("Edit GitHub Token") }
                    }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (folderSelected) "Folder ready" else "Choose a folder", style = MaterialTheme.typography.titleMedium)
                if (!isError && message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(lastVaultSync, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SecondaryButton(
                    onClick = onChoose,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (folderSelected) "Change Folder" else "Choose Folder")
                }
                if (hasSavedToken && !editingToken) {
                    Text("GitHub connected", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SecondaryButton(onClick = { editingToken = true }, enabled = !busy) { Text("Change Token") }
                } else {
                    OutlinedTextField(
                        value = token,
                        onValueChange = onTokenChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (hasSavedToken) "New token" else "GitHub token") },
                        singleLine = true,
                        enabled = !busy,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    SolidButton(onClick = onSaveToken, enabled = token.isNotBlank() && !busy, modifier = Modifier.fillMaxWidth()) {
                        Text("Save Token")
                    }
                    if (hasSavedToken) SecondaryButton(onClick = { onTokenChange(""); editingToken = false }, enabled = !busy) { Text("Cancel") }
                }
                if (busy) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(message, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                SolidButton(onClick = onPull, enabled = folderSelected && hasSavedToken && !busy, modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painterResource(R.drawable.ic_github),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        colorFilter = ColorFilter.tint(LocalContentColor.current),
                    )
                    Spacer(Modifier.size(10.dp))
                    Text("Pull from GitHub")
                }
            }
        }
    }

    @Composable
    private fun SettingsScreen(
        message: String,
        phoneReady: Boolean,
        healthReady: Boolean,
        healthBackgroundAvailable: Boolean,
        healthBackgroundReady: Boolean,
        captureBusy: Boolean,
        healthBusy: Boolean,
        onPhone: () -> Unit,
        onCapture: () -> Unit,
        onHealth: () -> Unit,
        onHealthCapture: () -> Unit,
        onOpenHistory: () -> Unit,
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Card(colors = CardDefaults.cardColors(containerColor = LucianSurface)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
                SettingsRow(Icons.Default.Phone, "Calls & Texts", if (phoneReady) "Ready" else "Permission needed", if (phoneReady) "Check" else "Allow", if (captureBusy) null else if (phoneReady) onCapture else onPhone)
                HorizontalDivider(color = LucianBlue)
                val canCheckHealth = healthReady && (!healthBackgroundAvailable || healthBackgroundReady)
                val healthStatus = when {
                    !healthReady -> "Permission needed"
                    !healthBackgroundAvailable -> "Manual only"
                    healthBackgroundReady -> "Ready for daily sync"
                    else -> "Background access needed"
                }
                SettingsRow(Icons.Default.Favorite, "Health", healthStatus, if (canCheckHealth) "Check" else "Allow", if (healthBusy) null else if (canCheckHealth) onHealthCapture else onHealth)
                HorizontalDivider(color = LucianBlue)
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Image(
                            painterResource(R.drawable.ic_history),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("History", style = MaterialTheme.typography.titleSmall)
                            Text("Sync history", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        SecondaryButton(onClick = onOpenHistory) { Text("View") }
                    }
                }
            }
        }
        if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    @Composable
    private fun SettingsRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, action: String, onClick: (() -> Unit)?) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (onClick != null) SecondaryButton(onClick = onClick) { Text(buttonTitle(action)) }
                else CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        }
    }
}
