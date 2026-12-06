package com.nacitone.desktop

import com.nacitone.innertube.models.Artist
import com.nacitone.innertube.models.SongItem
import java.io.File

/** Riwayat putar lokal di ~/.nacitone/history.tsv (tanpa akun). Gagal baca/tulis diabaikan. */
class HistoryStore(
    private val file: File = File(System.getProperty("user.home"), ".nacitone/history.tsv"),
    private val max: Int = 200,
) {
    @Synchronized
    fun load(): List<SongItem> =
        runCatching {
            if (!file.exists()) return emptyList()
            file.readLines().mapNotNull { decode(it) }
        }.getOrDefault(emptyList())

    /** Taruh [song] di paling atas (tanpa duplikat) dan kembalikan daftar baru. */
    @Synchronized
    fun add(song: SongItem): List<SongItem> {
        val list = (listOf(song) + load().filter { it.id != song.id }).take(max)
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(list.joinToString("\n") { encode(it) })
            java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
        return list
    }

    companion object {
        // Pemisah yang tidak mungkin ada di nama artis (mis. "Tyler, The Creator").
        private const val SEP = "\u001F"

        private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')

        fun encode(s: SongItem): String =
            listOf(s.id, clean(s.title), clean(s.artists.joinToString(SEP) { it.name }), s.duration?.toString().orEmpty(), s.thumbnail)
                .joinToString("\t")

        fun decode(line: String): SongItem? {
            val p = line.split('\t')
            if (p.size < 5 || p[0].isBlank()) return null
            val artists = p[2].split(SEP).filter { it.isNotBlank() }.map { Artist(name = it, id = null) }
            return SongItem(id = p[0], title = p[1], artists = artists, duration = p[3].toIntOrNull(), thumbnail = p[4])
        }
    }
}
