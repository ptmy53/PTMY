package com.nuvio.tv.core.tmdb

import android.util.Log
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.data.local.TmdbSettingsDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TmdbApiKeyProvider @Inject constructor(
    private val tmdbSettingsDataStore: TmdbSettingsDataStore
) {
    companion object {
        private const val TAG = "TmdbApiKey"

        /**
         * Default app-level TMDB v3 API key used when neither the user's saved key nor the
         * build-time key (local.properties) is present or the saved key is rejected by TMDB.
         * Same default key the Nuvio Mobile app ships with, so plugins that resolve titles
         * through the TMDB API work out of the box. A valid key saved in Settings (or
         * BuildConfig.TMDB_API_KEY) always takes priority.
         */
        const val DEFAULT_TMDB_API_KEY = "01926d2187b6a5d861eefc750e9df3e3"
        private const val TMDB_VALIDATE_URL = "https://api.themoviedb.org/3/configuration?api_key="
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()

    private val validationCache = ConcurrentHashMap<String, Boolean>()

    @Volatile
    private var resolvedBase: String? = null

    @Volatile
    private var resolvedKey: String? = null

    private fun configuredKey(rawUserKey: String): String {
        val user = rawUserKey.trim()
        if (user.isNotBlank()) return user
        val build = BuildConfig.TMDB_API_KEY.trim()
        if (build.isNotBlank()) return build
        return DEFAULT_TMDB_API_KEY
    }

    /** null = could not check (network error / other status), treated as usable. */
    private fun checkKey(key: String): Boolean? {
        validationCache[key]?.let { return it }
        return try {
            val request = Request.Builder().url(TMDB_VALIDATE_URL + key).get().build()
            client.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> { validationCache[key] = true; true }
                    response.code == 401 || response.code == 403 -> { validationCache[key] = false; false }
                    else -> null
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getApiKey(): String {
        val base = configuredKey(tmdbSettingsDataStore.settings.first().apiKey)
        if (base == resolvedBase) resolvedKey?.let { return it }
        val valid = withContext(Dispatchers.IO) { checkKey(base) }
        val result = if (valid == false && base != DEFAULT_TMDB_API_KEY) {
            DEFAULT_TMDB_API_KEY
        } else {
            base
        }
        if (valid == false && base != DEFAULT_TMDB_API_KEY) {
            Log.w(TAG, "Saved TMDB API key was rejected by TMDB (401); using default key")
        } else {
            Log.w(TAG, "TMDB API key ready: source=${if (base == DEFAULT_TMDB_API_KEY) "default" else "user/build"} valid=${valid ?: "unchecked"}")
        }
        resolvedBase = base
        resolvedKey = result
        return result
    }

    fun getApiKeyBlocking(): String {
        val base = configuredKey(tmdbSettingsDataStore.settings.value.apiKey)
        if (base == resolvedBase) resolvedKey?.let { return it }
        return base
    }
}
