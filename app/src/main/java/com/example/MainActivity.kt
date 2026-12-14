package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.*
import com.example.ui.components.AlertToastBanner
import com.example.ui.components.CommandPaletteDialog
import com.example.ui.components.NotificationCenterDialog
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.util.DateUtils
import com.example.util.ProductivityCalculator
import com.example.util.configureAppCheck
import com.example.viewmodel.ApexViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory App Check configuration with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val vm: ApexViewModel = viewModel()
            val snapshot by vm.snapshot.collectAsStateWithLifecycle()

            ApexTheme(darkTheme = snapshot.settings.darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ApexWorkspaceApp(vm = vm, snapshot = snapshot)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApexWorkspaceApp(
    vm: ApexViewModel,
    snapshot: ApexStateSnapshot
) {
    val currentTab by vm.currentTab.collectAsStateWithLifecycle()
    val isCommandPaletteOpen by vm.isCommandPaletteOpen.collectAsStateWithLifecycle()
    val isNotificationDrawerOpen by vm.isNotificationDrawerOpen.collectAsStateWithLifecycle()
    val activeToastAlert by vm.activeToastAlert.collectAsStateWithLifecycle()

    val timerDuration by vm.timerDurationMinutes.collectAsStateWithLifecycle()
    val timerRemaining by vm.timerRemainingSeconds.collectAsStateWithLifecycle()
    val timerRunning by vm.timerRunning.collectAsStateWithLifecycle()
    val selectedTimerTask by vm.selectedTimerTaskId.collectAsStateWithLifecycle()
    val aiCoachState by vm.aiCoachState.collectAsStateWithLifecycle()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val todayKey by vm.currentDateKey.collectAsStateWithLifecycle()
    val todayScore = remember(snapshot, todayKey) {
        ProductivityCalculator.calculateDailyScore(
            dateKey = todayKey,
            tasks = snapshot.tasks,
            habits = snapshot.habits,
            focusSessions = snapshot.focusSessions,
            journals = snapshot.journals,
            dailyFocusTargetMinutes = snapshot.settings.dailyFocusTargetMinutes,
            todayKey = todayKey
        )
    }

    val unreadAlertsCount = remember(snapshot.alerts) {
        snapshot.alerts.count { !it.isRead }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.width(290.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    // Notion-style Workspace Switcher Header
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ApexPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "A",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column {
                            Text(
                                text = "APEX WORKSPACE",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${snapshot.settings.profileName} • Score ${todayScore.totalScore} (${todayScore.letterGrade})",
                                style = MaterialTheme.typography.labelSmall,
                                color = ApexPrimaryLight
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Quick Search / Command Palette Trigger in Sidebar
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch { drawerState.close() }
                                vm.setCommandPaletteOpen(true)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Quick Command…", style = MaterialTheme.typography.bodySmall)
                            }
                            Text("⌘K", style = MaterialTheme.typography.labelSmall, color = ApexPrimaryLight)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "MODULES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    NavigationTab.entries.forEach { tab ->
                        NavigationDrawerItem(
                            icon = { Icon(iconForTab(tab), contentDescription = tab.label) },
                            label = { Text(tab.label, style = MaterialTheme.typography.bodyMedium) },
                            selected = currentTab == tab,
                            onClick = {
                                vm.selectTab(tab)
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier
                                .padding(vertical = 2.dp)
                                .testTag("drawer_nav_${tab.route}")
                        )
                    }
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.testTag("sidebar_menu_button")
                        ) {
                            Icon(Icons.Default.Menu, contentDescription = "Open Sidebar")
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = currentTab.label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ApexPrimary.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "${todayScore.letterGrade} • ${todayScore.totalScore}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ApexPrimaryLight,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    },
                    actions = {
                        // Command Palette (⌘K) Button
                        FilledTonalIconButton(
                            onClick = { vm.setCommandPaletteOpen(true) },
                            modifier = Modifier.testTag("command_palette_button")
                        ) {
                            Icon(Icons.Default.Terminal, contentDescription = "Command Palette (Ctrl+K)")
                        }

                        // Notification Center Button with Badge
                        IconButton(
                            onClick = { vm.setNotificationDrawerOpen(true) },
                            modifier = Modifier.testTag("notification_center_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadAlertsCount > 0) {
                                        Badge(containerColor = ApexRose) {
                                            Text("$unreadAlertsCount")
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = "Notifications")
                            }
                        }

                        // Dark / Light Theme Toggle
                        IconButton(
                            onClick = { vm.toggleTheme() },
                            modifier = Modifier.testTag("top_theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (snapshot.settings.darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Toggle Dark/Light Theme"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                val primaryTabs = listOf(
                    NavigationTab.TODAY,
                    NavigationTab.TASKS,
                    NavigationTab.FOCUS,
                    NavigationTab.COACH,
                    NavigationTab.ANALYTICS
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp
                ) {
                    primaryTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { vm.selectTab(tab) },
                            icon = { Icon(iconForTab(tab), contentDescription = tab.label) },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("bottom_nav_${tab.route}")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Live In-App Accountability Toast Banner
                AlertToastBanner(
                    alert = activeToastAlert,
                    onDismiss = { vm.dismissToastAlert() },
                    onSnooze = { id -> vm.snoozeAlert(id, 60) },
                    onOpenCenter = { vm.setNotificationDrawerOpen(true) }
                )

                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        NavigationTab.TODAY -> TodayScreen(
                            snapshot = snapshot,
                            todayKey = todayKey,
                            scoreBreakdown = todayScore,
                            timerRunning = timerRunning,
                            timerRemainingSeconds = timerRemaining,
                            onToggleTimer = { vm.toggleFocusTimer() },
                            onOpenFocusTab = { vm.selectTab(NavigationTab.FOCUS) },
                            onUpdateTaskStatus = { id, st -> vm.updateTaskStatus(id, st) },
                            onQuickAddDailyTask = { title, prio, cat ->
                                vm.saveTask(
                                    existingId = null,
                                    title = title,
                                    notes = "Added from Daily Task Spreadsheet",
                                    priority = prio,
                                    category = cat,
                                    dueDate = todayKey,
                                    dueTime = "17:00",
                                    estimatedMinutes = 30,
                                    subtasks = emptyList(),
                                    recurrence = RecurrenceRule.DAILY,
                                    isTopPriority = prio == TaskPriority.P1,
                                    linkedGoalId = null
                                )
                            },
                            onToggleHabitToday = { id -> vm.toggleHabitDate(id, todayKey) },
                            onAddTimeBlock = { s, e, title, cat -> vm.addTimeBlock(s, e, title, cat, null) },
                            onDeleteTimeBlock = { id -> vm.deleteTimeBlock(id) },
                            onNavigateTab = { tab -> vm.selectTab(tab) },
                            onJudgeMyDay = { vm.requestAiJudgment(ReviewPeriodType.DAILY) },
                            onClearDemoData = { vm.clearDemoData() },
                            onReloadDemoData = { vm.reloadDemoData() }
                        )

                        NavigationTab.TASKS -> TasksScreen(
                            snapshot = snapshot,
                            todayKey = todayKey,
                            onSaveTask = { id, title, notes, prio, cat, date, time, mins, subs, rec, top3, goalId ->
                                vm.saveTask(id, title, notes, prio, cat, date, time, mins, subs, rec, top3, goalId)
                            },
                            onUpdateStatus = { id, st -> vm.updateTaskStatus(id, st) },
                            onToggleSubtask = { taskId, subId -> vm.toggleSubtask(taskId, subId) },
                            onDeleteTask = { id -> vm.deleteTask(id) },
                            onBackToToday = { vm.selectTab(NavigationTab.TODAY) }
                        )

                        NavigationTab.GOALS -> GoalsScreen(
                            snapshot = snapshot,
                            todayKey = todayKey,
                            onSaveGoal = { id, title, desc, type, cat, mName, cVal, tVal, miles, deadline ->
                                vm.saveGoal(id, title, desc, type, cat, mName, cVal, tVal, miles, deadline)
                            },
                            onToggleMilestone = { gId, mId -> vm.toggleGoalMilestone(gId, mId) },
                            onIncrementMetric = { gId, delta -> vm.incrementGoalMetric(gId, delta) },
                            onDeleteGoal = { gId -> vm.deleteGoal(gId) },
                            onBackToToday = { vm.selectTab(NavigationTab.TODAY) }
                        )

                        NavigationTab.HABITS -> HabitsScreen(
                            snapshot = snapshot,
                            todayKey = todayKey,
                            onToggleHabitDate = { hId, dKey -> vm.toggleHabitDate(hId, dKey) },
                            onAddHabit = { title, cat, freq, target -> vm.addHabit(title, cat, freq, target) },
                            onDeleteHabit = { hId -> vm.deleteHabit(hId) },
                            onBackToToday = { vm.selectTab(NavigationTab.TODAY) }
                        )

                        NavigationTab.FOCUS -> FocusTimerScreen(
                            snapshot = snapshot,
                            todayKey = todayKey,
                            durationMinutes = timerDuration,
                            remainingSeconds = timerRemaining,
                            isRunning = timerRunning,
                            selectedTaskId = selectedTimerTask,
                            onSetPresetMinutes = { m -> vm.setTimerPresetMinutes(m) },
                            onSelectTask = { tId -> vm.selectTimerTask(tId) },
                            onToggleStartPause = { vm.toggleFocusTimer() },
                            onReset = { vm.resetFocusTimer() },
                            onFinishAndLogNow = { vm.finishAndLogElapsedFocusNow() },
                            onBackToToday = { vm.selectTab(NavigationTab.TODAY) }
                        )

                        NavigationTab.NOTES -> NotesAndJournalScreen(
                            snapshot = snapshot,
                            todayKey = todayKey,
                            onSaveMorningJournal = { dKey, top3, intent -> vm.saveMorningJournal(dKey, top3, intent) },
                            onSaveEveningJournal = { dKey, w, f, l, e, m -> vm.saveEveningJournal(dKey, w, f, l, e, m) },
                            onSaveNote = { id, title, content, folder, tags, pinned ->
                                vm.saveNote(id, title, content, folder, tags, pinned)
                            },
                            onDeleteNote = { id -> vm.deleteNote(id) },
                            onBackToToday = { vm.selectTab(NavigationTab.TODAY) }
                        )

                        NavigationTab.COACH -> AiCoachScreen(
                            snapshot = snapshot,
                            aiCoachState = aiCoachState,
                            onChangeStrictness = { mode -> vm.updateSettings { it.copy(strictness = mode) } },
                            onRequestJudgment = { period -> vm.requestAiJudgment(period) },
                            onBackToToday = { vm.selectTab(NavigationTab.TODAY) }
                        )

                        NavigationTab.ANALYTICS -> AnalyticsScreen(
                            snapshot = snapshot,
                            todayKey = todayKey,
                            onBackToToday = { vm.selectTab(NavigationTab.TODAY) }
                        )

                        NavigationTab.ACTIVITY -> ActivityLogScreen(
                            snapshot = snapshot,
                            onBackToToday = { vm.selectTab(NavigationTab.TODAY) }
                        )

                        NavigationTab.SETTINGS -> SettingsScreen(
                            snapshot = snapshot,
                            onUpdateSettings = { transform -> vm.updateSettings(transform) },
                            onAddCategory = { cat -> vm.addCustomCategory(cat) },
                            onRemoveCategory = { cat -> vm.removeCategory(cat) },
                            onExportJson = { vm.exportBackupJson() },
                            onImportJson = { json -> vm.importBackupJson(json) },
                            onClearDemoData = { vm.clearDemoData() },
                            onReloadDemoData = { vm.reloadDemoData() },
                            onBackToToday = { vm.selectTab(NavigationTab.TODAY) }
                        )
                    }
                }
            }
        }
    }

    if (isCommandPaletteOpen) {
        CommandPaletteDialog(
            snapshot = snapshot,
            onDismiss = { vm.setCommandPaletteOpen(false) },
            onNavigate = { tab -> vm.selectTab(tab) },
            onQuickAddTask = { title ->
                vm.saveTask(
                    existingId = null,
                    title = title,
                    notes = "Added via Command Palette",
                    priority = TaskPriority.P2,
                    category = snapshot.settings.categories.firstOrNull() ?: "Work",
                    dueDate = todayKey,
                    dueTime = "17:00",
                    estimatedMinutes = 30,
                    subtasks = emptyList(),
                    recurrence = RecurrenceRule.NONE,
                    isTopPriority = true,
                    linkedGoalId = null
                )
            },
            onStartQuickTimer = {
                vm.setTimerPresetMinutes(25)
                if (!timerRunning) vm.toggleFocusTimer()
            },
            onJudgeMyDay = { vm.requestAiJudgment(ReviewPeriodType.DAILY) },
            onToggleTheme = { vm.toggleTheme() }
        )
    }

    if (isNotificationDrawerOpen) {
        NotificationCenterDialog(
            alerts = snapshot.alerts,
            onDismiss = { vm.setNotificationDrawerOpen(false) },
            onMarkAllRead = { vm.markAllAlertsRead() },
            onSnooze = { id -> vm.snoozeAlert(id, 60) },
            onRunCheckNow = { vm.evaluateAlertsNow(triggerToast = true) }
        )
    }
}

private fun iconForTab(tab: NavigationTab): ImageVector {
    return when (tab) {
        NavigationTab.TODAY -> Icons.Default.Dashboard
        NavigationTab.TASKS -> Icons.Default.CheckCircle
        NavigationTab.GOALS -> Icons.Default.Flag
        NavigationTab.HABITS -> Icons.Default.Loop
        NavigationTab.FOCUS -> Icons.Default.Timer
        NavigationTab.NOTES -> Icons.AutoMirrored.Filled.MenuBook
        NavigationTab.COACH -> Icons.Default.Gavel
        NavigationTab.ANALYTICS -> Icons.Default.BarChart
        NavigationTab.ACTIVITY -> Icons.Default.History
        NavigationTab.SETTINGS -> Icons.Default.Settings
    }
}
