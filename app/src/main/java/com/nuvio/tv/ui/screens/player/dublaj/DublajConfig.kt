package com.nuvio.tv.ui.screens.player.dublaj

import android.content.Context
import android.content.SharedPreferences

/**
 * Dublaj ayarları: SharedPreferences "dublaj".
 *
 * Debug derlemede adb ile yazılabilir:
 *   adb shell run-as com.nuvio.tv sh -c "mkdir -p shared_prefs; cat > shared_prefs/dublaj.xml <<'EOF'
 *   <?xml version='1.0' encoding='utf-8' standalone='yes' ?>
 *   <map>
 *     <string name=\"api_key\">AQ....</string>
 *     <boolean name=\"enabled\" value=\"true\" />
 *   </map>
 *   EOF"
 */
object DublajConfig {
    private const val PREFS = "dublaj"
    const val KEY_API_KEY = "api_key"
    const val KEY_ENABLED = "enabled"
    const val KEY_MODEL = "model"
    const val DEFAULT_MODEL = "gemini-4-live-translate"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun apiKey(context: Context): String =
        prefs(context).getString(KEY_API_KEY, "").orEmpty().trim()

    fun enabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, true) && apiKey(context).isNotEmpty()

    fun model(context: Context): String =
        prefs(context).getString(KEY_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL
}
