package com.nacitone.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/** Pengambil sampul dengan cache memori terbatas. Gagal diam-diam: sampul hanya hiasan. */
object Covers {
    private const val MAX_BYTES = 96L * 1024 * 1024
    private var bytes = 0L
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build()
    private val cache = LinkedHashMap<String, ImageBitmap>(64, 0.75f, true)

    private fun size(b: ImageBitmap) = b.width.toLong() * b.height * 4

    private fun put(url: String, bitmap: ImageBitmap) =
        synchronized(cache) {
            cache.put(url, bitmap)?.let { bytes -= size(it) }
            bytes += size(bitmap)
            val it = cache.entries.iterator()
            while (bytes > MAX_BYTES && it.hasNext()) {
                val eldest = it.next()
                if (eldest.key == url) continue
                bytes -= size(eldest.value)
                it.remove()
            }
        }

    suspend fun load(url: String?): ImageBitmap? {
        if (url.isNullOrBlank() || !url.startsWith("http")) return null
        synchronized(cache) { cache[url] }?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10)).GET().build()
                val response = http.send(request, HttpResponse.BodyHandlers.ofByteArray())
                if (response.statusCode() !in 200..299) return@runCatching null
                Image.makeFromEncoded(response.body()).toComposeImageBitmap()
            }.getOrNull()?.also { put(url, it) }
        }
    }
}
