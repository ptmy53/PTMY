package com.nuvio.tv.core.dublaj

import android.content.Context
import android.util.Log
import com.nuvio.tv.ui.screens.player.dublaj.DublajConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Yerleşik "Dublaj TV" altyazı kaynağı: OpenSubtitles v3'ten İngilizce altyazıyı alır,
 * Gemini ile Türkçeye çevirir ve yerel sunucu ([com.nuvio.tv.core.server.DublajSubtitleServer])
 * üzerinden oynatıcıya servis eder. API anahtarı APK'ya gömülmez; dublaj ayarlarındaki
 * Gemini anahtarı (SharedPreferences "dublaj") kullanılır.
 */
object DublajSubtitleTranslator {
    private const val TAG = "DublajAltyazi"
    private const val OPENSUBTITLES_BASE = "https://opensubtitles-v3.strem.io"
    private const val GEMINI_BASE = "https://generativelanguage.googleapis.com/v1beta/models"
    // Birincil model kotaya takılırsa (429) veya bulunamazsa (404) sıradaki denenir.
    private val TRANSLATE_MODELS = listOf(
        "gemini-3.5-flash",
        "gemini-3.5-flash-lite",
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite",
        "gemini-2.0-flash"
    )
    private const val CHUNK_SIZE = 40

    private const val PROMPT =
        "Sen bir altyazı çevirmenisin. Aşağıdaki İngilizce altyazı satırlarını doğal Türkçeye çevir. " +
            "Her satır 'numara|metin' biçimindedir. Yanıtında YALNIZCA aynı numaralarla " +
            "'numara|çevrilmiş metin' satırlarını ver; açıklama, boş satır veya başka bir şey yazma. " +
            "Metni kısaltma, satır numaralarını değiştirme."

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, CompletableDeferred<String?>>()

    /** Kotaya takılan modeli atlamak için: şu an kullanılan model indeksi. */
    @Volatile
    private var modelIndex = 0

    private data class Cue(val index: Int, val time: String, val text: String)

    private sealed interface GeminiResult {
        data class Ok(val text: String) : GeminiResult
        /** 429: quota/rate limit. Tried only briefly so the next model can be used right away. */
        data object RateLimited : GeminiResult
        data object Failed : GeminiResult
    }

    fun isConfigured(context: Context): Boolean = DublajConfig.apiKey(context).isNotBlank()

    fun cacheDir(context: Context): File = File(context.filesDir, "dublaj_subs").apply { mkdirs() }

    private fun cacheFile(context: Context, key: String): File = File(cacheDir(context), "$key.srt")

    fun keyFor(type: String, id: String, videoId: String?): String =
        ("v2-${videoId ?: id}-$type").replace(Regex("[^A-Za-z0-9._-]"), "_")

    /**
     * Çeviriyi arka planda başlatır (önbellekte varsa hemen döner) ve anahtarı döndürür.
     * Anahtar, yerel sunucudaki SRT adresinde kullanılır.
     */
    fun prepare(context: Context, type: String, id: String, videoId: String?, sourceUrl: String? = null): String {
        val key = keyFor(type, id, videoId)
        val file = cacheFile(context, key)
        if (file.exists() && file.length() > 0) return key
        if (jobs.containsKey(key)) return key
        val deferred = CompletableDeferred<String?>()
        if (jobs.putIfAbsent(key, deferred) != null) return key
        scope.launch {
            try {
                val srt = translateSubtitle(context.applicationContext, type, id, videoId, sourceUrl)
                if (!srt.isNullOrBlank()) {
                    file.writeText(srt)
                    deferred.complete(srt)
                } else {
                    deferred.complete(null)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Çeviri hatası: ${t.message}")
                deferred.complete(null)
            }
        }
        return key
    }

    /** Çevrilmiş SRT'yi döndürür; hazır değilse en fazla [timeoutMs] bekler. */
    suspend fun awaitSrt(context: Context, key: String, timeoutMs: Long): String? {
        cacheFile(context, key).takeIf { it.exists() && it.length() > 0 }?.let { return it.readText() }
        val deferred = jobs[key] ?: return null
        return withTimeoutOrNull(timeoutMs) { deferred.await() }
    }

    private fun translateSubtitle(
        context: Context,
        type: String,
        id: String,
        videoId: String?,
        preferredSourceUrl: String?
    ): String? {
        val apiKey = DublajConfig.apiKey(context)
        if (apiKey.isBlank()) return null
        val sourceUrl = preferredSourceUrl?.takeIf { it.isNotBlank() }
            ?: findOpenSubtitlesUrl(type, id, videoId)
            ?: return null

        val srt = httpGet(sourceUrl) ?: return null
        val cues = parseSrt(srt)
        if (cues.isEmpty()) return null
        Log.i(TAG, "Altyazı bulundu: ${cues.size} satır çevrilecek")

        val translated = HashMap<Int, String>()
        var done = 0
        for (chunk in cues.chunked(CHUNK_SIZE)) {
            // Bir parça bile çevrilemezse yarım/İngilizce altyazıyı önbelleğe yazmayız.
            val result = translateChunk(chunk, apiKey) ?: return null
            translated.putAll(result)
            done += chunk.size
            Log.i(TAG, "Çeviri ilerlemesi: $done/${cues.size}")
        }

        return buildString {
            for (cue in cues) {
                append(cue.index).append('\n')
                append(cue.time).append('\n')
                append(translated[cue.index] ?: cue.text).append('\n')
                append('\n')
            }
        }
    }

    private fun translateChunk(chunk: List<Cue>, apiKey: String): Map<Int, String>? {
        val numbered = chunk.joinToString("\n") { cue ->
            "${cue.index}|${cue.text.replace('\n', ' ').trim()}"
        }
        val prompt = "$PROMPT\n\n$numbered"
        // Up to two passes: after all models answer 429, wait briefly once and retry.
        for (pass in 0 until 2) {
            var anyRateLimited = false
            for (i in modelIndex until TRANSLATE_MODELS.size) {
                val model = TRANSLATE_MODELS[i]
                when (val res = callGemini(model, prompt, apiKey)) {
                    is GeminiResult.Ok -> {
                        val result = parseTranslatedLines(res.text)
                        if (result.isNotEmpty()) {
                            if (i != modelIndex) modelIndex = i
                            return result
                        }
                    }
                    GeminiResult.RateLimited -> anyRateLimited = true
                    GeminiResult.Failed -> Unit
                }
            }
            if (!anyRateLimited) return null
            if (pass == 0) {
                Log.w(TAG, "Tüm Gemini modelleri 429; 15 sn sonra tekrar denenecek")
                Thread.sleep(15_000)
            }
        }
        return null
    }

    private fun parseTranslatedLines(text: String): Map<Int, String> {
        val result = HashMap<Int, String>()
        for (line in text.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val sep = trimmed.indexOf('|')
            if (sep <= 0) continue
            val index = trimmed.substring(0, sep).trim().toIntOrNull() ?: continue
            val value = trimmed.substring(sep + 1).trim()
            if (value.isNotEmpty()) result[index] = value
        }
        return result
    }

    /** Tek bir Gemini isteği; 429'da beklemeden döner ki çağıran sıradaki modeli hemen denesin. */
    private fun callGemini(model: String, prompt: String, apiKey: String): GeminiResult {
        val body = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", prompt))
                    )
                )
            )
            .put("generationConfig", JSONObject().put("temperature", 0.2))
        val request = Request.Builder()
            .url("$GEMINI_BASE/$model:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (response.code == 429) {
                    Log.w(TAG, "Gemini($model) 429 (kota); sıradaki model denenecek")
                    return GeminiResult.RateLimited
                }
                if (!response.isSuccessful) {
                    Log.w(TAG, "Gemini($model) HTTP ${response.code}")
                    return GeminiResult.Failed
                }
                val responseText = response.body?.string() ?: return GeminiResult.Failed
                val parts = JSONObject(responseText).optJSONArray("candidates")
                    ?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                    ?: return GeminiResult.Failed
                val text = buildString {
                    for (i in 0 until parts.length()) {
                        append(parts.optJSONObject(i)?.optString("text").orEmpty())
                    }
                }
                if (text.isBlank()) GeminiResult.Failed else GeminiResult.Ok(text)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gemini($model) isteği başarısız: ${e.message}")
            GeminiResult.Failed
        }
    }

    /** Yedek kaynak: OpenSubtitles v3 listesinden İngilizce altyazı adresi. */
    private fun findOpenSubtitlesUrl(type: String, id: String, videoId: String?): String? {
        val requestType = if (type.equals("tv", ignoreCase = true)) "series" else type.lowercase()
        val actualId = if (requestType == "series" && !videoId.isNullOrEmpty()) {
            videoId
        } else {
            videoId?.takeIf { it.isNotBlank() } ?: id
        }
        val listUrl = "$OPENSUBTITLES_BASE/subtitles/$requestType/${encode(actualId)}.json"
        val listJson = httpGet(listUrl) ?: return null
        val entries = JSONObject(listJson).optJSONArray("subtitles") ?: return null
        var fallback: String? = null
        for (i in 0 until entries.length()) {
            val entry = entries.optJSONObject(i) ?: continue
            val url = entry.optString("url").takeIf { it.isNotBlank() } ?: continue
            val lang = entry.optString("lang")
            if (lang.startsWith("en", ignoreCase = true) || lang.startsWith("eng", ignoreCase = true)) {
                return url
            }
            if (fallback == null) fallback = url
        }
        return fallback
    }

    private fun parseSrt(srt: String): List<Cue> {
        val cues = mutableListOf<Cue>()
        val blocks = srt.replace("\r\n", "\n").replace('\r', '\n').split(Regex("\\n\\s*\\n"))
        for (block in blocks) {
            val lines = block.trim('\n').lines()
            if (lines.size < 2) continue
            val index = lines[0].trim().toIntOrNull() ?: continue
            val time = lines.getOrNull(1)?.trim() ?: continue
            if (!time.contains("-->")) continue
            val text = lines.drop(2).joinToString("\n").trim()
            if (text.isNotEmpty()) cues.add(Cue(index, time, text))
        }
        return cues
    }

    private fun httpGet(url: String): String? {
        val request = Request.Builder().url(url).header("User-Agent", "PTMY/1.2").build()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "HTTP ${response.code}: $url")
                    null
                } else {
                    response.body?.string()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "İstek başarısız ($url): ${e.message}")
            null
        }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
