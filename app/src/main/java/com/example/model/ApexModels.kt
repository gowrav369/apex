package com.example.model

enum class NavigationTab(val route: String, val label: String) {
    TODAY("today", "Today"),
    TASKS("tasks", "Tasks"),
    GOALS("goals", "Goals"),
    HABITS("habits", "Habits"),
    FOCUS("focus", "Focus Timer"),
    NOTES("notes", "Notes & Journal"),
    COACH("coach", "AI Judge"),
    ANALYTICS("analytics", "Analytics"),
    ACTIVITY("activity", "Activity Log"),
    SETTINGS("settings", "Settings")
}

enum class TaskPriority(val label: String, val weight: Int) {
    P1("P1 • Critical", 4),
    P2("P2 • High", 3),
    P3("P3 • Medium", 2),
    P4("P4 • Low", 1)
}

enum class TaskStatus(val label: String) {
    TODO("To Do"),
    DOING("Doing"),
    DONE("Done"),
    POSTPONED("Postponed")
}

enum class TaskViewMode(val label: String) {
    SPREADSHEET("Spreadsheet"),
    LIST("List"),
    KANBAN("Kanban"),
    CALENDAR("Calendar")
}

enum class RecurrenceRule(val label: String) {
    NONE("One-time"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

data class Subtask(
    val id: String,
    val title: String,
    val isDone: Boolean = false
)

data class ApexTask(
    val id: String,
    val title: String,
    val notes: String = "",
    val priority: TaskPriority = TaskPriority.P2,
    val category: String = "Work",
    val dueDate: String, // yyyy-MM-dd
    val dueTime: String = "17:00", // HH:mm
    val estimatedMinutes: Int = 30,
    val subtasks: List<Subtask> = emptyList(),
    val recurrence: RecurrenceRule = RecurrenceRule.NONE,
    val status: TaskStatus = TaskStatus.TODO,
    val isTopPriority: Boolean = false,
    val linkedGoalId: String? = null,
    val postponedCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)

enum class GoalType(val label: String) {
    YEARLY("Yearly"),
    QUARTERLY("Quarterly"),
    MONTHLY("Monthly"),
    WEEKLY("Weekly")
}

enum class GoalStatus(val label: String) {
    ON_TRACK("On Track"),
    AT_RISK("At Risk"),
    BEHIND("Behind")
}

data class Milestone(
    val id: String,
    val title: String,
    val isDone: Boolean = false
)

data class ApexGoal(
    val id: String,
    val title: String,
    val description: String = "",
    val type: GoalType = GoalType.MONTHLY,
    val category: String = "Work",
    val targetMetricName: String = "",
    val currentMetricValue: Int = 0,
    val targetMetricValue: Int = 100,
    val milestones: List<Milestone> = emptyList(),
    val deadlineDate: String, // yyyy-MM-dd
    val createdAt: Long = System.currentTimeMillis()
)

enum class HabitFrequency(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly")
}

data class ApexHabit(
    val id: String,
    val title: String,
    val category: String = "Health",
    val frequency: HabitFrequency = HabitFrequency.DAILY,
    val targetPerWeek: Int = 7,
    val completedDates: List<String> = emptyList(), // list of yyyy-MM-dd
    val bestStreak: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

data class FocusSession(
    val id: String,
    val taskId: String? = null,
    val taskTitle: String = "Deep Focus Session",
    val category: String = "Work",
    val durationMinutes: Int = 25,
    val timestamp: Long = System.currentTimeMillis(),
    val dateKey: String,
    val hourOfDay: Int = 10,
    val completed: Boolean = true
)

data class TimeBlock(
    val id: String,
    val dateKey: String,
    val startHour: Int,
    val endHour: Int,
    val title: String,
    val category: String = "Work",
    val taskId: String? = null
)

data class ApexNote(
    val id: String,
    val title: String,
    val content: String,
    val folder: String = "General",
    val tags: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

data class DailyJournal(
    val dateKey: String, // yyyy-MM-dd
    val morningTop3: List<String> = emptyList(),
    val morningIntention: String = "",
    val morningCompletedAt: Long? = null,
    val eveningWins: String = "",
    val eveningFailures: String = "",
    val eveningLessons: String = "",
    val energyRating: Int = 4, // 1..5
    val moodRating: Int = 4,   // 1..5
    val eveningCompletedAt: Long? = null
)

enum class ActivityActionType(val label: String) {
    TASK_CREATED("Task Created"),
    TASK_COMPLETED("Task Completed"),
    TASK_POSTPONED("Task Postponed"),
    TASK_DELETED("Task Deleted"),
    TIMER_STARTED("Focus Timer Started"),
    TIMER_STOPPED("Focus Session Logged"),
    HABIT_CHECKED("Habit Checked"),
    NOTE_CREATED("Note Saved"),
    GOAL_UPDATED("Goal Updated"),
    REVIEW_DONE("Journal Review Completed"),
    AI_JUDGMENT("AI Coach Judgment"),
    APP_OPENED("Workspace Opened")
}

data class ActivityLogEntry(
    val id: String,
    val timestamp: Long,
    val dateKey: String,
    val hourOfDay: Int,
    val actionType: ActivityActionType,
    val title: String,
    val details: String = "",
    val category: String = "Workspace"
)

enum class CoachStrictness(val label: String, val tagline: String) {
    GENTLE("Gentle", "Supportive, encouraging, and empathetic accountability"),
    HONEST("Honest", "Direct, objective, data-driven feedback without sugarcoating"),
    BRUTAL("Brutal", "Zero-excuses, tough-love high-performer critique")
}

enum class ReviewPeriodType(val label: String) {
    DAILY("Daily Judgment"),
    WEEKLY("Weekly Review"),
    MONTHLY("Monthly Review")
}

data class AiJudgmentReview(
    val id: String,
    val timestamp: Long,
    val dateKey: String,
    val periodType: ReviewPeriodType,
    val strictness: CoachStrictness,
    val score: Int,
    val grade: String,
    val verdictHeadline: String,
    val wins: List<String>,
    val failures: List<String>,
    val behaviorPatterns: List<String>,
    val tomorrowCommitment: String
)

enum class AlertSeverity {
    INFO, WARNING, CRITICAL
}

data class AppAlert(
    val id: String,
    val timestamp: Long,
    val alertKey: String,
    val title: String,
    val message: String,
    val severity: AlertSeverity = AlertSeverity.WARNING,
    val isRead: Boolean = false,
    val snoozedUntil: Long = 0L
)

data class AlertSettings(
    val taskDueSoon: Boolean = true,
    val overdueTasks: Boolean = true,
    val inactivityAlert: Boolean = true,
    val inactivityMinutes: Int = 45,
    val habitStreakRisk: Boolean = true,
    val morningPlanReminder: Boolean = true,
    val morningPlanDeadlineHour: Int = 10,
    val eveningReviewReminder: Boolean = true,
    val eveningReviewHour: Int = 20,
    val focusTargetBehind: Boolean = true,
    val goalAtRisk: Boolean = true,
    val top3Unfinished: Boolean = true,
    val quietHoursStart: Int = 23,
    val quietHoursEnd: Int = 7
)

data class UserSettings(
    val profileName: String = "Alex Rivera",
    val workStartHour: Int = 9,
    val workEndHour: Int = 18,
    val dailyFocusTargetMinutes: Int = 120,
    val strictness: CoachStrictness = CoachStrictness.HONEST,
    val darkTheme: Boolean = true,
    val includeNotesInAi: Boolean = false,
    val endOfDayJudgeHour: Int = 21,
    val categories: List<String> = listOf("Study", "Work", "Health", "Personal", "Learning"),
    val isDemoDataLoaded: Boolean = true,
    val alertSettings: AlertSettings = AlertSettings(),
    val lastAutoJudgeDate: String = ""
)

data class ProductivityScoreBreakdown(
    val dateKey: String,
    val totalScore: Int,
    val letterGrade: String,
    val taskComponent: Int,       // out of 40
    val focusComponent: Int,      // out of 25
    val habitComponent: Int,      // out of 20
    val journalComponent: Int,    // out of 10
    val consistencyBonus: Int = 0,// out of 5 (zero overdue/postpone discipline bonus)
    val penaltyPoints: Int,       // 0..15 subtracted
    val completedTasks: Int,
    val totalTasksForDay: Int,
    val focusMinutesDone: Int,
    val focusTargetMinutes: Int,
    val habitsDone: Int,
    val totalHabits: Int,
    val morningPlanDone: Boolean,
    val eveningReviewDone: Boolean,
    val overdueTasksCount: Int,
    val postponedCountToday: Int
)

data class ApexStateSnapshot(
    val tasks: List<ApexTask> = emptyList(),
    val goals: List<ApexGoal> = emptyList(),
    val habits: List<ApexHabit> = emptyList(),
    val focusSessions: List<FocusSession> = emptyList(),
    val timeBlocks: List<TimeBlock> = emptyList(),
    val notes: List<ApexNote> = emptyList(),
    val journals: List<DailyJournal> = emptyList(),
    val activityLog: List<ActivityLogEntry> = emptyList(),
    val aiReviews: List<AiJudgmentReview> = emptyList(),
    val alerts: List<AppAlert> = emptyList(),
    val settings: UserSettings = UserSettings()
)
