package com.nacitone.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.nacitone.innertube.YouTube
import com.nacitone.innertube.models.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.net.URI

private enum class Page { Search, Queue }

private val Suggestions = listOf("Lagu Indonesia", "Pop", "Lofi", "Akustik", "Dangdut", "Hits terbaru")

fun main() =
    application {
        val player = remember { AudioPlayer() }
        Window(
            onCloseRequest = ::exitApplication,
            title = "Nacitone",
            state = rememberWindowState(size = DpSize(1180.dp, 800.dp)),
        ) {
            MaterialTheme(colorScheme = NacitoneColors) { App(player) }
        }
    }

@Composable
private fun App(audio: AudioPlayer) {
    val scope = rememberCoroutineScope()
    val controller = remember { PlayerController(scope, audio) }
    DisposableEffect(Unit) { onDispose { controller.shutdown() } }
    LaunchedEffect(Unit) {
        while (true) {
            delay(400)
            controller.refresh()
        }
    }

    var page by remember { mutableStateOf(Page.Search) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    fun search(text: String = query) {
        val q = text.trim()
        if (q.isEmpty()) return
        query = q
        page = Page.Search
        searchJob?.cancel()
        searching = true
        searchJob =
            scope.launch {
                val result = withContext(Dispatchers.IO) { YouTube.search(q, YouTube.SearchFilter.FILTER_SONG) }
                searching = false
                searched = true
                result
                    .onSuccess {
                        results = it.items.filterIsInstance<SongItem>()
                        if (!controller.vlcMissing && !controller.isLoading && controller.queue.current == null) {
                            controller.showStatus(if (results.isEmpty()) "Tidak ada hasil untuk \"$q\"." else "${results.size} lagu")
                        }
                    }.onFailure { controller.showStatus("Pencarian gagal: ${it.message ?: "periksa koneksi internet"}") }
            }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF0A0A0B), Color(0xFF111113)))),
    ) {
        Row(Modifier.weight(1f).fillMaxWidth()) {
            Sidebar(page) { page = it }
            Column(Modifier.weight(1f).fillMaxHeight().padding(top = 24.dp, end = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (controller.vlcMissing) VlcBanner()
                when (page) {
                    Page.Search ->
                        SearchPage(
                            query = query,
                            onQuery = { query = it },
                            searching = searching,
                            searched = searched,
                            results = results,
                            current = controller.queue.current?.id,
                            onSearch = { search(it) },
                            onPlay = { controller.playFrom(results, it) },
                        )
                    Page.Queue ->
                        QueuePage(controller.queue, controller.isPlaying) { controller.playFrom(controller.queue.items, it) }
                }
            }
        }
        PlayerBar(controller)
    }
}

@Composable
private fun Sidebar(page: Page, onPage: (Page) -> Unit) {
    Column(
        Modifier.width(236.dp).fillMaxHeight().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Nacitone", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Musik tanpa iklan", style = MaterialTheme.typography.bodySmall, color = MutedText)
        Spacer(Modifier.height(20.dp))
        NavItem(Glyph.Search, "Cari", page == Page.Search) { onPage(Page.Search) }
        NavItem(Glyph.Queue, "Antrean", page == Page.Queue) { onPage(Page.Queue) }
        Spacer(Modifier.weight(1f))
        Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Sumber terbuka", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("Dibuat oleh Muhammad Ikhsan.", style = MaterialTheme.typography.bodySmall, color = MutedText)
            PillButton("Buka GitHub", onClick = {
                runCatching { Desktop.getDesktop().browse(URI("https://github.com/NASHKITWO/Nacitone")) }
            }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun VlcBanner() {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0x33FF6B6B)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("VLC belum terpasang", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text("Nacitone memakai VLC untuk memutar suara. Pasang VLC 64-bit, lalu buka ulang aplikasi.", style = MaterialTheme.typography.bodyMedium)
        PillButton("Unduh VLC", onClick = {
            runCatching { Desktop.getDesktop().browse(URI("https://www.videolan.org/vlc/")) }
        })
    }
}

@Composable
private fun ColumnScope.SearchPage(
    query: String,
    onQuery: (String) -> Unit,
    searching: Boolean,
    searched: Boolean,
    results: List<SongItem>,
    current: String?,
    onSearch: (String) -> Unit,
    onPlay: (Int) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            placeholder = { Text("Cari lagu atau artis", color = MutedText) },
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
    if (results.isEmpty()) {
        if (searching) {
            Text("Mencari…", color = MutedText)
        } else if (searched) {
            Text("Tidak ada hasil. Coba kata kunci lain.", color = MutedText)
        } else {
            Text("Coba cari", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Suggestions.forEach { s -> GlassChip(s) { onSearch(s) } }
            }
        }
        return
    }
    LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(results, key = { _, song -> song.id }) { index, song ->
            SongRow(song, selected = current == song.id) { onPlay(index) }
        }
    }
}

@Composable
private fun ColumnScope.QueuePage(queue: PlayQueue, playing: Boolean, onJump: (Int) -> Unit) {
    Text("Antrean", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    if (queue.items.isEmpty()) {
        Text("Antrean kosong. Cari lagu lalu klik untuk memutar.", color = MutedText)
        return
    }
    LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(queue.items, key = { i, song -> "$i-${song.id}" }) { index, song ->
            SongRow(song, selected = index == queue.index) { onJump(index) }
        }
    }
}

@Composable
private fun SongRow(song: SongItem, selected: Boolean, onClick: () -> Unit) {
    val cover by produceState<ImageBitmap?>(null, song.thumbnail) { value = Covers.load(song.thumbnail) }
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).glass(shape, selected).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CoverImage(cover, 52)
        Column(Modifier.weight(1f)) {
            Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                song.artists.joinToString { it.name },
                style = MaterialTheme.typography.bodyMedium,
                color = MutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        song.duration?.let { Text(formatTime(it * 1000L), color = MutedText, style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
private fun CoverImage(bitmap: ImageBitmap?, sizeDp: Int) {
    Box(Modifier.size(sizeDp.dp).clip(RoundedCornerShape(14.dp)).background(GlassFill)) {
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun PlayerBar(controller: PlayerController) {
    val song = controller.queue.current
    val cover by produceState<ImageBitmap?>(null, song?.thumbnail) { value = Covers.load(song?.thumbnail) }
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf(0f) }
    val fraction = if (controller.lengthMs > 0) (controller.positionMs.toFloat() / controller.lengthMs).coerceIn(0f, 1f) else 0f
    val ready = song != null && !controller.vlcMissing
    val sliderColors =
        SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = Color.White.copy(alpha = 0.2f),
        )
    val barShape = RoundedCornerShape(28.dp)

    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 20.dp).clip(barShape).glass(barShape).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            CoverImage(cover, 60)
            Column {
                Text(song?.title ?: "Belum ada lagu", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (song != null) song.artists.joinToString { it.name } else controller.status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (song != null && (controller.isLoading || !controller.isPlaying && controller.lengthMs == 0L)) {
                    Text(controller.status, style = MaterialTheme.typography.labelSmall, color = MutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Column(Modifier.weight(1.6f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                RoundIconButton(Glyph.Previous, controller::previous, enabled = ready)
                RoundIconButton(
                    if (controller.isPlaying) Glyph.Pause else Glyph.Play,
                    controller::togglePause,
                    enabled = ready && !controller.isLoading,
                    filled = true,
                    size = 56.dp,
                )
                RoundIconButton(Glyph.Next, controller::next, enabled = controller.queue.hasNext && !controller.vlcMissing)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    formatTime(if (dragging) (controller.lengthMs * dragFraction).toLong() else controller.positionMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedText,
                )
                Slider(
                    value = if (dragging) dragFraction else fraction,
                    onValueChange = {
                        dragging = true
                        dragFraction = it
                    },
                    onValueChangeFinished = {
                        controller.seek(dragFraction)
                        dragging = false
                    },
                    enabled = controller.lengthMs > 0,
                    colors = sliderColors,
                    modifier = Modifier.weight(1f),
                )
                Text(formatTime(controller.lengthMs), style = MaterialTheme.typography.labelSmall, color = MutedText)
            }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(Glyph.Volume, MutedText)
            Slider(
                value = controller.volume,
                onValueChange = controller::changeVolume,
                valueRange = 0f..100f,
                colors = sliderColors,
                modifier = Modifier.width(140.dp),
            )
        }
    }
}
