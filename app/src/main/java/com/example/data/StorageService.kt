package com.example.data

import android.content.Context
import android.util.Log
import com.example.model.*
import com.example.models.Task
import com.example.models.TaskLocalStorageRepository
import com.google.gson.Gson
import com.google.gson.GsonBuilder

/**
 * Single unified StorageService that saves all Apex workspace data locally using Gson
 * and syncs tasks with [TaskLocalStorageRepository], supporting full JSON Export and Import backups.
 */
class StorageService(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val taskRepository = TaskLocalStorageRepository(context)

    private val gson: Gson = GsonBuilder()
        .setPrettyPrinting()
        .create()

    fun loadSnapshot(): ApexStateSnapshot {
        val rawJson = prefs.getString(KEY_SNAPSHOT_JSON, null)
        val initialized = prefs.getBoolean(KEY_INITIALIZED, false)

        if (!initialized || rawJson.isNullOrBlank()) {
            val demo = DemoDataGenerator.generateRealisticDemoSnapshot()
            saveSnapshot(demo)
            prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
            return demo
        }

        return try {
            val parsed = gson.fromJson(rawJson, ApexStateSnapshot::class.java)
                ?: DemoDataGenerator.generateRealisticDemoSnapshot()
            sanitizeSnapshot(parsed)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse stored snapshot, loading fresh demo snapshot", e)
            DemoDataGenerator.generateRealisticDemoSnapshot()
        }
    }

    fun saveSnapshot(snapshot: ApexStateSnapshot) {
        try {
            val clean = sanitizeSnapshot(snapshot)
            taskRepository.saveTasks(clean.tasks.map { Task.fromApexTask(it) })
            val json = gson.toJson(clean)
            prefs.edit()
                .putString(KEY_SNAPSHOT_JSON, json)
                .putBoolean(KEY_INITIALIZED, true)
                .apply()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save snapshot", e)
        }
    }

    fun exportToJson(snapshot: ApexStateSnapshot): String {
        return try {
            gson.toJson(sanitizeSnapshot(snapshot))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export snapshot to JSON", e)
            "{}"
        }
    }

    fun importFromJson(jsonString: String): Result<ApexStateSnapshot> {
        val trimmed = jsonString.trim()
        if (trimmed.isEmpty() || !trimmed.startsWith("{")) {
            return Result.failure(IllegalArgumentException("Backup must be a valid JSON object starting with '{'."))
        }
        return try {
            val parsed = gson.fromJson(trimmed, ApexStateSnapshot::class.java)
                ?: return Result.failure(IllegalArgumentException("Invalid or empty backup JSON."))
            val sanitized = sanitizeSnapshot(parsed)
            saveSnapshot(sanitized)
            Result.success(sanitized)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import JSON backup", e)
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "StorageService"
        private const val PREFS_NAME = "apex_workspace_storage_v1"
        private const val KEY_SNAPSHOT_JSON = "apex_snapshot_json"
        private const val KEY_INITIALIZED = "apex_initialized"

        /**
         * Guards against Gson setting non-null Kotlin fields to null when partial/edited
         * JSON backups are imported.
         */
        @Suppress("USELESS_ELVIS")
        fun sanitizeSnapshot(raw: ApexStateSnapshot): ApexStateSnapshot {
            val safeTasks = (raw.tasks as List<ApexTask>?)
                ?.filterNotNull()
                ?.map { Task.fromApexTask(it).toApexTask() }
                ?: emptyList()

            val safeGoals = (raw.goals as List<ApexGoal>?)?.filterNotNull()?.map { g ->
                ApexGoal(
                    id = (g.id as String?).orEmpty().ifBlank { "goal_${System.nanoTime()}" },
                    title = (g.title as String?).orEmpty().ifBlank { "Untitled Goal" },
                    description = (g.description as String?).orEmpty(),
                    type = (g.type as GoalType?) ?: GoalType.MONTHLY,
                    category = (g.category as String?).orEmpty().ifBlank { "Work" },
                    targetMetricName = (g.targetMetricName as String?).orEmpty(),
                    currentMetricValue = g.currentMetricValue.coerceAtLeast(0),
                    targetMetricValue = g.targetMetricValue.coerceAtLeast(1),
                    milestones = (g.milestones as List<Milestone>?)?.filterNotNull()?.map { m ->
                        Milestone(
                            id = (m.id as String?).orEmpty().ifBlank { "ms_${System.nanoTime()}" },
                            title = (m.title as String?).orEmpty(),
                            isDone = m.isDone
                        )
                    } ?: emptyList(),
                    deadlineDate = com.example.util.DateUtils.normalizeDateKey(g.deadlineDate as String?),
                    createdAt = if (g.createdAt > 0L) g.createdAt else System.currentTimeMillis()
                )
            } ?: emptyList()

            val safeHabits = (raw.habits as List<ApexHabit>?)?.filterNotNull()?.map { h ->
                ApexHabit(
                    id = (h.id as String?).orEmpty().ifBlank { "habit_${System.nanoTime()}" },
                    title = (h.title as String?).orEmpty().ifBlank { "Daily Habit" },
                    category = (h.category as String?).orEmpty().ifBlank { "Health" },
                    frequency = (h.frequency as HabitFrequency?) ?: HabitFrequency.DAILY,
                    targetPerWeek = h.targetPerWeek.coerceIn(1, 7),
                    completedDates = (h.completedDates as List<String>?)?.filterNotNull()?.distinct() ?: emptyList(),
                    bestStreak = h.bestStreak.coerceAtLeast(0),
                    createdAt = if (h.createdAt > 0L) h.createdAt else System.currentTimeMillis()
                )
            } ?: emptyList()

            val safeSessions = (raw.focusSessions as List<FocusSession>?)?.filterNotNull()?.map { s ->
                FocusSession(
                    id = (s.id as String?).orEmpty().ifBlank { "fs_${System.nanoTime()}" },
                    taskId = s.taskId,
                    taskTitle = (s.taskTitle as String?).orEmpty().ifBlank { "Deep Focus" },
                    category = (s.category as String?).orEmpty().ifBlank { "Work" },
                    durationMinutes = s.durationMinutes.coerceAtLeast(1),
                    dateKey = com.example.util.DateUtils.normalizeDateKey(s.dateKey as String?),
                    hourOfDay = s.hourOfDay.coerceIn(0, 23),
                    timestamp = if (s.timestamp > 0L) s.timestamp else System.currentTimeMillis(),
                    completed = s.completed
                )
            } ?: emptyList()

            val safeBlocks = (raw.timeBlocks as List<TimeBlock>?)?.filterNotNull()?.map { b ->
                val start = b.startHour.coerceIn(0, 23)
                TimeBlock(
                    id = (b.id as String?).orEmpty().ifBlank { "tb_${System.nanoTime()}" },
                    dateKey = com.example.util.DateUtils.normalizeDateKey(b.dateKey as String?),
                    startHour = start,
                    endHour = b.endHour.coerceIn(start + 1, 24),
                    title = (b.title as String?).orEmpty().ifBlank { "Focus Block" },
                    category = (b.category as String?).orEmpty().ifBlank { "Work" },
                    taskId = b.taskId
                )
            } ?: emptyList()

            val safeNotes = (raw.notes as List<ApexNote>?)?.filterNotNull()?.map { n ->
                ApexNote(
                    id = (n.id as String?).orEmpty().ifBlank { "note_${System.nanoTime()}" },
                    title = (n.title as String?).orEmpty().ifBlank { "Untitled Note" },
                    content = (n.content as String?).orEmpty(),
                    folder = (n.folder as String?).orEmpty().ifBlank { "General" },
                    tags = (n.tags as List<String>?)?.filterNotNull() ?: emptyList(),
                    updatedAt = if (n.updatedAt > 0L) n.updatedAt else System.currentTimeMillis(),
                    isPinned = n.isPinned
                )
            } ?: emptyList()

            val safeJournals = (raw.journals as List<DailyJournal>?)?.filterNotNull()?.map { j ->
                DailyJournal(
                    dateKey = com.example.util.DateUtils.normalizeDateKey(j.dateKey as String?),
                    morningTop3 = (j.morningTop3 as List<String>?)?.filterNotNull() ?: emptyList(),
                    morningIntention = (j.morningIntention as String?).orEmpty(),
                    morningCompletedAt = j.morningCompletedAt,
                    eveningWins = (j.eveningWins as String?).orEmpty(),
                    eveningFailures = (j.eveningFailures as String?).orEmpty(),
                    eveningLessons = (j.eveningLessons as String?).orEmpty(),
                    energyRating = j.energyRating.coerceIn(1, 5),
                    moodRating = j.moodRating.coerceIn(1, 5),
                    eveningCompletedAt = j.eveningCompletedAt
                )
            } ?: emptyList()

            val safeLogs = (raw.activityLog as List<ActivityLogEntry>?)?.filterNotNull()?.map { l ->
                ActivityLogEntry(
                    id = (l.id as String?).orEmpty().ifBlank { "act_${System.nanoTime()}" },
                    timestamp = if (l.timestamp > 0L) l.timestamp else System.currentTimeMillis(),
                    dateKey = com.example.util.DateUtils.normalizeDateKey(l.dateKey as String?),
                    hourOfDay = l.hourOfDay.coerceIn(0, 23),
                    actionType = (l.actionType as ActivityActionType?) ?: ActivityActionType.APP_OPENED,
                    title = (l.title as String?).orEmpty(),
                    details = (l.details as String?).orEmpty(),
                    category = (l.category as String?).orEmpty().ifBlank { "System" }
                )
            } ?: emptyList()

            val safeReviews = (raw.aiReviews as List<AiJudgmentReview>?)?.filterNotNull()?.map { r ->
                AiJudgmentReview(
                    id = (r.id as String?).orEmpty().ifBlank { "rev_${System.nanoTime()}" },
                    timestamp = if (r.timestamp > 0L) r.timestamp else System.currentTimeMillis(),
                    dateKey = com.example.util.DateUtils.normalizeDateKey(r.dateKey as String?),
                    periodType = (r.periodType as ReviewPeriodType?) ?: ReviewPeriodType.DAILY,
                    strictness = (r.strictness as CoachStrictness?) ?: CoachStrictness.HONEST,
                    score = r.score.coerceIn(0, 100),
                    grade = (r.grade as String?).orEmpty().ifBlank { "C" },
                    verdictHeadline = (r.verdictHeadline as String?).orEmpty(),
                    wins = (r.wins as List<String>?)?.filterNotNull() ?: emptyList(),
                    failures = (r.failures as List<String>?)?.filterNotNull() ?: emptyList(),
                    behaviorPatterns = (r.behaviorPatterns as List<String>?)?.filterNotNull() ?: emptyList(),
                    tomorrowCommitment = (r.tomorrowCommitment as String?).orEmpty()
                )
            } ?: emptyList()

            val safeAlerts = (raw.alerts as List<AppAlert>?)?.filterNotNull()?.map { a ->
                AppAlert(
                    id = (a.id as String?).orEmpty().ifBlank { "alert_${System.nanoTime()}" },
                    timestamp = if (a.timestamp > 0L) a.timestamp else System.currentTimeMillis(),
                    alertKey = (a.alertKey as String?).orEmpty().ifBlank { "alert_general" },
                    title = (a.title as String?).orEmpty(),
                    message = (a.message as String?).orEmpty(),
                    severity = (a.severity as AlertSeverity?) ?: AlertSeverity.INFO,
                    isRead = a.isRead,
                    snoozedUntil = a.snoozedUntil
                )
            } ?: emptyList()

            val rawSettings = (raw.settings as UserSettings?) ?: UserSettings()
            val safeAlertSettings = (rawSettings.alertSettings as AlertSettings?) ?: AlertSettings()
            val safeCategories = (rawSettings.categories as List<String>?)
                ?.filterNotNull()
                ?.filter { it.isNotBlank() }
                ?.distinct()
                ?.takeIf { it.isNotEmpty() }
                ?: listOf("Study", "Work", "Health", "Personal", "Learning")

            val safeWorkStart = rawSettings.workStartHour.coerceIn(0, 22)
            val safeWorkEnd = rawSettings.workEndHour.coerceIn(safeWorkStart + 1, 23)

            val safeSettings = UserSettings(
                profileName = (rawSettings.profileName as String?).orEmpty().ifBlank { "Apex User" },
                darkTheme = rawSettings.darkTheme,
                workStartHour = safeWorkStart,
                workEndHour = safeWorkEnd,
                dailyFocusTargetMinutes = rawSettings.dailyFocusTargetMinutes.coerceIn(15, 600),
                strictness = (rawSettings.strictness as CoachStrictness?) ?: CoachStrictness.HONEST,
                includeNotesInAi = rawSettings.includeNotesInAi,
                endOfDayJudgeHour = rawSettings.endOfDayJudgeHour.coerceIn(12, 23),
                categories = safeCategories,
                alertSettings = safeAlertSettings,
                isDemoDataLoaded = rawSettings.isDemoDataLoaded,
                lastAutoJudgeDate = (rawSettings.lastAutoJudgeDate as String?).orEmpty()
            )

            return ApexStateSnapshot(
                tasks = safeTasks,
                goals = safeGoals,
                habits = safeHabits,
                focusSessions = safeSessions,
                timeBlocks = safeBlocks,
                notes = safeNotes,
                journals = safeJournals,
                activityLog = safeLogs,
                aiReviews = safeReviews,
                alerts = safeAlerts,
                settings = safeSettings
            )
        }
    }
}
