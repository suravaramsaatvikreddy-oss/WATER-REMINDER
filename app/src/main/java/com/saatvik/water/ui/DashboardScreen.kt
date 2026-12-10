@file:OptIn(ExperimentalMaterial3Api::class)

package com.saatvik.water.ui

import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saatvik.water.data.DEFAULT_VOICE_TEXT
import com.saatvik.water.data.SettingsRepository
import com.saatvik.water.data.WaterPrefs
import com.saatvik.water.scheduler.ReminderScheduler
import com.saatvik.water.service.VoiceService
import com.saatvik.water.util.PermissionHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(refreshTick: Int) {
    val context = LocalContext.current
    val repo = remember { SettingsRepository(context.applicationContext) }
    val prefsState by repo.prefs.collectAsState(initial = null)
    val current = prefsState

    if (current == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    DashboardContent(prefs = current, repo = repo, refreshTick = refreshTick)
}

private data class PermItem(
    val title: String,
    val description: String,
    val granted: Boolean,
    val onGrant: () -> Unit
)

@Composable
private fun DashboardContent(prefs: WaterPrefs, repo: SettingsRepository, refreshTick: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var localTick by remember { mutableIntStateOf(0) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) context.startSafely(PermissionHelper.notificationSettingsIntent(context))
        localTick++
    }

    /** Applies a settings change, then re-arms (or cancels) the background alarm. */
    fun applyAndReschedule(change: suspend () -> Unit) {
        scope.launch {
            change()
            val updated = repo.prefs.first()
            if (updated.remindersEnabled) {
                ReminderScheduler.scheduleNext(context, updated)
            } else {
                ReminderScheduler.cancel(context)
            }
        }
    }

    fun pickTime(initialMinutes: Int, onPicked: (Int) -> Unit) {
        TimePickerDialog(
            context,
            { _, hour, minute -> onPicked(hour * 60 + minute) },
            initialMinutes / 60,
            initialMinutes % 60,
            false
        ).show()
    }

    val permItems = remember(refreshTick, localTick) {
        listOf(
            PermItem(
                "Notifications",
                "Needed to show the reminder alert",
                PermissionHelper.hasNotificationPermission(context)
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    context.startSafely(PermissionHelper.notificationSettingsIntent(context))
                }
            },
            PermItem(
                "Exact alarms",
                "Fires reminders on time, even in Doze",
                PermissionHelper.canScheduleExactAlarms(context)
            ) { context.startSafely(PermissionHelper.exactAlarmSettingsIntent(context)) },
            PermItem(
                "Display over other apps",
                "Lets the popup appear on top of any app",
                PermissionHelper.canDrawOverlays(context)
            ) { context.startSafely(PermissionHelper.overlaySettingsIntent(context)) },
            PermItem(
                "Ignore battery optimization",
                "Stops Android from killing the reminder engine",
                PermissionHelper.isIgnoringBatteryOptimizations(context)
            ) { context.startSafely(PermissionHelper.batteryOptimizationIntent(context)) }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "💧 SaatvikWater",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary
        )

        PermissionCard(permItems)

        ProgressCard(
            consumed = prefs.consumedMl,
            goal = prefs.goalMl,
            onAdd = { scope.launch { repo.addWater(250) } },
            onReset = { scope.launch { repo.resetToday() } },
            onGoalChange = { newGoal -> scope.launch { repo.setGoal(newGoal.coerceIn(500, 6000)) } }
        )

        // ---- Reminder controls
        SectionCard(title = "Reminders") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Hydration reminders", fontWeight = FontWeight.SemiBold)
                    Text(
                        if (prefs.remindersEnabled) "ON – running in the background" else "OFF",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = prefs.remindersEnabled,
                    onCheckedChange = { enabled ->
                        applyAndReschedule { repo.setEnabled(enabled) }
                    }
                )
            }

            Text("Remind me every", fontWeight = FontWeight.SemiBold)
            val options = listOf(30 to "30 min", 45 to "45 min", 60 to "1 hour", 120 to "2 hours")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (minutes, label) ->
                    FilterChip(
                        selected = prefs.intervalMinutes == minutes,
                        onClick = { applyAndReschedule { repo.setInterval(minutes) } },
                        label = { Text(label) }
                    )
                }
            }

            Text("Active hours (quiet outside this window)", fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        pickTime(prefs.activeStartMinutes) { picked ->
                            applyAndReschedule { repo.setActiveStart(picked) }
                        }
                    }
                ) { Text("From ${formatMinutes(prefs.activeStartMinutes)}") }
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        pickTime(prefs.activeEndMinutes) { picked ->
                            applyAndReschedule { repo.setActiveEnd(picked) }
                        }
                    }
                ) { Text("To ${formatMinutes(prefs.activeEndMinutes)}") }
            }
        }

        VoiceCard(
            initialText = prefs.voiceText,
            repeat = prefs.repeatVoice,
            onTextChange = { text -> scope.launch { repo.setVoiceText(text) } },
            onRepeatChange = { value -> scope.launch { repo.setRepeatVoice(value) } },
            onTest = { VoiceService.start(context) }
        )
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun PermissionCard(items: List<PermItem>) {
    val allGranted = items.all { it.granted }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (allGranted) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                if (allGranted) "✅ All permissions granted" else "⚠️ Permissions needed for background reminders",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            (if (item.granted) "✓ " else "✗ ") + item.title,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(item.description, style = MaterialTheme.typography.bodySmall)
                    }
                    if (!item.granted) {
                        Button(onClick = item.onGrant) { Text("Grant") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressCard(
    consumed: Int,
    goal: Int,
    onAdd: () -> Unit,
    onReset: () -> Unit,
    onGoalChange: (Int) -> Unit
) {
    val fraction = if (goal > 0) (consumed.toFloat() / goal).coerceIn(0f, 1f) else 0f
    val animated by animateFloatAsState(targetValue = fraction, label = "waterProgress")

    SectionCard(title = "Today's water") {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(200.dp)) {
                CircularProgressIndicator(
                    progress = { animated },
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 16.dp,
                    strokeCap = StrokeCap.Round
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "$consumed ml",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text("of $goal ml", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                Text("+250 ml")
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = { onGoalChange(goal - 250) }) { Text("Goal −250") }
                OutlinedButton(onClick = { onGoalChange(goal + 250) }) { Text("Goal +250") }
            }
            TextButton(onClick = onReset) { Text("Reset today") }
        }
    }
}

@Composable
private fun VoiceCard(
    initialText: String,
    repeat: Boolean,
    onTextChange: (String) -> Unit,
    onRepeatChange: (Boolean) -> Unit,
    onTest: () -> Unit
) {
    var text by remember { mutableStateOf(initialText) }

    SectionCard(title = "Voice & popup") {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                onTextChange(it)
            },
            label = { Text("Spoken phrase") },
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(onClick = {
            text = DEFAULT_VOICE_TEXT
            onTextChange(DEFAULT_VOICE_TEXT)
        }) { Text("Reset to \"$DEFAULT_VOICE_TEXT\"") }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text("Repeat voice", fontWeight = FontWeight.SemiBold)
                Text(
                    "Speak again every 5 seconds until you tap a button",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Switch(checked = repeat, onCheckedChange = onRepeatChange)
        }

        Button(onClick = onTest, modifier = Modifier.fillMaxWidth()) {
            Text("Test Popup & Voice Now")
        }
    }
}

private fun formatMinutes(total: Int): String {
    val h24 = total / 60
    val m = total % 60
    val suffix = if (h24 >= 12) "PM" else "AM"
    val h12 = when {
        h24 == 0 -> 12
        h24 > 12 -> h24 - 12
        else -> h24
    }
    return "%d:%02d %s".format(h12, m, suffix)
}

private fun Context.startSafely(intent: Intent) {
    try {
        startActivity(intent)
    } catch (e: Exception) {
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            )
        } catch (_: Exception) {
            // nothing more we can do
        }
    }
}
