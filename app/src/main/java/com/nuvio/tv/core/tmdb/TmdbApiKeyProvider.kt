package com.nuvio.tv.core.tmdb

import com.nuvio.tv.BuildConfig
import com.nuvio.tv.data.local.TmdbSettingsDataStore
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TmdbApiKeyProvider @Inject constructor(
    private val tmdbSettingsDataStore: TmdbSettingsDataStore
) {
    suspend fun getApiKey(): String {
        val userKey = tmdbSettingsDataStore.settings.first().apiKey.trim()
        return userKey.ifBlank { BuildConfig.TMDB_API_KEY }
    }

    fun getApiKeyBlocking(): String {
        val userKey = tmdbSettingsDataStore.settings.value.apiKey.trim()
        return userKey.ifBlank { BuildConfig.TMDB_API_KEY }
    }
}
