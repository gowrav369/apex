package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.*
import com.example.ui.components.ScoreCircularGauge
import com.example.ui.theme.*
import com.example.util.DateUtils
import com.example.util.ProductivityCalculator

/**
 * Interactive circle indicator beside every task to show and toggle Completed vs Uncompleted state.
 */
@Composable
fun TaskCompletionCircle(
    isCompleted: Boolean,
    priorityColor: Color = ApexPrimary,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(
                if (isCompleted) ApexEmerald else Color.Transparent
            )
            .border(
                width = 2.dp,
                color = if (isCompleted) ApexEmerald else priorityColor,
                shape = CircleShape
            )
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        if (isCompleted) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Task Completed",
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
fun TodayScreen(
    snapshot: ApexStateSnapshot,
    todayKey: String,
    scoreBreakdown: ProductivityScoreBreakdown,
    timerRunning: Boolean,
    timerRemainingSeconds: Int,
    onToggleTimer: () -> Unit,
    onOpenFocusTab: () -> Unit,
    onUpdateTaskStatus: (String, TaskStatus) -> Unit,
    onQuickAddDailyTask: (String, TaskPriority, String) -> Unit,
    onToggleHabitToday: (String) -> Unit,
    onAddTimeBlock: (Int, Int, String, String) -> Unit,
    onDeleteTimeBlock: (String) -> Unit,
    onNavigateTab: (NavigationTab) -> Unit,
    onJudgeMyDay: () -> Unit,
    onClearDemoData: () -> Unit,
    onReloadDemoData: () -> Unit
) {
    val greeting = DateUtils.greetingForHour()
    val nextAction = remember(snapshot, scoreBreakdown, todayKey) {
        ProductivityCalculator.suggestNextAction(
            tasks = snapshot.tasks,
            habits = snapshot.habits,
            journals = snapshot.journals,
            scoreBreakdown = scoreBreakdown,
            todayKey = todayKey
        )
    }
    var showAddBlockDialog by remember { mutableStateOf(false) }
    var newSheetTaskTitle by remember { mutableStateOf("") }
    var newSheetPriority by remember { mutableStateOf(TaskPriority.P2) }

    val top3Tasks = remember(snapshot.tasks) {
        snapshot.tasks.filter { it.isTopPriority && it.status != TaskStatus.DONE }
            .sortedBy { it.priority.ordinal }
            .take(3)
    }
    val todayTasks = remember(snapshot.tasks, todayKey) {
        snapshot.tasks.filter { it.dueDate <= todayKey }.sortedWith(
            compareBy<ApexTask> { it.status == TaskStatus.DONE }
                .thenBy { it.priority.ordinal }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("today_screen_list"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        // Hero Header Card with Vector Illustration
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_apex_hero),
                    contentDescription = "Apex Peak Productivity Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = DateUtils.formatFullDate().uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = ApexSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$greeting, ${snapshot.settings.profileName}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Strictness: ${snapshot.settings.strictness.label} Mode • Target ${snapshot.settings.dailyFocusTargetMinutes}m Focus",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                        if (snapshot.settings.isDemoDataLoaded) {
                            OutlinedButton(
                                onClick = onClearDemoData,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                modifier = Modifier.testTag("clear_demo_data_btn")
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Clear Demo Data", style = MaterialTheme.typography.labelSmall)
                            }
                        } else if (snapshot.tasks.isEmpty()) {
                            OutlinedButton(
                                onClick = onReloadDemoData,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                            ) {
                                Text("Load Demo Data", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // Daily Productivity Score & Transparent Breakdown Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "TODAY'S PRODUCTIVITY SCORE",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = {
                                onNavigateTab(NavigationTab.COACH)
                                onJudgeMyDay()
                            },
                            modifier = Modifier.testTag("today_judge_day_button")
                        ) {
                            Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Judge My Day")
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        ScoreCircularGauge(
                            score = scoreBreakdown.totalScore,
                            grade = scoreBreakdown.letterGrade
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ScoreFormulaRow("Tasks (40% wt)", "+${scoreBreakdown.taskComponent} pts", "${scoreBreakdown.completedTasks}/${scoreBreakdown.totalTasksForDay} done", ApexPrimary)
                            ScoreFormulaRow("Focus (25% wt)", "+${scoreBreakdown.focusComponent} pts", "${scoreBreakdown.focusMinutesDone}/${scoreBreakdown.focusTargetMinutes}m", ApexSecondary)
                            ScoreFormulaRow("Habits (20% wt)", "+${scoreBreakdown.habitComponent} pts", "${scoreBreakdown.habitsDone}/${scoreBreakdown.totalHabits} checked", ApexEmerald)
                            ScoreFormulaRow("Journal (10% wt)", "+${scoreBreakdown.journalComponent} pts", "AM:${if (scoreBreakdown.morningPlanDone) "✓" else "✗"} PM:${if (scoreBreakdown.eveningReviewDone) "✓" else "✗"}", ApexViolet)
                            if (scoreBreakdown.consistencyBonus > 0) {
                                ScoreFormulaRow("Discipline Bonus (+5% wt)", "+${scoreBreakdown.consistencyBonus} pts", "0 overdue & 0 delayed", ApexEmerald)
                            }
                            if (scoreBreakdown.penaltyPoints > 0) {
                                ScoreFormulaRow(
                                    "Overdue/Postpone Penalty",
                                    "-${scoreBreakdown.penaltyPoints} pts",
                                    "${scoreBreakdown.overdueTasksCount} overdue, ${scoreBreakdown.postponedCountToday}x delayed",
                                    ApexRose
                                )
                            }
                        }
                    }
                }
            }
        }

        // DAILY TASK SPREADSHEET CARD (with Circle beside every task)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                    .testTag("today_daily_task_spreadsheet")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.TableChart,
                                contentDescription = null,
                                tint = ApexPrimaryLight,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "DAILY TASK SPREADSHEET",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Open Full Sheet →",
                            style = MaterialTheme.typography.labelLarge,
                            color = ApexPrimaryLight,
                            modifier = Modifier.clickable { onNavigateTab(NavigationTab.TASKS) }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Inline Spreadsheet Quick-Add Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newSheetTaskTitle,
                            onValueChange = { newSheetTaskTitle = it },
                            placeholder = { Text("Add daily task to spreadsheet…") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("spreadsheet_quick_add_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                val next = TaskPriority.entries[(newSheetPriority.ordinal + 1) % TaskPriority.entries.size]
                                newSheetPriority = next
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Text(newSheetPriority.name, style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = {
                                if (newSheetTaskTitle.isNotBlank()) {
                                    onQuickAddDailyTask(
                                        newSheetTaskTitle.trim(),
                                        newSheetPriority,
                                        snapshot.settings.categories.firstOrNull() ?: "Work"
                                    )
                                    newSheetTaskTitle = ""
                                }
                            },
                            enabled = newSheetTaskTitle.isNotBlank(),
                            modifier = Modifier.testTag("spreadsheet_quick_add_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Row", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Spreadsheet Table (horizontally scrollable on narrow screens so task titles stay readable)
                    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    val doneCount = todayTasks.count { it.status == TaskStatus.DONE }
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val tableWidth = if (maxWidth < 520.dp) 520.dp else maxWidth
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Column(modifier = Modifier.width(tableWidth)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                        .border(1.dp, borderColor, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("DONE", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                                    Text("#", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(26.dp))
                                    Text("DAILY TASK", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                    Text("PRIO", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                                    Text("CATEGORY", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(78.dp))
                                    Text("STATE", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(56.dp))
                                }

                                if (todayTasks.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, borderColor)
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "No daily tasks in the sheet yet. Type above and tap 'Add'!",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    todayTasks.forEachIndexed { index, task ->
                                        val isDone = task.status == TaskStatus.DONE
                                        val prioColor = when (task.priority) {
                                            TaskPriority.P1 -> PriorityP1Color
                                            TaskPriority.P2 -> PriorityP2Color
                                            TaskPriority.P3 -> PriorityP3Color
                                            TaskPriority.P4 -> PriorityP4Color
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    if (isDone) ApexEmerald.copy(alpha = 0.06f)
                                                    else if (index % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
                                                    else Color.Transparent
                                                )
                                                .border(0.5.dp, borderColor)
                                                .clickable {
                                                    val next = if (isDone) TaskStatus.TODO else TaskStatus.DONE
                                                    onUpdateTaskStatus(task.id, next)
                                                }
                                                .padding(horizontal = 10.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(modifier = Modifier.width(44.dp), contentAlignment = Alignment.CenterStart) {
                                                TaskCompletionCircle(
                                                    isCompleted = isDone,
                                                    priorityColor = prioColor,
                                                    onToggle = {
                                                        val next = if (isDone) TaskStatus.TODO else TaskStatus.DONE
                                                        onUpdateTaskStatus(task.id, next)
                                                    },
                                                    modifier = Modifier.testTag("sheet_circle_${task.id}")
                                                )
                                            }
                                            Text(
                                                text = "${index + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.width(26.dp)
                                            )
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                textDecoration = if (isDone) TextDecoration.LineThrough else null,
                                                color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 8.dp)
                                            )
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
                                                modifier = Modifier.width(78.dp)
                                            )
                                            Text(
                                                text = if (isDone) "Done" else "Open",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isDone) ApexEmerald else ApexAmber,
                                                modifier = Modifier.width(56.dp)
                                            )
                                        }
                                    }
                                }

                                // Spreadsheet Footer Summary Row
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                        .border(1.dp, borderColor, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Completed: $doneCount / ${todayTasks.size} tasks",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ApexEmerald
                                    )
                                    Text(
                                        text = "Total Est: ${todayTasks.sumOf { it.estimatedMinutes }} mins",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Next Action Suggestion Card + Mini Focus Timer Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ApexPrimary.copy(alpha = 0.14f),
                    modifier = Modifier
                        .weight(1.3f)
                        .border(1.dp, ApexPrimary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .clickable { onNavigateTab(NavigationTab.TASKS) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = ApexPrimaryLight, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "LIVE NEXT ACTION",
                                style = MaterialTheme.typography.labelSmall,
                                color = ApexPrimaryLight
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = nextAction.first,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = nextAction.second,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Quick Focus Timer Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .clickable { onOpenFocusTab() }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "FOCUS TIMER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val mins = timerRemainingSeconds / 60
                        val secs = timerRemainingSeconds % 60
                        Text(
                            text = "%02d:%02d".format(mins, secs),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (timerRunning) ApexEmerald else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = onToggleTimer,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("today_quick_timer_btn")
                        ) {
                            Icon(
                                imageVector = if (timerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (timerRunning) "Pause" else "Start", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Top 3 Priorities Section
        item {
            SectionCardHeader(
                title = "TOP 3 PRIORITIES TODAY",
                actionLabel = "Manage Tasks →",
                onAction = { onNavigateTab(NavigationTab.TASKS) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (top3Tasks.isEmpty()) {
                EmptyInlineBanner("All Top-3 priorities completed or none starred yet.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    top3Tasks.forEach { task ->
                        CompactTaskItemRow(
                            task = task,
                            todayKey = todayKey,
                            onToggleDone = {
                                val next = if (task.status == TaskStatus.DONE) TaskStatus.TODO else TaskStatus.DONE
                                onUpdateTaskStatus(task.id, next)
                            },
                            onPostpone = { onUpdateTaskStatus(task.id, TaskStatus.POSTPONED) }
                        )
                    }
                }
            }
        }

        // Habits Checklist Section
        item {
            SectionCardHeader(
                title = "DAILY HABITS CHECKLIST (${scoreBreakdown.habitsDone}/${scoreBreakdown.totalHabits})",
                actionLabel = "All Streaks →",
                onAction = { onNavigateTab(NavigationTab.HABITS) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (snapshot.habits.isEmpty()) {
                EmptyInlineBanner("No habits configured yet. Tap 'All Streaks' to add daily habits.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    snapshot.habits.forEach { habit ->
                        val isDone = habit.completedDates.contains(todayKey)
                        val streak = ProductivityCalculator.calculateHabitCurrentStreak(habit, todayKey)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .clickable { onToggleHabitToday(habit.id) }
                                .testTag("today_habit_${habit.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TaskCompletionCircle(
                                    isCompleted = isDone,
                                    priorityColor = ApexEmerald,
                                    onToggle = { onToggleHabitToday(habit.id) }
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = habit.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        textDecoration = if (isDone) TextDecoration.LineThrough else null
                                    )
                                    Text(
                                        text = "${habit.category} • ${habit.frequency.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ApexAmber.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "🔥 ${streak}d",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ApexAmber,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Time-Block Schedule Section
        item {
            SectionCardHeader(
                title = "TODAY'S TIME-BLOCK SCHEDULE",
                actionLabel = "+ Add Block",
                onAction = { showAddBlockDialog = true }
            )
            Spacer(modifier = Modifier.height(8.dp))
            val todayBlocks = snapshot.timeBlocks.filter { it.dateKey == todayKey }.sortedBy { it.startHour }
            if (todayBlocks.isEmpty()) {
                EmptyInlineBanner("No time blocks scheduled for today. Tap '+ Add Block' to structure your hours.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val currentHr = DateUtils.currentHour()
                    todayBlocks.forEach { block ->
                        val isActiveHour = currentHr in block.startHour until block.endHour
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isActiveHour) ApexPrimary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (isActiveHour) ApexPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    RoundedCornerShape(10.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "%02d:00 - %02d:00".format(block.startHour, block.endHour),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isActiveHour) ApexPrimaryLight else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = block.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = block.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteTimeBlock(block.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove Block", modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddBlockDialog) {
        var title by remember { mutableStateOf("") }
        var startHr by remember { mutableStateOf("9") }
        var endHr by remember { mutableStateOf("10") }
        var category by remember { mutableStateOf(snapshot.settings.categories.firstOrNull() ?: "Work") }

        AlertDialog(
            onDismissRequest = { showAddBlockDialog = false },
            title = { Text("Add Time Block") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Block Activity / Focus Topic") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startHr,
                            onValueChange = { startHr = it.filter { c -> c.isDigit() } },
                            label = { Text("Start Hour (0-23)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = endHr,
                            onValueChange = { endHr = it.filter { c -> c.isDigit() } },
                            label = { Text("End Hour (1-24)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val s = startHr.toIntOrNull() ?: 9
                        val e = endHr.toIntOrNull() ?: (s + 1)
                        onAddTimeBlock(s, e, title, category)
                        showAddBlockDialog = false
                    },
                    enabled = title.isNotBlank()
                ) {
                    Text("Save Block")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddBlockDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ScoreFormulaRow(label: String, points: String, detail: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = "$detail ($points)",
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}

@Composable
fun SectionCardHeader(title: String, actionLabel: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelLarge,
            color = ApexPrimaryLight,
            modifier = Modifier.clickable(onClick = onAction)
        )
    }
}

@Composable
fun CompactTaskItemRow(
    task: ApexTask,
    todayKey: String = DateUtils.todayKey(),
    onToggleDone: () -> Unit,
    onPostpone: () -> Unit
) {
    val isDone = task.status == TaskStatus.DONE
    val prioColor = when (task.priority) {
        TaskPriority.P1 -> PriorityP1Color
        TaskPriority.P2 -> PriorityP2Color
        TaskPriority.P3 -> PriorityP3Color
        TaskPriority.P4 -> PriorityP4Color
    }
    val isOverdue = !isDone && DateUtils.isDateKeyBefore(task.dueDate, todayKey)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isOverdue) ApexRose.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                RoundedCornerShape(12.dp)
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TaskCompletionCircle(
                isCompleted = isDone,
                priorityColor = prioColor,
                onToggle = onToggleDone,
                modifier = Modifier.testTag("task_checkbox_${task.id}")
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = prioColor.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = task.priority.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = prioColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (isDone) TextDecoration.LineThrough else null,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${task.category} • Due ${task.dueDate} ${task.dueTime} • ${task.estimatedMinutes}m" +
                        if (task.postponedCount > 0) " • Postponed ${task.postponedCount}x" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isOverdue) ApexRose else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!isDone) {
                TextButton(
                    onClick = onPostpone,
                    modifier = Modifier.testTag("postpone_btn_${task.id}")
                ) {
                    Text("Postpone", style = MaterialTheme.typography.labelSmall, color = ApexAmber)
                }
            }
        }
    }
}

@Composable
fun EmptyInlineBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp)
        )
    }
}
