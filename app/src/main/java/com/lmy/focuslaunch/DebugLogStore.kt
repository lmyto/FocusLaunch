package com.lmy.focuslaunch

import android.content.Context
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DebugLogStore {
    private const val PREFS_NAME = "focus_launch_debug"
    private const val KEY_LOGS = "event_logs"
    private const val MAX_LINES = 300
    private const val LOG_TAG = "FocusLaunchDebug"

    @Synchronized
    fun append(context: Context, message: String) {
        val timestamp = SimpleDateFormat(
            "HH:mm:ss.SSS",
            Locale.getDefault(),
        ).format(Date())
        val newLine = "$timestamp $message"
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lines = preferences.getString(KEY_LOGS, "")
            .orEmpty()
            .lineSequence()
            .filter { line -> line.isNotBlank() }
            .toMutableList()

        lines += newLine
        preferences.edit()
            .putString(KEY_LOGS, lines.takeLast(MAX_LINES).joinToString("\n"))
            .apply()
        Log.d(LOG_TAG, newLine)
    }

    fun read(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LOGS, "")
            .orEmpty()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_LOGS)
            .apply()
    }
}
