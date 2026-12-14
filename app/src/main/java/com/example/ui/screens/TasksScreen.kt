package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.theme.*
import com.example.util.DateUtils
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    snapshot: ApexStateSnapshot,
    todayKey: String,
    onSaveTask: (
        existingId: String?,
        title: String,
        notes: String,
        priority: TaskPriority,
        category: String,
        dueDate: String,
        dueTime: String,
        estimatedMinutes: Int,
        subtasks: List<Subtask>,
        recurrence: RecurrenceRule,
        isTopPriority: Boolean,
        linkedGoalId: String?
    ) -> Unit,
    onUpdateStatus: (String, TaskStatus) -> Unit,
    onToggleSubtask: (String, String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onBackToToday: () -> Unit
) {
    BackHandler(onBack = onBackToToday)

    // Default to SPREADSHEET so the user's daily task spreadsheet is immediately front and center!
    var viewMode by remember { mutableStateOf(TaskViewMode.SPREADSHEET) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedPriority by remember { mutableStateOf<TaskPriority?>(null) }
    var selectedCalendarDate by remember(todayKey) { mutableStateOf(todayKey) }
    var onlyTodayInSheet by remember { mutableStateOf(false) }

    var editingTask by remember { mutableStateOf<ApexTask?>(null) }
    var isTaskModalOpen by remember { mutableStateOf(false) }

    val filteredTasks = remember(snapshot.tasks, searchQuery, selectedCategory, selectedPriority, onlyTodayInSheet, viewMode, todayKey) {
        snapshot.tasks.filter { t ->
            val matchesQuery = searchQuery.isBlank() ||
                t.title.contains(searchQuery, ignoreCase = true) ||
                t.notes.contains(searchQuery, ignoreCase = true)
            val matchesCat = selectedCategory == "All" || t.category.equals(selectedCategory, ignoreCase = true)
            val matchesPrio = selectedPriority == null || t.priority == selectedPriority
            val matchesToday = !(viewMode == TaskViewMode.SPREADSHEET && onlyTodayInSheet) || t.dueDate <= todayKey
            matchesQuery && matchesCat && matchesPrio && matchesToday
        }.sortedWith(compareBy<ApexTask> { it.status == TaskStatus.DONE }.thenBy { it.priority.ordinal })
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Header + View Switcher + Add Task Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TaskViewMode.entries.forEach { mode ->
                    FilterChip(
                        selected = viewMode == mode,
                        onClick = { viewMode = mode },
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("task_view_${mode.name.lowercase()}")
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    editingTask = null
                    isTaskModalOpen = true
                },
                modifier = Modifier.testTag("add_task_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("New Task")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search and Category Filters
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search daily tasks in spreadsheet or notes…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tasks_search_input")
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (viewMode == TaskViewMode.SPREADSHEET) {
                FilterChip(
                    selected = onlyTodayInSheet,
                    onClick = { onlyTodayInSheet = !onlyTodayInSheet },
                    label = { Text(if (onlyTodayInSheet) "Showing: Today Only" else "Showing: All Daily Tasks") }
                )
            }
            val allCats = listOf("All") + snapshot.settings.categories
            allCats.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) }
                )
            }
            TaskPriority.entries.forEach { prio ->
                FilterChip(
                    selected = selectedPriority == prio,
                    onClick = { selectedPriority = if (selectedPriority == prio) null else prio },
                    label = { Text(prio.name) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (viewMode) {
            TaskViewMode.SPREADSHEET -> {
                DailyTasksSpreadsheetView(
                    tasks = filteredTasks,
                    categories = snapshot.settings.categories,
                    todayKey = todayKey,
                    onToggleTaskDone = { task ->
                        val next = if (task.status == TaskStatus.DONE) TaskStatus.TODO else TaskStatus.DONE
                        onUpdateStatus(task.id, next)
                    },
                    onQuickAddRow = { title, prio, cat, estMins ->
                        onSaveTask(
                            null,
                            title,
                            "",
                            prio,
                            cat,
                            todayKey,
                            "17:00",
                            estMins,
                            emptyList(),
                            RecurrenceRule.DAILY,
                            false,
                            null
                        )
                    },
                    onEditTask = { task ->
                        editingTask = task
                        isTaskModalOpen = true
                    },
                    onDeleteTask = onDeleteTask
                )
            }

            TaskViewMode.LIST -> {
                if (filteredTasks.isEmpty()) {
                    EmptyInlineBanner("No tasks match your current filters. Tap 'New Task' to create one.")
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredTasks, key = { it.id }) { task ->
                            DetailedTaskCard(
                                task = task,
                                goalTitle = snapshot.goals.find { it.id == task.linkedGoalId }?.title,
                                onEdit = {
                                    editingTask = task
                                    isTaskModalOpen = true
                                },
                                onUpdateStatus = { st -> onUpdateStatus(task.id, st) },
                                onToggleSubtask = { subId -> onToggleSubtask(task.id, subId) },
                                onDelete = { onDeleteTask(task.id) }
                            )
                        }
                    }
                }
            }

            TaskViewMode.KANBAN -> {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TaskStatus.entries.forEach { columnStatus ->
                        val colTasks = filteredTasks.filter { it.status == columnStatus }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .width(275.dp)
                                .fillMaxHeight()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "${columnStatus.label.uppercase()} (${colTasks.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(colTasks, key = { it.id }) { task ->
                                        DetailedTaskCard(
                                            task = task,
                                            goalTitle = snapshot.goals.find { it.id == task.linkedGoalId }?.title,
                                            onEdit = {
                                                editingTask = task
                                                isTaskModalOpen = true
                                            },
                                            onUpdateStatus = { st -> onUpdateStatus(task.id, st) },
                                            onToggleSubtask = { subId -> onToggleSubtask(task.id, subId) },
                                            onDelete = { onDeleteTask(task.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            TaskViewMode.CALENDAR -> {
                val stripDates = remember(todayKey) {
                    (-5..9).map { offset ->
                        if (offset < 0) DateUtils.dateKeyDaysBefore(todayKey, -offset)
                        else DateUtils.dateKeyDaysAfter(todayKey, offset)
                    }
                }
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        stripDates.forEach { dKey ->
                            val count = snapshot.tasks.count { it.dueDate == dKey }
                            val isSelected = dKey == selectedCalendarDate
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) ApexPrimary else MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .clickable { selectedCalendarDate = dKey }
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = DateUtils.formatDayOfWeek(dKey),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = dKey.takeLast(2),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$count tasks",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) Color.White.copy(alpha = 0.85f) else ApexPrimaryLight
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    val dayTasks = filteredTasks.filter { it.dueDate == selectedCalendarDate }
                    if (dayTasks.isEmpty()) {
                        EmptyInlineBanner("No tasks scheduled for $selectedCalendarDate.")
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(dayTasks, key = { it.id }) { task ->
                                DetailedTaskCard(
                                    task = task,
                                    goalTitle = snapshot.goals.find { it.id == task.linkedGoalId }?.title,
                                    onEdit = {
                                        editingTask = task
                                        isTaskModalOpen = true
                                    },
                                    onUpdateStatus = { st -> onUpdateStatus(task.id, st) },
                                    onToggleSubtask = { subId -> onToggleSubtask(task.id, subId) },
                                    onDelete = { onDeleteTask(task.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (isTaskModalOpen) {
        TaskEditorDialog(
            initialTask = editingTask,
            todayKey = todayKey,
            categories = snapshot.settings.categories,
            goals = snapshot.goals,
            onDismiss = { isTaskModalOpen = false },
            onSave = { id, title, notes, prio, cat, date, time, mins, subs, rec, top3, goalId ->
                onSaveTask(id, title, notes, prio, cat, date, time, mins, subs, rec, top3, goalId)
                isTaskModalOpen = false
            }
        )
    }
}

@Composable
private fun DailyTasksSpreadsheetView(
    tasks: List<ApexTask>,
    categories: List<String>,
    todayKey: String,
    onToggleTaskDone: (ApexTask) -> Unit,
    onQuickAddRow: (String, TaskPriority, String, Int) -> Unit,
    onEditTask: (ApexTask) -> Unit,
    onDeleteTask: (String) -> Unit
) {
    var quickTitle by remember { mutableStateOf("") }
    var quickPrio by remember { mutableStateOf(TaskPriority.P2) }
    var quickCat by remember { mutableStateOf(categories.firstOrNull() ?: "Work") }
    var quickMins by remember { mutableStateOf("30") }

    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val completedCount = tasks.count { it.status == TaskStatus.DONE }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxSize()
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .testTag("tasks_spreadsheet_table")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Inline Spreadsheet Row Creator Bar (stacked cleanly so text input never gets crushed on phones)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = quickTitle,
                        onValueChange = { quickTitle = it },
                        placeholder = { Text("Type a daily task row…") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sheet_new_row_title_input")
                    )
                    Button(
                        onClick = {
                            if (quickTitle.isNotBlank()) {
                                onQuickAddRow(
                                    quickTitle.trim(),
                                    quickPrio,
                                    quickCat,
                                    quickMins.toIntOrNull() ?: 30
                                )
                                quickTitle = ""
                            }
                        },
                        enabled = quickTitle.isNotBlank(),
                        modifier = Modifier.testTag("sheet_add_row_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Row")
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            val next = TaskPriority.entries[(quickPrio.ordinal + 1) % TaskPriority.entries.size]
                            quickPrio = next
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Priority: ${quickPrio.name}", style = MaterialTheme.typography.labelMedium)
                    }
                    FilledTonalButton(
                        onClick = {
                            if (categories.isNotEmpty()) {
                                val idx = categories.indexOf(quickCat)
                                quickCat = categories[(idx + 1) % categories.size]
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Category: $quickCat", style = MaterialTheme.typography.labelSmall)
                    }
                    FilledTonalButton(
                        onClick = {
                            val options = listOf("15", "30", "45", "60", "90")
                            val idx = options.indexOf(quickMins)
                            quickMins = options[(idx + 1) % options.size]
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Est: ${quickMins}m", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            HorizontalDivider(color = borderColor)

            // Horizontally scrollable table area so narrow phone screens keep full readable task titles
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val tableWidth = if (maxWidth < 580.dp) 580.dp else maxWidth
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(rememberScrollState())
                ) {
                    Column(
                        modifier = Modifier
                            .width(tableWidth)
                            .fillMaxHeight()
                    ) {
                        // Spreadsheet Grid Header Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f))
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("CIRCLE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(50.dp))
                            Text("#", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
                            Text("DAILY TASK TITLE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("PRIO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(44.dp))
                            Text("CATEGORY", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(82.dp))
                            Text("DUE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(56.dp))
                            Text("DEL", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp))
                        }

                        HorizontalDivider(color = borderColor)

                        if (tasks.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Spreadsheet is empty. Add your daily tasks using the row input above!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                itemsIndexed(tasks, key = { _, t -> t.id }) { index, task ->
                                    val isDone = task.status == TaskStatus.DONE
                                    val prioColor = when (task.priority) {
                                        TaskPriority.P1 -> PriorityP1Color
                                        TaskPriority.P2 -> PriorityP2Color
                                        TaskPriority.P3 -> PriorityP3Color
                                        TaskPriority.P4 -> PriorityP4Color
                                    }
                                    val isOverdue = !isDone && DateUtils.isDateKeyBefore(task.dueDate, todayKey)

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                when {
                                                    isDone -> ApexEmerald.copy(alpha = 0.07f)
                                                    index % 2 == 1 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .clickable { onEditTask(task) }
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Circle beside every task indicating completed or uncompleted
                                        Box(
                                            modifier = Modifier.width(50.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            TaskCompletionCircle(
                                                isCompleted = isDone,
                                                priorityColor = prioColor,
                                                onToggle = { onToggleTaskDone(task) },
                                                modifier = Modifier.testTag("task_sheet_circle_${task.id}")
                                            )
                                        }

                                        Text(
                                            text = "${index + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(28.dp)
                                        )

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp)
                                        ) {
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                textDecoration = if (isDone) TextDecoration.LineThrough else null,
                                                color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (isDone) "Completed • ${task.estimatedMinutes}m" else "Uncompleted • ${task.estimatedMinutes}m est",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isDone) ApexEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Text(
                                            text = task.priority.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = prioColor,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.width(44.dp)
                                        )

                                        Text(
                                            text = task.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.width(82.dp)
                                        )

                                        Text(
                                            text = task.dueDate.takeLast(5),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isOverdue) ApexRose else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(56.dp)
                                        )

                                        IconButton(
                                            onClick = { onDeleteTask(task.id) },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Delete Row",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = borderColor.copy(alpha = 0.4f))
                                }
                            }
                        }
                    }
                }
            }

            // Spreadsheet Summary Footer Bar
            val pct = if (tasks.isNotEmpty()) (completedCount * 100) / tasks.size else 0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ROWS: ${tasks.size} • DONE: $completedCount • OPEN: ${tasks.size - completedCount}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$pct% (${tasks.sumOf { it.estimatedMinutes }}m)",
                    style = MaterialTheme.typography.labelSmall,
                    color = ApexEmerald
                )
            }
        }
    }
}

@Composable
private fun DetailedTaskCard(
    task: ApexTask,
    goalTitle: String?,
    onEdit: () -> Unit,
    onUpdateStatus: (TaskStatus) -> Unit,
    onToggleSubtask: (String) -> Unit,
    onDelete: () -> Unit
) {
    val prioColor = when (task.priority) {
        TaskPriority.P1 -> PriorityP1Color
        TaskPriority.P2 -> PriorityP2Color
        TaskPriority.P3 -> PriorityP3Color
        TaskPriority.P4 -> PriorityP4Color
    }
    val isDone = task.status == TaskStatus.DONE
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .clickable(onClick = onEdit)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TaskCompletionCircle(
                    isCompleted = isDone,
                    priorityColor = prioColor,
                    onToggle = {
                        onUpdateStatus(if (isDone) TaskStatus.TODO else TaskStatus.DONE)
                    }
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(shape = RoundedCornerShape(4.dp), color = prioColor.copy(alpha = 0.2f)) {
                            Text(
                                text = task.priority.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = prioColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (task.isTopPriority) {
                            Surface(shape = RoundedCornerShape(4.dp), color = ApexAmber.copy(alpha = 0.2f)) {
                                Text(
                                    text = "★ TOP 3",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ApexAmber,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (task.recurrence != RecurrenceRule.NONE) {
                            Text(
                                text = "↻ ${task.recurrence.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ApexSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (isDone) TextDecoration.LineThrough else null
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Task", modifier = Modifier.size(18.dp))
                }
            }

            if (task.notes.isNotBlank()) {
                Text(
                    text = task.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp)
                )
            }

            if (goalTitle != null) {
                Text(
                    text = "🎯 Linked Goal: $goalTitle",
                    style = MaterialTheme.typography.labelSmall,
                    color = ApexViolet,
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp)
                )
            }

            // Subtasks Checklist
            if (task.subtasks.isNotEmpty()) {
                Column(modifier = Modifier.padding(start = 12.dp, top = 8.dp)) {
                    task.subtasks.forEach { sub ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleSubtask(sub.id) }
                                .padding(vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (sub.isDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (sub.isDone) ApexEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = sub.title,
                                style = MaterialTheme.typography.bodySmall,
                                textDecoration = if (sub.isDone) TextDecoration.LineThrough else null
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${task.category} • Due ${task.dueDate} ${task.dueTime} • ${task.estimatedMinutes}m",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TaskStatus.entries.forEach { st ->
                        val active = task.status == st
                        Text(
                            text = st.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) ApexPrimaryLight else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) ApexPrimary.copy(alpha = 0.2f) else Color.Transparent)
                                .clickable { onUpdateStatus(st) }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskEditorDialog(
    initialTask: ApexTask?,
    todayKey: String,
    categories: List<String>,
    goals: List<ApexGoal>,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        title: String,
        notes: String,
        priority: TaskPriority,
        category: String,
        dueDate: String,
        dueTime: String,
        estimatedMinutes: Int,
        subtasks: List<Subtask>,
        recurrence: RecurrenceRule,
        isTopPriority: Boolean,
        linkedGoalId: String?
    ) -> Unit
) {
    var title by remember { mutableStateOf(initialTask?.title ?: "") }
    var notes by remember { mutableStateOf(initialTask?.notes ?: "") }
    var priority by remember { mutableStateOf(initialTask?.priority ?: TaskPriority.P2) }
    var category by remember { mutableStateOf(initialTask?.category ?: (categories.firstOrNull() ?: "Work")) }
    var dueDate by remember { mutableStateOf(initialTask?.dueDate ?: todayKey) }
    var dueTime by remember { mutableStateOf(initialTask?.dueTime ?: "17:00") }
    var estMins by remember { mutableStateOf((initialTask?.estimatedMinutes ?: 30).toString()) }
    var recurrence by remember { mutableStateOf(initialTask?.recurrence ?: RecurrenceRule.NONE) }
    var isTopPriority by remember { mutableStateOf(initialTask?.isTopPriority ?: false) }
    var linkedGoalId by remember { mutableStateOf(initialTask?.linkedGoalId) }
    var subtasks by remember { mutableStateOf(initialTask?.subtasks ?: emptyList()) }
    var newSubtaskText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialTask == null) "Create Task" else "Edit Task") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Title *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_modal_title_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Context") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Priority", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.name) }
                        )
                    }
                }
                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = c },
                            label = { Text(c) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dueDate,
                        onValueChange = { dueDate = it },
                        label = { Text("Due (yyyy-MM-dd)") },
                        modifier = Modifier.weight(1.2f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dueTime,
                        onValueChange = { dueTime = it },
                        label = { Text("Time (HH:mm)") },
                        modifier = Modifier.weight(0.9f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = estMins,
                        onValueChange = { estMins = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Mins") },
                        modifier = Modifier.weight(0.7f),
                        singleLine = true
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isTopPriority, onCheckedChange = { isTopPriority = it })
                    Text("Mark as Today's Top 3 Priority", style = MaterialTheme.typography.bodySmall)
                }

                Text("Recurrence", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RecurrenceRule.entries.forEach { r ->
                        FilterChip(
                            selected = recurrence == r,
                            onClick = { recurrence = r },
                            label = { Text(r.label) }
                        )
                    }
                }

                if (goals.isNotEmpty()) {
                    Text("Link to Goal", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = linkedGoalId == null,
                            onClick = { linkedGoalId = null },
                            label = { Text("None") }
                        )
                        goals.forEach { g ->
                            FilterChip(
                                selected = linkedGoalId == g.id,
                                onClick = { linkedGoalId = g.id },
                                label = { Text(g.title.take(22)) }
                            )
                        }
                    }
                }

                Text("Subtasks (${subtasks.size})", style = MaterialTheme.typography.labelMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newSubtaskText,
                        onValueChange = { newSubtaskText = it },
                        placeholder = { Text("Add subtask step…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (newSubtaskText.isNotBlank()) {
                            subtasks = subtasks + Subtask("st_${UUID.randomUUID().toString().take(6)}", newSubtaskText.trim(), false)
                            newSubtaskText = ""
                        }
                    }) {
                        Icon(Icons.Default.AddCircle, contentDescription = "Add Subtask", tint = ApexPrimary)
                    }
                }
                subtasks.forEach { st ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("• ${st.title}", style = MaterialTheme.typography.bodySmall)
                        IconButton(
                            onClick = { subtasks = subtasks.filterNot { it.id == st.id } },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initialTask?.id,
                        title,
                        notes,
                        priority,
                        category,
                        dueDate,
                        dueTime,
                        estMins.toIntOrNull() ?: 30,
                        subtasks,
                        recurrence,
                        isTopPriority,
                        linkedGoalId
                    )
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("save_task_modal_button")
            ) {
                Text("Save Task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
