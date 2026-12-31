package com.shubhan.convia.core

import android.content.Context

/**
 * Manages paused transfer sessions and application preferences.
 */
object SessionStore {
    private const val PREFS = "convia_session"
    private const val K_PAUSED = "paused"
    private const val K_IP = "ip"
    private const val K_PORT = "port"
    private const val K_SESSION = "session"

    private const val K_ONBOARDING_COMPLETED = "onboarding_completed"
    private const val K_THEME_MODE = "theme_mode" // 0: System, 1: Light, 2: Dark
    private const val K_DYNAMIC_COLOR = "dynamic_color"
    private const val K_DURATION_HOURS = "duration_hours"

    data class PausedSession(val ip: String, val port: Int, val sessionId: String)

    fun savePaused(context: Context, ip: String, port: Int, sessionId: String) {
        prefs(context).edit()
            .putBoolean(K_PAUSED, true)
            .putString(K_IP, ip)
            .putInt(K_PORT, port)
            .putString(K_SESSION, sessionId)
            .apply()
    }

    fun loadPaused(context: Context): PausedSession? {
        val p = prefs(context)
        if (!p.getBoolean(K_PAUSED, false)) return null
        val ip = p.getString(K_IP, null) ?: return null
        val session = p.getString(K_SESSION, null) ?: return null
        val port = p.getInt(K_PORT, 0)
        if (port <= 0) return null
        return PausedSession(ip, port, session)
    }

    fun isPaused(context: Context): Boolean = loadPaused(context) != null

    fun clear(context: Context) {
        prefs(context).edit()
            .remove(K_PAUSED)
            .remove(K_IP)
            .remove(K_PORT)
            .remove(K_SESSION)
            .apply()
    }

    // Onboarding Preference
    fun isOnboardingCompleted(context: Context): Boolean =
        prefs(context).getBoolean(K_ONBOARDING_COMPLETED, false)

    fun setOnboardingCompleted(context: Context, completed: Boolean) {
        prefs(context).edit().putBoolean(K_ONBOARDING_COMPLETED, completed).apply()
    }

    // Theme Mode Preference
    fun getThemeMode(context: Context): Int =
        prefs(context).getInt(K_THEME_MODE, 0)

    fun setThemeMode(context: Context, mode: Int) {
        prefs(context).edit().putInt(K_THEME_MODE, mode).apply()
    }

    // Dynamic Color Preference
    fun getUseDynamicColor(context: Context): Boolean =
        prefs(context).getBoolean(K_DYNAMIC_COLOR, false)

    fun setUseDynamicColor(context: Context, useDynamic: Boolean) {
        prefs(context).edit().putBoolean(K_DYNAMIC_COLOR, useDynamic).apply()
    }

    // Session Duration Preference
    fun getSessionDurationHours(context: Context): Int =
        prefs(context).getInt(K_DURATION_HOURS, 6)

    fun setSessionDurationHours(context: Context, hours: Int) {
        prefs(context).edit().putInt(K_DURATION_HOURS, hours).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
