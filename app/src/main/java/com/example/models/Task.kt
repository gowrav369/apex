package com.example.models

import android.content.Context
import android.content.SharedPreferences
import com.example.model.ApexTask
import com.example.model.RecurrenceRule
import com.example.model.Subtask
import com.example.model.TaskPriority
import com.example.model.TaskStatus
import com.example.util.DateUtils
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import java.util.UUID

typealias Priority = TaskPriority
typealias Status = TaskStatus

/**
 * Task data class representing a productivity task in Apex with title,
 * priority (P1-P4), category, dueDate, subtasks, and status.
 */
data class Task(
    val id: String = "task_${UUID.randomUUID().toString().take(8)}",
    val title: String,
    val priority: TaskPriority = TaskPriority.P2,
    val category: String = "Work",
    val dueDate: String = "",
    val subtasks: List<Subtask> = emptyList(),
    val status: TaskStatus = TaskStatus.TODO,
    val notes: String = "",
    val dueTime: String = "17:00",
    val estimatedMinutes: Int = 30,
    val recurrence: RecurrenceRule = RecurrenceRule.NONE,
    val isTopPriority: Boolean = false,
    val linkedGoalId: String? = null,
    val postponedCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
) {
    /**
     * Convenience constructor with the 6 core fields in order:
     * title, priority (P1-P4), category, dueDate, subtasks, and status.
     */
    constructor(
        title: String,
        priority: TaskPriority,
        category: String,
        dueDate: String,
        subtasks: List<Subtask> = emptyList(),
        status: TaskStatus = TaskStatus.TODO
    ) : this(
        id = "task_${UUID.randomUUID().toString().take(8)}",
        title = title,
        priority = priority,
        category = category,
        dueDate = dueDate,
        subtasks = subtasks,
        status = status
    )

    fun toApexTask(): ApexTask = ApexTask(
        id = id,
        title = title,
        notes = notes,
        priority = priority,
        category = category,
        dueDate = dueDate,
        dueTime = dueTime,
        estimatedMinutes = estimatedMinutes,
        subtasks = subtasks,
        recurrence = recurrence,
        status = status,
        isTopPriority = isTopPriority,
        linkedGoalId = linkedGoalId,
        postponedCount = postponedCount,
        createdAt = createdAt,
        completedAt = completedAt
    )

    companion object {
        @Suppress("USELESS_ELVIS")
        fun fromApexTask(apexTask: ApexTask): Task = sanitize(
            Task(
                id = (apexTask.id as String?).orEmpty(),
                title = (apexTask.title as String?).orEmpty(),
                priority = (apexTask.priority as TaskPriority?) ?: TaskPriority.P2,
                category = (apexTask.category as String?).orEmpty(),
                dueDate = (apexTask.dueDate as String?).orEmpty(),
                subtasks = (apexTask.subtasks as List<Subtask>?) ?: emptyList(),
                status = (apexTask.status as TaskStatus?) ?: TaskStatus.TODO,
                notes = (apexTask.notes as String?).orEmpty(),
                dueTime = (apexTask.dueTime as String?).orEmpty(),
                estimatedMinutes = apexTask.estimatedMinutes,
                recurrence = (apexTask.recurrence as RecurrenceRule?) ?: RecurrenceRule.NONE,
                isTopPriority = apexTask.isTopPriority,
                linkedGoalId = apexTask.linkedGoalId,
                postponedCount = apexTask.postponedCount,
                createdAt = apexTask.createdAt,
                completedAt = apexTask.completedAt
            )
        )

        /**
         * Defensively sanitizes a Gson-deserialized [Task] so omitted JSON fields
         * can never leave null values in non-null Kotlin properties.
         */
        @Suppress("USELESS_ELVIS")
        fun sanitize(raw: Task): Task {
            val safeId = (raw.id as String?).takeUnless { it.isNullOrBlank() }
                ?: "task_${UUID.randomUUID().toString().take(8)}"
            val safeTitle = (raw.title as String?)?.trim().orEmpty().ifBlank { "Untitled Task" }
            val safePriority = (raw.priority as TaskPriority?) ?: TaskPriority.P2
            val safeCategory = (raw.category as String?)?.trim().orEmpty().ifBlank { "Work" }
            val safeDueDate = DateUtils.normalizeDateKey(raw.dueDate as String?)
            val safeDueTime = DateUtils.normalizeTimeString(raw.dueTime as String?)
            val safeSubtasks = (raw.subtasks as List<Subtask>?)?.mapNotNull { sub ->
                if (sub == null) null else Subtask(
                    id = (sub.id as String?).takeUnless { it.isNullOrBlank() } ?: "st_${UUID.randomUUID().toString().take(6)}",
                    title = (sub.title as String?).orEmpty(),
                    isDone = sub.isDone
                )
            } ?: emptyList()
            val safeStatus = (raw.status as TaskStatus?) ?: TaskStatus.TODO
            val safeNotes = (raw.notes as String?).orEmpty()
            val safeRecurrence = (raw.recurrence as RecurrenceRule?) ?: RecurrenceRule.NONE
            return Task(
                id = safeId,
                title = safeTitle,
                priority = safePriority,
                category = safeCategory,
                dueDate = safeDueDate,
                subtasks = safeSubtasks,
                status = safeStatus,
                notes = safeNotes,
                dueTime = safeDueTime,
                estimatedMinutes = raw.estimatedMinutes.coerceAtLeast(5),
                recurrence = safeRecurrence,
                isTopPriority = raw.isTopPriority,
                linkedGoalId = raw.linkedGoalId,
                postponedCount = raw.postponedCount.coerceAtLeast(0),
                createdAt = if (raw.createdAt > 0L) raw.createdAt else System.currentTimeMillis(),
                completedAt = raw.completedAt
            )
        }
    }
}

/**
 * Repository handling LocalStorage (SharedPreferences) persistence for [Task] items
 * using [Gson] for JSON serialization and deserialization.
 */
class TaskLocalStorageRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val gson: Gson = GsonBuilder()
        .setPrettyPrinting()
        .create()

    private val taskListType = object : TypeToken<List<Task>>() {}.type

    fun getAllTasks(): List<Task> {
        val rawJson = prefs.getString(KEY_TASKS_JSON, null)
        if (rawJson.isNullOrBlank()) return emptyList()
        return try {
            val parsed = gson.fromJson<List<Task>?>(rawJson, taskListType) ?: emptyList()
            parsed.filterNotNull().map { Task.sanitize(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveTasks(tasks: List<Task>) {
        val sanitized = tasks.map { Task.sanitize(it) }
        val json = gson.toJson(sanitized, taskListType)
        prefs.edit().putString(KEY_TASKS_JSON, json).apply()
    }

    fun upsertTask(task: Task): List<Task> {
        val safeTask = Task.sanitize(task)
        val current = getAllTasks().toMutableList()
        val index = current.indexOfFirst { it.id == safeTask.id }
        if (index >= 0) {
            current[index] = safeTask
        } else {
            current.add(0, safeTask)
        }
        saveTasks(current)
        return current
    }

    fun updateTaskStatus(taskId: String, newStatus: TaskStatus): List<Task> {
        val now = System.currentTimeMillis()
        val todayKey = DateUtils.todayKey(now)
        val updated = getAllTasks().map { task ->
            if (task.id == taskId) {
                val isPostponing = newStatus == TaskStatus.POSTPONED && task.status != TaskStatus.POSTPONED
                val nextDue = if (isPostponing) {
                    val base = if (task.dueDate >= todayKey) task.dueDate else todayKey
                    DateUtils.dateKeyDaysAfter(base, 1)
                } else task.dueDate
                task.copy(
                    status = newStatus,
                    dueDate = nextDue,
                    postponedCount = if (isPostponing) task.postponedCount + 1 else task.postponedCount,
                    completedAt = if (newStatus == TaskStatus.DONE) now else null
                )
            } else {
                task
            }
        }
        saveTasks(updated)
        return updated
    }

    fun toggleSubtask(taskId: String, subtaskId: String): List<Task> {
        val updated = getAllTasks().map { task ->
            if (task.id == taskId) {
                val updatedSubtasks = task.subtasks.map { sub ->
                    if (sub.id == subtaskId) sub.copy(isDone = !sub.isDone) else sub
                }
                task.copy(subtasks = updatedSubtasks)
            } else {
                task
            }
        }
        saveTasks(updated)
        return updated
    }

    fun deleteTask(taskId: String): List<Task> {
        val updated = getAllTasks().filterNot { it.id == taskId }
        saveTasks(updated)
        return updated
    }

    fun exportTasksJson(): String {
        return gson.toJson(getAllTasks(), taskListType)
    }

    fun importTasksJson(json: String): Result<List<Task>> {
        return try {
            val parsed: List<Task>? = gson.fromJson(json, taskListType)
            if (parsed == null) {
                return Result.failure(IllegalArgumentException("Invalid task JSON payload"))
            }
            val sanitized = parsed.filterNotNull().map { Task.sanitize(it) }
            saveTasks(sanitized)
            Result.success(sanitized)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun clearTasks() {
        prefs.edit().remove(KEY_TASKS_JSON).apply()
    }

    companion object {
        private const val PREFS_NAME = "apex_tasks_local_storage"
        private const val KEY_TASKS_JSON = "apex_tasks_gson_list"
    }
}
