package com.nacitone.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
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

private val NacitoneColors =
    darkColorScheme(
        primary = Color(0xFF8AB4F8),
        onPrimary = Color(0xFF00182E),
        background = Color(0xFF000000),
        surface = Color(0xFF0B0B0D),
    )

private val GlassFill = Color.White.copy(alpha = 0.07f)
private val GlassBorder = Color.White.copy(alpha = 0.16f)

fun main() =
    application {
        val player = remember { AudioPlayer() }
        Window(
            onCloseRequest = ::exitApplication,
            title = "Nacitone",
            state = rememberWindowState(size = DpSize(1100.dp, 780.dp)),
        ) {
            MaterialTheme(colorScheme = NacitoneColors) { App(player) }
        }
    }

@Composable
private fun App(audio: AudioPlayer) {
    val scope = rememberCoroutineScope()
    val controller = remember { PlayerController(scope, audio) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { controller.shutdown() } }
    LaunchedEffect(Unit) {
        while (true) {
            delay(400)
            controller.refresh()
        }
    }

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    fun search() {
        val q = query.trim()
        if (q.isEmpty()) return
        searchJob?.cancel()
        searching = true
        searchJob =
            scope.launch {
                val result = withContext(Dispatchers.IO) { YouTube.search(q, YouTube.SearchFilter.FILTER_SONG) }
                searching = false
                result
                    .onSuccess {
                        results = it.items.filterIsInstance<SongItem>()
                        if (!controller.vlcMissing && !controller.isLoading) {
                            controller.showStatus(if (results.isEmpty()) "Tidak ada hasil untuk \"$q\"." else "${results.size} lagu")
                        }
                    }.onFailure { controller.showStatus("Pencarian gagal: ${it.message ?: "periksa koneksi internet"}") }
            }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF0A1020))))
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Nacitone", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text("Cari lagu atau artis") },
                shape = RoundedCornerShape(28.dp),
                modifier =
                    Modifier.weight(1f).onKeyEvent {
                        if (it.key == Key.Enter && it.type == KeyEventType.KeyUp) {
                            search()
                            true
                        } else {
                            false
                        }
                    },
            )
            Button(onClick = ::search, enabled = !searching && query.isNotBlank(), shape = RoundedCornerShape(24.dp)) {
                Text(if (searching) "Mencari…" else "Cari")
            }
        }

        if (controller.vlcMissing) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0x33FF6B6B))
                    .padding(16.dp),
            ) { Text(PlayerController.VLC_MESSAGE) }
        }

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(results, key = { _, song -> song.id }) { index, song ->
                SongRow(song, selected = controller.queue.current?.id == song.id) { controller.playFrom(results, index) }
            }
        }

        PlayerBar(controller)
    }
}

@Composable
private fun SongRow(song: SongItem, selected: Boolean, onClick: () -> Unit) {
    val cover by produceState<ImageBitmap?>(null, song.thumbnail) { value = Covers.load(song.thumbnail) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) Color.White.copy(alpha = 0.14f) else GlassFill)
            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else GlassBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CoverImage(cover, 52)
        Column(Modifier.weight(1f)) {
            Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                song.artists.joinToString { it.name },
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        song.duration?.let { Text(formatTime(it * 1000L), color = Color.White.copy(alpha = 0.5f)) }
    }
}

@Composable
private fun CoverImage(bitmap: ImageBitmap?, sizeDp: Int) {
    Box(
        Modifier.size(sizeDp.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.08f)),
    ) {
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

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(GlassFill)
            .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            CoverImage(cover, 64)
            Column(Modifier.weight(1f)) {
                Text(
                    song?.title ?: "Belum ada lagu",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    song?.artists?.joinToString { it.name }.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(onClick = controller::previous, enabled = song != null && !controller.vlcMissing) { Text("Sebelumnya") }
            Button(
                onClick = controller::togglePause,
                enabled = song != null && !controller.isLoading && !controller.vlcMissing,
                colors = ButtonDefaults.buttonColors(),
                modifier = Modifier.width(110.dp),
            ) { Text(if (controller.isPlaying) "Jeda" else "Putar") }
            OutlinedButton(onClick = controller::next, enabled = controller.queue.hasNext && !controller.vlcMissing) { Text("Berikutnya") }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(formatTime(if (dragging) (controller.lengthMs * dragFraction).toLong() else controller.positionMs), style = MaterialTheme.typography.labelMedium)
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
                modifier = Modifier.weight(1f),
            )
            Text(formatTime(controller.lengthMs), style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(12.dp))
            Text("Volume", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = controller.volume,
                onValueChange = controller::changeVolume,
                valueRange = 0f..100f,
                modifier = Modifier.width(130.dp),
            )
        }
        Text(controller.status, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
