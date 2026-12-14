package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*
import com.example.util.DateUtils
import com.example.util.ProductivityCalculator
import java.util.UUID

@Composable
fun GoalsScreen(
    snapshot: ApexStateSnapshot,
    todayKey: String,
    onSaveGoal: (
        existingId: String?,
        title: String,
        description: String,
        type: GoalType,
        category: String,
        targetMetricName: String,
        currentMetricValue: Int,
        targetMetricValue: Int,
        milestones: List<Milestone>,
        deadlineDate: String
    ) -> Unit,
    onToggleMilestone: (String, String) -> Unit,
    onIncrementMetric: (String, Int) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onBackToToday: () -> Unit
) {
    BackHandler(onBack = onBackToToday)

    var selectedType by remember { mutableStateOf<GoalType?>(null) }
    var editingGoal by remember { mutableStateOf<ApexGoal?>(null) }
    var showModal by remember { mutableStateOf(false) }

    val filteredGoals = remember(snapshot.goals, selectedType) {
        snapshot.goals.filter { selectedType == null || it.type == selectedType }
    }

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
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedType == null,
                    onClick = { selectedType = null },
                    label = { Text("All Goals") }
                )
                GoalType.entries.forEach { gt ->
                    FilterChip(
                        selected = selectedType == gt,
                        onClick = { selectedType = gt },
                        label = { Text(gt.label) }
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    editingGoal = null
                    showModal = true
                },
                modifier = Modifier.testTag("add_goal_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New Goal")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (filteredGoals.isEmpty()) {
            EmptyInlineBanner("No goals found for this horizon. Tap 'New Goal' to set a measurable target.")
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredGoals, key = { it.id }) { goal ->
                    val progressInfo = ProductivityCalculator.calculateGoalProgress(goal, snapshot.tasks)
                    val statusColor = when (progressInfo.status) {
                        GoalStatus.ON_TRACK -> ApexEmerald
                        GoalStatus.AT_RISK -> ApexAmber
                        GoalStatus.BEHIND -> ApexRose
                    }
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
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = ApexViolet.copy(alpha = 0.18f)) {
                                        Text(
                                            text = goal.type.label.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ApexViolet,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(6.dp), color = statusColor.copy(alpha = 0.18f)) {
                                        Text(
                                            text = progressInfo.status.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            editingGoal = goal
                                            showModal = true
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Goal", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { onDeleteGoal(goal.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Goal", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = goal.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (goal.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = goal.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Auto Progress: ${progressInfo.progressPercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = statusColor
                                )
                                Text(
                                    text = "Deadline: ${goal.deadlineDate} (${progressInfo.daysRemaining}d)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { progressInfo.progressPercent / 100f },
                                color = statusColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )

                            // Measurable Target Controls
                            if (goal.targetMetricName.isNotBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${goal.targetMetricName}: ${goal.currentMetricValue} / ${goal.targetMetricValue}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = { onIncrementMetric(goal.id, -1) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                            modifier = Modifier.height(30.dp)
                                        ) { Text("-1") }
                                        FilledTonalButton(
                                            onClick = { onIncrementMetric(goal.id, 1) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                            modifier = Modifier.height(30.dp)
                                        ) { Text("+1") }
                                    }
                                }
                            }

                            // Milestones
                            if (goal.milestones.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "MILESTONES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                goal.milestones.forEach { m ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onToggleMilestone(goal.id, m.id) }
                                            .padding(vertical = 3.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (m.isDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (m.isDone) ApexEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = m.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            textDecoration = if (m.isDone) TextDecoration.LineThrough else null
                                        )
                                    }
                                }
                            }

                            // Linked Tasks Summary
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Linked Tasks: ${progressInfo.completedLinkedTasks}/${progressInfo.linkedTasks.size} completed",
                                style = MaterialTheme.typography.labelSmall,
                                color = ApexPrimaryLight
                            )
                        }
                    }
                }
            }
        }
    }

    if (showModal) {
        GoalEditorDialog(
            initialGoal = editingGoal,
            todayKey = todayKey,
            categories = snapshot.settings.categories,
            onDismiss = { showModal = false },
            onSave = { id, title, desc, type, cat, metricName, currVal, targetVal, milestones, deadline ->
                onSaveGoal(id, title, desc, type, cat, metricName, currVal, targetVal, milestones, deadline)
                showModal = false
            }
        )
    }
}

@Composable
private fun GoalEditorDialog(
    initialGoal: ApexGoal?,
    todayKey: String,
    categories: List<String>,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        title: String,
        description: String,
        type: GoalType,
        category: String,
        targetMetricName: String,
        currentMetricValue: Int,
        targetMetricValue: Int,
        milestones: List<Milestone>,
        deadlineDate: String
    ) -> Unit
) {
    var title by remember { mutableStateOf(initialGoal?.title ?: "") }
    var description by remember { mutableStateOf(initialGoal?.description ?: "") }
    var type by remember { mutableStateOf(initialGoal?.type ?: GoalType.MONTHLY) }
    var category by remember { mutableStateOf(initialGoal?.category ?: (categories.firstOrNull() ?: "Work")) }
    var metricName by remember { mutableStateOf(initialGoal?.targetMetricName ?: "Units Completed") }
    var currentVal by remember { mutableStateOf((initialGoal?.currentMetricValue ?: 0).toString()) }
    var targetVal by remember { mutableStateOf((initialGoal?.targetMetricValue ?: 10).toString()) }
    var deadlineDate by remember { mutableStateOf(initialGoal?.deadlineDate ?: DateUtils.dateKeyDaysAfter(todayKey, 30)) }
    var milestones by remember { mutableStateOf(initialGoal?.milestones ?: emptyList()) }
    var newMilestoneText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialGoal == null) "Create Goal" else "Edit Goal") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Goal Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Why & Success Criteria") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GoalType.entries.forEach { gt ->
                        FilterChip(
                            selected = type == gt,
                            onClick = { type = gt },
                            label = { Text(gt.label) }
                        )
                    }
                }
                if (categories.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = deadlineDate,
                    onValueChange = { deadlineDate = it },
                    label = { Text("Deadline (yyyy-MM-dd)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = metricName,
                        onValueChange = { metricName = it },
                        label = { Text("Metric Label") },
                        modifier = Modifier.weight(1.2f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = currentVal,
                        onValueChange = { currentVal = it.filter { c -> c.isDigit() } },
                        label = { Text("Curr") },
                        modifier = Modifier.weight(0.7f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = targetVal,
                        onValueChange = { targetVal = it.filter { c -> c.isDigit() } },
                        label = { Text("Target") },
                        modifier = Modifier.weight(0.7f),
                        singleLine = true
                    )
                }
                Text("Milestones (${milestones.size})", style = MaterialTheme.typography.labelMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newMilestoneText,
                        onValueChange = { newMilestoneText = it },
                        placeholder = { Text("Add milestone…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (newMilestoneText.isNotBlank()) {
                            milestones = milestones + Milestone("m_${UUID.randomUUID().toString().take(6)}", newMilestoneText.trim(), false)
                            newMilestoneText = ""
                        }
                    }) {
                        Icon(Icons.Default.AddCircle, contentDescription = "Add Milestone", tint = ApexPrimary)
                    }
                }
                milestones.forEach { m ->
                    Text("• ${m.title}", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initialGoal?.id,
                        title,
                        description,
                        type,
                        category,
                        metricName,
                        currentVal.toIntOrNull() ?: 0,
                        targetVal.toIntOrNull() ?: 10,
                        milestones,
                        deadlineDate
                    )
                },
                enabled = title.isNotBlank()
            ) {
                Text("Save Goal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun HabitsScreen(
    snapshot: ApexStateSnapshot,
    todayKey: String,
    onToggleHabitDate: (String, String) -> Unit,
    onAddHabit: (String, String, HabitFrequency, Int) -> Unit,
    onDeleteHabit: (String) -> Unit,
    onBackToToday: () -> Unit
) {
    BackHandler(onBack = onBackToToday)

    var showAddDialog by remember { mutableStateOf(false) }
    val last14Days = remember(todayKey) { DateUtils.lastNDaysKeysEndingAt(14, todayKey) }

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
            Column {
                Text(
                    text = "Habit Streaks & Consistency",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Tap any day in the 14-day calendar to log or toggle completion",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_habit_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New Habit")
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (snapshot.habits.isEmpty()) {
            EmptyInlineBanner("No habits tracked yet. Tap 'New Habit' to build daily or weekly streaks.")
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(snapshot.habits, key = { it.id }) { habit ->
                    val currentStreak = ProductivityCalculator.calculateHabitCurrentStreak(habit, todayKey)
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
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = habit.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${habit.category} • ${habit.frequency.label} (${habit.targetPerWeek}x/wk)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ApexAmber.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "🔥 ${currentStreak}d  •  Best ${habit.bestStreak}d",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ApexAmber,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteHabit(habit.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Habit", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "LAST 14 DAYS COMPLETION CALENDAR",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                last14Days.forEach { dKey ->
                                    val done = habit.completedDates.contains(dKey)
                                    val isToday = dKey == todayKey
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (done) ApexEmerald else MaterialTheme.colorScheme.surfaceVariant
                                            )
                                            .border(
                                                width = if (isToday) 1.5.dp else 0.dp,
                                                color = if (isToday) ApexPrimaryLight else Color.Transparent,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .clickable { onToggleHabitDate(habit.id, dKey) }
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = DateUtils.formatDayOfWeek(dKey).take(2),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (done) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 9.sp
                                        )
                                        Text(
                                            text = dKey.takeLast(2),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (done) Color.White else MaterialTheme.colorScheme.onSurface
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

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(snapshot.settings.categories.firstOrNull() ?: "Health") }
        var frequency by remember { mutableStateOf(HabitFrequency.DAILY) }
        var targetPerWeek by remember { mutableStateOf("7") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Create Habit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Habit Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HabitFrequency.entries.forEach { freq ->
                            FilterChip(
                                selected = frequency == freq,
                                onClick = {
                                    frequency = freq
                                    targetPerWeek = if (freq == HabitFrequency.DAILY) "7" else "4"
                                },
                                label = { Text(freq.label) }
                            )
                        }
                    }
                    if (snapshot.settings.categories.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            snapshot.settings.categories.forEach { cat ->
                                FilterChip(
                                    selected = category == cat,
                                    onClick = { category = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = targetPerWeek,
                        onValueChange = { targetPerWeek = it.filter { c -> c.isDigit() } },
                        label = { Text("Target Days / Week (1-7)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddHabit(title, category, frequency, targetPerWeek.toIntOrNull() ?: 7)
                        showAddDialog = false
                    },
                    enabled = title.isNotBlank()
                ) {
                    Text("Save Habit")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}
