package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.*
import com.example.ui.theme.*
import com.example.util.DateUtils

@Composable
fun CommandPaletteDialog(
    snapshot: ApexStateSnapshot,
    onDismiss: () -> Unit,
    onNavigate: (NavigationTab) -> Unit,
    onQuickAddTask: (String) -> Unit,
    onStartQuickTimer: () -> Unit,
    onJudgeMyDay: () -> Unit,
    onToggleTheme: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Command Search",
                        tint = ApexPrimary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Type a command or search tasks, goals, notes…") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("command_palette_input")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close Command Palette")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (query.isNotBlank()) {
                        item {
                            CommandActionRow(
                                icon = Icons.Default.AddTask,
                                title = "Quick Add P2 Task: \"$query\"",
                                subtitle = "Create due today in Work",
                                badge = "Action",
                                onClick = {
                                    onQuickAddTask(query)
                                    onDismiss()
                                }
                            )
                        }
                    }

                    item {
                        Text(
                            text = "QUICK COMMANDS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    item {
                        CommandActionRow(
                            icon = Icons.Default.Gavel,
                            title = "Judge My Day (AI Coach)",
                            subtitle = "Run honest Gemini evaluation on today's telemetry",
                            badge = "AI",
                            onClick = {
                                onDismiss()
                                onNavigate(NavigationTab.COACH)
                                onJudgeMyDay()
                            }
                        )
                    }
                    item {
                        CommandActionRow(
                            icon = Icons.Default.Timer,
                            title = "Start 25m Pomodoro Focus Session",
                            subtitle = "Jump to Focus Timer & begin deep work",
                            badge = "Timer",
                            onClick = {
                                onDismiss()
                                onNavigate(NavigationTab.FOCUS)
                                onStartQuickTimer()
                            }
                        )
                    }
                    item {
                        CommandActionRow(
                            icon = Icons.Default.DarkMode,
                            title = "Toggle Dark / Light Theme",
                            subtitle = "Switch workspace appearance immediately",
                            badge = "Theme",
                            onClick = {
                                onToggleTheme()
                                onDismiss()
                            }
                        )
                    }

                    val matchingTasks = snapshot.tasks.filter {
                        query.isBlank() || it.title.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true)
                    }.take(5)

                    if (matchingTasks.isNotEmpty()) {
                        item {
                            Text(
                                text = "TASKS (${matchingTasks.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                        items(matchingTasks, key = { it.id }) { task ->
                            CommandActionRow(
                                icon = Icons.Default.CheckCircleOutline,
                                title = task.title,
                                subtitle = "${task.priority.name} • ${task.category} • ${task.status.label}",
                                badge = task.dueDate,
                                onClick = {
                                    onDismiss()
                                    onNavigate(NavigationTab.TASKS)
                                }
                            )
                        }
                    }

                    val matchingNotes = snapshot.notes.filter {
                        query.isNotBlank() && (it.title.contains(query, ignoreCase = true) || it.content.contains(query, ignoreCase = true))
                    }.take(4)

                    if (matchingNotes.isNotEmpty()) {
                        item {
                            Text(
                                text = "NOTES (${matchingNotes.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                        items(matchingNotes, key = { it.id }) { note ->
                            CommandActionRow(
                                icon = Icons.Default.Description,
                                title = note.title,
                                subtitle = note.folder,
                                badge = "Note",
                                onClick = {
                                    onDismiss()
                                    onNavigate(NavigationTab.NOTES)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = title, tint = ApexPrimary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = ApexPrimary.copy(alpha = 0.16f)
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = ApexPrimaryLight,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun AlertToastBanner(
    alert: AppAlert?,
    onDismiss: () -> Unit,
    onSnooze: (String) -> Unit,
    onOpenCenter: () -> Unit
) {
    AnimatedVisibility(visible = alert != null) {
        alert?.let { a ->
            val accent = when (a.severity) {
                AlertSeverity.CRITICAL -> ApexRose
                AlertSeverity.WARNING -> ApexAmber
                AlertSeverity.INFO -> ApexSecondary
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .testTag("in_app_alert_toast"),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Alert",
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = a.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss Alert", modifier = Modifier.size(16.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = a.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onSnooze(a.id) }) {
                            Text("Snooze 1h", style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(onClick = {
                            onDismiss()
                            onOpenCenter()
                        }) {
                            Text("Notification Center", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationCenterDialog(
    alerts: List<AppAlert>,
    onDismiss: () -> Unit,
    onMarkAllRead: () -> Unit,
    onSnooze: (String) -> Unit,
    onRunCheckNow: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Notifications, contentDescription = null, tint = ApexPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Accountability Alerts (${alerts.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row {
                        TextButton(onClick = onRunCheckNow) {
                            Text("Scan Now")
                        }
                        TextButton(onClick = onMarkAllRead) {
                            Text("Mark Read")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                if (alerts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Zero active alerts — you are executing cleanly.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(alerts, key = { it.id }) { alert ->
                            val color = when (alert.severity) {
                                AlertSeverity.CRITICAL -> ApexRose
                                AlertSeverity.WARNING -> ApexAmber
                                AlertSeverity.INFO -> ApexSecondary
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (alert.isRead) 0.35f else 0.75f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = alert.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = color,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = DateUtils.formatTimestampTime(alert.timestamp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = alert.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(onClick = { onSnooze(alert.id) }) {
                                            Text("Snooze 60m", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
