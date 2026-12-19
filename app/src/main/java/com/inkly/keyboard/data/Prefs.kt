package com.inkly.keyboard.data

import android.content.Context
import androidx.core.content.edit

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("inkly", Context.MODE_PRIVATE)

    var statsEnabled: Boolean
        get() = sp.getBoolean(KEY_STATS_ENABLED, true)
        set(value) = sp.edit { putBoolean(KEY_STATS_ENABLED, value) }

    var language: String
        get() = sp.getString(KEY_LANGUAGE, null) ?: "ru"
        set(value) = sp.edit { putString(KEY_LANGUAGE, value) }

    private companion object {
        const val KEY_STATS_ENABLED = "stats_enabled"
        const val KEY_LANGUAGE = "language"
    }
}
