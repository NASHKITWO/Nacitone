package com.nacitone.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nacitone.innertube.models.SongItem
import java.io.File

class LocalPlaylist(val name: String, val songs: List<SongItem>)

/**
 * Pustaka lokal di ~/.nacitone/library.tsv: lagu yang disukai dan playlist buatan sendiri.
 * Baris "#liked" dan "#playlist<TAB>nama" membuka bagian baru; baris lain adalah lagu (format riwayat).
 */
class LibraryStore(
    private val file: File = File(System.getProperty("user.home"), ".nacitone/library.tsv"),
) {
    var liked by mutableStateOf<List<SongItem>>(emptyList())
        private set
    var playlists by mutableStateOf<List<LocalPlaylist>>(emptyList())
        private set

    init {
        load()
    }

    fun isLiked(id: String) = liked.any { it.id == id }

    /** Suka atau batal suka; true bila sekarang disukai. */
    fun toggleLike(song: SongItem): Boolean {
        val now = !isLiked(song.id)
        liked = if (now) listOf(song) + liked else liked.filter { it.id != song.id }
        save()
        return now
    }

    /** Buat playlist kosong; false bila nama kosong atau sudah ada (tanpa membedakan huruf besar). */
    fun createPlaylist(raw: String): Boolean {
        val name = cleanName(raw)
        if (name.isEmpty() || playlists.any { it.name.equals(name, ignoreCase = true) }) return false
        playlists = playlists + LocalPlaylist(name, emptyList())
        save()
        return true
    }

    /** Buat playlist dari [songs] (tanpa duplikat); nama yang bentrok diberi akhiran angka. Mengembalikan nama akhir, atau null bila kosong. */
    fun createPlaylistFrom(raw: String, songs: List<SongItem>): String? {
        val base = cleanName(raw)
        val unique = songs.distinctBy { it.id }
        if (base.isEmpty() || unique.isEmpty()) return null
        var name = base
        var n = 2
        while (playlists.any { it.name.equals(name, ignoreCase = true) }) name = "$base ${n++}"
        playlists = playlists + LocalPlaylist(name, unique)
        save()
        return name
    }

    fun deletePlaylist(name: String) {
        playlists = playlists.filter { it.name != name }
        save()
    }

    /** Tambah [song] ke akhir playlist; false bila sudah ada di sana. */
    fun addToPlaylist(name: String, song: SongItem): Boolean {
        val pl = playlists.firstOrNull { it.name == name } ?: return false
        if (pl.songs.any { it.id == song.id }) return false
        playlists = playlists.map { if (it.name == name) LocalPlaylist(name, it.songs + song) else it }
        save()
        return true
    }

    fun removeFromPlaylist(name: String, songId: String) {
        playlists = playlists.map { if (it.name == name) LocalPlaylist(name, it.songs.filter { s -> s.id != songId }) else it }
        save()
    }

    @Synchronized
    private fun load() {
        runCatching {
            if (!file.exists()) return
            val likedList = mutableListOf<SongItem>()
            val pls = mutableListOf<Pair<String, MutableList<SongItem>>>()
            var target: MutableList<SongItem>? = null
            file.readLines().forEach { line ->
                when {
                    line == LIKED -> target = likedList
                    line.startsWith(PLAYLIST) -> pls += line.removePrefix(PLAYLIST) to mutableListOf<SongItem>().also { target = it }
                    else -> HistoryStore.decode(line)?.let { target?.add(it) }
                }
            }
            liked = likedList
            playlists = pls.map { LocalPlaylist(it.first, it.second) }
        }
    }

    @Synchronized
    private fun save() {
        runCatching {
            val text =
                buildString {
                    appendLine(LIKED)
                    liked.forEach { appendLine(HistoryStore.encode(it)) }
                    playlists.forEach { pl ->
                        appendLine(PLAYLIST + pl.name)
                        pl.songs.forEach { appendLine(HistoryStore.encode(it)) }
                    }
                }
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(text)
            java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
    }

    companion object {
        private const val LIKED = "#liked"
        private const val PLAYLIST = "#playlist\t"

        fun cleanName(raw: String) = raw.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim().take(60)
    }
}
