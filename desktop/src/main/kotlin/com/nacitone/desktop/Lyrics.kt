package com.nacitone.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

data class LyricLine(val timeMs: Long, val text: String)

/** [synced] true bila tiap baris punya waktu; kalau tidak, hanya teks polos. */
data class Lyrics(val lines: List<LyricLine>, val synced: Boolean)

object LrcParser {
    private val tag = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parse(raw: String): List<LyricLine> {
        val out = mutableListOf<LyricLine>()
        for (line in raw.lines()) {
            val tags = tag.findAll(line).toList()
            if (tags.isEmpty()) continue
            val text = line.substring(tags.last().range.last + 1).trim()
            if (text.isEmpty()) continue
            for (m in tags) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3].takeIf { it.isNotEmpty() }?.let { ("0.$it").toDouble() } ?: 0.0
                out += LyricLine(min * 60_000 + sec * 1000 + (frac * 1000).toLong(), text)
            }
        }
        return out.sortedBy { it.timeMs }
    }

    /** Indeks baris yang sedang dinyanyikan; -1 bila lagu belum sampai baris pertama. */
    fun activeIndex(lines: List<LyricLine>, positionMs: Long): Int {
        var lo = 0
        var hi = lines.lastIndex
        var found = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                found = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return found
    }
}

/** Mengambil lirik dari LRCLIB (sama dengan sumber di aplikasi Android). Null bila tidak ada. */
object LyricsClient {
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build()

    suspend fun fetch(title: String, artist: String, durationSec: Int?): Lyrics? =
        withContext(Dispatchers.IO) {
            val t = enc(title)
            val a = enc(artist)
            val exact =
                runCatching {
                    toLyrics(get("https://lrclib.net/api/get?track_name=$t&artist_name=$a" + (durationSec?.let { "&duration=$it" } ?: "")) as? JsonObject)
                }.getOrNull()
            exact
                ?: runCatching {
                    (get("https://lrclib.net/api/search?track_name=$t&artist_name=$a") as? JsonArray)
                        ?.firstNotNullOfOrNull { toLyrics(it as? JsonObject) }
                }.getOrNull()
        }

    private fun enc(s: String) = URLEncoder.encode(s, Charsets.UTF_8)

    private fun get(url: String): kotlinx.serialization.json.JsonElement? {
        val request =
            HttpRequest
                .newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("User-Agent", "Nacitone Desktop (https://github.com/NASHKITWO/Nacitone)")
                .GET()
                .build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() !in 200..299) return null
        return Json.parseToJsonElement(response.body())
    }

    private fun toLyrics(obj: JsonObject?): Lyrics? {
        obj ?: return null
        val synced = obj["syncedLyrics"]?.jsonPrimitive?.contentOrNull
        if (!synced.isNullOrBlank()) {
            val lines = LrcParser.parse(synced)
            if (lines.isNotEmpty()) return Lyrics(lines, synced = true)
        }
        val plain = obj["plainLyrics"]?.jsonPrimitive?.contentOrNull
        if (!plain.isNullOrBlank()) {
            return Lyrics(plain.lines().map { LyricLine(0L, it.trim()) }.filter { it.text.isNotEmpty() }, synced = false)
        }
        return null
    }
}
