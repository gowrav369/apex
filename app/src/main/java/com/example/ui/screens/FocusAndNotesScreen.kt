package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.theme.*
import com.example.util.DateUtils
import kotlin.math.max

@Composable
fun FocusTimerScreen(
    snapshot: ApexStateSnapshot,
    todayKey: String,
    durationMinutes: Int,
    remainingSeconds: Int,
    isRunning: Boolean,
    selectedTaskId: String?,
    onSetPresetMinutes: (Int) -> Unit,
    onSelectTask: (String?) -> Unit,
    onToggleStartPause: () -> Unit,
    onReset: () -> Unit,
    onFinishAndLogNow: () -> Unit,
    onBackToToday: () -> Unit
) {
    BackHandler(onBack = onBackToToday)

    val todayFocusMinutes = remember(snapshot.focusSessions, todayKey) {
        snapshot.focusSessions.filter { it.dateKey == todayKey && it.completed }.sumOf { it.durationMinutes }
    }
    val targetMinutes = snapshot.settings.dailyFocusTargetMinutes
    val activeTasks = remember(snapshot.tasks) {
        snapshot.tasks.filter { it.status != TaskStatus.DONE }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Daily Target Progress Header
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "DAILY DEEP FOCUS TARGET",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$todayFocusMinutes / ${targetMinutes}m (${((todayFocusMinutes.toFloat() / max(1, targetMinutes)) * 100).toInt()}%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = ApexSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (todayFocusMinutes.toFloat() / max(1, targetMinutes)).coerceIn(0f, 1f) },
                        color = ApexSecondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }

        // Presets Row
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                listOf(15, 25, 45, 60, 90).forEach { mins ->
                    FilterChip(
                        selected = durationMinutes == mins,
                        onClick = { onSetPresetMinutes(mins) },
                        label = { Text("${mins}m") },
                        modifier = Modifier.testTag("timer_preset_${mins}")
                    )
                }
            }
        }

        // Circular Pomodoro Countdown
        item {
            val totalSeconds = max(1, durationMinutes * 60)
            val progress = remainingSeconds.toFloat() / totalSeconds.toFloat()
            val mins = remainingSeconds / 60
            val secs = remainingSeconds % 60
            val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

            Box(
                modifier = Modifier.size(230.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 14.dp.toPx()
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    val offset = Offset(stroke / 2f, stroke / 2f)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = offset,
                        size = arcSize,
                        style = Stroke(width = stroke)
                    )
                    drawArc(
                        color = if (isRunning) ApexEmerald else ApexPrimary,
                        startAngle = -90f,
                        sweepAngle = progress * 360f,
                        useCenter = false,
                        topLeft = offset,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "%02d:%02d".format(mins, secs),
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isRunning) "DEEP FOCUS ACTIVE" else "READY TO FOCUS",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isRunning) ApexEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Attach Session to Task Selector
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "ATTACH FOCUS SESSION TO TASK",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTaskId == null,
                        onClick = { onSelectTask(null) },
                        label = { Text("General Deep Work") }
                    )
                    activeTasks.forEach { t ->
                        FilterChip(
                            selected = selectedTaskId == t.id,
                            onClick = { onSelectTask(t.id) },
                            label = { Text("${t.priority.name}: ${t.title.take(24)}") }
                        )
                    }
                }
            }
        }

        // Timer Control Buttons
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onToggleStartPause,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("focus_start_pause_button")
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isRunning) "Pause Session" else "Start Focus")
                }
                OutlinedButton(
                    onClick = onFinishAndLogNow,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("focus_log_session_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Complete & Log")
                }
                IconButton(onClick = onReset) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset Timer")
                }
            }
        }

        // Focus Session History
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "LOGGED FOCUS SESSIONS (${snapshot.focusSessions.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (snapshot.focusSessions.isEmpty()) {
            item {
                EmptyInlineBanner("No focus sessions logged yet. Start the Pomodoro timer above to log deep work.")
            }
        } else {
            items(snapshot.focusSessions.take(15), key = { it.id }) { session ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = session.taskTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${session.category} • ${session.dateKey} • ${DateUtils.formatTimestampTime(session.timestamp)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ApexSecondary.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "+${session.durationMinutes}m",
                            style = MaterialTheme.typography.labelMedium,
                            color = ApexSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
fun NotesAndJournalScreen(
    snapshot: ApexStateSnapshot,
    todayKey: String,
    onSaveMorningJournal: (String, List<String>, String) -> Unit,
    onSaveEveningJournal: (String, String, String, String, Int, Int) -> Unit,
    onSaveNote: (String?, String, String, String, List<String>, Boolean) -> Unit,
    onDeleteNote: (String) -> Unit,
    onBackToToday: () -> Unit
) {
    BackHandler(onBack = onBackToToday)

    var subTab by remember { mutableStateOf(0) } // 0 = Daily Journal, 1 = Markdown Notes
    val todayJournal = remember(snapshot.journals, todayKey) {
        snapshot.journals.find { it.dateKey == todayKey } ?: DailyJournal(dateKey = todayKey)
    }

    var editingNote by remember { mutableStateOf<ApexNote?>(null) }
    var showNoteModal by remember { mutableStateOf(false) }
    var selectedFolder by remember { mutableStateOf("All") }
    var noteSearch by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = subTab == 0,
                    onClick = { subTab = 0 },
                    label = { Text("Daily Journal (+10% Score)") },
                    modifier = Modifier.testTag("journal_subtab_btn")
                )
                FilterChip(
                    selected = subTab == 1,
                    onClick = { subTab = 1 },
                    label = { Text("Markdown Notes (${snapshot.notes.size})") },
                    modifier = Modifier.testTag("notes_subtab_btn")
                )
            }
            if (subTab == 1) {
                Button(
                    onClick = {
                        editingNote = null
                        showNoteModal = true
                    },
                    modifier = Modifier.testTag("add_note_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Note")
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (subTab == 0) {
            var goal1 by remember(todayKey, todayJournal.morningCompletedAt) { mutableStateOf(todayJournal.morningTop3.getOrNull(0) ?: "") }
            var goal2 by remember(todayKey, todayJournal.morningCompletedAt) { mutableStateOf(todayJournal.morningTop3.getOrNull(1) ?: "") }
            var goal3 by remember(todayKey, todayJournal.morningCompletedAt) { mutableStateOf(todayJournal.morningTop3.getOrNull(2) ?: "") }
            var intention by remember(todayKey, todayJournal.morningCompletedAt) { mutableStateOf(todayJournal.morningIntention) }

            var wins by remember(todayKey, todayJournal.eveningCompletedAt) { mutableStateOf(todayJournal.eveningWins) }
            var failures by remember(todayKey, todayJournal.eveningCompletedAt) { mutableStateOf(todayJournal.eveningFailures) }
            var lessons by remember(todayKey, todayJournal.eveningCompletedAt) { mutableStateOf(todayJournal.eveningLessons) }
            var energy by remember(todayKey, todayJournal.eveningCompletedAt) { mutableIntStateOf(todayJournal.energyRating) }
            var mood by remember(todayKey, todayJournal.eveningCompletedAt) { mutableIntStateOf(todayJournal.moodRating) }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Morning Plan Card
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "☀️ MORNING PLAN ($todayKey)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (todayJournal.morningCompletedAt != null) "✓ Saved (+5 pts)" else "+5 Score Pts",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (todayJournal.morningCompletedAt != null) ApexEmerald else ApexPrimaryLight
                                )
                            }
                            OutlinedTextField(
                                value = goal1,
                                onValueChange = { goal1 = it },
                                label = { Text("Top Priority #1") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = goal2,
                                onValueChange = { goal2 = it },
                                label = { Text("Top Priority #2") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = goal3,
                                onValueChange = { goal3 = it },
                                label = { Text("Top Priority #3") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = intention,
                                onValueChange = { intention = it },
                                label = { Text("Daily Intention & Mindset") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onSaveMorningJournal(todayKey, listOf(goal1, goal2, goal3), intention)
                                },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Save Morning Plan")
                            }
                        }
                    }
                }

                // Evening Review Card (Counts toward Daily Score)
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "🌙 EVENING REVIEW ($todayKey)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (todayJournal.eveningCompletedAt != null) "✓ Completed (+5 pts)" else "+5 Score Pts",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (todayJournal.eveningCompletedAt != null) ApexEmerald else ApexAmber
                                )
                            }
                            OutlinedTextField(
                                value = wins,
                                onValueChange = { wins = it },
                                label = { Text("Today's Wins (What went well?)") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("evening_wins_input")
                            )
                            OutlinedTextField(
                                value = failures,
                                onValueChange = { failures = it },
                                label = { Text("Failures & Friction (Where did I slack?)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = lessons,
                                onValueChange = { lessons = it },
                                label = { Text("Key Lesson & System Adjustment") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Energy Level (1-5): $energy/5", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    (1..5).forEach { lvl ->
                                        FilterChip(
                                            selected = energy == lvl,
                                            onClick = { energy = lvl },
                                            label = { Text("$lvl") }
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Mood Level (1-5): $mood/5", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    (1..5).forEach { lvl ->
                                        FilterChip(
                                            selected = mood == lvl,
                                            onClick = { mood = lvl },
                                            label = { Text("$lvl") }
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    onSaveEveningJournal(todayKey, wins, failures, lessons, energy, mood)
                                },
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .testTag("save_evening_review_button")
                            ) {
                                Text("Complete Evening Review (+5 pts)")
                            }
                        }
                    }
                }
            }
        } else {
            // Markdown Notes Sub-tab
            OutlinedTextField(
                value = noteSearch,
                onValueChange = { noteSearch = it },
                placeholder = { Text("Search markdown notes, folders, or #tags…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            val folders = remember(snapshot.notes, snapshot.settings.categories) {
                (listOf("All") + snapshot.settings.categories + snapshot.notes.map { it.folder }).distinct()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                folders.forEach { folder ->
                    FilterChip(
                        selected = selectedFolder == folder,
                        onClick = { selectedFolder = folder },
                        label = { Text(folder) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            val filteredNotes = snapshot.notes.filter { n ->
                val folderMatch = selectedFolder == "All" || n.folder.equals(selectedFolder, ignoreCase = true)
                val queryMatch = noteSearch.isBlank() ||
                    n.title.contains(noteSearch, ignoreCase = true) ||
                    n.content.contains(noteSearch, ignoreCase = true) ||
                    n.tags.any { it.contains(noteSearch, ignoreCase = true) }
                folderMatch && queryMatch
            }

            if (filteredNotes.isEmpty()) {
                EmptyInlineBanner("No markdown notes match your filter. Tap 'New Note' to create one.")
            } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredNotes, key = { it.id }) { note ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            .clickable {
                                editingNote = note
                                showNoteModal = true
                            }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = (if (note.isPinned) "📌 " else "") + note.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(onClick = { onDeleteNote(note.id) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Note", modifier = Modifier.size(16.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            // Clean Markdown-styled preview
                            Text(
                                text = note.content.replace("# ", "").replace("**", ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 4
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(shape = RoundedCornerShape(6.dp), color = ApexPrimary.copy(alpha = 0.16f)) {
                                    Text(
                                        text = "📁 ${note.folder}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ApexPrimaryLight,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                note.tags.forEach { tag ->
                                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                        Text(
                                            text = "#$tag",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
    }

    if (showNoteModal) {
        var title by remember { mutableStateOf(editingNote?.title ?: "") }
        var content by remember { mutableStateOf(editingNote?.content ?: "") }
        var folder by remember { mutableStateOf(editingNote?.folder ?: "Study") }
        var tagsText by remember { mutableStateOf(editingNote?.tags?.joinToString(", ") ?: "") }
        var isPinned by remember { mutableStateOf(editingNote?.isPinned ?: false) }

        AlertDialog(
            onDismissRequest = { showNoteModal = false },
            title = { Text(if (editingNote == null) "New Markdown Note" else "Edit Note") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = folder,
                        onValueChange = { folder = it },
                        label = { Text("Folder") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tagsText,
                        onValueChange = { tagsText = it },
                        label = { Text("Tags (comma separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Markdown Content") },
                        minLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isPinned, onCheckedChange = { isPinned = it })
                        Text("Pin note to top")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val tags = tagsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                        onSaveNote(editingNote?.id, title, content, folder, tags, isPinned)
                        showNoteModal = false
                    },
                    enabled = title.isNotBlank()
                ) {
                    Text("Save Note")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNoteModal = false }) { Text("Cancel") }
            }
        )
    }
}
