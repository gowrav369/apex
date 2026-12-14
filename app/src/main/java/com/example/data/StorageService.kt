package com.example.data

import android.content.Context
import android.util.Log
import com.example.model.ApexStateSnapshot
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
            val snapshot = gson.fromJson(rawJson, ApexStateSnapshot::class.java)
                ?: DemoDataGenerator.generateRealisticDemoSnapshot()
            val repoTasks = taskRepository.getAllTasks()
            if (repoTasks.isNotEmpty()) {
                snapshot.copy(tasks = repoTasks.map { it.toApexTask() })
            } else {
                taskRepository.saveTasks(snapshot.tasks.map { Task.fromApexTask(it) })
                snapshot
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse stored snapshot, loading fresh demo snapshot", e)
            DemoDataGenerator.generateRealisticDemoSnapshot()
        }
    }

    fun saveSnapshot(snapshot: ApexStateSnapshot) {
        try {
            taskRepository.saveTasks(snapshot.tasks.map { Task.fromApexTask(it) })
            val json = gson.toJson(snapshot)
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
            gson.toJson(snapshot)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export snapshot to JSON", e)
            "{}"
        }
    }

    fun importFromJson(jsonString: String): Result<ApexStateSnapshot> {
        return try {
            val parsed = gson.fromJson(jsonString.trim(), ApexStateSnapshot::class.java)
                ?: return Result.failure(IllegalArgumentException("Invalid or empty backup JSON."))
            saveSnapshot(parsed)
            Result.success(parsed)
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
    }
}
