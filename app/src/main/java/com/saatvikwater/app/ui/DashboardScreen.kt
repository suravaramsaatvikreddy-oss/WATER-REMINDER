package com.saatvikwater.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saatvikwater.app.R
import com.saatvikwater.app.data.HydrationSettings
import com.saatvikwater.app.reminder.HydrationSchedule
import com.saatvikwater.app.ui.theme.Amber
import com.saatvikwater.app.ui.theme.AmberInk
import com.saatvikwater.app.ui.theme.Mist
import com.saatvikwater.app.ui.theme.Muted
import com.saatvikwater.app.ui.theme.Tide
import com.saatvikwater.app.ui.theme.TideDeep
import com.saatvikwater.app.util.batteryIntent
import com.saatvikwater.app.util.exactAlarmIntent
import com.saatvikwater.app.util.formatClock
import com.saatvikwater.app.util.formatDelta
import com.saatvikwater.app.util.formatMinutesLabel
import com.saatvikwater.app.util.fullScreenIntent
import com.saatvikwater.app.util.notificationSettingsIntent
import com.saatvikwater.app.util.overlayIntent
import com.saatvikwater.app.util.permissionSnapshot
import com.saatvikwater.app.util.startSafely
import kotlinx.coroutines.delay

private val intervals = listOf(30, 45, 60, 120)
private val goals = listOf(1500, 2000, 2500, 3000)
private val times = (0 until 24 * 60 step 30).toList()

@Composable
fun DashboardScreen(viewModel: DashboardViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    var permissionTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permissionTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissions = remember(permissionTick, context) { permissionSnapshot(context) }
    var askedNotifications by rememberSaveable { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { permissionTick++ }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = stringResource(R.string.tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = Muted,
        )
        GoalCard(settings, viewModel)
        ReminderCard(settings, now, viewModel)
        PermissionCard(
            notifications = permissions.notifications,
            exactAlarm = permissions.exactAlarm,
            overlay = permissions.overlay,
            battery = permissions.batteryUnrestricted,
            fullScreen = permissions.fullScreenIntent,
            onNotifications = {
                if (Build.VERSION.SDK_INT >= 33 && !askedNotifications && !permissions.notifications) {
                    askedNotifications = true
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    startSafely(context, notificationSettingsIntent(context))
                }
            },
            onExact = { startSafely(context, exactAlarmIntent(context)) },
            onOverlay = { startSafely(context, overlayIntent(context)) },
            onFullScreen = { startSafely(context, fullScreenIntent(context)) },
            onBattery = { startSafely(context, batteryIntent(context)) },
        )
    }
}

@Composable
private fun GoalCard(settings: HydrationSettings, viewModel: DashboardViewModel) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GoalRing(intake = settings.intakeMl, goal = settings.dailyGoalMl)
            Text(
                text = if (settings.intakeMl >= settings.dailyGoalMl) {
                    stringResource(R.string.goal_reached)
                } else {
                    stringResource(R.string.resets_midnight)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (settings.intakeMl >= settings.dailyGoalMl) TideDeep else Muted,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = viewModel::addGlass,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = AmberInk),
            ) {
                Text(stringResource(R.string.add_glass), style = MaterialTheme.typography.titleLarge)
            }
            if (settings.intakeMl > 0) {
                TextButton(onClick = viewModel::undoGlass) {
                    Text(stringResource(R.string.undo_glass))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                goals.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { goal ->
                            FilterChip(
                                selected = settings.dailyGoalMl == goal,
                                onClick = { viewModel.setGoal(goal) },
                                label = { Text(stringResource(R.string.goal_ml, goal)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalRing(intake: Int, goal: Int) {
    val progress = if (goal <= 0) 0f else (intake.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    Box(modifier = Modifier.size(220.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            val stroke = 14.dp.toPx()
            val diameter = size.minDimension
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            drawArc(
                color = Mist,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = Tide,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = intake.toString(),
                style = MaterialTheme.typography.displaySmall,
            )
            Text(
                text = stringResource(R.string.of_goal, goal),
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
        }
    }
}

@Composable
private fun ReminderCard(settings: HydrationSettings, now: Long, viewModel: DashboardViewModel) {
    val quiet = !HydrationSchedule.isWithinActive(now, settings.activeStartMinutes, settings.activeEndMinutes)
    val status = when {
        !settings.remindersEnabled -> stringResource(R.string.reminders_off)
        quiet -> stringResource(R.string.quiet_hours, formatMinutesLabel(settings.activeStartMinutes))
        settings.nextAtMillis > 0L -> stringResource(
            R.string.next_sip,
            formatDelta(now, settings.nextAtMillis),
            formatClock(settings.nextAtMillis),
        )
        else -> stringResource(R.string.not_scheduled)
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(stringResource(R.string.reminders), style = MaterialTheme.typography.titleLarge)
                    Text(status, style = MaterialTheme.typography.bodyMedium, color = Muted)
                }
                Switch(checked = settings.remindersEnabled, onCheckedChange = viewModel::setEnabled)
            }
            Text(stringResource(R.string.interval), style = MaterialTheme.typography.labelLarge)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                intervals.chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { minutes ->
                            FilterChip(
                                selected = settings.intervalMinutes == minutes,
                                onClick = { viewModel.setInterval(minutes) },
                                label = { Text(intervalLabel(minutes)) },
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeMenu(
                    label = stringResource(R.string.active_from),
                    value = settings.activeStartMinutes,
                    onPick = viewModel::setStart,
                    modifier = Modifier.weight(1f),
                )
                TimeMenu(
                    label = stringResource(R.string.quiet_after),
                    value = settings.activeEndMinutes,
                    onPick = viewModel::setEnd,
                    modifier = Modifier.weight(1f),
                )
            }
            if (settings.activeStartMinutes == settings.activeEndMinutes) {
                Text(stringResource(R.string.all_day_hint), style = MaterialTheme.typography.bodyMedium, color = Muted)
            }
            OutlinedTextField(
                value = settings.voicePhrase,
                onValueChange = viewModel::setPhrase,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.voice_phrase)) },
                minLines = 2,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(stringResource(R.string.repeat_voice), style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(R.string.repeat_voice_help), style = MaterialTheme.typography.bodyMedium, color = Muted)
                }
                Switch(checked = settings.repeatVoice, onCheckedChange = viewModel::setRepeat)
            }
            Button(
                onClick = viewModel::testNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TideDeep, contentColor = MaterialTheme.colorScheme.onPrimary),
            ) {
                Text(stringResource(R.string.test_now))
            }
        }
    }
}

@Composable
private fun intervalLabel(minutes: Int): String {
    return when (minutes) {
        30 -> stringResource(R.string.every_30)
        45 -> stringResource(R.string.every_45)
        60 -> stringResource(R.string.every_60)
        else -> stringResource(R.string.every_120)
    }
}

@Composable
private fun TimeMenu(label: String, value: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Column {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = Muted)
                Text(formatMinutesLabel(value), style = MaterialTheme.typography.labelLarge)
            }
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.heightIn(max = 320.dp),
        ) {
            times.forEach { minutes ->
                DropdownMenuItem(
                    text = { Text(formatMinutesLabel(minutes)) },
                    onClick = {
                        onPick(minutes)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(
    notifications: Boolean,
    exactAlarm: Boolean,
    overlay: Boolean,
    battery: Boolean,
    fullScreen: Boolean,
    onNotifications: () -> Unit,
    onExact: () -> Unit,
    onOverlay: () -> Unit,
    onFullScreen: () -> Unit,
    onBattery: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.permissions), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.permissions_help), style = MaterialTheme.typography.bodyMedium, color = Muted)
            PermissionRow(stringResource(R.string.perm_notifications), stringResource(R.string.perm_notifications_help), notifications, onNotifications)
            PermissionRow(stringResource(R.string.perm_exact), stringResource(R.string.perm_exact_help), exactAlarm, onExact)
            PermissionRow(stringResource(R.string.perm_overlay), stringResource(R.string.perm_overlay_help), overlay, onOverlay)
            PermissionRow(stringResource(R.string.perm_fullscreen), stringResource(R.string.perm_fullscreen_help), fullScreen, onFullScreen)
            PermissionRow(stringResource(R.string.perm_battery), stringResource(R.string.perm_battery_help), battery, onBattery)
        }
    }
}

@Composable
private fun PermissionRow(title: String, detail: String, granted: Boolean, onAllow: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = Muted)
        }
        if (granted) {
            Text(stringResource(R.string.granted), color = TideDeep, style = MaterialTheme.typography.labelLarge)
        } else {
            TextButton(onClick = onAllow) { Text(stringResource(R.string.allow)) }
        }
    }
}
