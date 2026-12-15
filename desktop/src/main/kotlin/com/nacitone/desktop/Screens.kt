package com.nacitone.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nacitone.innertube.YouTube
import com.nacitone.innertube.models.AlbumItem
import com.nacitone.innertube.models.ArtistItem
import com.nacitone.innertube.models.PlaylistItem
import com.nacitone.innertube.models.SongItem
import com.nacitone.innertube.models.YTItem
import com.nacitone.innertube.pages.ArtistPage
import com.nacitone.innertube.pages.ExplorePage
import com.nacitone.innertube.pages.HomePage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class SearchKind(val label: String, val filter: YouTube.SearchFilter) {
    Song("Lagu", YouTube.SearchFilter.FILTER_SONG),
    Album("Album", YouTube.SearchFilter.FILTER_ALBUM),
    Artist("Artis", YouTube.SearchFilter.FILTER_ARTIST),
    Playlist("Playlist", YouTube.SearchFilter.FILTER_FEATURED_PLAYLIST),
}

private val Suggestions = listOf("Lagu Indonesia", "Pop", "Lofi", "Akustik", "Dangdut", "Hits terbaru")

fun subtitleOf(item: YTItem): String =
    when (item) {
        is SongItem -> item.artists.joinToString { it.name }
        is AlbumItem -> listOfNotNull("Album", item.artists?.joinToString { it.name }, item.year?.toString()).joinToString(" • ")
        is PlaylistItem -> listOfNotNull("Playlist", item.author?.name, item.songCountText).joinToString(" • ")
        is ArtistItem -> "Artis"
        else -> ""
    }

@Composable
fun VlcBanner() {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0x33FF6B6B)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("VLC belum terpasang", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text("Nacitone memakai VLC untuk memutar suara. Pasang VLC 64-bit, lalu buka ulang aplikasi.", style = MaterialTheme.typography.bodyMedium)
        PillButton("Unduh VLC", onClick = { openUrl("https://www.videolan.org/vlc/") })
    }
}

@Composable
fun CoverImage(bitmap: ImageBitmap?, size: Dp, shape: Shape = RoundedCornerShape(16.dp)) {
    Box(Modifier.size(size).clip(shape).background(GlassFill)) {
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
fun rememberCover(url: String?): ImageBitmap? {
    val cover by produceState<ImageBitmap?>(null, url) {
        value = null
        value = Covers.load(url)
    }
    return cover
}

/** Kartu persegi seperti di Beranda Android: sampul besar, judul, keterangan. */
@Composable
private fun ItemCard(item: YTItem, centered: Boolean = false, onClick: () -> Unit) {
    val cover = rememberCover(item.thumbnail)
    Column(
        (if (centered) Modifier.fillMaxWidth() else Modifier.width(172.dp)).clip(RoundedCornerShape(22.dp)).hoverGlow(RoundedCornerShape(22.dp)).pointerHoverIcon(PointerIcon.Hand).clickable(onClick = onClick).padding(6.dp),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CoverImage(cover, 160.dp, if (item is ArtistItem) CircleShape else RoundedCornerShape(20.dp))
        val align = if (centered) androidx.compose.ui.text.style.TextAlign.Center else androidx.compose.ui.text.style.TextAlign.Start
        Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = align)
        Text(subtitleOf(item), style = MaterialTheme.typography.bodySmall, color = MutedText, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = align)
    }
}

/** Baris kaca: dipakai untuk hasil pencarian, antrean, riwayat, dan isi album. */
@Composable
fun ItemRow(
    item: YTItem,
    selected: Boolean = false,
    index: Int? = null,
    playing: Boolean = false,
    queueIndex: Int? = null,
    playlistName: String? = null,
    onClick: () -> Unit,
) {
    val cover = rememberCover(item.thumbnail)
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).glass(shape, selected).hoverGlow(shape).pointerHoverIcon(PointerIcon.Hand).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (index != null) Text("${index + 1}", color = MutedText, modifier = Modifier.width(28.dp))
        Box(contentAlignment = Alignment.Center) {
            CoverImage(cover, 52.dp, if (item is ArtistItem) CircleShape else RoundedCornerShape(14.dp))
            if (selected && item is SongItem) {
                Box(Modifier.size(52.dp).background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                    EqBars(playing, Color.White)
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitleOf(item), style = MaterialTheme.typography.bodyMedium, color = MutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        (item as? SongItem)?.duration?.let { Text(formatTime(it * 1000L), color = MutedText, style = MaterialTheme.typography.labelLarge) }
        if (item is SongItem) SongActions(item, queueIndex, playlistName)
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().glass().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Gagal memuat", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MutedText)
        PillButton("Coba lagi", onClick = onRetry)
    }
}

@Composable
private fun Heading(text: String) = Text(text, style = MaterialTheme.typography.headlineSmall)

@Composable
fun ColumnScope.HomePageScreen(
    home: HomePage?,
    error: String?,
    chip: String?,
    onChip: (String?) -> Unit,
    onRetry: () -> Unit,
    recent: List<SongItem>,
    onPlayRecent: () -> Unit,
    current: String?,
    playing: Boolean,
    onItem: (YTItem, List<YTItem>) -> Unit,
) {
    Heading("Beranda")
    val last = recent.firstOrNull()
    home?.chips?.takeIf { it.isNotEmpty() }?.let { chips ->
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(chips) { c ->
                val params = c.endpoint?.params
                val selected = chip != null && chip == params
                GlassChip(c.title, selected = selected) { onChip(if (selected) null else params) }
            }
        }
    }
    when {
        error != null -> {
            last?.let { HeroCard(it, onPlayRecent) }
            ErrorCard(error, onRetry)
        }
        home == null -> {
            last?.let { HeroCard(it, onPlayRecent) }
            SkeletonCards()
        }
        home.sections.isEmpty() -> Text("YouTube Music belum mengirim rekomendasi. Coba lagi nanti atau cari lagu langsung.", color = MutedText)
        else ->
            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                last?.let { item { HeroCard(it, onPlayRecent) } }
                items(home.sections.filter { it.items.isNotEmpty() }) { section ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(section.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        section.label?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MutedText) }
                        val songs = section.items.filterIsInstance<SongItem>()
                        if (songs.size == section.items.size && songs.size >= 4) {
                            // Bagian berisi lagu semua (mis. pilihan cepat): dua kolom baris ringkas, lebih padat daripada kartu.
                            songs.take(8).chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pair.forEach { song ->
                                        Box(Modifier.weight(1f)) {
                                            ItemRow(song, selected = current == song.id, playing = playing) { onItem(song, section.items) }
                                        }
                                    }
                                    if (pair.size == 1) Box(Modifier.weight(1f))
                                }
                            }
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(section.items, key = { i, it -> "$i-${it.id}" }) { _, item -> ItemCard(item) { onItem(item, section.items) } }
                            }
                        }
                    }
                }
            }
    }
}

@Composable
fun ColumnScope.SearchScreen(
    query: String,
    onQuery: (String) -> Unit,
    kind: SearchKind,
    onKind: (SearchKind) -> Unit,
    searching: Boolean,
    searched: Boolean,
    error: String?,
    results: List<YTItem>,
    current: String?,
    playing: Boolean,
    onSearch: (String) -> Unit,
    onItem: (YTItem, List<YTItem>) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            placeholder = { Text("Cari lagu, album, atau artis", color = MutedText) },
            shape = RoundedCornerShape(50),
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GlassFill,
                    unfocusedContainerColor = GlassFill,
                    focusedBorderColor = GlassStrokeStrong,
                    unfocusedBorderColor = GlassStroke,
                    cursorColor = MaterialTheme.colorScheme.primary,
                ),
            modifier =
                Modifier.weight(1f).onKeyEvent {
                    if (it.key == Key.Enter && it.type == KeyEventType.KeyUp) {
                        onSearch(query)
                        true
                    } else {
                        false
                    }
                },
        )
        PillButton(if (searching) "Mencari…" else "Cari", onClick = { onSearch(query) }, enabled = !searching && query.isNotBlank())
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SearchKind.entries.forEach { k -> GlassChip(k.label, selected = k == kind) { onKind(k) } }
    }
    when {
        error != null -> ErrorCard(error) { onSearch(query) }
        results.isEmpty() && searching -> SkeletonRows()
        results.isEmpty() && searched -> Text("Tidak ada hasil untuk \"$query\". Periksa ejaannya atau ganti filter di atas.", color = MutedText)
        results.isEmpty() -> {
            Text("Coba cari", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Suggestions.forEach { s -> GlassChip(s) { onSearch(s) } } }
        }
        kind != SearchKind.Song ->
            LazyVerticalGrid(
                GridCells.Adaptive(180.dp),
                Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(results, key = { i, item -> "$i-${item.id}" }) { _, item -> ItemCard(item, centered = true) { onItem(item, results) } }
            }
        else ->
            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(results, key = { i, item -> "$i-${item.id}" }) { _, item ->
                    ItemRow(item, selected = current == item.id, playing = playing) { onItem(item, results) }
                }
            }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.ExploreScreen(
    page: ExplorePage?,
    error: String?,
    onRetry: () -> Unit,
    onItem: (YTItem, List<YTItem>) -> Unit,
    onMood: (String) -> Unit,
) {
    Heading("Jelajah")
    when {
        error != null -> ErrorCard(error, onRetry)
        page == null -> SkeletonCards(1)
        else ->
            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                if (page.newReleaseAlbums.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Rilis baru", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(page.newReleaseAlbums, key = { i, it -> "$i-${it.id}" }) { _, a -> ItemCard(a) { onItem(a, page.newReleaseAlbums) } }
                            }
                        }
                    }
                }
                if (page.moodAndGenres.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Suasana dan genre", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                page.moodAndGenres.forEach { m -> GlassChip(m.title) { onMood(m.title) } }
                            }
                        }
                    }
                }
            }
    }
}

enum class LibraryTab(val label: String) { History("Riwayat"), Queue("Antrean"), Liked("Disukai") }

@Composable
fun ColumnScope.LibraryScreen(controller: PlayerController, tab: LibraryTab, onGoSearch: () -> Unit, onItem: (YTItem, List<YTItem>) -> Unit) {
    Heading(tab.label)
    val songs =
        when (tab) {
            LibraryTab.History -> controller.recent
            LibraryTab.Queue -> controller.queue.items
            LibraryTab.Liked -> controller.library.liked
        }
    if (songs.isEmpty()) {
        Text(
            when (tab) {
                LibraryTab.History -> "Lagu yang kamu putar akan muncul di sini."
                LibraryTab.Queue -> "Belum ada lagu di antrean. Putar satu lagu untuk memulai."
                LibraryTab.Liked -> "Tekan ikon hati pada lagu untuk menyimpannya di sini."
            },
            color = MutedText,
        )
        PillButton("Cari lagu", onClick = onGoSearch)
        return
    }
    if (tab == LibraryTab.Queue) {
        PillButton("Simpan jadi playlist", onClick = { controller.saveQueueAsPlaylist() }, primary = false)
    }
    if (tab == LibraryTab.Liked) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Putar semua", onClick = { controller.playFrom(songs, 0) })
            PillButton("Acak", onClick = { controller.playFrom(songs.shuffled(), 0) }, primary = false)
        }
    }
    LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(songs, key = { i, s -> "$i-${s.id}" }) { index, song ->
            val selected = tab == LibraryTab.Queue && index == controller.queue.index
            ItemRow(song, selected = selected, playing = controller.isPlaying, queueIndex = if (tab == LibraryTab.Queue) index else null) {
                if (tab == LibraryTab.Queue) {
                    if (!selected) controller.playFrom(songs, index)
                } else {
                    onItem(song, songs)
                }
            }
        }
    }
}

@Composable
fun ColumnScope.PlaylistsScreen(controller: PlayerController) {
    val lib = controller.library
    var openName by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    val open = lib.playlists.firstOrNull { it.name == openName }
    if (open != null) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            RoundIconButton(Glyph.Back, { openName = null })
            Text(open.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            PillButton("Putar", onClick = { controller.playFrom(open.songs, 0) }, enabled = open.songs.isNotEmpty())
            PillButton("Hapus playlist", onClick = { lib.deletePlaylist(open.name); openName = null }, primary = false)
        }
        if (open.songs.isEmpty()) Text("Playlist kosong. Tambahkan lagu lewat menu titik tiga pada lagu.", color = MutedText)
        LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(open.songs, key = { i, s -> "$i-${s.id}" }) { index, song ->
                ItemRow(song, selected = controller.queue.current?.id == song.id, playing = controller.isPlaying, playlistName = open.name) {
                    controller.playFrom(open.songs, index)
                }
            }
        }
        return
    }
    Heading("Playlist")
    fun create() {
        if (lib.createPlaylist(newName)) newName = "" else controller.showStatus("Nama playlist kosong atau sudah dipakai")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = newName,
            onValueChange = { newName = it },
            singleLine = true,
            placeholder = { Text("Nama playlist baru", color = MutedText) },
            shape = RoundedCornerShape(50),
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GlassFill,
                    unfocusedContainerColor = GlassFill,
                    focusedBorderColor = GlassStrokeStrong,
                    unfocusedBorderColor = GlassStroke,
                    cursorColor = MaterialTheme.colorScheme.primary,
                ),
            modifier =
                Modifier.weight(1f).onKeyEvent {
                    if (it.key == Key.Enter && it.type == KeyEventType.KeyUp) {
                        create()
                        true
                    } else {
                        false
                    }
                },
        )
        PillButton("Buat", onClick = ::create)
    }
    if (lib.playlists.isEmpty()) Text("Belum ada playlist. Buat satu di atas, lalu isi lewat menu titik tiga pada lagu.", color = MutedText)
    LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(lib.playlists, key = { it.name }) { pl ->
            val shape = RoundedCornerShape(22.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape).glass(shape).hoverGlow(shape).pointerHoverIcon(PointerIcon.Hand).clickable { openName = pl.name }.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(pl.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${pl.songs.size} lagu", style = MaterialTheme.typography.bodyMedium, color = MutedText)
                }
            }
        }
    }
}

@Composable
fun ColumnScope.DetailPage(item: YTItem, controller: PlayerController, onBack: () -> Unit, onOpen: (YTItem) -> Unit) {
    if (item is ArtistItem) {
        ArtistDetail(item, controller, onBack, onOpen)
        return
    }
    var songs by remember(item.id) { mutableStateOf<List<SongItem>?>(null) }
    var error by remember(item.id) { mutableStateOf<String?>(null) }
    var reload by remember(item.id) { mutableStateOf(0) }
    val cover = rememberCover(item.thumbnail)
    LaunchedEffect(item.id, reload) {
        songs = null
        error = null
        val fallback = item.thumbnail.orEmpty()
        val result =
            withContext(Dispatchers.IO) {
                when (item) {
                    is AlbumItem -> YouTube.album(item.browseId).map { it.songs }
                    is PlaylistItem -> YouTube.playlist(item.id).map { it.songs }
                    else -> Result.success(emptyList())
                }
            }
        result
            .onSuccess { list -> songs = list.map { if (it.thumbnail.isBlank()) it.copy(thumbnail = fallback) else it } }
            .onFailure { error = it.message ?: "periksa koneksi internet" }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        RoundIconButton(Glyph.Back, onBack)
        CoverImage(cover, 140.dp, RoundedCornerShape(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(item.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitleOf(item), style = MaterialTheme.typography.bodyMedium, color = MutedText)
            val list = songs
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Putar", onClick = { list?.let { controller.playFrom(it, 0) } }, enabled = !list.isNullOrEmpty())
                PillButton("Acak", onClick = { list?.let { controller.playFrom(it.shuffled(), 0) } }, enabled = !list.isNullOrEmpty(), primary = false)
            }
        }
    }
    val list = songs
    when {
        error != null -> ErrorCard(error!!) { reload++ }
        list == null -> SkeletonRows()
        list.isEmpty() -> Text("Tidak ada lagu.", color = MutedText)
        else ->
            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(list, key = { i, s -> "$i-${s.id}" }) { index, song ->
                    ItemRow(song, selected = controller.queue.current?.id == song.id, index = index, playing = controller.isPlaying) { controller.playFrom(list, index) }
                }
            }
    }
}

@Composable
private fun ColumnScope.ArtistDetail(item: ArtistItem, controller: PlayerController, onBack: () -> Unit, onOpen: (YTItem) -> Unit) {
    var page by remember(item.id) { mutableStateOf<ArtistPage?>(null) }
    var error by remember(item.id) { mutableStateOf<String?>(null) }
    var reload by remember(item.id) { mutableStateOf(0) }
    val cover = rememberCover(page?.artist?.thumbnail ?: item.thumbnail)
    LaunchedEffect(item.id, reload) {
        page = null
        error = null
        withContext(Dispatchers.IO) { YouTube.artist(item.id) }
            .onSuccess { page = it }
            .onFailure { error = it.message ?: "periksa koneksi internet" }
    }
    val loaded = page
    val topSongs = loaded?.sections?.firstNotNullOfOrNull { s -> s.items.filterIsInstance<SongItem>().takeIf { it.isNotEmpty() } }.orEmpty()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        RoundIconButton(Glyph.Back, onBack)
        CoverImage(cover, 140.dp, CircleShape)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(item.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(loaded?.monthlyListenerCount, loaded?.subscriberCountText).joinToString(" • ").ifEmpty { "Artis" },
                style = MaterialTheme.typography.bodyMedium,
                color = MutedText,
            )
            PillButton("Putar lagu populer", onClick = { controller.playFrom(topSongs, 0) }, enabled = topSongs.isNotEmpty())
        }
    }
    when {
        error != null -> ErrorCard(error!!) { reload++ }
        loaded == null -> SkeletonRows(4)
        else ->
            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                loaded.description?.takeIf { it.isNotBlank() }?.let { d ->
                    item { Text(d, style = MaterialTheme.typography.bodyMedium, color = MutedText, maxLines = 4, overflow = TextOverflow.Ellipsis) }
                }
                items(loaded.sections.filter { it.items.isNotEmpty() }) { section ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(section.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        val songs = section.items.filterIsInstance<SongItem>()
                        if (songs.size == section.items.size) {
                            songs.take(8).forEachIndexed { index, song ->
                                ItemRow(song, selected = controller.queue.current?.id == song.id, index = index, playing = controller.isPlaying) { controller.playFrom(songs, index) }
                            }
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(section.items, key = { i, it -> "$i-${it.id}" }) { _, it ->
                                    ItemCard(it) {
                                        if (it is SongItem) controller.playFrom(songs, songs.indexOfFirst { s -> s.id == it.id }.coerceAtLeast(0)) else onOpen(it)
                                    }
                                }
                            }
                        }
                    }
                }
            }
    }
}

/** Koleksi akun YouTube Music (playlist, album, artis yang disimpan). Hanya terbuka setelah masuk. */
@Composable
fun ColumnScope.YtLibraryScreen(account: AccountSession, onItem: (YTItem, List<YTItem>) -> Unit) {
    Heading("YouTube Music")
    var items by remember(account.version) { mutableStateOf<List<YTItem>?>(null) }
    var error by remember(account.version) { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(account.version, reload) {
        items = null
        error = null
        withContext(Dispatchers.IO) { YouTube.library("FEmusic_liked_playlists") }
            .onSuccess { items = it.items }
            .onFailure { error = it.message ?: "periksa koneksi internet" }
    }
    val list = items
    when {
        error != null -> ErrorCard(error!!) { reload++ }
        list == null -> SkeletonRows()
        list.isEmpty() -> Text("Koleksi akunmu masih kosong.", color = MutedText)
        else ->
            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(list, key = { i, it -> "$i-${it.id}" }) { _, item -> ItemRow(item) { onItem(item, list) } }
            }
    }
}
