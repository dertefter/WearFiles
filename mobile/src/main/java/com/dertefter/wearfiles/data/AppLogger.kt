package com.dertefter.wearfiles.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LogEntry(
    val timestamp: String,
    val message: String
)

class AppLogger(context: Context) {
    companion object {
        private val Context.logsDataStore by preferencesDataStore(name = "app_logs")
        private val LOGS_KEY = stringPreferencesKey("logs_list")
        private val gson = Gson()
    }

    private val dataStore = context.logsDataStore

    suspend fun log(message: String) {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val timestamp = dateFormat.format(Date())
        val entry = LogEntry(timestamp, message)

        dataStore.edit { prefs ->
            val currentJson = prefs[LOGS_KEY]
            val currentList = decode(currentJson).toMutableList()
            currentList.add(0, entry)
            if (currentList.size > 500) {
                currentList.subList(500, currentList.size).clear()
            }
            prefs[LOGS_KEY] = gson.toJson(currentList)
        }
    }

    suspend fun clearLogs() {
        dataStore.edit { prefs ->
            prefs.remove(LOGS_KEY)
        }
    }

    val logsFlow: Flow<List<LogEntry>> = dataStore.data.map { prefs ->
        decode(prefs[LOGS_KEY])
    }

    private fun decode(json: String?): List<LogEntry> {
        if (json.isNullOrEmpty()) return emptyList()
        return try {
            val type = object : TypeToken<List<LogEntry>>() {}.type
            gson.fromJson(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }
}
