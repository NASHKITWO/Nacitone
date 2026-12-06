package com.nacitone.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.nacitone.innertube.YouTube
import com.nacitone.innertube.models.AlbumItem
import com.nacitone.innertube.models.ArtistItem
import com.nacitone.innertube.models.PlaylistItem
import com.nacitone.innertube.models.SongItem
import com.nacitone.innertube.models.YTItem
import com.nacitone.innertube.pages.ExplorePage
import com.nacitone.innertube.pages.HomePage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.net.URI

enum class Dest { Home, Search, Explore, Library }

fun openUrl(url: String) {
    runCatching { Desktop.getDesktop().browse(URI(url)) }
}

fun main() =
    application {
        val player = remember { AudioPlayer() }
        Window(
            onCloseRequest = ::exitApplication,
            title = "Nacitone",
            state = rememberWindowState(size = DpSize(1240.dp, 820.dp)),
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
            delay(250)
            controller.refresh()
        }
    }

    var dest by remember { mutableStateOf(Dest.Home) }
    var detail by remember { mutableStateOf<YTItem?>(null) }
    var showPlayer by remember { mutableStateOf(false) }

    // Beranda
    var home by remember { mutableStateOf<HomePage?>(null) }
    var homeError by remember { mutableStateOf<String?>(null) }
    var homeChip by remember { mutableStateOf<String?>(null) }
    var homeReload by remember { mutableStateOf(0) }
    LaunchedEffect(homeChip, homeReload) {
        home = null
        homeError = null
        withContext(Dispatchers.IO) { YouTube.home(params = homeChip) }
            .onSuccess { home = it }
            .onFailure { homeError = it.message ?: "periksa koneksi internet" }
    }

    // Jelajah
    var explore by remember { mutableStateOf<ExplorePage?>(null) }
    var exploreError by remember { mutableStateOf<String?>(null) }
    var exploreReload by remember { mutableStateOf(0) }
    LaunchedEffect(exploreReload) {
        explore = null
        exploreError = null
        withContext(Dispatchers.IO) { YouTube.explore() }
            .onSuccess { explore = it }
            .onFailure { exploreError = it.message ?: "periksa koneksi internet" }
    }

    // Cari
    var query by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(SearchKind.Song) }
    var results by remember { mutableStateOf<List<YTItem>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    fun search(text: String = query, newKind: SearchKind = kind) {
        val q = text.trim()
        if (q.isEmpty()) return
        query = q
        kind = newKind
        dest = Dest.Search
        detail = null
        searchJob?.cancel()
        searching = true
        searchError = null
        searchJob =
            scope.launch {
                val result = withContext(Dispatchers.IO) { YouTube.search(q, newKind.filter) }
                searching = false
                searched = true
                result
                    .onSuccess { results = it.items }
                    .onFailure {
                        results = emptyList()
                        searchError = it.message ?: "periksa koneksi internet"
                    }
            }
    }

    /** Klik satu item: lagu diputar bersama saudaranya, album/playlist dibuka, artis dicari. */
    fun open(item: YTItem, siblings: List<YTItem>) {
        when (item) {
            is SongItem -> {
                val songs = siblings.filterIsInstance<SongItem>()
                controller.playFrom(songs, songs.indexOfFirst { it.id == item.id }.coerceAtLeast(0))
            }
            is AlbumItem, is PlaylistItem -> detail = item
            is ArtistItem -> search(item.title, SearchKind.Song)
            else -> Unit
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF0A0A0B), Color(0xFF111113)))),
        ) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Rail(dest, onGithub = { openUrl("https://github.com/NASHKITWO/Nacitone") }) {
                    dest = it
                    detail = null
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight().padding(top = 24.dp, end = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (controller.vlcMissing) VlcBanner()
                    val d = detail
                    if (d != null) {
                        DetailPage(d, controller, onBack = { detail = null })
                    } else {
                        when (dest) {
                            Dest.Home ->
                                HomePageScreen(
                                    home = home,
                                    error = homeError,
                                    chip = homeChip,
                                    onChip = { homeChip = it },
                                    onRetry = { homeReload++ },
                                    onItem = ::open,
                                )
                            Dest.Search ->
                                SearchScreen(
                                    query = query,
                                    onQuery = { query = it },
                                    kind = kind,
                                    onKind = { k ->
                                        kind = k
                                        if (query.isNotBlank()) search(query, k)
                                    },
                                    searching = searching,
                                    searched = searched,
                                    error = searchError,
                                    results = results,
                                    current = controller.queue.current?.id,
                                    onSearch = { search(it) },
                                    onItem = ::open,
                                )
                            Dest.Explore ->
                                ExploreScreen(
                                    page = explore,
                                    error = exploreError,
                                    onRetry = { exploreReload++ },
                                    onItem = ::open,
                                    onMood = { search(it, SearchKind.Song) },
                                )
                            Dest.Library -> LibraryScreen(controller, onItem = ::open)
                        }
                    }
                }
            }
            PlayerBar(controller, onOpen = { showPlayer = true })
        }
        if (showPlayer) NowPlaying(controller, onClose = { showPlayer = false })
    }
}

@Composable
private fun Rail(dest: Dest, onGithub: () -> Unit, onDest: (Dest) -> Unit) {
    Column(
        Modifier.width(104.dp).fillMaxHeight().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        androidx.compose.material3.Text("Nacitone", style = MaterialTheme.typography.labelLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        Box(Modifier.padding(6.dp))
        RailItem(Glyph.Home, "Beranda", dest == Dest.Home) { onDest(Dest.Home) }
        RailItem(Glyph.Search, "Cari", dest == Dest.Search) { onDest(Dest.Search) }
        RailItem(Glyph.Explore, "Jelajah", dest == Dest.Explore) { onDest(Dest.Explore) }
        RailItem(Glyph.Library, "Pustaka", dest == Dest.Library) { onDest(Dest.Library) }
        Box(Modifier.weight(1f))
        RoundIconButton(Glyph.Github, onGithub, size = 40.dp)
    }
}
