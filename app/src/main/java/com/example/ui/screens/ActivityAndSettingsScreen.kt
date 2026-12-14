package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.theme.*
import com.example.util.DateUtils
import com.example.util.NotificationHelper

@Composable
fun ActivityLogScreen(
    snapshot: ApexStateSnapshot,
    onBackToToday: () -> Unit
) {
    BackHandler(onBack = onBackToToday)

    var searchQuery by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<ActivityActionType?>(null) }

    val filteredLogs = remember(snapshot.activityLog, searchQuery, selectedType) {
        snapshot.activityLog.filter { entry ->
            val matchesQuery = searchQuery.isBlank() ||
                entry.title.contains(searchQuery, ignoreCase = true) ||
                entry.details.contains(searchQuery, ignoreCase = true) ||
                entry.category.contains(searchQuery, ignoreCase = true)
            val matchesType = selectedType == null || entry.actionType == selectedType
            matchesQuery && matchesType
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Activity Log Timeline (${filteredLogs.size})",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Every workspace action is automatically timestamped for AI judging & analytics",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search activity timeline…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("activity_log_search")
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedType == null,
                onClick = { selectedType = null },
                label = { Text("All Events") }
            )
            ActivityActionType.entries.forEach { t ->
                FilterChip(
                    selected = selectedType == t,
                    onClick = { selectedType = if (selectedType == t) null else t },
                    label = { Text(t.label) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (filteredLogs.isEmpty()) {
            EmptyInlineBanner("No activity events match your search or filter.")
        } else {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filteredLogs, key = { it.id }) { log ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = ApexPrimary.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = log.actionType.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ApexPrimaryLight,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = DateUtils.formatTimestampDateTime(log.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = log.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (log.details.isNotBlank()) {
                                Text(
                                    text = log.details,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
fun SettingsScreen(
    snapshot: ApexStateSnapshot,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onAddCategory: (String) -> Unit,
    onRemoveCategory: (String) -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Result<Unit>,
    onClearDemoData: () -> Unit,
    onReloadDemoData: () -> Unit,
    onBackToToday: () -> Unit
) {
    BackHandler(onBack = onBackToToday)

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val settings = snapshot.settings

    var profileName by remember(settings.profileName) { mutableStateOf(settings.profileName) }
    var focusTarget by remember(settings.dailyFocusTargetMinutes) { mutableStateOf(settings.dailyFocusTargetMinutes.toString()) }
    var workStart by remember(settings.workStartHour) { mutableStateOf(settings.workStartHour.toString()) }
    var workEnd by remember(settings.workEndHour) { mutableStateOf(settings.workEndHour.toString()) }
    var eodJudgeHour by remember(settings.endOfDayJudgeHour) { mutableStateOf(settings.endOfDayJudgeHour.toString()) }
    var newCategory by remember { mutableStateOf("") }

    var showBackupModal by remember { mutableStateOf(false) }
    var backupJsonText by remember { mutableStateOf("") }
    var backupStatusMsg by remember { mutableStateOf<String?>(null) }

    var notifPermGranted by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifPermGranted = granted
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Profile & Work Hours
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("PROFILE & WORKSPACE TARGETS", style = MaterialTheme.typography.labelMedium, color = ApexPrimaryLight)
                    OutlinedTextField(
                        value = profileName,
                        onValueChange = {
                            profileName = it
                            onUpdateSettings { s -> s.copy(profileName = it) }
                        },
                        label = { Text("Profile Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = focusTarget,
                            onValueChange = {
                                focusTarget = it.filter { c -> c.isDigit() }
                                focusTarget.toIntOrNull()?.let { mins ->
                                    onUpdateSettings { s -> s.copy(dailyFocusTargetMinutes = mins.coerceIn(15, 600)) }
                                }
                            },
                            label = { Text("Daily Focus (mins)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = workStart,
                            onValueChange = {
                                workStart = it.filter { c -> c.isDigit() }
                                workStart.toIntOrNull()?.let { hr ->
                                    onUpdateSettings { s -> s.copy(workStartHour = hr.coerceIn(0, 23)) }
                                }
                            },
                            label = { Text("Work Start Hr") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = workEnd,
                            onValueChange = {
                                workEnd = it.filter { c -> c.isDigit() }
                                workEnd.toIntOrNull()?.let { hr ->
                                    onUpdateSettings { s -> s.copy(workEndHour = hr.coerceIn((s.workStartHour + 1).coerceAtMost(23), 23)) }
                                }
                            },
                            label = { Text("Work End Hr") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = eodJudgeHour,
                        onValueChange = {
                            eodJudgeHour = it.filter { c -> c.isDigit() }
                            eodJudgeHour.toIntOrNull()?.let { hr ->
                                onUpdateSettings { s -> s.copy(endOfDayJudgeHour = hr.coerceIn(12, 23)) }
                            }
                        },
                        label = { Text("Auto End-of-Day AI Judge Hour (12–23)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Dark Theme (Notion Obsidian)", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = settings.darkTheme,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(darkTheme = checked) } },
                            modifier = Modifier.testTag("settings_dark_theme_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Include Journal Text in AI Coach Summary", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = settings.includeNotesInAi,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(includeNotesInAi = checked) } }
                        )
                    }
                }
            }
        }

        // Category Editor
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("CUSTOM CATEGORIES", style = MaterialTheme.typography.labelMedium, color = ApexSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        settings.categories.forEach { cat ->
                            InputChip(
                                selected = true,
                                onClick = { onRemoveCategory(cat) },
                                label = { Text("$cat  ✕") }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newCategory,
                            onValueChange = { newCategory = it },
                            placeholder = { Text("Add new category…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onAddCategory(newCategory)
                                newCategory = ""
                            },
                            enabled = newCategory.isNotBlank()
                        ) {
                            Text("Add")
                        }
                    }
                }
            }
        }

        // Alerts Engine & System Notifications
        item {
            val alertsCfg = settings.alertSettings
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ALERTS ENGINE & NOTIFICATIONS", style = MaterialTheme.typography.labelMedium, color = ApexAmber)
                        if (!notifPermGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            OutlinedButton(
                                onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                            ) {
                                Text("Enable System Push", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    AlertToggleRow("Task Due Soon Alert (within 60m)", alertsCfg.taskDueSoon) { v ->
                        onUpdateSettings { it.copy(alertSettings = alertsCfg.copy(taskDueSoon = v)) }
                    }
                    AlertToggleRow("Overdue Tasks Penalty Alert", alertsCfg.overdueTasks) { v ->
                        onUpdateSettings { it.copy(alertSettings = alertsCfg.copy(overdueTasks = v)) }
                    }
                    AlertToggleRow("Unfinished Top-3 Priorities Near EOD", alertsCfg.top3Unfinished) { v ->
                        onUpdateSettings { it.copy(alertSettings = alertsCfg.copy(top3Unfinished = v)) }
                    }
                    AlertToggleRow("Habit Streak at Risk Alert", alertsCfg.habitStreakRisk) { v ->
                        onUpdateSettings { it.copy(alertSettings = alertsCfg.copy(habitStreakRisk = v)) }
                    }
                    AlertToggleRow("Goal At Risk / Behind Alert", alertsCfg.goalAtRisk) { v ->
                        onUpdateSettings { it.copy(alertSettings = alertsCfg.copy(goalAtRisk = v)) }
                    }
                    AlertToggleRow("Daily Focus Target Behind Alert", alertsCfg.focusTargetBehind) { v ->
                        onUpdateSettings { it.copy(alertSettings = alertsCfg.copy(focusTargetBehind = v)) }
                    }
                    AlertToggleRow("Work Hours Inactivity Alert (${alertsCfg.inactivityMinutes}m)", alertsCfg.inactivityAlert) { v ->
                        onUpdateSettings { it.copy(alertSettings = alertsCfg.copy(inactivityAlert = v)) }
                    }
                    AlertToggleRow("Morning Plan Reminder", alertsCfg.morningPlanReminder) { v ->
                        onUpdateSettings { it.copy(alertSettings = alertsCfg.copy(morningPlanReminder = v)) }
                    }
                    AlertToggleRow("Evening Review Reminder", alertsCfg.eveningReviewReminder) { v ->
                        onUpdateSettings { it.copy(alertSettings = alertsCfg.copy(eveningReviewReminder = v)) }
                    }
                }
            }
        }

        // JSON Backup Export / Import & Reset Data
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("STORAGE BACKUP (EXPORT / IMPORT JSON)", style = MaterialTheme.typography.labelMedium, color = ApexEmerald)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                backupJsonText = onExportJson()
                                backupStatusMsg = "Exported workspace JSON (${backupJsonText.length} chars). Tap 'Copy JSON' or edit to import."
                                showBackupModal = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_json_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export / Import JSON")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onClearDemoData,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Clear All / Demo Data")
                        }
                        OutlinedButton(
                            onClick = onReloadDemoData,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Restore Demo Data")
                        }
                    }
                }
            }
        }
    }

    if (showBackupModal) {
        AlertDialog(
            onDismissRequest = { showBackupModal = false },
            title = { Text("Workspace JSON Backup & Restore") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    backupStatusMsg?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = ApexEmerald)
                    }
                    OutlinedTextField(
                        value = backupJsonText,
                        onValueChange = { backupJsonText = it },
                        label = { Text("JSON Backup Payload") },
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        clipboard.setText(AnnotatedString(backupJsonText))
                        backupStatusMsg = "Copied JSON backup to clipboard!"
                    }) {
                        Text("Copy JSON")
                    }
                    Button(onClick = {
                        val res = onImportJson(backupJsonText)
                        backupStatusMsg = if (res.isSuccess) {
                            "Successfully imported JSON backup!"
                        } else {
                            "Import error: ${res.exceptionOrNull()?.localizedMessage}"
                        }
                    }) {
                        Text("Import JSON")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupModal = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun AlertToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
