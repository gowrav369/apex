package com.example.data

import com.example.model.*
import com.example.util.DateUtils

object DemoDataGenerator {

    fun generateRealisticDemoSnapshot(nowMillis: Long = System.currentTimeMillis()): ApexStateSnapshot {
        val today = DateUtils.todayKey(nowMillis)
        val yesterday = DateUtils.dateKeyDaysAgo(1, nowMillis)
        val twoDaysAgo = DateUtils.dateKeyDaysAgo(2, nowMillis)
        val threeDaysAgo = DateUtils.dateKeyDaysAgo(3, nowMillis)
        val tomorrow = DateUtils.dateKeyDaysFromNow(1, nowMillis)
        val nextWeek = DateUtils.dateKeyDaysFromNow(7, nowMillis)
        val nextMonth = DateUtils.dateKeyDaysFromNow(25, nowMillis)
        val nextQuarter = DateUtils.dateKeyDaysFromNow(75, nowMillis)

        val goals = listOf(
            ApexGoal(
                id = "goal_1",
                title = "Ship Production v2 Architecture & API",
                description = "Complete core systems redesign, benchmark latency under 40ms, and pass security audit.",
                type = GoalType.QUARTERLY,
                category = "Work",
                targetMetricName = "Endpoints Migrated",
                currentMetricValue = 18,
                targetMetricValue = 24,
                milestones = listOf(
                    Milestone("m_1", "Finalize schema & auth middleware", true),
                    Milestone("m_2", "Load test primary cluster at 10k RPS", true),
                    Milestone("m_3", "Zero-downtime production cutover", false)
                ),
                deadlineDate = nextQuarter,
                createdAt = nowMillis - 14 * 86400_000L
            ),
            ApexGoal(
                id = "goal_2",
                title = "Master Distributed Systems & Algorithms",
                description = "Finish MIT 6.824 lectures, implement Raft consensus lab, and solve 40 hard graph problems.",
                type = GoalType.MONTHLY,
                category = "Study",
                targetMetricName = "Labs & Problems",
                currentMetricValue = 26,
                targetMetricValue = 40,
                milestones = listOf(
                    Milestone("m_4", "Complete Leader Election module", true),
                    Milestone("m_5", "Implement Log Replication & Persistence", true),
                    Milestone("m_6", "Pass all linearizability stress tests", false)
                ),
                deadlineDate = nextMonth,
                createdAt = nowMillis - 12 * 86400_000L
            ),
            ApexGoal(
                id = "goal_3",
                title = "Sub-20 Minute 5K & Peak Metabolic Conditioning",
                description = "Consistent zone-2 cardio, 4x weekly strength training, and strict sleep hygiene.",
                type = GoalType.MONTHLY,
                category = "Health",
                targetMetricName = "Workouts Logged",
                currentMetricValue = 14,
                targetMetricValue = 20,
                milestones = listOf(
                    Milestone("m_7", "Hit 45 km weekly running volume", true),
                    Milestone("m_8", "21:15 5K time trial", true),
                    Milestone("m_9", "Sub-20:00 official track test", false)
                ),
                deadlineDate = nextMonth,
                createdAt = nowMillis - 10 * 86400_000L
            ),
            ApexGoal(
                id = "goal_4",
                title = "Sprint Deep-Work Execution (15h Focus)",
                description = "Eliminate context switching during morning blocks and finish all P1 deliverables.",
                type = GoalType.WEEKLY,
                category = "Work",
                targetMetricName = "Deep Focus Hours",
                currentMetricValue = 11,
                targetMetricValue = 15,
                milestones = listOf(
                    Milestone("m_10", "Complete 3 morning 90m blocks", true),
                    Milestone("m_11", "Inbox zero & sprint backlog grooming", false)
                ),
                deadlineDate = nextWeek,
                createdAt = nowMillis - 5 * 86400_000L
            )
        )

        val tasks = mutableListOf(
            // Today's Top 3 Priorities & Active Tasks
            ApexTask(
                id = "task_1",
                title = "Complete Raft log compaction & snapshot state machine",
                notes = "Focus on edge cases when follower lags behind snapshot index. Run race detector.",
                priority = TaskPriority.P1,
                category = "Study",
                dueDate = today,
                dueTime = "14:00",
                estimatedMinutes = 60,
                subtasks = listOf(
                    Subtask("st_1", "Implement InstallSnapshot RPC handler", true),
                    Subtask("st_2", "Trim in-memory log array safely", true),
                    Subtask("st_3", "Run 50 iterations of TestSnapshotInstall2D", false)
                ),
                recurrence = RecurrenceRule.NONE,
                status = TaskStatus.DOING,
                isTopPriority = true,
                linkedGoalId = "goal_2",
                postponedCount = 0,
                createdAt = nowMillis - 86400_000L
            ),
            ApexTask(
                id = "task_2",
                title = "Benchmark API gateway rate-limiter under burst traffic",
                notes = "Verify Redis Lua token bucket script latency at p99.",
                priority = TaskPriority.P1,
                category = "Work",
                dueDate = today,
                dueTime = "11:30",
                estimatedMinutes = 45,
                subtasks = listOf(
                    Subtask("st_4", "Configure k6 load generator script", true),
                    Subtask("st_5", "Export flamegraph & p99 latency report", true)
                ),
                recurrence = RecurrenceRule.NONE,
                status = TaskStatus.DONE,
                isTopPriority = true,
                linkedGoalId = "goal_1",
                postponedCount = 0,
                createdAt = nowMillis - 72000_000L,
                completedAt = nowMillis - 7200_000L
            ),
            ApexTask(
                id = "task_3",
                title = "Threshold interval run (6 x 800m @ 3:55/km pace)",
                notes = "Warm up 15 mins dynamic drills + 10 mins cooldown jog.",
                priority = TaskPriority.P2,
                category = "Health",
                dueDate = today,
                dueTime = "17:30",
                estimatedMinutes = 50,
                subtasks = listOf(
                    Subtask("st_6", "Dynamic mobility warmup", false),
                    Subtask("st_7", "6x800m track intervals", false)
                ),
                recurrence = RecurrenceRule.WEEKLY,
                status = TaskStatus.TODO,
                isTopPriority = true,
                linkedGoalId = "goal_3",
                postponedCount = 0,
                createdAt = nowMillis - 36000_000L
            ),
            ApexTask(
                id = "task_4",
                title = "Review pull requests for telemetry pipeline v2",
                notes = "Check OpenTelemetry span propagation across async workers.",
                priority = TaskPriority.P2,
                category = "Work",
                dueDate = today,
                dueTime = "16:00",
                estimatedMinutes = 30,
                subtasks = listOf(
                    Subtask("st_8", "Audit memory allocation in batch exporter", true),
                    Subtask("st_9", "Approve PR #418", false)
                ),
                recurrence = RecurrenceRule.DAILY,
                status = TaskStatus.TODO,
                isTopPriority = false,
                linkedGoalId = "goal_4",
                postponedCount = 1,
                createdAt = nowMillis - 90000_000L
            ),
            ApexTask(
                id = "task_5",
                title = "Read Chapter 9 of Designing Data-Intensive Applications",
                notes = "Consistency and Consensus: Linearizability vs Serializability.",
                priority = TaskPriority.P3,
                category = "Learning",
                dueDate = today,
                dueTime = "20:30",
                estimatedMinutes = 40,
                subtasks = emptyList(),
                recurrence = RecurrenceRule.NONE,
                status = TaskStatus.DONE,
                isTopPriority = false,
                linkedGoalId = "goal_2",
                postponedCount = 0,
                createdAt = nowMillis - 50000_000L,
                completedAt = nowMillis - 3600_000L
            ),
            // Overdue task to demonstrate penalty & alerts engine
            ApexTask(
                id = "task_6",
                title = "Reconcile monthly cloud infrastructure & SaaS budget",
                notes = "Audit unused staging instances and prune orphaned EBS volumes.",
                priority = TaskPriority.P2,
                category = "Personal",
                dueDate = yesterday,
                dueTime = "18:00",
                estimatedMinutes = 35,
                subtasks = listOf(
                    Subtask("st_10", "Download AWS Cost Explorer CSV", true),
                    Subtask("st_11", "Terminate idle dev nodes", false)
                ),
                recurrence = RecurrenceRule.MONTHLY,
                status = TaskStatus.POSTPONED,
                isTopPriority = false,
                linkedGoalId = null,
                postponedCount = 2,
                createdAt = nowMillis - 3 * 86400_000L
            ),
            // Upcoming tomorrow
            ApexTask(
                id = "task_7",
                title = "Write technical RFC for zero-downtime schema migration",
                notes = "Include dual-write backfill strategy and rollback triggers.",
                priority = TaskPriority.P1,
                category = "Work",
                dueDate = tomorrow,
                dueTime = "15:00",
                estimatedMinutes = 75,
                subtasks = emptyList(),
                recurrence = RecurrenceRule.NONE,
                status = TaskStatus.TODO,
                isTopPriority = false,
                linkedGoalId = "goal_1",
                postponedCount = 0,
                createdAt = nowMillis - 12000_000L
            )
        )

        // Add historical completed tasks across the last 13 days so Bar Charts & Analytics are rich
        val histCategories = listOf("Work", "Study", "Health", "Learning", "Personal")
        val histPriorities = listOf(TaskPriority.P1, TaskPriority.P2, TaskPriority.P2, TaskPriority.P3)
        for (d in 1..13) {
            val dayKey = DateUtils.dateKeyDaysAgo(d, nowMillis)
            val dayMillis = nowMillis - d * 86400_000L
            val countForDay = 2 + (d % 3)
            for (idx in 1..countForDay) {
                val cat = histCategories[(d + idx) % histCategories.size]
                val prio = histPriorities[(d + idx) % histPriorities.size]
                tasks.add(
                    ApexTask(
                        id = "hist_task_${d}_$idx",
                        title = when (cat) {
                            "Work" -> "Sprint deliverable #$d.$idx: backend service optimization"
                            "Study" -> "Systems lab exercise & lecture review #$d.$idx"
                            "Health" -> "Conditioning & mobility protocol session #$d"
                            "Learning" -> "Technical paper synthesis & flashcards #$d"
                            else -> "Weekly life admin & environment reset #$d"
                        },
                        notes = "Completed during scheduled block.",
                        priority = prio,
                        category = cat,
                        dueDate = dayKey,
                        dueTime = "16:00",
                        estimatedMinutes = 35,
                        status = TaskStatus.DONE,
                        linkedGoalId = if (cat == "Work") "goal_1" else if (cat == "Study") "goal_2" else "goal_3",
                        postponedCount = if (d % 5 == 0 && idx == 1) 1 else 0,
                        createdAt = dayMillis - 14400_000L,
                        completedAt = dayMillis - 3600_000L
                    )
                )
            }
        }

        // Generate 14-day habit history
        val recent14Days = DateUtils.lastNDaysKeys(14, nowMillis)
        val habits = listOf(
            ApexHabit(
                id = "habit_1",
                title = "90m Deep Work Before Checking Messages",
                category = "Work",
                frequency = HabitFrequency.DAILY,
                targetPerWeek = 7,
                completedDates = recent14Days.filterIndexed { i, _ -> i != 3 }, // 13 of 14 days including today!
                bestStreak = 12,
                createdAt = nowMillis - 30 * 86400_000L
            ),
            ApexHabit(
                id = "habit_2",
                title = "Zone-2 Cardio or Strength Training (45m)",
                category = "Health",
                frequency = HabitFrequency.DAILY,
                targetPerWeek = 6,
                completedDates = recent14Days.filterIndexed { i, _ -> i % 4 != 0 || i == 13 }, // Done today
                bestStreak = 9,
                createdAt = nowMillis - 30 * 86400_000L
            ),
            ApexHabit(
                id = "habit_3",
                title = "Read 25 Pages of Technical / Non-Fiction",
                category = "Learning",
                frequency = HabitFrequency.DAILY,
                targetPerWeek = 7,
                completedDates = recent14Days.dropLast(1), // Not checked yet today -> great for testing streak & checking!
                bestStreak = 14,
                createdAt = nowMillis - 30 * 86400_000L
            ),
            ApexHabit(
                id = "habit_4",
                title = "No Screens 45m Before Sleep & 8h Sleep Window",
                category = "Health",
                frequency = HabitFrequency.WEEKLY,
                targetPerWeek = 5,
                completedDates = recent14Days.filterIndexed { i, _ -> i % 3 != 0 && i != 13 },
                bestStreak = 7,
                createdAt = nowMillis - 30 * 86400_000L
            )
        )

        // Generate Focus Sessions across the last 14 days + today
        val focusSessions = mutableListOf(
            FocusSession(
                id = "fs_today_1",
                taskId = "task_2",
                taskTitle = "Benchmark API gateway rate-limiter under burst traffic",
                category = "Work",
                durationMinutes = 50,
                timestamp = nowMillis - 10800_000L,
                dateKey = today,
                hourOfDay = 9,
                completed = true
            ),
            FocusSession(
                id = "fs_today_2",
                taskId = "task_1",
                taskTitle = "Complete Raft log compaction & snapshot state machine",
                category = "Study",
                durationMinutes = 45,
                timestamp = nowMillis - 5400_000L,
                dateKey = today,
                hourOfDay = 11,
                completed = true
            )
        )

        val productiveHours = listOf(9, 10, 11, 14, 15, 16, 20)
        for (d in 1..13) {
            val dayKey = DateUtils.dateKeyDaysAgo(d, nowMillis)
            val dayMillis = nowMillis - d * 86400_000L
            val sessionsCount = 2 + (d % 3)
            for (s in 0 until sessionsCount) {
                val cat = histCategories[(d + s) % histCategories.size]
                val hr = productiveHours[(d + s) % productiveHours.size]
                focusSessions.add(
                    FocusSession(
                        id = "fs_${d}_$s",
                        taskId = "hist_task_${d}_1",
                        taskTitle = "$cat Deep Focus Block #${s + 1}",
                        category = cat,
                        durationMinutes = if (s % 2 == 0) 45 else 30,
                        timestamp = dayMillis - (6 - s) * 3600_000L,
                        dateKey = dayKey,
                        hourOfDay = hr,
                        completed = true
                    )
                )
            }
        }

        // Today's Time-Block Schedule
        val timeBlocks = listOf(
            TimeBlock("tb_1", today, 8, 9, "Morning Plan, Mobility & Espresso", "Health", null),
            TimeBlock("tb_2", today, 9, 11, "Deep Work: API Gateway Rate-Limiter Benchmark", "Work", "task_2"),
            TimeBlock("tb_3", today, 11, 13, "Distributed Systems Lab: Raft Log Compaction", "Study", "task_1"),
            TimeBlock("tb_4", today, 14, 16, "PR Reviews & Telemetry Pipeline Audit", "Work", "task_4"),
            TimeBlock("tb_5", today, 17, 18, "Track Interval Session (6 x 800m)", "Health", "task_3"),
            TimeBlock("tb_6", today, 20, 21, "DDIA Chapter 9 Reading & Evening Review", "Learning", "task_5")
        )

        // Notes & Journal
        val notes = listOf(
            ApexNote(
                id = "note_1",
                title = "Raft Consensus & Log Compaction Notes",
                content = "# Raft Snapshot Architecture\n\n- **InstallSnapshot RPC**: Used when leader has already discarded the next log entry needed by a follower.\n- **Safety Invariant**: Only compact committed entries that have been applied to the state machine.\n- **Key Takeaway**: Always persist `lastIncludedIndex` and `lastIncludedTerm` atomically with the snapshot file.",
                folder = "Study",
                tags = listOf("distributed-systems", "raft", "mit-6824"),
                isPinned = true,
                updatedAt = nowMillis - 7200_000L
            ),
            ApexNote(
                id = "note_2",
                title = "Q4 Engineering Execution Principles",
                content = "# High-Leverage Engineering Habits\n\n1. **Protect the first 90 minutes** of the workday from Slack and email.\n2. **Write RFCs before code** on any distributed state change.\n3. **Measure p99 latency**, never just averages.\n4. **Never postpone P1 tasks** past 5:00 PM.",
                folder = "Work",
                tags = listOf("productivity", "engineering", "principles"),
                isPinned = true,
                updatedAt = nowMillis - 86400_000L
            ),
            ApexNote(
                id = "note_3",
                title = "5K Sub-20 Training Paces & Zones",
                content = "# Running Paces\n\n- **Easy / Zone 2**: 5:05 - 5:25 /km (HR < 148 bpm)\n- **Threshold / Tempo**: 4:08 - 4:12 /km\n- **VO2Max 800m Intervals**: 3:52 - 3:56 /km (3:06 per 800m)\n- **Recovery**: 90s slow jog between reps.",
                folder = "Health",
                tags = listOf("running", "conditioning", "5k"),
                isPinned = false,
                updatedAt = nowMillis - 2 * 86400_000L
            )
        )

        val journals = mutableListOf(
            DailyJournal(
                dateKey = today,
                morningTop3 = listOf(
                    "Benchmark API gateway rate-limiter under burst traffic",
                    "Complete Raft log compaction & snapshot state machine",
                    "Threshold interval run (6 x 800m @ 3:55/km pace)"
                ),
                morningIntention = "Execute with zero context-switching during morning deep work blocks and close all P1 items before 6 PM.",
                morningCompletedAt = nowMillis - 18000_000L,
                eveningWins = "",
                eveningFailures = "",
                eveningLessons = "",
                energyRating = 4,
                moodRating = 4,
                eveningCompletedAt = null
            ),
            DailyJournal(
                dateKey = yesterday,
                morningTop3 = listOf(
                    "Configure Redis Lua token bucket script",
                    "Complete MIT 6.824 Lecture 7 notes",
                    "45m Zone-2 aerobic base run"
                ),
                morningIntention = "Stay locked in on single-threaded execution.",
                morningCompletedAt = nowMillis - 86400_000L - 28800_000L,
                eveningWins = "Finished Redis token bucket prototype 30m ahead of schedule; logged 105 minutes of deep focus.",
                eveningFailures = "Postponed cloud infrastructure budget reconciliation after 8 PM due to decision fatigue.",
                eveningLessons = "Batch administrative & finance tasks right after lunch instead of leaving them for late evening.",
                energyRating = 4,
                moodRating = 5,
                eveningCompletedAt = nowMillis - 86400_000L + 7200_000L
            ),
            DailyJournal(
                dateKey = twoDaysAgo,
                morningTop3 = listOf(
                    "Audit telemetry span context propagation",
                    "Solve 3 graph shortest-path problems",
                    "Strength training: lower body & core"
                ),
                morningIntention = "High physical energy and deliberate problem solving.",
                morningCompletedAt = nowMillis - 2 * 86400_000L - 28800_000L,
                eveningWins = "Hit 100% of daily habits and solved all 3 graph problems without hints.",
                eveningFailures = "Allowed an unplanned 40m meeting to fragment the afternoon block.",
                eveningLessons = "Decline non-agenda sync calls during scheduled deep work blocks.",
                energyRating = 5,
                moodRating = 4,
                eveningCompletedAt = nowMillis - 2 * 86400_000L + 7200_000L
            )
        )

        // Activity Log entries
        val activityLog = mutableListOf(
            ActivityLogEntry("act_1", nowMillis - 18000_000L, today, 8, ActivityActionType.APP_OPENED, "Opened Apex Workspace", "Started daily planning session", "Workspace"),
            ActivityLogEntry("act_2", nowMillis - 17800_000L, today, 8, ActivityActionType.REVIEW_DONE, "Completed Morning Plan", "Set Top 3 priorities & daily intention", "Journal"),
            ActivityLogEntry("act_3", nowMillis - 10800_000L, today, 9, ActivityActionType.TIMER_STOPPED, "Logged 50m Focus Session", "Benchmark API gateway rate-limiter under burst traffic", "Work"),
            ActivityLogEntry("act_4", nowMillis - 7200_000L, today, 10, ActivityActionType.TASK_COMPLETED, "Completed P1 Task", "Benchmark API gateway rate-limiter under burst traffic", "Work"),
            ActivityLogEntry("act_5", nowMillis - 7000_000L, today, 10, ActivityActionType.HABIT_CHECKED, "Checked Daily Habit", "90m Deep Work Before Checking Messages (13d streak)", "Work"),
            ActivityLogEntry("act_6", nowMillis - 5400_000L, today, 11, ActivityActionType.TIMER_STOPPED, "Logged 45m Focus Session", "Complete Raft log compaction & snapshot state machine", "Study"),
            ActivityLogEntry("act_7", nowMillis - 3600_000L, today, 12, ActivityActionType.TASK_COMPLETED, "Completed P3 Task", "Read Chapter 9 of Designing Data-Intensive Applications", "Learning"),
            ActivityLogEntry("act_8", nowMillis - 86400_000L + 3600_000L, yesterday, 21, ActivityActionType.TASK_POSTPONED, "Postponed P2 Task (2x)", "Reconcile monthly cloud infrastructure & SaaS budget", "Personal"),
            ActivityLogEntry("act_9", nowMillis - 86400_000L + 7200_000L, yesterday, 21, ActivityActionType.REVIEW_DONE, "Completed Evening Review", "Logged wins, lessons, Energy 4/5, Mood 5/5", "Journal"),
            ActivityLogEntry("act_10", nowMillis - 2 * 86400_000L, twoDaysAgo, 15, ActivityActionType.GOAL_UPDATED, "Updated Goal Milestone", "Ship Production v2 Architecture & API (75% progress)", "Work"),
            ActivityLogEntry("act_11", nowMillis - 3 * 86400_000L, threeDaysAgo, 11, ActivityActionType.NOTE_CREATED, "Created Study Note", "Raft Consensus & Log Compaction Notes", "Study")
        )

        // Add historical activity entries for GitHub-style heatmap richness
        for (d in 1..27) {
            val dayKey = DateUtils.dateKeyDaysAgo(d, nowMillis)
            val dayMillis = nowMillis - d * 86400_000L
            val eventsCount = 2 + (d % 4)
            for (e in 1..eventsCount) {
                activityLog.add(
                    ActivityLogEntry(
                        id = "hist_act_${d}_$e",
                        timestamp = dayMillis - e * 3600_000L,
                        dateKey = dayKey,
                        hourOfDay = 9 + ((d + e) % 10),
                        actionType = if (e % 2 == 0) ActivityActionType.TASK_COMPLETED else ActivityActionType.TIMER_STOPPED,
                        title = if (e % 2 == 0) "Completed Scheduled Sprint Task #$e" else "Logged 45m Deep Focus Block",
                        details = "Historical execution record on $dayKey",
                        category = histCategories[(d + e) % histCategories.size]
                    )
                )
            }
        }

        val aiReviews = listOf(
            AiJudgmentReview(
                id = "rev_1",
                timestamp = nowMillis - 86400_000L + 7500_000L,
                dateKey = yesterday,
                periodType = ReviewPeriodType.DAILY,
                strictness = CoachStrictness.HONEST,
                score = 84,
                grade = "B+",
                verdictHeadline = "Strong technical deep work, but evening admin procrastination cost you an A.",
                wins = listOf(
                    "Completed 105 focus minutes (88% of your 120m target) with 2 uninterrupted morning blocks.",
                    "Closed all P1 engineering tasks before 2:00 PM.",
                    "Maintained a 12-day streak on '90m Deep Work Before Checking Messages'."
                ),
                failures = listOf(
                    "Postponed 'Reconcile monthly cloud infrastructure & SaaS budget' for the 2nd consecutive time at 9:00 PM.",
                    "Fell 15 minutes short of your 120-minute daily focus target.",
                    "Zero tasks completed in the Personal category despite 1 overdue item."
                ),
                behaviorPatterns = listOf(
                    "Peak execution occurs between 09:00 and 12:00 (72% of your focus minutes).",
                    "Tasks in the 'Personal' category are 3.4x more likely to be postponed after 8:00 PM."
                ),
                tomorrowCommitment = "Complete the overdue cloud budget reconciliation task at 13:30 immediately after lunch before opening any code editor."
            )
        )

        val alerts = listOf(
            AppAlert(
                id = "alert_demo_1",
                timestamp = nowMillis - 1800_000L,
                alertKey = "overdue_task_6",
                title = "Overdue P2 Task (Postponed 2x)",
                message = "'Reconcile monthly cloud infrastructure & SaaS budget' was due yesterday. Stop postponing it and clear the -8pt score penalty.",
                severity = AlertSeverity.CRITICAL,
                isRead = false
            ),
            AppAlert(
                id = "alert_demo_2",
                timestamp = nowMillis - 900_000L,
                alertKey = "streak_risk_habit_3",
                title = "14-Day Habit Streak at Risk",
                message = "'Read 25 Pages of Technical / Non-Fiction' is still unchecked today. Protect your 14-day best streak!",
                severity = AlertSeverity.WARNING,
                isRead = false
            )
        )

        return ApexStateSnapshot(
            tasks = tasks,
            goals = goals,
            habits = habits,
            focusSessions = focusSessions,
            timeBlocks = timeBlocks,
            notes = notes,
            journals = journals,
            activityLog = activityLog.sortedByDescending { it.timestamp },
            aiReviews = aiReviews,
            alerts = alerts,
            settings = UserSettings(isDemoDataLoaded = true)
        )
    }
}
