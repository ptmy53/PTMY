package com.nuvio.tv.core.server

import android.content.Context
import com.nuvio.tv.core.dublaj.DublajSubtitleTranslator
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.runBlocking

/**
 * Yerleşik Dublaj TV altyazı kaynağını oynatıcıya servis eden yerel (127.0.0.1) sunucu.
 * `/dublaj/{anahtar}.srt` isteğinde çeviriyi bekler ve hazır olunca SRT döndürür.
 */
class DublajSubtitleServer(
    private val context: Context,
    port: Int
) : NanoHTTPD("127.0.0.1", port) {

    override fun serve(session: IHTTPSession): Response {
        if (session.method != Method.GET) {
            return newFixedLengthResponse(Response.Status.METHOD_NOT_ALLOWED, MIME_PLAINTEXT, "Method not allowed")
        }
        val uri = session.uri
        if (!uri.startsWith("/dublaj/") || !uri.endsWith(".srt")) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
        }
        val key = uri.removePrefix("/dublaj/").removeSuffix(".srt")
        if (key.isBlank() || key.contains('/')) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
        }
        val srt = runBlocking {
            DublajSubtitleTranslator.awaitSrt(context, key, SERVE_WAIT_MS)
        } ?: return newFixedLengthResponse(
            Response.Status.lookup(503),
            MIME_PLAINTEXT,
            "Translation not ready yet, try again shortly"
        )
        return newFixedLengthResponse(Response.Status.OK, "text/plain; charset=utf-8", srt)
    }

    companion object {
        private const val SERVE_WAIT_MS = 20_000L

        @Volatile
        private var instance: DublajSubtitleServer? = null

        /** Sunucuyu (gerekirse) başlatır ve dinlenen portu döndürür. */
        fun ensureStarted(
            context: Context,
            startPort: Int = 8095,
            maxAttempts: Int = 10
        ): Int? {
            instance?.let { return it.listeningPort }
            synchronized(this) {
                instance?.let { return it.listeningPort }
                for (port in startPort until startPort + maxAttempts) {
                    val server = DublajSubtitleServer(context.applicationContext, port)
                    if (runCatching { server.start(SOCKET_READ_TIMEOUT, false) }.isSuccess) {
                        instance = server
                        return port
                    }
                }
            }
            return null
        }
    }
}
