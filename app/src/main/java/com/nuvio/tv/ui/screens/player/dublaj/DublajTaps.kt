package com.nuvio.tv.ui.screens.player.dublaj

import android.content.Context
import android.os.SystemClock
import androidx.media3.exoplayer.audio.AudioSink
import com.nuvio.tv.ui.screens.player.audiosync.PlaybackAudioTap
import com.nuvio.tv.ui.screens.player.audiosync.PlaybackPcmListener

/**
 * Oynatıcının kendi çözülmüş PCM'ini dublaj motoruna aktarır.
 * AudioPlaybackCapture (Android 10+) gerekmez; Android 9'da da çalışır.
 */
object DublajTaps {
    private const val DUCK_VOLUME = 0.35f
    private const val SPEAK_WINDOW_MS = 700L

    @Volatile
    private var engine: DublajEngine? = null

    fun wrap(context: Context, sink: AudioSink): AudioSink {
        if (!DublajConfig.enabled(context)) return sink
        val app = context.applicationContext
        val current = engine ?: DublajEngine(DublajConfig.apiKey(app), DublajConfig.model(app))
            .also {
                engine = it
                it.connect()
            }
        return PlaybackAudioTap(sink, DublajPcmListener(current) { volume -> sink.setVolume(volume) })
    }

    fun release() {
        engine?.release()
        engine = null
    }

    private class DublajPcmListener(
        private val engine: DublajEngine,
        private val setOriginalVolume: (Float) -> Unit,
    ) : PlaybackPcmListener {
        private val resampler = MonoResampler(16_000)
        private var ducked = false

        override fun wantsPlaybackPcm(mediaTimeUs: Long, durationUs: Long): Boolean = engine.ready

        override fun onPlaybackPcm(mono: FloatArray, frames: Int, sampleRate: Int, mediaTimeUs: Long) {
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
