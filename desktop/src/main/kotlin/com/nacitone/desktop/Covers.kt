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
    private const val MAX_ENTRIES = 200
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build()
    private val cache =
        object : LinkedHashMap<String, ImageBitmap>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > MAX_ENTRIES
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
            }.getOrNull()?.also { synchronized(cache) { cache[url] = it } }
        }
    }
}
