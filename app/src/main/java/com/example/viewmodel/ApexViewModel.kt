package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DemoDataGenerator
import com.example.data.StorageService
import com.example.model.*
import com.example.util.DateUtils
import com.example.util.NotificationHelper
import com.example.util.PeriodAnalyticsSummary
import com.example.util.ProductivityCalculator
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.max

sealed interface AiCoachUiState {
    data object Idle : AiCoachUiState
    data class Loading(val periodType: ReviewPeriodType) : AiCoachUiState
    data class Success(val review: AiJudgmentReview) : AiCoachUiState
    data class Error(val message: String, val fallbackReview: AiJudgmentReview) : AiCoachUiState
}

class ApexViewModel(application: Application) : AndroidViewModel(application) {
    private val storageService = StorageService(application)

    private val _snapshot = MutableStateFlow(storageService.loadSnapshot())
    val snapshot: StateFlow<ApexStateSnapshot> = _snapshot.asStateFlow()

    private val _currentDateKey = MutableStateFlow(DateUtils.todayKey())
    val currentDateKey: StateFlow<String> = _currentDateKey.asStateFlow()

    private val _currentTab = MutableStateFlow(NavigationTab.TODAY)
    val currentTab: StateFlow<NavigationTab> = _currentTab.asStateFlow()

    private val _isCommandPaletteOpen = MutableStateFlow(false)
    val isCommandPaletteOpen: StateFlow<Boolean> = _isCommandPaletteOpen.asStateFlow()

    private val _isNotificationDrawerOpen = MutableStateFlow(false)
    val isNotificationDrawerOpen: StateFlow<Boolean> = _isNotificationDrawerOpen.asStateFlow()

    private val _activeToastAlert = MutableStateFlow<AppAlert?>(null)
    val activeToastAlert: StateFlow<AppAlert?> = _activeToastAlert.asStateFlow()

    // Focus Timer Live State
    private val _timerDurationMinutes = MutableStateFlow(25)
    val timerDurationMinutes: StateFlow<Int> = _timerDurationMinutes.asStateFlow()

    private val _timerRemainingSeconds = MutableStateFlow(25 * 60)
    val timerRemainingSeconds: StateFlow<Int> = _timerRemainingSeconds.asStateFlow()

    private val _timerRunning = MutableStateFlow(false)
    val timerRunning: StateFlow<Boolean> = _timerRunning.asStateFlow()

    private val _selectedTimerTaskId = MutableStateFlow<String?>(null)
    val selectedTimerTaskId: StateFlow<String?> = _selectedTimerTaskId.asStateFlow()

    private val _aiCoachState = MutableStateFlow<AiCoachUiState>(AiCoachUiState.Idle)
    val aiCoachState: StateFlow<AiCoachUiState> = _aiCoachState.asStateFlow()

    private var timerJob: Job? = null
    private var lastUserInteractionMillis: Long = System.currentTimeMillis()

    // Lazy Firebase AI Logic model with structured JSON Schema (using Schema.obj as mandated)
    private val judgeResponseSchema = Schema.obj(
        properties = mapOf(
            "grade" to Schema.string(description = "Letter grade from A+ to F matching the user's performance"),
            "verdictHeadline" to Schema.string(description = "Punchy 1-sentence verdict matching the requested strictness"),
            "wins" to Schema.array(
                items = Schema.string(),
                description = "Exactly 3 concrete wins backed by numbers from the summary"
            ),
            "failures" to Schema.array(
                items = Schema.string(),
                description = "Exactly 3 concrete failures or gaps backed by numbers from the summary"
            ),
            "behaviorPatterns" to Schema.array(
                items = Schema.string(),
                description = "2 to 3 specific behavioral patterns detected from timestamps, categories, and postponements"
            ),
            "tomorrowCommitment" to Schema.string(description = "ONE specific, concrete, time-bound commitment for tomorrow")
        )
    )

    private val aiJudgeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = judgeResponseSchema
            }
        )
    }

    init {
        recordActivity(
            actionType = ActivityActionType.APP_OPENED,
            title = "Opened Apex Workspace",
            details = "Active session started",
            category = "Workspace"
        )
        startAlertsEngineLoop()
    }

    fun selectTab(tab: NavigationTab) {
        touchInteraction()
        _currentTab.value = tab
    }

    fun setCommandPaletteOpen(open: Boolean) {
        touchInteraction()
        _isCommandPaletteOpen.value = open
    }

    fun setNotificationDrawerOpen(open: Boolean) {
        touchInteraction()
        _isNotificationDrawerOpen.value = open
    }

    fun dismissToastAlert() {
        _activeToastAlert.value = null
    }

    private fun touchInteraction() {
        lastUserInteractionMillis = System.currentTimeMillis()
    }

    private fun updateAndSave(transform: (ApexStateSnapshot) -> ApexStateSnapshot) {
        touchInteraction()
        _snapshot.update { current ->
            val updated = transform(current)
            storageService.saveSnapshot(updated)
            updated
        }
    }

    fun recordActivity(
        actionType: ActivityActionType,
        title: String,
        details: String = "",
        category: String = "Workspace"
    ) {
        val now = System.currentTimeMillis()
        val entry = ActivityLogEntry(
            id = "act_${UUID.randomUUID().toString().take(8)}",
            timestamp = now,
            dateKey = DateUtils.todayKey(now),
            hourOfDay = DateUtils.currentHour(now),
            actionType = actionType,
            title = title,
            details = details,
            category = category
        )
        updateAndSave { s ->
            s.copy(activityLog = listOf(entry) + s.activityLog.take(250))
        }
    }

    // ---------------- TASKS CRUD ----------------

    fun saveTask(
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
    ) {
        if (title.isBlank()) return
        val now = System.currentTimeMillis()
        val safeDueDate = DateUtils.normalizeDateKey(dueDate, DateUtils.todayKey(now))
        val safeDueTime = DateUtils.normalizeTimeString(dueTime, "17:00")
        if (existingId == null) {
            val newTask = ApexTask(
                id = "task_${UUID.randomUUID().toString().take(8)}",
                title = title.trim(),
                notes = notes.trim(),
                priority = priority,
                category = category.ifBlank { "Work" },
                dueDate = safeDueDate,
                dueTime = safeDueTime,
                estimatedMinutes = estimatedMinutes.coerceAtLeast(5),
                subtasks = subtasks,
                recurrence = recurrence,
                status = TaskStatus.TODO,
                isTopPriority = isTopPriority,
                linkedGoalId = linkedGoalId,
                createdAt = now
            )
            updateAndSave { s -> s.copy(tasks = listOf(newTask) + s.tasks) }
            recordActivity(
                actionType = ActivityActionType.TASK_CREATED,
                title = "Created ${priority.name} Task: ${newTask.title}",
                details = "Due $safeDueDate at $safeDueTime (${newTask.estimatedMinutes}m est)",
                category = newTask.category
            )
        } else {
            updateAndSave { s ->
                s.copy(
                    tasks = s.tasks.map { t ->
                        if (t.id == existingId) {
                            t.copy(
                                title = title.trim(),
                                notes = notes.trim(),
                                priority = priority,
                                category = category.ifBlank { "Work" },
                                dueDate = safeDueDate,
                                dueTime = safeDueTime,
                                estimatedMinutes = estimatedMinutes.coerceAtLeast(5),
                                subtasks = subtasks,
                                recurrence = recurrence,
                                isTopPriority = isTopPriority,
                                linkedGoalId = linkedGoalId
                            )
                        } else t
                    }
                )
            }
        }
    }

    fun updateTaskStatus(taskId: String, newStatus: TaskStatus) {
        val task = _snapshot.value.tasks.find { it.id == taskId } ?: return
        val now = System.currentTimeMillis()
        val todayKey = DateUtils.todayKey(now)
        val isCompleting = newStatus == TaskStatus.DONE && task.status != TaskStatus.DONE
        val isPostponing = newStatus == TaskStatus.POSTPONED && task.status != TaskStatus.POSTPONED

        val nextDueDate = if (isPostponing) {
            val baseDate = if (task.dueDate >= todayKey) task.dueDate else todayKey
            DateUtils.dateKeyDaysAfter(baseDate, 1)
        } else task.dueDate

        updateAndSave { s ->
            val updatedList = s.tasks.map { t ->
                if (t.id == taskId) {
                    t.copy(
                        status = newStatus,
                        dueDate = nextDueDate,
                        postponedCount = if (isPostponing) t.postponedCount + 1 else t.postponedCount,
                        completedAt = if (newStatus == TaskStatus.DONE) now else null
                    )
                } else t
            }.toMutableList()

            // If recurring task was completed, spawn next occurrence automatically
            if (isCompleting && task.recurrence != RecurrenceRule.NONE) {
                val daysOffset = when (task.recurrence) {
                    RecurrenceRule.DAILY -> 1
                    RecurrenceRule.WEEKLY -> 7
                    RecurrenceRule.MONTHLY -> 30
                    RecurrenceRule.NONE -> 0
                }
                val spawned = task.copy(
                    id = "task_${UUID.randomUUID().toString().take(8)}",
                    dueDate = DateUtils.dateKeyDaysFromNow(daysOffset, now),
                    status = TaskStatus.TODO,
                    subtasks = task.subtasks.map { it.copy(isDone = false) },
                    postponedCount = 0,
                    createdAt = now,
                    completedAt = null
                )
                updatedList.add(0, spawned)
            }
            s.copy(tasks = updatedList)
        }

        if (isCompleting) {
            recordActivity(
                actionType = ActivityActionType.TASK_COMPLETED,
                title = "Completed ${task.priority.name} Task: ${task.title}",
                details = "Category: ${task.category} • Est ${task.estimatedMinutes}m",
                category = task.category
            )
        } else if (isPostponing) {
            recordActivity(
                actionType = ActivityActionType.TASK_POSTPONED,
                title = "Postponed Task (${task.postponedCount + 1}x): ${task.title}",
                details = "Pushed due date to $nextDueDate",
                category = task.category
            )
        }
    }

    fun toggleTaskTopPriority(taskId: String) {
        updateAndSave { s ->
            s.copy(
                tasks = s.tasks.map { t ->
                    if (t.id == taskId) t.copy(isTopPriority = !t.isTopPriority) else t
                }
            )
        }
    }

    fun toggleSubtask(taskId: String, subtaskId: String) {
        updateAndSave { s ->
            s.copy(
                tasks = s.tasks.map { t ->
                    if (t.id == taskId) {
                        val updatedSubs = t.subtasks.map { st ->
                            if (st.id == subtaskId) st.copy(isDone = !st.isDone) else st
                        }
                        t.copy(subtasks = updatedSubs)
                    } else t
                }
            )
        }
    }

    fun deleteTask(taskId: String) {
        val task = _snapshot.value.tasks.find { it.id == taskId } ?: return
        if (_selectedTimerTaskId.value == taskId) {
            _selectedTimerTaskId.value = null
        }
        updateAndSave { s ->
            s.copy(tasks = s.tasks.filterNot { it.id == taskId })
        }
        recordActivity(
            actionType = ActivityActionType.TASK_DELETED,
            title = "Deleted Task: ${task.title}",
            details = "Priority ${task.priority.name}",
            category = task.category
        )
    }

    // ---------------- GOALS CRUD ----------------

    fun saveGoal(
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
    ) {
        if (title.isBlank()) return
        val safeDeadline = DateUtils.normalizeDateKey(deadlineDate, DateUtils.dateKeyDaysFromNow(30))
        if (existingId == null) {
            val goal = ApexGoal(
                id = "goal_${UUID.randomUUID().toString().take(8)}",
                title = title.trim(),
                description = description.trim(),
                type = type,
                category = category.ifBlank { "Work" },
                targetMetricName = targetMetricName.trim(),
                currentMetricValue = currentMetricValue.coerceAtLeast(0),
                targetMetricValue = max(1, targetMetricValue),
                milestones = milestones,
                deadlineDate = safeDeadline
            )
            updateAndSave { s -> s.copy(goals = listOf(goal) + s.goals) }
            recordActivity(
                actionType = ActivityActionType.GOAL_UPDATED,
                title = "Created ${type.label} Goal: ${goal.title}",
                details = "Deadline: $safeDeadline",
                category = goal.category
            )
        } else {
            updateAndSave { s ->
                s.copy(
                    goals = s.goals.map { g ->
                        if (g.id == existingId) {
                            g.copy(
                                title = title.trim(),
                                description = description.trim(),
                                type = type,
                                category = category.ifBlank { "Work" },
                                targetMetricName = targetMetricName.trim(),
                                currentMetricValue = currentMetricValue.coerceAtLeast(0),
                                targetMetricValue = max(1, targetMetricValue),
                                milestones = milestones,
                                deadlineDate = safeDeadline
                            )
                        } else g
                    }
                )
            }
            recordActivity(
                actionType = ActivityActionType.GOAL_UPDATED,
                title = "Updated Goal: ${title.trim()}",
                details = "Metric: $currentMetricValue / $targetMetricValue $targetMetricName",
                category = category
            )
        }
    }

    fun toggleGoalMilestone(goalId: String, milestoneId: String) {
        val goal = _snapshot.value.goals.find { it.id == goalId } ?: return
        updateAndSave { s ->
            s.copy(
                goals = s.goals.map { g ->
                    if (g.id == goalId) {
                        g.copy(
                            milestones = g.milestones.map { m ->
                                if (m.id == milestoneId) m.copy(isDone = !m.isDone) else m
                            }
                        )
                    } else g
                }
            )
        }
        recordActivity(
            actionType = ActivityActionType.GOAL_UPDATED,
            title = "Updated Milestone on '${goal.title}'",
            details = "Goal progress recalculated automatically",
            category = goal.category
        )
    }

    fun incrementGoalMetric(goalId: String, delta: Int) {
        val goal = _snapshot.value.goals.find { it.id == goalId } ?: return
        val nextVal = (goal.currentMetricValue + delta).coerceIn(0, goal.targetMetricValue * 2)
        updateAndSave { s ->
            s.copy(
                goals = s.goals.map { g ->
                    if (g.id == goalId) g.copy(currentMetricValue = nextVal) else g
                }
            )
        }
        recordActivity(
            actionType = ActivityActionType.GOAL_UPDATED,
            title = "Progress on '${goal.title}'",
            details = "$nextVal / ${goal.targetMetricValue} ${goal.targetMetricName}",
            category = goal.category
        )
    }

    fun deleteGoal(goalId: String) {
        updateAndSave { s ->
            s.copy(
                goals = s.goals.filterNot { it.id == goalId },
                // Safely unlink deleted goal from tasks
                tasks = s.tasks.map { t -> if (t.linkedGoalId == goalId) t.copy(linkedGoalId = null) else t }
            )
        }
    }

    // ---------------- HABITS CRUD ----------------

    fun toggleHabitDate(habitId: String, dateKey: String = DateUtils.todayKey()) {
        val habit = _snapshot.value.habits.find { it.id == habitId } ?: return
        val wasDone = habit.completedDates.contains(dateKey)
        val updatedDates = if (wasDone) {
            habit.completedDates - dateKey
        } else {
            (habit.completedDates + dateKey).distinct().sorted()
        }
        val tempHabit = habit.copy(completedDates = updatedDates)
        val currentStreak = ProductivityCalculator.calculateHabitCurrentStreak(tempHabit)
        val newBest = max(habit.bestStreak, currentStreak)

        updateAndSave { s ->
            s.copy(
                habits = s.habits.map { h ->
                    if (h.id == habitId) tempHabit.copy(bestStreak = newBest) else h
                }
            )
        }

        if (!wasDone) {
            recordActivity(
                actionType = ActivityActionType.HABIT_CHECKED,
                title = "Checked Habit: ${habit.title}",
                details = "Current streak: $currentStreak days (Best: $newBest)",
                category = habit.category
            )
        }
    }

    fun addHabit(title: String, category: String, frequency: HabitFrequency, targetPerWeek: Int) {
        if (title.isBlank()) return
        val newHabit = ApexHabit(
            id = "habit_${UUID.randomUUID().toString().take(8)}",
            title = title.trim(),
            category = category,
            frequency = frequency,
            targetPerWeek = targetPerWeek.coerceIn(1, 7),
            completedDates = emptyList(),
            bestStreak = 0
        )
        updateAndSave { s -> s.copy(habits = s.habits + newHabit) }
        recordActivity(
            actionType = ActivityActionType.HABIT_CHECKED,
            title = "Created Habit: ${newHabit.title}",
            details = "${frequency.label} • Target ${newHabit.targetPerWeek}x/week",
            category = category
        )
    }

    fun deleteHabit(habitId: String) {
        updateAndSave { s -> s.copy(habits = s.habits.filterNot { it.id == habitId }) }
    }

    // ---------------- FOCUS TIMER ----------------

    fun setTimerPresetMinutes(minutes: Int) {
        touchInteraction()
        val clamped = minutes.coerceIn(5, 180)
        _timerDurationMinutes.value = clamped
        if (!_timerRunning.value) {
            _timerRemainingSeconds.value = clamped * 60
        }
    }

    fun selectTimerTask(taskId: String?) {
        touchInteraction()
        _selectedTimerTaskId.value = taskId
    }

    fun toggleFocusTimer() {
        touchInteraction()
        if (_timerRunning.value) {
            pauseFocusTimer()
        } else {
            startFocusTimer()
        }
    }

    private fun startFocusTimer() {
        if (_timerRemainingSeconds.value <= 0) {
            _timerRemainingSeconds.value = _timerDurationMinutes.value * 60
        }
        _timerRunning.value = true
        val linkedTask = _snapshot.value.tasks.find { it.id == _selectedTimerTaskId.value }
        recordActivity(
            actionType = ActivityActionType.TIMER_STARTED,
            title = "Started ${_timerDurationMinutes.value}m Focus Timer",
            details = linkedTask?.title ?: "Unlinked Deep Work Session",
            category = linkedTask?.category ?: "Work"
        )
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive && _timerRemainingSeconds.value > 0 && _timerRunning.value) {
                delay(1000L)
                _timerRemainingSeconds.value = (_timerRemainingSeconds.value - 1).coerceAtLeast(0)
                if (_timerRemainingSeconds.value == 0) {
                    _timerRunning.value = false
                    completeAndLogFocusSession(_timerDurationMinutes.value)
                }
            }
        }
    }

    private fun pauseFocusTimer() {
        _timerRunning.value = false
        timerJob?.cancel()
    }

    fun resetFocusTimer() {
        pauseFocusTimer()
        _timerRemainingSeconds.value = _timerDurationMinutes.value * 60
    }

    fun finishAndLogElapsedFocusNow() {
        val totalSeconds = _timerDurationMinutes.value * 60
        val elapsedSeconds = (totalSeconds - _timerRemainingSeconds.value).coerceAtLeast(0)
        val minutesToLog = if (elapsedSeconds > 0) {
            ((elapsedSeconds + 30) / 60).coerceAtLeast(1)
        } else {
            _timerDurationMinutes.value
        }
        pauseFocusTimer()
        _timerRemainingSeconds.value = totalSeconds
        completeAndLogFocusSession(minutesToLog)
    }

    fun completeAndLogFocusSession(durationMinutes: Int) {
        val now = System.currentTimeMillis()
        val linkedTask = _snapshot.value.tasks.find { it.id == _selectedTimerTaskId.value }
        val session = FocusSession(
            id = "fs_${UUID.randomUUID().toString().take(8)}",
            taskId = linkedTask?.id,
            taskTitle = linkedTask?.title ?: "Deep Focus Session",
            category = linkedTask?.category ?: "Work",
            durationMinutes = durationMinutes,
            timestamp = now,
            dateKey = DateUtils.todayKey(now),
            hourOfDay = DateUtils.currentHour(now),
            completed = true
        )
        updateAndSave { s ->
            s.copy(focusSessions = listOf(session) + s.focusSessions)
        }
        recordActivity(
            actionType = ActivityActionType.TIMER_STOPPED,
            title = "Logged ${durationMinutes}m Focus Session",
            details = session.taskTitle,
            category = session.category
        )
    }

    // ---------------- TIME BLOCKS ----------------

    fun addTimeBlock(startHour: Int, endHour: Int, title: String, category: String, taskId: String?) {
        if (title.isBlank()) return
        val block = TimeBlock(
            id = "tb_${UUID.randomUUID().toString().take(8)}",
            dateKey = DateUtils.todayKey(),
            startHour = startHour.coerceIn(0, 23),
            endHour = max(startHour + 1, endHour).coerceIn(1, 24),
            title = title.trim(),
            category = category,
            taskId = taskId
        )
        updateAndSave { s ->
            s.copy(timeBlocks = (s.timeBlocks + block).sortedBy { it.startHour })
        }
    }

    fun deleteTimeBlock(blockId: String) {
        updateAndSave { s -> s.copy(timeBlocks = s.timeBlocks.filterNot { it.id == blockId }) }
    }

    // ---------------- NOTES & DAILY JOURNAL ----------------

    fun saveNote(
        existingId: String?,
        title: String,
        content: String,
        folder: String,
        tags: List<String>,
        isPinned: Boolean
    ) {
        if (title.isBlank()) return
        val now = System.currentTimeMillis()
        if (existingId == null) {
            val note = ApexNote(
                id = "note_${UUID.randomUUID().toString().take(8)}",
                title = title.trim(),
                content = content,
                folder = folder.ifBlank { "General" },
                tags = tags,
                isPinned = isPinned,
                updatedAt = now
            )
            updateAndSave { s -> s.copy(notes = listOf(note) + s.notes) }
            recordActivity(
                actionType = ActivityActionType.NOTE_CREATED,
                title = "Created Note: ${note.title}",
                details = "Folder: ${note.folder}",
                category = note.folder
            )
        } else {
            updateAndSave { s ->
                s.copy(
                    notes = s.notes.map { n ->
                        if (n.id == existingId) {
                            n.copy(
                                title = title.trim(),
                                content = content,
                                folder = folder.ifBlank { "General" },
                                tags = tags,
                                isPinned = isPinned,
                                updatedAt = now
                            )
                        } else n
                    }
                )
            }
            recordActivity(
                actionType = ActivityActionType.NOTE_CREATED,
                title = "Updated Note: ${title.trim()}",
                details = "Folder: $folder",
                category = folder
            )
        }
    }

    fun deleteNote(noteId: String) {
        updateAndSave { s -> s.copy(notes = s.notes.filterNot { it.id == noteId }) }
    }

    fun saveMorningJournal(dateKey: String, top3: List<String>, intention: String) {
        val now = System.currentTimeMillis()
        updateAndSave { s ->
            val existing = s.journals.find { it.dateKey == dateKey }
            val updatedJournal = (existing ?: DailyJournal(dateKey = dateKey)).copy(
                morningTop3 = top3.filter { it.isNotBlank() },
                morningIntention = intention.trim(),
                morningCompletedAt = now
            )
            val others = s.journals.filterNot { it.dateKey == dateKey }
            s.copy(journals = listOf(updatedJournal) + others)
        }
        recordActivity(
            actionType = ActivityActionType.REVIEW_DONE,
            title = "Completed Morning Plan ($dateKey)",
            details = "Intention: ${intention.take(60)}",
            category = "Journal"
        )
    }

    fun saveEveningJournal(
        dateKey: String,
        wins: String,
        failures: String,
        lessons: String,
        energyRating: Int,
        moodRating: Int
    ) {
        val now = System.currentTimeMillis()
        updateAndSave { s ->
            val existing = s.journals.find { it.dateKey == dateKey }
            val updatedJournal = (existing ?: DailyJournal(dateKey = dateKey)).copy(
                eveningWins = wins.trim(),
                eveningFailures = failures.trim(),
                eveningLessons = lessons.trim(),
                energyRating = energyRating.coerceIn(1, 5),
                moodRating = moodRating.coerceIn(1, 5),
                eveningCompletedAt = now
            )
            val others = s.journals.filterNot { it.dateKey == dateKey }
            s.copy(journals = listOf(updatedJournal) + others)
        }
        recordActivity(
            actionType = ActivityActionType.REVIEW_DONE,
            title = "Completed Evening Review ($dateKey)",
            details = "Energy $energyRating/5 • Mood $moodRating/5 (+5 score pts)",
            category = "Journal"
        )
    }

    // ---------------- AI JUDGE / COACH (GEMINI) ----------------

    fun requestAiJudgment(periodType: ReviewPeriodType) {
        touchInteraction()
        val currentSnapshot = _snapshot.value
        val today = DateUtils.todayKey()
        val scoreBreakdown = ProductivityCalculator.calculateDailyScore(
            dateKey = today,
            tasks = currentSnapshot.tasks,
            habits = currentSnapshot.habits,
            focusSessions = currentSnapshot.focusSessions,
            journals = currentSnapshot.journals,
            dailyFocusTargetMinutes = currentSnapshot.settings.dailyFocusTargetMinutes
        )
        val analytics = ProductivityCalculator.computeAnalytics(
            isMonthly = periodType == ReviewPeriodType.MONTHLY,
            snapshot = currentSnapshot
        )
        val strictness = currentSnapshot.settings.strictness

        // Build compact JSON payload locally (never sending raw private notes unless enabled in Settings)
        val compactSummaryJson = buildCompactAiPayload(
            periodType = periodType,
            snapshot = currentSnapshot,
            scoreBreakdown = scoreBreakdown,
            analytics = analytics
        )

        val fallbackReview = generateDataDrivenFallbackReview(
            periodType = periodType,
            strictness = strictness,
            scoreBreakdown = scoreBreakdown,
            analytics = analytics,
            snapshot = currentSnapshot
        )

        val prompt = """
            You are the Apex AI Accountability Judge & Productivity Coach.
            Strictness Mode: ${strictness.label} (${strictness.tagline}).
            Review Type: ${periodType.label}.
            
            STRICT RULES:
            1. NEVER invent numbers or tasks. Use ONLY the exact numbers, task titles, habit streaks, and timestamps in the JSON summary below.
            2. Match the requested strictness (${strictness.label}): be tough, constructive, and razor-sharp, never abusive.
            3. Provide:
               - grade: letter grade (e.g. "${scoreBreakdown.letterGrade}")
               - verdictHeadline: 1-sentence direct assessment
               - wins: array of 3 specific wins citing numbers from the JSON
               - failures: array of 3 specific failures/gaps citing numbers from the JSON
               - behaviorPatterns: array of 2-3 behavioral patterns observed (e.g. postponement timing, category bias, focus window)
               - tomorrowCommitment: ONE concrete, time-bound action commitment for tomorrow.
               
            COMPACT USER TELEMETRY JSON:
            $compactSummaryJson
        """.trimIndent()

        viewModelScope.launch {
            _aiCoachState.value = AiCoachUiState.Loading(periodType)
            try {
                val response = withTimeout(60_000L) {
                    aiJudgeModel.generateContent(prompt)
                }
                val jsonText = response.text ?: throw IllegalStateException("Model returned an empty response.")
                val json = JSONObject(jsonText)

                val grade = json.optString("grade", scoreBreakdown.letterGrade)
                val headline = json.optString("verdictHeadline", fallbackReview.verdictHeadline)
                val wins = json.optJSONArray("wins").toStringList().ifEmpty { fallbackReview.wins }
                val failures = json.optJSONArray("failures").toStringList().ifEmpty { fallbackReview.failures }
                val patterns = json.optJSONArray("behaviorPatterns").toStringList().ifEmpty { fallbackReview.behaviorPatterns }
                val commitment = json.optString("tomorrowCommitment", fallbackReview.tomorrowCommitment)

                val review = AiJudgmentReview(
                    id = "rev_${UUID.randomUUID().toString().take(8)}",
                    timestamp = System.currentTimeMillis(),
                    dateKey = today,
                    periodType = periodType,
                    strictness = strictness,
                    score = if (periodType == ReviewPeriodType.DAILY) scoreBreakdown.totalScore else analytics.avgScore,
                    grade = grade,
                    verdictHeadline = headline,
                    wins = wins.take(3),
                    failures = failures.take(3),
                    behaviorPatterns = patterns.take(3),
                    tomorrowCommitment = commitment
                )

                updateAndSave { s ->
                    s.copy(aiReviews = listOf(review) + s.aiReviews)
                }
                recordActivity(
                    actionType = ActivityActionType.AI_JUDGMENT,
                    title = "Completed ${periodType.label} (Grade ${review.grade})",
                    details = review.verdictHeadline,
                    category = "AI Coach"
                )
                _aiCoachState.value = AiCoachUiState.Success(review)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Coach generation timed out", e)
                saveFallbackReviewOnError(
                    fallbackReview,
                    "AI request timed out after 60s. Generated data-verified local judgment instead."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI Judge call failed", e)
                saveFallbackReviewOnError(
                    fallbackReview,
                    "Cloud AI unavailable (${e.localizedMessage ?: "check connection"}). Generated data-verified local judgment."
                )
            }
        }
    }

    private fun saveFallbackReviewOnError(fallback: AiJudgmentReview, errorMsg: String) {
        updateAndSave { s ->
            s.copy(aiReviews = listOf(fallback) + s.aiReviews)
        }
        recordActivity(
            actionType = ActivityActionType.AI_JUDGMENT,
            title = "Completed ${fallback.periodType.label} (Grade ${fallback.grade})",
            details = fallback.verdictHeadline,
            category = "AI Coach"
        )
        _aiCoachState.value = AiCoachUiState.Error(errorMsg, fallback)
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }
    }

    private fun buildCompactAiPayload(
        periodType: ReviewPeriodType,
        snapshot: ApexStateSnapshot,
        scoreBreakdown: ProductivityScoreBreakdown,
        analytics: PeriodAnalyticsSummary
    ): String {
        val root = JSONObject()
        root.put("period", periodType.name)
        root.put("date", scoreBreakdown.dateKey)
        root.put("todayScore", scoreBreakdown.totalScore)
        root.put("letterGrade", scoreBreakdown.letterGrade)
        root.put("tasksDoneToday", "${scoreBreakdown.completedTasks}/${scoreBreakdown.totalTasksForDay}")
        root.put("focusMinutesToday", "${scoreBreakdown.focusMinutesDone}/${scoreBreakdown.focusTargetMinutes}")
        root.put("habitsDoneToday", "${scoreBreakdown.habitsDone}/${scoreBreakdown.totalHabits}")
        root.put("morningPlanDone", scoreBreakdown.morningPlanDone)
        root.put("eveningReviewDone", scoreBreakdown.eveningReviewDone)
        root.put("overdueTasksCount", scoreBreakdown.overdueTasksCount)
        root.put("postponedCountToday", scoreBreakdown.postponedCountToday)
        root.put("periodAvgScore", analytics.avgScore)
        root.put("periodCompletionRatePercent", analytics.completionRate)
        root.put("periodFocusHours", analytics.focusHours)
        root.put("biggestTimeWasterCategory", analytics.biggestTimeWasterCategory)
        root.put("procrastinationRatePercent", analytics.procrastinationRate)

        val overdueArr = JSONArray()
        snapshot.tasks.filter { it.status != TaskStatus.DONE }.take(5).forEach { t ->
            overdueArr.put("${t.priority.name} '${t.title}' (${t.category}, due ${t.dueDate}, postponed ${t.postponedCount}x)")
        }
        root.put("openAndOverdueTasks", overdueArr)

        if (snapshot.settings.includeNotesInAi) {
            val todayJournal = snapshot.journals.find { it.dateKey == scoreBreakdown.dateKey }
            if (todayJournal != null) {
                root.put("morningIntention", todayJournal.morningIntention)
                root.put("eveningWins", todayJournal.eveningWins)
                root.put("eveningFailures", todayJournal.eveningFailures)
            }
        }
        return root.toString()
    }

    private fun generateDataDrivenFallbackReview(
        periodType: ReviewPeriodType,
        strictness: CoachStrictness,
        scoreBreakdown: ProductivityScoreBreakdown,
        analytics: PeriodAnalyticsSummary,
        snapshot: ApexStateSnapshot
    ): AiJudgmentReview {
        val score = if (periodType == ReviewPeriodType.DAILY) scoreBreakdown.totalScore else analytics.avgScore
        val grade = ProductivityCalculator.gradeForScore(score)
        val headline = when (strictness) {
            CoachStrictness.GENTLE ->
                "Solid effort scoring $score/100 ($grade) — you logged ${scoreBreakdown.focusMinutesDone}m of deep focus and kept key habits moving."
            CoachStrictness.HONEST ->
                "Score: $score/100 ($grade). You completed ${scoreBreakdown.focusMinutesDone}/${scoreBreakdown.focusTargetMinutes} focus minutes, but ${scoreBreakdown.overdueTasksCount} overdue task(s) and ${scoreBreakdown.postponedCountToday} postponements are dragging your execution down."
            CoachStrictness.BRUTAL ->
                "Grade $grade ($score/100): You left ${scoreBreakdown.overdueTasksCount} task(s) overdue and postponed items ${scoreBreakdown.postponedCountToday}x — stop negotiating with your deadlines."
        }

        val wins = listOf(
            "Logged ${scoreBreakdown.focusMinutesDone} minutes of deep focus today (${analytics.focusHours}h across ${analytics.periodLabel}).",
            "Completed ${scoreBreakdown.completedTasks} of ${scoreBreakdown.totalTasksForDay} scheduled today tasks (${analytics.completionRate}% period completion rate).",
            "Checked ${scoreBreakdown.habitsDone}/${scoreBreakdown.totalHabits} daily habits with a best streak of ${analytics.bestStreak} days."
        )

        val overdueTask = snapshot.tasks.firstOrNull { it.status != TaskStatus.DONE }
        val failures = listOf(
            if (scoreBreakdown.overdueTasksCount > 0)
                "${scoreBreakdown.overdueTasksCount} overdue task(s) incurred a -${scoreBreakdown.penaltyPoints}pt score penalty (including '${overdueTask?.title ?: "pending task"}')."
            else "Fell ${max(0, scoreBreakdown.focusTargetMinutes - scoreBreakdown.focusMinutesDone)} minutes short of your ${scoreBreakdown.focusTargetMinutes}m daily focus target.",
            "Postponed tasks ${analytics.postponedCount} time(s) during ${analytics.periodLabel} (${analytics.procrastinationRate}% procrastination rate).",
            if (!scoreBreakdown.eveningReviewDone)
                "Evening review is still incomplete today, leaving +5 easy productivity score points on the table."
            else "Lowest execution day in period dropped to ${analytics.worstDayLabel}."
        )

        val patterns = listOf(
            "Highest postponement concentration is in ${analytics.biggestTimeWasterCategory}.",
            "Best performance day reached ${analytics.bestDayLabel} when morning deep work started before 10:00 AM.",
            "Period average score is ${analytics.avgScore}/100 (${if (analytics.scoreDeltaPercent >= 0) "+${analytics.scoreDeltaPercent}%" else "${analytics.scoreDeltaPercent}%"} vs prior period)."
        )

        val commitment = if (overdueTask != null) {
            "Tomorrow at ${snapshot.settings.workStartHour}:00, start a ${overdueTask.estimatedMinutes}m Focus Timer on '${overdueTask.title}' before opening any other app."
        } else {
            "Tomorrow at ${snapshot.settings.workStartHour}:00, complete a 45m uninterrupted P1 focus block before checking messages."
        }

        return AiJudgmentReview(
            id = "rev_${UUID.randomUUID().toString().take(8)}",
            timestamp = System.currentTimeMillis(),
            dateKey = scoreBreakdown.dateKey,
            periodType = periodType,
            strictness = strictness,
            score = score,
            grade = grade,
            verdictHeadline = headline,
            wins = wins,
            failures = failures,
            behaviorPatterns = patterns,
            tomorrowCommitment = commitment
        )
    }

    // ---------------- ALERTS ENGINE (RUNS EVERY MINUTE) ----------------

    private fun startAlertsEngineLoop() {
        viewModelScope.launch {
            while (isActive) {
                evaluateAlertsNow(triggerToast = false)
                delay(60_000L)
            }
        }
    }

    fun evaluateAlertsNow(triggerToast: Boolean = true) {
        val now = System.currentTimeMillis()
        val s = _snapshot.value
        val cfg = s.settings.alertSettings
        val hour = DateUtils.currentHour(now)
        val nowMinutes = DateUtils.currentMinutesOfDay(now)
        val today = DateUtils.todayKey(now)
        if (_currentDateKey.value != today) {
            _currentDateKey.value = today
        }

        // Check Quiet Hours unless user manually triggered a check
        val inQuietHours = if (cfg.quietHoursStart > cfg.quietHoursEnd) {
            hour >= cfg.quietHoursStart || hour < cfg.quietHoursEnd
        } else {
            hour in cfg.quietHoursStart until cfg.quietHoursEnd
        }
        if (inQuietHours && !triggerToast) return

        val strictness = s.settings.strictness
        val existingAlerts = s.alerts.toMutableList()
        var newestAlert: AppAlert? = null

        fun maybeEmitAlert(key: String, title: String, baseMessage: String, severity: AlertSeverity) {
            val alreadyExists = existingAlerts.any {
                it.alertKey == key && (it.snoozedUntil > now || (now - it.timestamp) < 3600_000L)
            }
            if (alreadyExists) return

            val tonedMessage = when (strictness) {
                CoachStrictness.GENTLE -> "$baseMessage You've got this — take one small step now."
                CoachStrictness.HONEST -> baseMessage
                CoachStrictness.BRUTAL -> "NO EXCUSES: $baseMessage Execute immediately."
            }
            val alert = AppAlert(
                id = "alert_${UUID.randomUUID().toString().take(8)}",
                timestamp = now,
                alertKey = key,
                title = title,
                message = tonedMessage,
                severity = severity,
                isRead = false
            )
            existingAlerts.add(0, alert)
            newestAlert = alert
        }

        // 0. Task due soon (within the next 60 minutes today)
        if (cfg.taskDueSoon) {
            val dueSoonTask = s.tasks.firstOrNull { task ->
                if (task.status == TaskStatus.DONE || task.dueDate != today) return@firstOrNull false
                val taskMinutes = DateUtils.parseTimeToMinutesOfDay(task.dueTime) ?: return@firstOrNull false
                val diff = taskMinutes - nowMinutes
                diff in 1..60
            }
            if (dueSoonTask != null) {
                val minsLeft = (DateUtils.parseTimeToMinutesOfDay(dueSoonTask.dueTime) ?: nowMinutes) - nowMinutes
                maybeEmitAlert(
                    key = "due_soon_${dueSoonTask.id}_$today",
                    title = "Task Due in ${minsLeft}m: ${dueSoonTask.title}",
                    baseMessage = "${dueSoonTask.priority.name} task '${dueSoonTask.title}' is due at ${dueSoonTask.dueTime}.",
                    severity = AlertSeverity.WARNING
                )
            }
        }

        // 1. Overdue tasks
        if (cfg.overdueTasks) {
            val overdue = s.tasks.filter { it.status != TaskStatus.DONE && DateUtils.isDateKeyBefore(it.dueDate, today) }
            if (overdue.isNotEmpty()) {
                val first = overdue.first()
                maybeEmitAlert(
                    key = "overdue_${first.id}_$today",
                    title = "${overdue.size} Overdue Task(s) Dragging Your Score",
                    baseMessage = "'${first.title}' (${first.priority.name}) is overdue and costing you penalty points.",
                    severity = AlertSeverity.CRITICAL
                )
            }
        }

        // 2. Unfinished Top-3 Priorities
        if (cfg.top3Unfinished) {
            val openTop3 = s.tasks.filter { it.dueDate == today && it.isTopPriority && it.status != TaskStatus.DONE }
            if (openTop3.isNotEmpty() && hour >= s.settings.workEndHour - 2) {
                maybeEmitAlert(
                    key = "top3_unfinished_$today",
                    title = "${openTop3.size} Top-3 Priority Task(s) Still Unfinished",
                    baseMessage = "'${openTop3.first().title}' is still open as end of workday approaches.",
                    severity = AlertSeverity.CRITICAL
                )
            }
        }

        // 3. Habit streak at risk
        if (cfg.habitStreakRisk) {
            val atRisk = s.habits.firstOrNull { !it.completedDates.contains(today) && it.bestStreak >= 5 }
            if (atRisk != null) {
                val streak = ProductivityCalculator.calculateHabitCurrentStreak(atRisk, today)
                maybeEmitAlert(
                    key = "habit_risk_${atRisk.id}_$today",
                    title = "Habit Streak at Risk (${max(streak, atRisk.bestStreak)}d)",
                    baseMessage = "You haven't checked '${atRisk.title}' today yet.",
                    severity = AlertSeverity.WARNING
                )
            }
        }

        // 4. Daily focus target behind
        if (cfg.focusTargetBehind) {
            val focusDone = s.focusSessions.filter { it.dateKey == today && it.completed }.sumOf { it.durationMinutes }
            if (focusDone < s.settings.dailyFocusTargetMinutes / 2 && hour >= 14) {
                maybeEmitAlert(
                    key = "focus_behind_$today",
                    title = "Daily Focus Target Behind ($focusDone/${s.settings.dailyFocusTargetMinutes}m)",
                    baseMessage = "You've only logged ${focusDone}m of deep work today. Start a 25m Pomodoro now.",
                    severity = AlertSeverity.WARNING
                )
            }
        }

        // 5. No Morning Plan by deadline
        if (cfg.morningPlanReminder && hour >= cfg.morningPlanDeadlineHour) {
            val todayJournal = s.journals.find { it.dateKey == today }
            if (todayJournal == null || todayJournal.morningIntention.isBlank()) {
                maybeEmitAlert(
                    key = "no_morning_plan_$today",
                    title = "Morning Plan Missing",
                    baseMessage = "You haven't locked in today's Top 3 goals and morning intention yet (+5 score pts).",
                    severity = AlertSeverity.INFO
                )
            }
        }

        // 6. No Evening Review by deadline
        if (cfg.eveningReviewReminder && hour >= cfg.eveningReviewHour) {
            val todayJournal = s.journals.find { it.dateKey == today }
            if (todayJournal == null || todayJournal.eveningWins.isBlank()) {
                maybeEmitAlert(
                    key = "no_evening_review_$today",
                    title = "Evening Review Due",
                    baseMessage = "Log your evening wins, failures, and energy rating before bed (+5 score pts).",
                    severity = AlertSeverity.INFO
                )
            }
        }

        // 7. Inactivity during work hours
        if (cfg.inactivityAlert && hour in s.settings.workStartHour..s.settings.workEndHour && !_timerRunning.value) {
            val idleMins = ((now - lastUserInteractionMillis) / 60_000L).toInt()
            if (idleMins >= cfg.inactivityMinutes) {
                maybeEmitAlert(
                    key = "inactivity_${today}_$hour",
                    title = "No Workspace Activity for ${idleMins}m",
                    baseMessage = "It's work hours (${s.settings.workStartHour}:00-${s.settings.workEndHour}:00) and no timer or task is moving.",
                    severity = AlertSeverity.WARNING
                )
            }
        }

        // 8. Goal at risk
        if (cfg.goalAtRisk) {
            val riskyGoal = s.goals.map { ProductivityCalculator.calculateGoalProgress(it, s.tasks, today) }
                .firstOrNull { it.status != GoalStatus.ON_TRACK }
            if (riskyGoal != null) {
                maybeEmitAlert(
                    key = "goal_risk_${riskyGoal.goal.id}_$today",
                    title = "Goal ${riskyGoal.status.label}: ${riskyGoal.goal.title}",
                    baseMessage = "Goal is at ${riskyGoal.progressPercent}% with ${riskyGoal.daysRemaining} days left.",
                    severity = AlertSeverity.WARNING
                )
            }
        }

        // 9. Auto-prompt Daily AI Judgment at user's chosen end-of-day hour
        var autoJudgeTriggered = false
        if (hour >= s.settings.endOfDayJudgeHour && s.settings.lastAutoJudgeDate != today) {
            maybeEmitAlert(
                key = "eod_ai_judge_$today",
                title = "Time for Your Daily AI Judgment",
                baseMessage = "It's past ${s.settings.endOfDayJudgeHour}:00. Open AI Judge and tap 'Judge My Day' for today's verdict.",
                severity = AlertSeverity.INFO
            )
            autoJudgeTriggered = true
        }

        if (newestAlert != null || autoJudgeTriggered) {
            _snapshot.update { curr ->
                val updatedSettings = if (autoJudgeTriggered) {
                    curr.settings.copy(lastAutoJudgeDate = today)
                } else curr.settings
                val updated = curr.copy(alerts = existingAlerts.take(50), settings = updatedSettings)
                storageService.saveSnapshot(updated)
                updated
            }
            newestAlert?.let { alert ->
                _activeToastAlert.value = alert
                NotificationHelper.sendSystemNotification(
                    getApplication(),
                    alert.id.hashCode(),
                    alert.title,
                    alert.message
                )
            }
        } else if (triggerToast && existingAlerts.isNotEmpty()) {
            _activeToastAlert.value = existingAlerts.first()
        }
    }

    fun markAllAlertsRead() {
        updateAndSave { s ->
            s.copy(alerts = s.alerts.map { it.copy(isRead = true) })
        }
    }

    fun snoozeAlert(alertId: String, minutes: Int = 60) {
        val until = System.currentTimeMillis() + minutes * 60_000L
        updateAndSave { s ->
            s.copy(
                alerts = s.alerts.map {
                    if (it.id == alertId) it.copy(isRead = true, snoozedUntil = until) else it
                }
            )
        }
        if (_activeToastAlert.value?.id == alertId) {
            _activeToastAlert.value = null
        }
    }

    // ---------------- SETTINGS & BACKUP ----------------

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        updateAndSave { s ->
            s.copy(settings = transform(s.settings))
        }
    }

    fun toggleTheme() {
        updateSettings { it.copy(darkTheme = !it.darkTheme) }
    }

    fun addCustomCategory(category: String) {
        val clean = category.trim()
        if (clean.isBlank()) return
        updateSettings { s ->
            if (s.categories.contains(clean)) s else s.copy(categories = s.categories + clean)
        }
    }

    fun removeCategory(category: String) {
        updateSettings { s ->
            if (s.categories.size <= 1) s else s.copy(categories = s.categories - category)
        }
    }

    fun clearDemoData() {
        resetFocusTimer()
        _selectedTimerTaskId.value = null
        _activeToastAlert.value = null
        val currentSettings = _snapshot.value.settings.copy(isDemoDataLoaded = false)
        val cleanSnapshot = ApexStateSnapshot(
            tasks = emptyList(),
            goals = emptyList(),
            habits = emptyList(),
            focusSessions = emptyList(),
            timeBlocks = emptyList(),
            notes = emptyList(),
            journals = emptyList(),
            activityLog = listOf(
                ActivityLogEntry(
                    id = "act_reset",
                    timestamp = System.currentTimeMillis(),
                    dateKey = DateUtils.todayKey(),
                    hourOfDay = DateUtils.currentHour(),
                    actionType = ActivityActionType.APP_OPENED,
                    title = "Cleared Demo Data",
                    details = "Started fresh personal workspace",
                    category = "Workspace"
                )
            ),
            aiReviews = emptyList(),
            alerts = emptyList(),
            settings = currentSettings
        )
        storageService.saveSnapshot(cleanSnapshot)
        _snapshot.value = cleanSnapshot
    }

    fun reloadDemoData() {
        resetFocusTimer()
        _selectedTimerTaskId.value = null
        val demo = DemoDataGenerator.generateRealisticDemoSnapshot()
        storageService.saveSnapshot(demo)
        _snapshot.value = demo
    }

    fun exportBackupJson(): String {
        return storageService.exportToJson(_snapshot.value)
    }

    fun importBackupJson(jsonString: String): Result<Unit> {
        return storageService.importFromJson(jsonString).map { imported ->
            _snapshot.value = imported
        }
    }

    companion object {
        private const val TAG = "ApexViewModel"
    }
}
