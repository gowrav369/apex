package com.example

import com.example.data.DemoDataGenerator
import com.example.data.StorageService
import com.example.model.*
import com.example.models.Task
import com.example.util.DateUtils
import com.example.util.ProductivityCalculator
import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class ApexCoreUnitTest {

    @Test
    fun `daily score components sum accurately to total score with discipline bonus`() {
        val today = "2026-06-15"
        val tasks = listOf(
            ApexTask(
                id = "t1",
                title = "Finish release build",
                priority = TaskPriority.P1,
                dueDate = today,
                status = TaskStatus.DONE
            )
        )
        val habits = listOf(
            ApexHabit(id = "h1", title = "Deep Work", completedDates = listOf(today)),
            ApexHabit(id = "h2", title = "Exercise", completedDates = listOf(today))
        )
        val sessions = listOf(
            FocusSession(id = "f1", durationMinutes = 120, dateKey = today, completed = true)
        )
        val journals = listOf(
            DailyJournal(
                dateKey = today,
                morningTop3 = listOf("Ship Apex"),
                morningIntention = "Stay focused",
                morningCompletedAt = 1000L,
                eveningWins = "Shipped cleanly",
                eveningCompletedAt = 2000L
            )
        )

        val breakdown = ProductivityCalculator.calculateDailyScore(
            dateKey = today,
            tasks = tasks,
            habits = habits,
            focusSessions = sessions,
            journals = journals,
            dailyFocusTargetMinutes = 120,
            todayKey = today
        )

        assertEquals(40, breakdown.taskComponent)
        assertEquals(25, breakdown.focusComponent)
        assertEquals(20, breakdown.habitComponent)
        assertEquals(10, breakdown.journalComponent)
        assertEquals(5, breakdown.consistencyBonus)
        assertEquals(0, breakdown.penaltyPoints)
        assertEquals(100, breakdown.totalScore)
        assertEquals("A+", breakdown.letterGrade)
    }

    @Test
    fun `postponed task penalty is never double counted and caps at 15`() {
        val today = "2026-06-15"
        val postponedToday = ApexTask(
            id = "t_postponed",
            title = "Delayed task",
            priority = TaskPriority.P1,
            dueDate = today,
            status = TaskStatus.POSTPONED,
            postponedCount = 2
        )

        val breakdown = ProductivityCalculator.calculateDailyScore(
            dateKey = today,
            tasks = listOf(postponedToday),
            habits = emptyList(),
            focusSessions = emptyList(),
            journals = emptyList(),
            dailyFocusTargetMinutes = 120,
            todayKey = today
        )

        // Should count postponedCount=2 ONCE (2 * 2 = 4 penalty points), not twice!
        assertEquals(2, breakdown.postponedCountToday)
        assertEquals(4, breakdown.penaltyPoints)
        assertEquals(0, breakdown.consistencyBonus)

        // Many overdue tasks should cap penalty at 15
        val manyOverdue = (1..10).map { i ->
            ApexTask(
                id = "od_$i",
                title = "Overdue $i",
                dueDate = "2026-06-01",
                status = TaskStatus.TODO
            )
        }
        val capped = ProductivityCalculator.calculateDailyScore(
            dateKey = today,
            tasks = manyOverdue,
            habits = emptyList(),
            focusSessions = emptyList(),
            journals = emptyList(),
            dailyFocusTargetMinutes = 120,
            todayKey = today
        )
        assertEquals(15, capped.penaltyPoints)
        assertEquals(0, capped.totalScore)
    }

    @Test
    fun `habit current streak respects deterministic todayKey parameter`() {
        val habit = ApexHabit(
            id = "h1",
            title = "Read 20 pages",
            completedDates = listOf("2026-06-12", "2026-06-13", "2026-06-14", "2026-06-15")
        )
        assertEquals(4, ProductivityCalculator.calculateHabitCurrentStreak(habit, "2026-06-15"))
        // Even if not yet checked on 2026-06-16, active streak from yesterday is preserved
        assertEquals(4, ProductivityCalculator.calculateHabitCurrentStreak(habit, "2026-06-16"))
        // Broken by 2026-06-17
        assertEquals(0, ProductivityCalculator.calculateHabitCurrentStreak(habit, "2026-06-17"))
    }

    @Test
    fun `goal progress combines linked tasks, milestones, and measurable targets`() {
        val today = "2026-06-15"
        val goal = ApexGoal(
            id = "g1",
            title = "Publish Open-Source v1.0",
            targetMetricName = "PRs Merged",
            currentMetricValue = 5,
            targetMetricValue = 10,
            milestones = listOf(
                Milestone("m1", "Audit bugs", true),
                Milestone("m2", "Write README", false)
            ),
            deadlineDate = "2026-07-15"
        )
        val tasks = listOf(
            ApexTask(id = "t1", title = "Fix tests", linkedGoalId = "g1", dueDate = today, status = TaskStatus.DONE),
            ApexTask(id = "t2", title = "Tag release", linkedGoalId = "g1", dueDate = "2026-06-20", status = TaskStatus.TODO)
        )

        val info = ProductivityCalculator.calculateGoalProgress(goal, tasks, today)
        assertEquals(50, info.progressPercent)
        assertEquals(1, info.completedLinkedTasks)
        assertEquals(GoalStatus.ON_TRACK, info.status)
    }

    @Test
    fun `analytics handles both demo data and empty cleared workspace safely`() {
        val demo = DemoDataGenerator.generateRealisticDemoSnapshot()
        val weeklyDemo = ProductivityCalculator.computeAnalytics(isMonthly = false, snapshot = demo)
        assertTrue(weeklyDemo.dailyScores.isNotEmpty())
        assertTrue(weeklyDemo.heatmapCounts.size == 28)

        val empty = ApexStateSnapshot()
        val weeklyEmpty = ProductivityCalculator.computeAnalytics(isMonthly = false, snapshot = empty)
        assertEquals(0, weeklyEmpty.tasksCompleted)
        assertEquals(0, weeklyEmpty.completionRate)
        assertEquals(0, weeklyEmpty.tasksDeltaPercent)
        assertEquals(0, weeklyEmpty.focusDeltaPercent)
        assertEquals(0, weeklyEmpty.procrastinationRate)
    }

    @Test
    fun `date utils validates and normalizes malformed date and time strings`() {
        assertEquals("2026-06-15", DateUtils.normalizeDateKey("2026-06-15", "2026-01-01"))
        assertEquals("2026-01-01", DateUtils.normalizeDateKey("2026-02-31", "2026-01-01"))
        assertEquals("2026-01-01", DateUtils.normalizeDateKey("not-a-date", "2026-01-01"))

        assertEquals("09:05", DateUtils.normalizeTimeString("9:05"))
        assertEquals("17:00", DateUtils.normalizeTimeString("25:99"))
        assertEquals(545, DateUtils.parseTimeToMinutesOfDay("09:05"))
        assertNull(DateUtils.parseTimeToMinutesOfDay("invalid"))

        assertEquals("2026-06-14", DateUtils.dateKeyDaysBefore("2026-06-15", 1))
        assertEquals("2026-06-16", DateUtils.dateKeyDaysAfter("2026-06-15", 1))
        assertTrue(DateUtils.isDateKeyBefore("2026-06-14", "2026-06-15"))
        assertFalse(DateUtils.isDateKeyBefore("bad-date", "2026-06-15"))
    }

    @Test
    fun `partial Gson JSON backup deserialization sanitizes all fields without NPE`() {
        val gson = Gson()
        val partialJson = """
            {
              "tasks": [
                { "title": "Imported partial task" }
              ],
              "goals": [
                { "title": "Partial goal" }
              ],
              "habits": [
                { "title": "Partial habit" }
              ],
              "settings": {
                "profileName": "",
                "workStartHour": 20,
                "workEndHour": 10
              }
            }
        """.trimIndent()

        val raw = gson.fromJson(partialJson, ApexStateSnapshot::class.java)
        val clean = StorageService.sanitizeSnapshot(raw)

        assertEquals(1, clean.tasks.size)
        assertEquals("Imported partial task", clean.tasks[0].title)
        assertEquals(TaskPriority.P2, clean.tasks[0].priority)
        assertEquals(TaskStatus.TODO, clean.tasks[0].status)
        assertEquals("17:00", clean.tasks[0].dueTime)
        assertNotNull(clean.tasks[0].subtasks)

        assertEquals(1, clean.goals.size)
        assertEquals(GoalType.MONTHLY, clean.goals[0].type)

        assertEquals(1, clean.habits.size)
        assertEquals(HabitFrequency.DAILY, clean.habits[0].frequency)

        assertEquals("Apex User", clean.settings.profileName)
        assertTrue(clean.settings.workEndHour > clean.settings.workStartHour)
        assertTrue(clean.settings.categories.isNotEmpty())
        assertNotNull(clean.notes)
        assertNotNull(clean.journals)
        assertNotNull(clean.activityLog)
        assertNotNull(clean.aiReviews)
        assertNotNull(clean.alerts)

        // Also test completely empty JSON object "{}"
        val emptyRaw = gson.fromJson("{}", ApexStateSnapshot::class.java)
        val emptyClean = StorageService.sanitizeSnapshot(emptyRaw)
        assertTrue(emptyClean.tasks.isEmpty())
        assertTrue(emptyClean.settings.profileName.isNotBlank())

        // And test Task convenience constructor roundtrip
        val task = Task(
            title = "Roundtrip Task",
            priority = TaskPriority.P1,
            category = "Work",
            dueDate = "2026-06-15",
            subtasks = listOf(Subtask("s1", "Step 1", false)),
            status = TaskStatus.DOING
        )
        val roundtrip = Task.fromApexTask(task.toApexTask())
        assertEquals(task.title, roundtrip.title)
        assertEquals(task.priority, roundtrip.priority)
        assertEquals(task.status, roundtrip.status)
    }
}
