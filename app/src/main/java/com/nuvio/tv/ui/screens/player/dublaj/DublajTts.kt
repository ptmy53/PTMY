package com.nuvio.tv.ui.screens.player.dublaj

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import androidx.media3.common.text.Cue
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Altyazı seslendirme modu: görünen her altyazı satırını Gemini TTS ile Türkçe seslendirir.
 * Zamanlama altyazıdan geldiği için canlı çeviriden daha iyi senkron verir.
 *
 * Etkinleştirmek için (dublaj.xml): mode = tts
 */
object DublajTts {
    private const val TAG = "DublajTV"
    private const val TTS_MODEL = "gemini-2.5-flash-preview-tts"
    private const val OUT_RATE = 24_000

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "DublajTts").apply { isDaemon = true }
    }
    private val main = Handler(Looper.getMainLooper())

    @Volatile private var context: Context? = null
    @Volatile private var androidTts: TextToSpeech? = null
    @Volatile private var androidReady = false
    @Volatile private var track: AudioTrack? = null
    @Volatile private var generation = 0
    @Volatile private var lastText = ""
    @Volatile private var speaking = false
    @Volatile private var speechSeq = 0
    private var savedVolume = -1
    private val geminiBusy = java.util.concurrent.atomic.AtomicBoolean(false)

    fun init(ctx: Context) {
        context = ctx.applicationContext
        if (androidTts == null) {
            // TextToSpeech ana döngüde oluşturulmalı; aksi halde başlatma geri çağrısı gelmez.
            main.post { createAndroidTts(ctx.applicationContext) }
        }
    }

    private fun createAndroidTts(ctx: Context) {
        if (androidTts != null) return
        androidTts = TextToSpeech(ctx) { status ->
            androidReady = status == TextToSpeech.SUCCESS
            Log.i(TAG, "Android TTS hazır=$androidReady")
            if (androidReady) {
                try {
                    val result = androidTts?.setLanguage(Locale("tr", "TR"))
                    Log.i(TAG, "TTS dil sonucu=$result")
                } catch (_: Exception) {
                }
                androidTts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        duck(true)
                    }

                    override fun onDone(utteranceId: String?) {
                        val seq = speechSeq
                        main.postDelayed({
                            if (seq == speechSeq) duck(false)
                        }, 1_200)
                    }

                    @Deprecated("Eski API")
                    override fun onError(utteranceId: String?) {
                        duck(false)
                    }
                })
            }
        }
    }

    fun onCues(cues: List<Cue>) {
        val text = cues.mapNotNull { it.text?.toString()?.takeIf(String::isNotBlank) }.joinToString(" ")
        onText(text)
    }

    fun onText(raw: String) {
        val ctx = context ?: return
        val text = raw.replace(Regex("<[^>]+>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (text.isEmpty() || text == lastText) return
        if (!DublajConfig.enabled(ctx)) return
        val mode = DublajConfig.mode(ctx)
        if (mode != DublajConfig.MODE_TTS && mode != DublajConfig.MODE_TTS_GEMINI) return
        Log.i(TAG, "TTS cue ($mode): " + text.take(60))
        lastText = text
        if (mode == DublajConfig.MODE_TTS && androidReady) {
            speakDevice(text)
            return
        }
        // Cihaz TTS'i kurulu değilse/hazır değilse Gemini TTS denenir.
        val apiKey = DublajConfig.apiKey(ctx)
        // Aynı anda tek istek: kota boşa harcanmasın, eski cue'lar kuyrukta birikmesin.
        if (!geminiBusy.compareAndSet(false, true)) return
        val gen = ++generation
        executor.execute {
            try {
                val pcm = synthesize(text, apiKey)
                if (pcm != null && gen == generation) {
                    play(pcm)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "TTS hatası: ${t.message}")
            } finally {
                geminiBusy.set(false)
            }
        }
    }

    /** Cihazın kendi TTS motoruyla seslendirir (anında, kotasız). */
    private fun speakDevice(text: String) {
        val engine = androidTts
        if (engine == null || !androidReady) {
            Log.w(TAG, "Cihaz TTS'i hazır değil")
            return
        }
        val params = Bundle()
        params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
        speechSeq++
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "dublaj-$speechSeq")
    }

    private fun synthesize(text: String, apiKey: String): ByteArray? {
        val body = JSONObject()
            .put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", text)))
            ))
            .put("generationConfig", JSONObject()
                .put("responseModalities", JSONArray().put("AUDIO"))
                .put("speechConfig", JSONObject().put("voiceConfig", JSONObject()
                    .put("prebuiltVoiceConfig", JSONObject().put("voiceName", "Kore")))))
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$TTS_MODEL:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                Log.w(TAG, "TTS HTTP ${response.code}")
                return null
            }
            val json = JSONObject(response.body?.string() ?: return null)
            val data = json.optJSONArray("candidates")
                ?.optJSONObject(0)?.optJSONObject("content")
                ?.optJSONArray("parts")?.optJSONObject(0)
                ?.optJSONObject("inlineData")?.optString("data")
            if (data.isNullOrEmpty()) return null
            return Base64.decode(data, Base64.DEFAULT)
        }
    }

    private fun play(pcm: ByteArray) {
        // Oynatıcının ses gecikmesi + dublaj gecikmesi seslendirmeyi kaydırır.
        val delayMs = (DublajTaps.audioDelayMs() + DublajTaps.dubDelayMs).coerceAtLeast(0)
        if (delayMs > 0) main.postDelayed({ write(pcm) }, delayMs) else write(pcm)
    }

    private fun write(pcm: ByteArray) {
        val output = track ?: AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build())
            .setAudioFormat(AudioFormat.Builder()
                .setSampleRate(OUT_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build())
            .setBufferSizeInBytes(OUT_RATE)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
            .also {
                it.play()
                track = it
            }
        duck(true)
        output.write(pcm, 0, pcm.size)
        val ms = pcm.size * 1000L / (OUT_RATE * 2)
        main.postDelayed({ duck(false) }, ms + 500)
    }

    private fun duck(on: Boolean) {
        val ctx = context ?: return
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (on && !speaking) {
            speaking = true
            DublajTaps.active.value = true
            savedVolume = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val target = (savedVolume * 0.35f).toInt().coerceAtLeast(0)
            try {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            } catch (_: Exception) {
            }
        } else if (!on && speaking) {
            speaking = false
            DublajTaps.active.value = false
            try {
                if (savedVolume >= 0) am.setStreamVolume(AudioManager.STREAM_MUSIC, savedVolume, 0)
            } catch (_: Exception) {
            }
        }
    }

    fun release() {
        generation++
        duck(false)
        try {
            androidTts?.stop()
        } catch (_: Exception) {
        }
        track?.let {
            try {
                it.stop()
            } catch (_: Exception) {
            }
            it.release()
        }
        track = null
    }
}
