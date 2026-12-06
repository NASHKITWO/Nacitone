package com.nacitone.desktop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.nacitone.innertube.YouTube
import com.nacitone.innertube.models.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val NacitoneColors =
    darkColorScheme(
        primary = Color(0xFF8AB4F8),
        background = Color(0xFF000000),
        surface = Color(0xFF0B0B0D),
    )

fun main() =
    application {
        val player = remember { AudioPlayer() }
        Window(onCloseRequest = {
            player.release()
            exitApplication()
        }, title = "Nacitone") {
            MaterialTheme(colorScheme = NacitoneColors) { App(player) }
        }
    }

@Composable
private fun App(player: AudioPlayer) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var status by remember { mutableStateOf("Cari lagu untuk mulai.") }
    var nowPlaying by remember { mutableStateOf<SongItem?>(null) }

    fun search() {
        if (query.isBlank()) return
        status = "Mencari…"
        scope.launch {
            val result = withContext(Dispatchers.IO) { YouTube.search(query, YouTube.SearchFilter.FILTER_SONG) }
            result
                .onSuccess {
                    results = it.items.filterIsInstance<SongItem>()
                    status = if (results.isEmpty()) "Tidak ada hasil." else "${results.size} lagu"
                }.onFailure { status = "Pencarian gagal: ${it.message}" }
        }
    }

    fun play(song: SongItem) {
        nowPlaying = song
        status = "Memuat ${song.title}…"
        scope.launch {
            val stream = withContext(Dispatchers.IO) { Streams.resolve(song.id) }
            stream
                .onSuccess {
                    runCatching { player.play(it) }
                        .onSuccess { status = "Memutar: ${song.title}" }
                        .onFailure { status = "VLC tidak ditemukan. Pasang VLC lalu coba lagi." }
                }.onFailure { status = "Gagal memuat stream: ${it.message}" }
        }
    }

    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text("Cari lagu") },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp),
            )
            Button(onClick = ::search) { Text("Cari") }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(results, key = { it.id }) { song ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.06f)),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().clickable { play(song) },
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(song.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            song.artists.joinToString { it.name },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.6f),
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(status, style = MaterialTheme.typography.bodyMedium)
            if (nowPlaying != null) Button(onClick = { player.togglePause() }) { Text("Jeda / Lanjut") }
        }
    }
}
