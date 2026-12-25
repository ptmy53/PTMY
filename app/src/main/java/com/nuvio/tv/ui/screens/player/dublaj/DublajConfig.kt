package com.nuvio.tv.ui.screens.player.dublaj

import android.content.Context
import android.content.SharedPreferences

/** Gemini API anahtarı depolama (altyazı çevirisi için). */
object DublajConfig {
    private const val PREFS = "dublaj"
    const val KEY_API_KEY = "api_key"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun apiKey(context: Context): String =
        prefs(context).getString(KEY_API_KEY, "").orEmpty().trim()

    fun save(context: Context, key: String, value: String) {
        prefs(context).edit().putString(key, value).apply()
    }
}
