package com.example.util

import com.example.model.*
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class GoalProgressInfo(
    val goal: ApexGoal,
    val linkedTasks: List<ApexTask>,
    val completedLinkedTasks: Int,
    val progressPercent: Int,
    val status: GoalStatus,
    val daysRemaining: Int
)

data class PeriodAnalyticsSummary(
    val periodLabel: String,
    val avgScore: Int,
    val prevAvgScore: Int,
    val scoreDeltaPercent: Int,
    val tasksCompleted: Int,
    val prevTasksCompleted: Int,
    val tasksDeltaPercent: Int,
    val completionRate: Int,
    val prevCompletionRate: Int,
    val focusHours: Float,
    val prevFocusHours: Float,
    val focusDeltaPercent: Int,
    val bestStreak: Int,
    val postponedCount: Int,
    val prevPostponedCount: Int,
    val dailyScores: List<Pair<String, Int>>,
    val dailyTasksDone: List<Pair<String, Int>>,
    val dailyFocusMinutes: List<Pair<String, Int>>,
    val categoryMinutes: Map<String, Int>,
    val heatmapCounts: List<Pair<String, Int>>, // 28 days
    val hourlyProductivity: Map<Int, Int>,       // hour (0..23) -> focus mins + task completions
    val bestDayLabel: String,
    val worstDayLabel: String,
    val biggestTimeWasterCategory: String,
    val procrastinationRate: Int
)

object ProductivityCalculator {

    /**
     * Transparent Daily Productivity Score (0-100):
     * - 40% task completion (weighted by priority P1=4, P2=3, P3=2, P4=1)
     * - 25% focus minutes vs daily target
     * - 20% habits completed
     * - 10% morning plan (5%) + evening review (5%) done
     * -  5% discipline bonus when active today with 0 overdue and 0 postponed tasks
     * - Penalty up to -15 for overdue tasks (-4 each) and repeated postponing (-2 per postpone)
     * Every component displayed in the UI sums accurately to [totalScore] (clamped 0..100).
     */
    fun calculateDailyScore(
        dateKey: String,
        tasks: List<ApexTask>,
        habits: List<ApexHabit>,
        focusSessions: List<FocusSession>,
        journals: List<DailyJournal>,
        dailyFocusTargetMinutes: Int,
        todayKey: String = DateUtils.todayKey()
    ): ProductivityScoreBreakdown {
        val dayTasks = tasks.filter {
            it.dueDate == dateKey ||
                (it.completedAt != null && DateUtils.todayKey(it.completedAt) == dateKey)
        }.distinctBy { it.id }

        val totalWeight = dayTasks.sumOf { it.priority.weight }
        val completedWeight = dayTasks.filter { it.status == TaskStatus.DONE }.sumOf { it.priority.weight }
        val completedCount = dayTasks.count { it.status == TaskStatus.DONE }

        // 40% weight: priority-weighted task completion
        val taskComponent = if (totalWeight > 0) {
            ((completedWeight.toFloat() / totalWeight.toFloat()) * 40f).roundToInt()
        } else {
            if (dateKey < todayKey) 20 else 0
        }.coerceIn(0, 40)

        // 25% weight: focus minutes vs target
        val targetFocus = max(15, dailyFocusTargetMinutes)
        val focusDone = focusSessions.filter { it.dateKey == dateKey && it.completed }.sumOf { it.durationMinutes }
        val focusComponent = min(25f, (focusDone.toFloat() / targetFocus.toFloat()) * 25f).roundToInt()

        // 20% weight: habits completed
        val totalHabits = habits.size
        val habitsDone = habits.count { it.completedDates.contains(dateKey) }
        val habitComponent = if (totalHabits > 0) {
            ((habitsDone.toFloat() / totalHabits.toFloat()) * 20f).roundToInt()
        } else 0

        // 10% weight: Morning Plan (5) + Evening Review (5)
        val journal = journals.find { it.dateKey == dateKey }
        val morningDone = journal != null && (journal.morningCompletedAt != null || journal.morningIntention.isNotBlank() || journal.morningTop3.isNotEmpty())
        val eveningDone = journal != null && (journal.eveningCompletedAt != null || journal.eveningWins.isNotBlank() || journal.eveningLessons.isNotBlank())
        val journalComponent = (if (morningDone) 5 else 0) + (if (eveningDone) 5 else 0)

        // Penalty up to -15 for overdue tasks and repeated postponing (deduplicated to avoid double counting)
        val overdueTasksCount = if (dateKey >= todayKey) {
            tasks.count { it.status != TaskStatus.DONE && DateUtils.isDateKeyBefore(it.dueDate, todayKey) }
        } else {
            dayTasks.count { it.status != TaskStatus.DONE }
        }

        val postponedCandidates = if (dateKey == todayKey) {
            (dayTasks + tasks.filter { it.status == TaskStatus.POSTPONED }).distinctBy { it.id }
        } else {
            dayTasks
        }
        val postponedCount = postponedCandidates.sumOf { t ->
            if (t.status == TaskStatus.POSTPONED) max(1, t.postponedCount) else t.postponedCount
        }

        val penalty = min(15, overdueTasksCount * 4 + postponedCount * 2)

        // 5% Discipline Bonus when user took meaningful action today with zero overdue & zero postponements
        val hasActivity = completedCount > 0 || focusDone > 0 || habitsDone > 0
        val consistencyBonus = if (hasActivity && overdueTasksCount == 0 && postponedCount == 0) 5 else 0

        val totalScore = (taskComponent + focusComponent + habitComponent + journalComponent + consistencyBonus - penalty)
            .coerceIn(0, 100)
        val grade = gradeForScore(totalScore)

        return ProductivityScoreBreakdown(
            dateKey = dateKey,
            totalScore = totalScore,
            letterGrade = grade,
            taskComponent = taskComponent,
            focusComponent = focusComponent,
            habitComponent = habitComponent,
            journalComponent = journalComponent,
            consistencyBonus = consistencyBonus,
            penaltyPoints = penalty,
            completedTasks = completedCount,
            totalTasksForDay = dayTasks.size,
            focusMinutesDone = focusDone,
            focusTargetMinutes = targetFocus,
            habitsDone = habitsDone,
            totalHabits = totalHabits,
            morningPlanDone = morningDone,
            eveningReviewDone = eveningDone,
            overdueTasksCount = overdueTasksCount,
            postponedCountToday = postponedCount
        )
    }

    fun gradeForScore(score: Int): String {
        return when {
            score >= 95 -> "A+"
            score >= 88 -> "A"
            score >= 82 -> "B+"
            score >= 75 -> "B"
            score >= 65 -> "C"
            score >= 52 -> "D"
            else -> "F"
        }
    }

    /**
     * Calculates current consecutive streak ending on [todayKey] (or yesterday relative to [todayKey]).
     */
    fun calculateHabitCurrentStreak(habit: ApexHabit, todayKey: String = DateUtils.todayKey()): Int {
        val set = habit.completedDates.toSet()
        var streak = 0
        var offset = if (set.contains(todayKey)) 0 else 1
        while (offset < 365) {
            val key = DateUtils.dateKeyDaysBefore(todayKey, offset)
            if (set.contains(key)) {
                streak++
                offset++
            } else {
                break
            }
        }
        return streak
    }

    fun calculateGoalProgress(
        goal: ApexGoal,
        allTasks: List<ApexTask>,
        todayKey: String = DateUtils.todayKey()
    ): GoalProgressInfo {
        val linked = allTasks.filter { it.linkedGoalId == goal.id }
        val completedLinked = linked.count { it.status == TaskStatus.DONE }

        val taskRatio = if (linked.isNotEmpty()) completedLinked.toFloat() / linked.size.toFloat() else null
        val milestoneRatio = if (goal.milestones.isNotEmpty()) {
            goal.milestones.count { it.isDone }.toFloat() / goal.milestones.size.toFloat()
        } else null
        val metricRatio = if (goal.targetMetricValue > 0 && goal.targetMetricName.isNotBlank()) {
            (goal.currentMetricValue.toFloat() / goal.targetMetricValue.toFloat()).coerceIn(0f, 1f)
        } else null

        val ratios = listOfNotNull(taskRatio, milestoneRatio, metricRatio)
        val progressPercent = if (ratios.isNotEmpty()) {
            (ratios.average() * 100.0).roundToInt().coerceIn(0, 100)
        } else 0

        val daysRemaining = DateUtils.daysBetween(todayKey, goal.deadlineDate)
        val hasOverdueLinked = linked.any { it.status != TaskStatus.DONE && DateUtils.isDateKeyBefore(it.dueDate, todayKey) }

        val status = when {
            progressPercent >= 80 -> GoalStatus.ON_TRACK
            daysRemaining < 0 && progressPercent < 100 -> GoalStatus.BEHIND
            daysRemaining in 0..5 && progressPercent < 60 -> GoalStatus.BEHIND
            hasOverdueLinked || (daysRemaining in 0..14 && progressPercent < 50) -> GoalStatus.AT_RISK
            else -> GoalStatus.ON_TRACK
        }

        return GoalProgressInfo(
            goal = goal,
            linkedTasks = linked,
            completedLinkedTasks = completedLinked,
            progressPercent = progressPercent,
            status = status,
            daysRemaining = daysRemaining
        )
    }

    fun suggestNextAction(
        tasks: List<ApexTask>,
        habits: List<ApexHabit>,
        journals: List<DailyJournal>,
        scoreBreakdown: ProductivityScoreBreakdown,
        todayKey: String = DateUtils.todayKey(),
        currentHour: Int = DateUtils.currentHour()
    ): Pair<String, String> {
        val journal = journals.find { it.dateKey == todayKey }
        if (currentHour < 12 && (journal == null || journal.morningIntention.isBlank())) {
            return "Complete Your Morning Plan" to "Set your Top 3 goals and intention in Journal (+5 score pts)."
        }

        val overdue = tasks.filter { it.status != TaskStatus.DONE && DateUtils.isDateKeyBefore(it.dueDate, todayKey) }
            .minByOrNull { it.priority.ordinal }
        if (overdue != null) {
            return "Clear Overdue ${overdue.priority.name}: ${overdue.title}" to
                "Eliminate your overdue penalty (-4 pts) and regain momentum immediately."
        }

        val topPriorityTodo = tasks.filter { it.dueDate == todayKey && it.status != TaskStatus.DONE && it.isTopPriority }
            .minByOrNull { it.priority.ordinal }
        if (topPriorityTodo != null) {
            return "Execute Top Priority: ${topPriorityTodo.title}" to
                "Start a ${topPriorityTodo.estimatedMinutes}m Focus Timer on this ${topPriorityTodo.priority.name} task."
        }

        if (scoreBreakdown.focusMinutesDone < scoreBreakdown.focusTargetMinutes) {
            val remaining = scoreBreakdown.focusTargetMinutes - scoreBreakdown.focusMinutesDone
            return "Run a 25m Deep Focus Block" to
                "You are $remaining mins away from your daily ${scoreBreakdown.focusTargetMinutes}m focus target."
        }

        val uncheckedHabit = habits.firstOrNull { !it.completedDates.contains(todayKey) }
        if (uncheckedHabit != null) {
            return "Complete Habit: ${uncheckedHabit.title}" to
                "Keep your ${calculateHabitCurrentStreak(uncheckedHabit, todayKey)}-day streak alive (+habit score)."
        }

        if (currentHour >= 18 && (journal == null || journal.eveningWins.isBlank())) {
            return "Complete Evening Review & AI Judgment" to
                "Log today's wins, lessons, and energy rating (+5 pts), then press 'Judge My Day'."
        }

        return "Peak Execution Achieved" to "All priority tasks and focus blocks are on track. Review upcoming goals or take a restorative break."
    }

    fun computeAnalytics(
        isMonthly: Boolean,
        snapshot: ApexStateSnapshot,
        nowMillis: Long = System.currentTimeMillis()
    ): PeriodAnalyticsSummary {
        val todayKey = DateUtils.todayKey(nowMillis)
        val daysCount = if (isMonthly) 30 else 7
        val currentDays = (daysCount - 1 downTo 0).map { DateUtils.dateKeyDaysAgo(it, nowMillis) }
        val prevDays = (daysCount * 2 - 1 downTo daysCount).map { DateUtils.dateKeyDaysAgo(it, nowMillis) }

        val currentScores = currentDays.map { day ->
            day to calculateDailyScore(
                dateKey = day,
                tasks = snapshot.tasks,
                habits = snapshot.habits,
                focusSessions = snapshot.focusSessions,
                journals = snapshot.journals,
                dailyFocusTargetMinutes = snapshot.settings.dailyFocusTargetMinutes,
                todayKey = todayKey
            )
        }
        val prevScores = prevDays.map { day ->
            calculateDailyScore(
                dateKey = day,
                tasks = snapshot.tasks,
                habits = snapshot.habits,
                focusSessions = snapshot.focusSessions,
                journals = snapshot.journals,
                dailyFocusTargetMinutes = snapshot.settings.dailyFocusTargetMinutes,
                todayKey = todayKey
            )
        }

        val avgScore = if (currentScores.isNotEmpty()) currentScores.map { it.second.totalScore }.average().roundToInt() else 0
        val rawPrevAvg = if (prevScores.isNotEmpty()) prevScores.map { it.totalScore }.average().roundToInt() else 0
        val prevAvgScore = rawPrevAvg.coerceAtLeast(1)
        val scoreDelta = if (rawPrevAvg == 0) 0 else (((avgScore - prevAvgScore).toFloat() / prevAvgScore) * 100f).roundToInt()

        val currentSet = currentDays.toSet()
        val prevSet = prevDays.toSet()

        val tasksInCurrent = snapshot.tasks.filter { it.dueDate in currentSet }
        val tasksInPrev = snapshot.tasks.filter { it.dueDate in prevSet }

        val tasksCompleted = tasksInCurrent.count { it.status == TaskStatus.DONE }
        val rawPrevTasksCompleted = tasksInPrev.count { it.status == TaskStatus.DONE }
        val tasksDelta = if (rawPrevTasksCompleted == 0) {
            if (tasksCompleted > 0) 100 else 0
        } else {
            (((tasksCompleted - rawPrevTasksCompleted).toFloat() / rawPrevTasksCompleted) * 100f).roundToInt()
        }

        val completionRate = if (tasksInCurrent.isNotEmpty()) {
            ((tasksCompleted.toFloat() / tasksInCurrent.size) * 100f).roundToInt()
        } else 0
        val prevCompletionRate = if (tasksInPrev.isNotEmpty()) {
            ((rawPrevTasksCompleted.toFloat() / tasksInPrev.size) * 100f).roundToInt()
        } else 0

        val focusMinsCurrent = snapshot.focusSessions.filter { it.dateKey in currentSet && it.completed }.sumOf { it.durationMinutes }
        val focusMinsPrev = snapshot.focusSessions.filter { it.dateKey in prevSet && it.completed }.sumOf { it.durationMinutes }
        val focusHours = (focusMinsCurrent / 6f).roundToInt() / 10f
        val prevFocusHours = (focusMinsPrev / 6f).roundToInt() / 10f
        val focusDelta = if (focusMinsPrev == 0) {
            if (focusMinsCurrent > 0) 100 else 0
        } else {
            (((focusMinsCurrent - focusMinsPrev).toFloat() / focusMinsPrev) * 100f).roundToInt()
        }

        val bestStreak = snapshot.habits.maxOfOrNull { max(it.bestStreak, calculateHabitCurrentStreak(it, todayKey)) } ?: 0

        val postponedCurrent = tasksInCurrent.sumOf { it.postponedCount }
        val postponedPrev = tasksInPrev.sumOf { it.postponedCount }

        val chartDays = if (isMonthly) currentDays.takeLast(14) else currentDays
        val dailyScores = chartDays.map { d ->
            val label = if (isMonthly) DateUtils.formatShortDateKey(d) else DateUtils.formatDayOfWeek(d)
            val sc = currentScores.find { it.first == d }?.second?.totalScore ?: 0
            label to sc
        }
        val dailyTasksDone = chartDays.map { d ->
            val label = if (isMonthly) DateUtils.formatShortDateKey(d) else DateUtils.formatDayOfWeek(d)
            val cnt = snapshot.tasks.count { it.dueDate == d && it.status == TaskStatus.DONE }
            label to cnt
        }
        val dailyFocusMinutes = chartDays.map { d ->
            val label = if (isMonthly) DateUtils.formatShortDateKey(d) else DateUtils.formatDayOfWeek(d)
            val mins = snapshot.focusSessions.filter { it.dateKey == d && it.completed }.sumOf { it.durationMinutes }
            label to mins
        }

        val categoryMinutes = mutableMapOf<String, Int>()
        snapshot.focusSessions.filter { it.dateKey in currentSet && it.completed }.forEach { s ->
            categoryMinutes[s.category] = (categoryMinutes[s.category] ?: 0) + s.durationMinutes
        }
        if (categoryMinutes.isEmpty()) {
            tasksInCurrent.filter { it.status == TaskStatus.DONE }.forEach { t ->
                categoryMinutes[t.category] = (categoryMinutes[t.category] ?: 0) + t.estimatedMinutes
            }
        }

        val heatmapDays = DateUtils.lastNDaysKeys(28, nowMillis)
        val heatmapCounts = heatmapDays.map { d ->
            val actCount = snapshot.activityLog.count { it.dateKey == d } +
                snapshot.tasks.count { it.dueDate == d && it.status == TaskStatus.DONE } * 2 +
                snapshot.habits.count { it.completedDates.contains(d) }
            d to actCount
        }

        val hourlyProductivity = mutableMapOf<Int, Int>()
        for (h in 6..23) hourlyProductivity[h] = 0
        snapshot.focusSessions.filter { it.dateKey in currentSet }.forEach { s ->
            val h = s.hourOfDay.coerceIn(6, 23)
            hourlyProductivity[h] = (hourlyProductivity[h] ?: 0) + s.durationMinutes
        }
        snapshot.activityLog.filter { it.dateKey in currentSet && it.actionType == ActivityActionType.TASK_COMPLETED }.forEach { a ->
            val h = a.hourOfDay.coerceIn(6, 23)
            hourlyProductivity[h] = (hourlyProductivity[h] ?: 0) + 25
        }

        val bestDayEntry = currentScores.maxByOrNull { it.second.totalScore }
        val worstDayEntry = currentScores.minByOrNull { it.second.totalScore }
        val bestDayLabel = bestDayEntry?.let { "${DateUtils.formatShortDateKey(it.first)} (${it.second.totalScore} pts)" } ?: "N/A"
        val worstDayLabel = worstDayEntry?.let { "${DateUtils.formatShortDateKey(it.first)} (${it.second.totalScore} pts)" } ?: "N/A"

        val postponedByCategory = snapshot.tasks.groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.postponedCount } + list.count { it.status == TaskStatus.POSTPONED } }
        val biggestWaster = postponedByCategory.maxByOrNull { it.value }
        val biggestTimeWasterCategory = if (biggestWaster != null && biggestWaster.value > 0) {
            "${biggestWaster.key} (${biggestWaster.value}x postponed)"
        } else "None (0 postponements)"

        val procrastinationRate = if (tasksInCurrent.isNotEmpty()) {
            val delayed = tasksInCurrent.count { it.postponedCount > 0 || it.status == TaskStatus.POSTPONED }
            ((delayed.toFloat() / tasksInCurrent.size) * 100f).roundToInt()
        } else 0

        return PeriodAnalyticsSummary(
            periodLabel = if (isMonthly) "Last 30 Days" else "Last 7 Days",
            avgScore = avgScore,
            prevAvgScore = rawPrevAvg,
            scoreDeltaPercent = scoreDelta,
            tasksCompleted = tasksCompleted,
            prevTasksCompleted = rawPrevTasksCompleted,
            tasksDeltaPercent = tasksDelta,
            completionRate = completionRate,
            prevCompletionRate = prevCompletionRate,
            focusHours = focusHours,
            prevFocusHours = prevFocusHours,
            focusDeltaPercent = focusDelta,
            bestStreak = bestStreak,
            postponedCount = postponedCurrent,
            prevPostponedCount = postponedPrev,
            dailyScores = dailyScores,
            dailyTasksDone = dailyTasksDone,
            dailyFocusMinutes = dailyFocusMinutes,
            categoryMinutes = categoryMinutes,
            heatmapCounts = heatmapCounts,
            hourlyProductivity = hourlyProductivity,
            bestDayLabel = bestDayLabel,
            worstDayLabel = worstDayLabel,
            biggestTimeWasterCategory = biggestTimeWasterCategory,
            procrastinationRate = procrastinationRate
        )
    }
}
