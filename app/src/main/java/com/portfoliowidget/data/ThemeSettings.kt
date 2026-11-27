package com.portfoliowidget.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("Как в системе"),
    LIGHT("Светлая"),
    DARK("Тёмная"),
}

/** The app/widget theme chosen in the app. Shared by the activity and the widget. */
object ThemeSettings {
    private const val PREFS = "settings"
    private const val KEY = "theme_mode"
    private val state = MutableStateFlow<ThemeMode?>(null)

    fun get(context: Context): ThemeMode {
        state.value?.let { return it }
        val stored = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null)
        val mode = ThemeMode.entries.firstOrNull { it.name == stored } ?: ThemeMode.SYSTEM
        state.value = mode
        return mode
    }

    fun flow(context: Context): StateFlow<ThemeMode?> {
        get(context)
        return state.asStateFlow()
    }

    fun set(context: Context, mode: ThemeMode) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, mode.name).apply()
        state.value = mode
    }
}
