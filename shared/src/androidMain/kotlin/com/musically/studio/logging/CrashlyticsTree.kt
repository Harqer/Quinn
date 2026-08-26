package com.musically.studio.logging

import android.util.Log
import timber.log.Timber

/**
 * Timber logging tree that routes WARN / ERROR / ASSERT priority logs to logcat
 * with structured context (userId, custom keys) included in each line.
 *
 * Replace the android.util.Log calls here with your chosen crash reporting SDK
 * (e.g. Sentry, Supabase Postgres /logs table) when it is available.
 */
class CrashlyticsTree : Timber.Tree() {
    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        if (priority == Log.VERBOSE || priority == Log.DEBUG || priority == Log.INFO) {
            return
        }

        val priorityStr = when (priority) {
            Log.WARN   -> "WARN"
            Log.ERROR  -> "ERROR"
            Log.ASSERT -> "ASSERT"
            else       -> "UNKNOWN"
        }

        val contextStr = buildString {
            val uid = currentUserId
            if (!uid.isNullOrBlank()) append("[uid=$uid] ")
            if (customKeys.isNotEmpty()) append(customKeys.entries.joinToString(" ") { "[${it.key}=${it.value}]" } + " ")
        }

        val logTag = tag ?: "App"
        val logMessage = "[$priorityStr] $contextStr$message"

        // Write to logcat — swap this out for your crash reporting SDK call when ready.
        Log.println(priority, logTag, logMessage)
        if (t != null) {
            Log.e(logTag, "Exception:", t)
        }
    }

    companion object {
        @Volatile private var currentUserId: String? = null
        private val customKeys = mutableMapOf<String, String>()

        fun setUserId(userId: String) {
            currentUserId = userId.takeIf { it.isNotBlank() }
        }

        fun setCustomKey(key: String, value: String) {
            if (value.isBlank()) {
                customKeys.remove(key)
            } else {
                customKeys[key] = value
            }
        }
    }
}
