package com.nuvio.tv.ui.screens.player.dublaj

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Gemini Live Translate oturumu.
 *
 * Oynatıcıdan gelen 16 kHz PCM'i gönderir, dönen 24 kHz Türkçe sesi AudioTrack ile çalar.
 * Ekran/ses yakalama izni gerekmez: ses, oynatıcının kendi çözme hattından alınır.
 */
class DublajEngine(
    private val apiKey: String,
    private val model: String,
    /** Ekran göstergesi için oturum durumu. */
    private val onState: (Boolean) -> Unit = {},
) {
    companion object {
        private const val TAG = "DublajTV"
        private const val WS_URL =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"
        private const val OUT_RATE = 24_000
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    @Volatile
    var ready = false
        private set

    /** En son Türkçe ses parçasının geldiği an; oynatıcı bu pencere içinde kısılır. */
    @Volatile
    var lastAudioAtMs = 0L
        private set

    private var socket: WebSocket? = null
    private var track: AudioTrack? = null
    private val trackLock = Any()

    fun connect() {
        Log.i(TAG, "connect: socket=${socket != null} key=${apiKey.isNotEmpty()} model=$model")
        if (socket != null || apiKey.isBlank()) return
        val request = Request.Builder().url(WS_URL).header("x-goog-api-key", apiKey).build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.i(TAG, "WebSocket açıldı")
                val setup = JSONObject()
                    .put("setup", JSONObject()
                        .put("model", "models/$model")
                        .put("generationConfig", JSONObject()
                            .put("responseModalities", JSONArray().put("AUDIO"))
                            .put("translationConfig", JSONObject()
                                .put("targetLanguageCode", "tr")
                                .put("echoTargetLanguage", false))))
                webSocket.send(setup.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                Log.i(TAG, "gelen metin: " + text.take(160))
                handle(text)
            }

            override fun onMessage(webSocket: WebSocket, bytes: okio.ByteString) {
                val text = bytes.utf8()
                Log.i(TAG, "gelen ikili: " + text.take(160))
                handle(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "Gemini bağlantısı koptu: ${t.message}")
                ready = false
                onState(false)
                socket = null
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                ready = false
                onState(false)
                socket = null
            }
        })
    }

    private fun handle(text: String) {
        val obj = try {
            JSONObject(text)
        } catch (_: Exception) {
            return
        }
        if (obj.has("setupComplete")) {
            ready = true
            onState(true)
            Log.i(TAG, "Gemini oturumu hazır")
            return
        }
        if (obj.has("error")) {
            Log.w(TAG, "Gemini hatası: ${obj.optJSONObject("error")?.optString("message")}")
            return
        }
        val content = obj.optJSONObject("serverContent") ?: return
        val parts = content.optJSONObject("modelTurn")?.optJSONArray("parts") ?: return
        for (i in 0 until parts.length()) {
            val inline = parts.optJSONObject(i)?.optJSONObject("inlineData") ?: continue
            if (!inline.optString("mimeType").lowercase().startsWith("audio/pcm")) continue
            val raw = try {
                Base64.decode(inline.optString("data"), Base64.DEFAULT)
            } catch (_: Exception) {
                continue
            }
            play(raw)
            lastAudioAtMs = SystemClock.uptimeMillis()
        }
    }

    /** 16 kHz mono s16le PCM gönderir. */
    fun sendPcm(pcm: ShortArray) {
        if (!ready || pcm.isEmpty()) return
        val bytes = ByteArray(pcm.size * 2)
        for (i in pcm.indices) {
            bytes[i * 2] = (pcm[i].toInt() and 0xff).toByte()
            bytes[i * 2 + 1] = (pcm[i].toInt() shr 8).toByte()
        }
        val message = JSONObject().put(
            "realtimeInput",
            JSONObject().put(
                "audio",
                JSONObject()
                    .put("mimeType", "audio/pcm;rate=16000")
                    .put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
            )
        )
        socket?.send(message.toString())
    }

    private fun play(raw: ByteArray) {
        val output = track ?: synchronized(trackLock) {
            track ?: AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(OUT_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(OUT_RATE / 2) // 500 ms
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
                .also {
                    it.play()
                    track = it
                }
        }
        output.write(raw, 0, raw.size)
    }

    /** Dublaj ses seviyesi (0-100). */
    fun setVolume(percent: Int) {
        track?.setVolume((percent.coerceIn(0, 100)) / 100f)
    }

    fun release() {
        ready = false
        onState(false)
        socket?.close(1000, "bye")
        socket = null
        synchronized(trackLock) {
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
}
