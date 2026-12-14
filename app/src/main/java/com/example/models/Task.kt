package com.example.models

import android.content.Context
import android.content.SharedPreferences
import com.example.model.ApexTask
import com.example.model.RecurrenceRule
import com.example.model.Subtask
import com.example.model.TaskPriority
import com.example.model.TaskStatus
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
        fun fromApexTask(apexTask: ApexTask): Task = Task(
            id = apexTask.id,
            title = apexTask.title,
            priority = apexTask.priority,
            category = apexTask.category,
            dueDate = apexTask.dueDate,
            subtasks = apexTask.subtasks,
            status = apexTask.status,
            notes = apexTask.notes,
            dueTime = apexTask.dueTime,
            estimatedMinutes = apexTask.estimatedMinutes,
            recurrence = apexTask.recurrence,
            isTopPriority = apexTask.isTopPriority,
            linkedGoalId = apexTask.linkedGoalId,
            postponedCount = apexTask.postponedCount,
            createdAt = apexTask.createdAt,
            completedAt = apexTask.completedAt
        )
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
            gson.fromJson<List<Task>>(rawJson, taskListType) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveTasks(tasks: List<Task>) {
        val json = gson.toJson(tasks, taskListType)
        prefs.edit().putString(KEY_TASKS_JSON, json).apply()
    }

    fun upsertTask(task: Task): List<Task> {
        val current = getAllTasks().toMutableList()
        val index = current.indexOfFirst { it.id == task.id }
        if (index >= 0) {
            current[index] = task
        } else {
            current.add(0, task)
        }
        saveTasks(current)
        return current
    }

    fun updateTaskStatus(taskId: String, newStatus: TaskStatus): List<Task> {
        val now = System.currentTimeMillis()
        val updated = getAllTasks().map { task ->
            if (task.id == taskId) {
                task.copy(
                    status = newStatus,
                    postponedCount = if (newStatus == TaskStatus.POSTPONED) task.postponedCount + 1 else task.postponedCount,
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
            val parsed: List<Task> = gson.fromJson(json, taskListType)
                ?: return Result.failure(IllegalArgumentException("Invalid task JSON payload"))
            saveTasks(parsed)
            Result.success(parsed)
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
