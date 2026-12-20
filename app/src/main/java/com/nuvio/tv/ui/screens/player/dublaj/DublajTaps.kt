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

    fun wrap(context: Context, sink: AudioSink): AudioSink {
        DublajTts.init(context)
        val enabled = DublajConfig.enabled(context)
        val mode = DublajConfig.mode(context)
        android.util.Log.i("DublajTV", "wrap enabled=$enabled mode=$mode key=${DublajConfig.apiKey(context).isNotEmpty()}")
        // TTS modunda canlı ses yakalama kullanılmaz; altyazı olayları DublajTts'e gider.
        if (!enabled || mode != DublajConfig.MODE_LIVE) return sink
        val app = context.applicationContext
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
                setOriginalVolume(if (speaking) DUCK_VOLUME else 1f)
            }
            val pcm = resampler.process(mono, frames, sampleRate)
            if (pcm.isNotEmpty()) engine.sendPcm(pcm)
        }
    }
}
