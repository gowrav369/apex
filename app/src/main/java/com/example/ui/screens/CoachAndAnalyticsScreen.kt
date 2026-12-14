package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.DateUtils
import com.example.util.ProductivityCalculator
import com.example.viewmodel.AiCoachUiState

@Composable
fun AiCoachScreen(
    snapshot: ApexStateSnapshot,
    aiCoachState: AiCoachUiState,
    onChangeStrictness: (CoachStrictness) -> Unit,
    onRequestJudgment: (ReviewPeriodType) -> Unit,
    onBackToToday: () -> Unit
) {
    BackHandler(onBack = onBackToToday)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Coach Header & Strictness Selector
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Gavel, contentDescription = null, tint = ApexViolet)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Apex AI Accountability Judge (Gemini)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Computes telemetry locally & sends compact JSON to Gemini for honest judgment",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "COACH STRICTNESS LEVEL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CoachStrictness.entries.forEach { mode ->
                            FilterChip(
                                selected = snapshot.settings.strictness == mode,
                                onClick = { onChangeStrictness(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("strictness_chip_${mode.name.lowercase()}")
                            )
                        }
                    }
                    Text(
                        text = snapshot.settings.strictness.tagline,
                        style = MaterialTheme.typography.bodySmall,
                        color = ApexPrimaryLight
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    val isCoachLoading = aiCoachState is AiCoachUiState.Loading
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onRequestJudgment(ReviewPeriodType.DAILY) },
                            enabled = !isCoachLoading,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("coach_judge_day_btn")
                        ) {
                            Text("Judge My Day", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = { onRequestJudgment(ReviewPeriodType.WEEKLY) },
                            enabled = !isCoachLoading,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("coach_weekly_review_btn")
                        ) {
                            Text("Weekly Review", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = { onRequestJudgment(ReviewPeriodType.MONTHLY) },
                            enabled = !isCoachLoading,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("coach_monthly_review_btn")
                        ) {
                            Text("Monthly Review", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Loading or Error Banner
        item {
            when (aiCoachState) {
                is AiCoachUiState.Loading -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ApexPrimary.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            Text(
                                text = "Gemini AI Coach is analyzing your ${aiCoachState.periodType.label.lowercase()} telemetry…",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
                is AiCoachUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ApexAmber.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = aiCoachState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = ApexAmber,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                else -> {}
            }
        }

        // Saved Reviews History (Newest First)
        item {
            Text(
                text = "JUDGMENT & REVIEW HISTORY (${snapshot.aiReviews.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (snapshot.aiReviews.isEmpty()) {
            item {
                EmptyInlineBanner("No AI judgments yet. Choose a strictness level above and tap 'Judge My Day'.")
            }
        } else {
            items(snapshot.aiReviews, key = { it.id }) { review ->
                AiReviewVerdictCard(review = review)
            }
        }
    }
}

@Composable
private fun AiReviewVerdictCard(review: AiJudgmentReview) {
    val gradeColor = when {
        review.grade.startsWith("A") -> ApexEmerald
        review.grade.startsWith("B") -> ApexPrimaryLight
        review.grade.startsWith("C") -> ApexAmber
        else -> ApexRose
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, gradeColor.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${review.periodType.label.uppercase()} • ${review.strictness.label.uppercase()} MODE",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexViolet
                    )
                    Text(
                        text = DateUtils.formatTimestampDateTime(review.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = gradeColor.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = "Grade ${review.grade} (${review.score}/100)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = gradeColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Text(
                text = review.verdictHeadline,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            // 3 Wins
            Text("3 WINS (DATA-VERIFIED)", style = MaterialTheme.typography.labelSmall, color = ApexEmerald)
            review.wins.forEach { win ->
                Text("✓ $win", style = MaterialTheme.typography.bodySmall)
            }

            // 3 Failures
            Text("3 FAILURES & GAPS (EVIDENCE)", style = MaterialTheme.typography.labelSmall, color = ApexRose)
            review.failures.forEach { fail ->
                Text("✗ $fail", style = MaterialTheme.typography.bodySmall)
            }

            // Behavior Patterns
            Text("BEHAVIOR PATTERNS DETECTED", style = MaterialTheme.typography.labelSmall, color = ApexSecondary)
            review.behaviorPatterns.forEach { pat ->
                Text("• $pat", style = MaterialTheme.typography.bodySmall)
            }

            // Concrete Commitment for Tomorrow
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ApexPrimary.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "TOMORROW'S MANDATORY COMMITMENT",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexPrimaryLight
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = review.tomorrowCommitment,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun AnalyticsScreen(
    snapshot: ApexStateSnapshot,
    todayKey: String,
    onBackToToday: () -> Unit
) {
    BackHandler(onBack = onBackToToday)

    var isMonthly by remember { mutableStateOf(false) }
    val summary = remember(snapshot, isMonthly, todayKey) {
        ProductivityCalculator.computeAnalytics(isMonthly = isMonthly, snapshot = snapshot)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Weekly / Monthly Toggle Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Performance Analytics",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${summary.periodLabel} vs Previous Period",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !isMonthly,
                        onClick = { isMonthly = false },
                        label = { Text("Weekly (7d)") },
                        modifier = Modifier.testTag("analytics_weekly_toggle")
                    )
                    FilterChip(
                        selected = isMonthly,
                        onClick = { isMonthly = true },
                        label = { Text("Monthly (30d)") },
                        modifier = Modifier.testTag("analytics_monthly_toggle")
                    )
                }
            }
        }

        // 6 KPI Cards in 2x3 Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiStatCard(
                        title = "AVG SCORE",
                        value = "${summary.avgScore}/100",
                        deltaText = formatDelta(summary.scoreDeltaPercent),
                        positive = summary.scoreDeltaPercent >= 0,
                        modifier = Modifier.weight(1f)
                    )
                    KpiStatCard(
                        title = "TASKS DONE",
                        value = "${summary.tasksCompleted}",
                        deltaText = formatDelta(summary.tasksDeltaPercent),
                        positive = summary.tasksDeltaPercent >= 0,
                        modifier = Modifier.weight(1f)
                    )
                    KpiStatCard(
                        title = "COMPLETION",
                        value = "${summary.completionRate}%",
                        deltaText = "vs ${summary.prevCompletionRate}%",
                        positive = summary.completionRate >= summary.prevCompletionRate,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiStatCard(
                        title = "FOCUS HOURS",
                        value = "${summary.focusHours}h",
                        deltaText = formatDelta(summary.focusDeltaPercent),
                        positive = summary.focusDeltaPercent >= 0,
                        modifier = Modifier.weight(1f)
                    )
                    KpiStatCard(
                        title = "BEST STREAK",
                        value = "${summary.bestStreak}d",
                        deltaText = "Active",
                        positive = true,
                        modifier = Modifier.weight(1f)
                    )
                    KpiStatCard(
                        title = "POSTPONED",
                        value = "${summary.postponedCount}x",
                        deltaText = "vs ${summary.prevPostponedCount}x",
                        positive = summary.postponedCount <= summary.prevPostponedCount,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Insight Cards (Best Day, Worst Day, Biggest Time-Waster, Procrastination Rate)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("BEHAVIORAL INSIGHTS", style = MaterialTheme.typography.labelMedium, color = ApexPrimaryLight)
                    InsightRow("🏆 Best Day", summary.bestDayLabel, ApexEmerald)
                    InsightRow("⚠️ Worst Day", summary.worstDayLabel, ApexAmber)
                    InsightRow("⏳ Most Postponed Category", summary.biggestTimeWasterCategory, ApexRose)
                    InsightRow("📉 Procrastination Rate", "${summary.procrastinationRate}% of scheduled tasks delayed", ApexSecondary)
                }
            }
        }

        // Chart 1: Productivity Score Trend (Line Chart)
        item {
            ChartContainerCard(title = "PRODUCTIVITY SCORE TREND (LINE)") {
                LineAreaChartView(data = summary.dailyScores, lineColor = ApexPrimary, fillArea = false)
            }
        }

        // Chart 2: Tasks Done Per Day (Bar Chart)
        item {
            ChartContainerCard(title = "TASKS COMPLETED PER DAY (BAR)") {
                BarChartView(data = summary.dailyTasksDone, barColor = ApexEmerald)
            }
        }

        // Chart 3: Focus Minutes Trend (Area Chart)
        item {
            ChartContainerCard(title = "FOCUS MINUTES PER DAY (AREA)") {
                LineAreaChartView(data = summary.dailyFocusMinutes, lineColor = ApexSecondary, fillArea = true)
            }
        }

        // Chart 4: Time Per Category (Donut Chart)
        item {
            ChartContainerCard(title = "TIME PER CATEGORY (DONUT)") {
                CategoryDonutChart(categoryMinutes = summary.categoryMinutes)
            }
        }

        // Chart 5: GitHub-Style 28-Day Activity Heatmap
        item {
            ChartContainerCard(title = "28-DAY WORKSPACE ACTIVITY HEATMAP") {
                ActivityHeatmapGrid(heatmapCounts = summary.heatmapCounts)
            }
        }

        // Chart 6: Most Productive Hours of the Day
        item {
            val hourlyList = remember(summary.hourlyProductivity) {
                listOf(8, 10, 12, 14, 16, 18, 20, 22).map { h ->
                    val v = (summary.hourlyProductivity[h] ?: 0) + (summary.hourlyProductivity[h + 1] ?: 0)
                    "${h}h" to v
                }
            }
            ChartContainerCard(title = "MOST PRODUCTIVE HOURS OF THE DAY") {
                BarChartView(data = hourlyList, barColor = ApexViolet)
            }
        }
    }
}

private fun formatDelta(delta: Int): String = if (delta >= 0) "+$delta%" else "$delta%"

@Composable
private fun KpiStatCard(
    title: String,
    value: String,
    deltaText: String,
    positive: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = deltaText,
                style = MaterialTheme.typography.labelSmall,
                color = if (positive) ApexEmerald else ApexRose
            )
        }
    }
}

@Composable
private fun InsightRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ChartContainerCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}
