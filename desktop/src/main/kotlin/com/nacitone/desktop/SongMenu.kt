package com.nacitone.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nacitone.innertube.models.ArtistItem
import com.nacitone.innertube.models.SongItem
import com.nacitone.innertube.models.YTItem

/** Pemutar yang dipakai semua menu lagu; diisi sekali di jendela utama. */
val LocalPlayer = staticCompositionLocalOf<PlayerController?> { null }

/** Membuka album, playlist, atau artis di halaman rincian. */
val LocalOpenItem = compositionLocalOf<(YTItem) -> Unit> { {} }

/**
 * Tombol suka dan menu titik tiga untuk satu lagu. [queueIndex] diisi di layar antrean (menambah menu urutan),
 * [playlistName] diisi di rincian playlist lokal (menambah menu hapus).
 */
@Composable
fun SongActions(song: SongItem, queueIndex: Int? = null, playlistName: String? = null) {
    val controller = LocalPlayer.current ?: return
    val open = LocalOpenItem.current
    val liked = controller.library.isLiked(song.id)
    RoundIconButton(if (liked) Glyph.HeartFilled else Glyph.Heart, { controller.toggleLike(song) }, size = 36.dp, active = liked)
    Box {
        var expanded by remember { mutableStateOf(false) }
        var picking by remember { mutableStateOf(false) }
        RoundIconButton(Glyph.More, { picking = false; expanded = true }, size = 36.dp)
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            @Composable
            fun item(label: String, action: () -> Unit) =
                DropdownMenuItem(text = { Text(label) }, onClick = { expanded = false; action() })
            if (picking) {
                val lists = controller.library.playlists
                if (lists.isEmpty()) item("Belum ada playlist. Buat di Pustaka > Playlist") {}
                lists.forEach { pl ->
                    item(pl.name) {
                        controller.showStatus(
                            if (controller.library.addToPlaylist(pl.name, song)) "Ditambahkan ke ${pl.name}" else "Sudah ada di ${pl.name}",
                        )
                    }
                }
            } else {
                item("Putar berikutnya") { controller.playNext(song) }
                item("Mulai radio") { controller.startRadio(song) }
                item("Tambah ke antrean") { controller.addToQueue(song) }
                DropdownMenuItem(text = { Text("Tambah ke playlist") }, onClick = { picking = true })
                song.artists.firstOrNull { it.id != null }?.let { a ->
                    item("Buka artis: ${a.name}") {
                        open(ArtistItem(id = a.id!!, title = a.name, thumbnail = null, shuffleEndpoint = null, radioEndpoint = null))
                    }
                }
                if (queueIndex != null && queueIndex != controller.queue.index) {
                    if (queueIndex > 0) item("Pindah ke atas") { controller.moveInQueue(queueIndex, queueIndex - 1) }
                    if (queueIndex < controller.queue.items.lastIndex) item("Pindah ke bawah") { controller.moveInQueue(queueIndex, queueIndex + 1) }
                    item("Hapus dari antrean") { controller.removeFromQueue(queueIndex) }
                }
                if (playlistName != null) item("Hapus dari playlist") { controller.library.removeFromPlaylist(playlistName, song.id) }
            }
        }
    }
}
