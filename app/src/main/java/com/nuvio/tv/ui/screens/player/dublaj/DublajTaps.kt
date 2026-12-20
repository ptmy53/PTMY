package com.nuvio.tv.ui.screens.player.dublaj

import android.content.Context
import android.os.SystemClock
import androidx.media3.exoplayer.audio.AudioSink
import com.nuvio.tv.ui.screens.player.audiosync.PlaybackAudioTap
import com.nuvio.tv.ui.screens.player.audiosync.PlaybackPcmListener
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Oynatıcının kendi çözülmüş PCM'ini dublaj motoruna aktarır.
 * AudioPlaybackCapture (Android 10+) gerekmez; Android 9'da da çalışır.
 */
object DublajTaps {
    private const val DUCK_VOLUME = 0.35f
    private const val SPEAK_WINDOW_MS = 700L

    /** Oynatıcı ekranındaki "D" göstergesi için: Gemini oturumu hazır mı. */
    val active = MutableStateFlow(false)

    @Volatile
    private var engine: DublajEngine? = null

    /** Oynatıcının ses gecikmesi ayarı (mikrosaniye); dublaj sesini de kaydırır. */
    @Volatile
    private var audioDelayUsProvider: () -> Long = { 0L }

    fun setAudioDelayProvider(provider: () -> Long) {
        audioDelayUsProvider = provider
    }

    fun audioDelayMs(): Long = audioDelayUsProvider() / 1000L

    // ---- Çalışma anında ayarlar (ses menüsünden değiştirilebilir) ----
    @Volatile var mode: String = DublajConfig.MODE_LIVE
    @Volatile var dubDelayMs: Int = 0
    @Volatile var dubVolume: Int = 85
    @Volatile var originalVolume: Int = 100

    private var lastSink: AudioSink? = null

    fun loadSettings(context: Context) {
        mode = DublajConfig.mode(context)
        dubDelayMs = DublajConfig.dubDelayMs(context)
        dubVolume = DublajConfig.dubVolume(context)
        originalVolume = DublajConfig.originalVolume(context)
        engine?.setVolume(dubVolume)
        lastSink?.setVolume(originalVolume / 100f)
    }

    fun updateMode(context: Context, value: String) {
        mode = value
        DublajConfig.save(context, DublajConfig.KEY_MODE, value)
    }

    fun updateDubDelayMs(context: Context, value: Int) {
        dubDelayMs = value.coerceIn(0, 3000)
        DublajConfig.save(context, DublajConfig.KEY_DUB_DELAY_MS, dubDelayMs)
    }

    fun updateDubVolume(context: Context, value: Int) {
        dubVolume = value.coerceIn(0, 100)
        DublajConfig.save(context, DublajConfig.KEY_DUB_VOLUME, dubVolume)
        engine?.setVolume(dubVolume)
    }

    fun updateOriginalVolume(context: Context, value: Int) {
        originalVolume = value.coerceIn(0, 100)
        DublajConfig.save(context, DublajConfig.KEY_ORIGINAL_VOLUME, originalVolume)
        lastSink?.setVolume(originalVolume / 100f)
    }

    fun wrap(context: Context, sink: AudioSink): AudioSink {
        DublajTts.init(context)
        val enabled = DublajConfig.enabled(context)
        val mode = DublajConfig.mode(context)
        android.util.Log.i("DublajTV", "wrap enabled=$enabled mode=$mode key=${DublajConfig.apiKey(context).isNotEmpty()}")
        // TTS modunda canlı ses yakalama kullanılmaz; altyazı olayları DublajTts'e gider.
        if (!enabled || mode != DublajConfig.MODE_LIVE) return sink
        val app = context.applicationContext
        loadSettings(app)
        lastSink = sink
        val current = engine ?: DublajEngine(DublajConfig.apiKey(app), DublajConfig.model(app)) { active.value = it }
            .also {
                engine = it
                it.connect()
            }
        return PlaybackAudioTap(sink, DublajPcmListener(current) { volume -> sink.setVolume(volume) })
    }

    fun release() {
        engine?.release()
        engine = null
        active.value = false
    }

    private class DublajPcmListener(
        private val engine: DublajEngine,
        private val setOriginalVolume: (Float) -> Unit,
    ) : PlaybackPcmListener {
        private val resampler = MonoResampler(16_000)
        private var ducked = false
        private var logged = false

        override fun wantsPlaybackPcm(mediaTimeUs: Long, durationUs: Long): Boolean = engine.ready

        override fun onPlaybackPcm(mono: FloatArray, frames: Int, sampleRate: Int, mediaTimeUs: Long) {
            if (!logged) {
                logged = true
                android.util.Log.i("DublajTV", "PCM geldi: frames=$frames rate=$sampleRate")
            }
            val speaking = SystemClock.uptimeMillis() - engine.lastAudioAtMs < SPEAK_WINDOW_MS
            if (speaking != ducked) {
                ducked = speaking
                val base = DublajTaps.originalVolume / 100f
                setOriginalVolume(if (speaking) base * DUCK_VOLUME else base)
            }
            val pcm = resampler.process(mono, frames, sampleRate)
            if (pcm.isEmpty()) return
            // Ses gecikmesi ayarı: gelen PCM'i tamponlayıp gecikmeli gönder (16 kHz).
            val delaySamples = ((DublajTaps.audioDelayMs() + DublajTaps.dubDelayMs).coerceIn(0, 6000) * 16).toInt()
            if (delaySamples <= 0) {
                bufferLen = 0
                engine.sendPcm(pcm)
            } else {
                push(pcm)
                while (bufferLen - delaySamples >= 320) {
                    val chunk = buffer.copyOfRange(0, 320)
                    System.arraycopy(buffer, 320, buffer, 0, bufferLen - 320)
                    bufferLen -= 320
                    engine.sendPcm(chunk)
                }
            }
        }

        private var buffer = ShortArray(16 * 3000)
        private var bufferLen = 0

        private fun push(pcm: ShortArray) {
            if (bufferLen + pcm.size > buffer.size) {
                buffer = buffer.copyOf(buffer.size * 2)
            }
            System.arraycopy(pcm, 0, buffer, bufferLen, pcm.size)
            bufferLen += pcm.size
        }
    }
}
