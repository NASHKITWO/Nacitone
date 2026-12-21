package com.nacitone.desktop

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.res.useResource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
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

enum class Dest { Home, Search, Explore, History, Recap, Queue, Liked, Playlists, Settings }

fun openUrl(url: String) {
    runCatching { Desktop.getDesktop().browse(URI(url)) }
}

fun main() =
    application {
        val player = remember { AudioPlayer() }
        val scope = rememberCoroutineScope()
        val controller = remember { PlayerController(scope, player) }
        var palette by remember { mutableStateOf(false) }
        Window(
            onCloseRequest = ::exitApplication,
            title = "Nacitone",
            icon = remember { androidx.compose.ui.graphics.painter.BitmapPainter(logoBitmap()) },
            state = rememberWindowState(size = DpSize(1240.dp, 820.dp)),
            onPreviewKeyEvent = { handleShortcut(it, controller) { palette = true } },
        ) {
            MaterialTheme(colorScheme = NacitoneColors.withAccent(controller.settings.accent), typography = NacitoneTypography) {
                LaunchedEffect(Unit) { window.minimumSize = java.awt.Dimension(1000, 640) }
                App(controller, palette, onPalette = { palette = it })
            }
        }
    }

/** Pintasan: Ctrl+K palet perintah, Ctrl+Spasi putar/jeda, Ctrl+Kiri/Kanan lagu sebelumnya/berikutnya, Ctrl+Atas/Bawah volume. */
private fun handleShortcut(e: KeyEvent, c: PlayerController, openPalette: () -> Unit): Boolean {
    if (e.type != KeyEventType.KeyDown || !e.isCtrlPressed) return false
    when (e.key) {
        Key.K -> openPalette()
        Key.Spacebar -> c.togglePause()
        Key.DirectionRight -> c.next()
        Key.DirectionLeft -> c.previous()
        Key.DirectionUp -> c.changeVolume(c.volume + 5f)
        Key.DirectionDown -> c.changeVolume(c.volume - 5f)
        else -> return false
    }
    return true
}

@Composable
private fun App(controller: PlayerController, paletteOpen: Boolean, onPalette: (Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    DisposableEffect(Unit) { onDispose { controller.shutdown() } }
    LaunchedEffect(Unit) {
        while (true) {
            delay(250)
            controller.refresh()
        }
    }

    // Cahaya latar mengikuti warna sampul lagu yang diputar; berpindah halus saat lagu berganti.
    val nowCover = rememberCover(controller.queue.current?.thumbnail)
    val accent by produceState(Color.Transparent, nowCover) {
        value = nowCover?.let { withContext(Dispatchers.Default) { dominantColor(it) } } ?: Color.Transparent
    }
    val ambient by animateColorAsState(accent, tween(900))

    var dest by remember { mutableStateOf(Dest.Home) }
    var stack by remember { mutableStateOf<List<YTItem>>(emptyList()) }
    val detail = stack.lastOrNull()
    var showPlayer by remember { mutableStateOf(false) }
    var showPanel by remember { mutableStateOf(true) }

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
        stack = emptyList()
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
            is AlbumItem, is PlaylistItem, is ArtistItem -> stack = stack + item
            else -> Unit
        }
    }

    CompositionLocalProvider(LocalPlayer provides controller, LocalOpenItem provides { stack = stack + it }) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF0A0A0B), Color(0xFF111113)))))
        if (nowCover != null) {
            Image(nowCover, contentDescription = null, contentScale = ContentScale.Crop, alpha = 0.22f, modifier = Modifier.fillMaxSize().blur(90.dp))
        }
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(ambient.copy(alpha = 0.30f), Color.Transparent), center = Offset(260f, 0f), radius = 1300f)))
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(accentGlow(controller.settings.accent, Color(0xFFFFFFFF)).copy(alpha = 0.07f), Color.Transparent), center = Offset(1500f, 200f), radius = 700f)))
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(accentGlow(controller.settings.accent, Color(0xFFB8BCC8)).copy(alpha = 0.06f), Color.Transparent), center = Offset(300f, 900f), radius = 650f)))
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Sidebar(dest, onGithub = { openUrl("https://github.com/NASHKITWO/Nacitone") }) {
                    dest = it
                    stack = emptyList()
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight().padding(top = 24.dp, end = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (controller.vlcMissing) VlcBanner()
                    val d = detail
                    if (d != null) {
                        DetailPage(d, controller, onBack = { stack = stack.dropLast(1) }, onOpen = { stack = stack + it })
                    } else {
                        when (dest) {
                            Dest.Home ->
                                HomePageScreen(
                                    home = home,
                                    error = homeError,
                                    chip = homeChip,
                                    onChip = { homeChip = it },
                                    onRetry = { homeReload++ },
                                    recent = controller.recent,
                                    onPlayRecent = { controller.playFrom(controller.recent, 0) },
                                    current = controller.queue.current?.id,
                                    playing = controller.isPlaying,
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
                                    playing = controller.isPlaying,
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
                            Dest.History -> LibraryScreen(controller, LibraryTab.History, onGoSearch = { dest = Dest.Search }, onItem = ::open)
                            Dest.Recap -> RecapScreen(controller)
                            Dest.Queue -> LibraryScreen(controller, LibraryTab.Queue, onGoSearch = { dest = Dest.Search }, onItem = ::open)
                            Dest.Liked -> LibraryScreen(controller, LibraryTab.Liked, onGoSearch = { dest = Dest.Search }, onItem = ::open)
                            Dest.Playlists -> PlaylistsScreen(controller)
                            Dest.Settings -> SettingsScreen(controller)
                        }
                    }
                }
                if (showPanel && controller.queue.current != null && with(androidx.compose.ui.platform.LocalDensity.current) { androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width.toDp() } >= 1180.dp) NowPlayingPanel(controller, onOpen = { showPlayer = true })
            }
            PlayerBar(controller, onOpen = { showPlayer = true })
        }
        if (showPlayer) NowPlaying(controller, onClose = { showPlayer = false })
        if (paletteOpen) {
            CommandPalette(
                entries = { text ->
                    val q = text.trim()
                    val go = { d: Dest -> dest = d; stack = emptyList() }
                    val all =
                        buildList {
                            add(PaletteEntry("Putar atau jeda", "Ctrl+Spasi") { controller.togglePause() })
                            add(PaletteEntry("Lagu berikutnya", "Ctrl+Kanan") { controller.next() })
                            add(PaletteEntry("Lagu sebelumnya", "Ctrl+Kiri") { controller.previous() })
                            add(PaletteEntry("Beranda", "Halaman") { go(Dest.Home) })
                            add(PaletteEntry("Jelajah", "Halaman") { go(Dest.Explore) })
                            add(PaletteEntry("Riwayat", "Halaman") { go(Dest.History) })
                            add(PaletteEntry("Rekap", "Halaman") { go(Dest.Recap) })
                            add(PaletteEntry(if (showPanel) "Sembunyikan panel Sedang diputar" else "Tampilkan panel Sedang diputar", "Tampilan") { showPanel = !showPanel })
                            add(PaletteEntry("Disukai", "Halaman") { go(Dest.Liked) })
                            add(PaletteEntry("Playlist", "Halaman") { go(Dest.Playlists) })
                            add(PaletteEntry("Antrean", "Halaman") { go(Dest.Queue) })
                            add(PaletteEntry("Pengaturan", "Halaman") { go(Dest.Settings) })
                            if (controller.queue.items.isNotEmpty()) {
                                add(PaletteEntry("Simpan antrean jadi playlist", "Perintah") { controller.saveQueueAsPlaylist() })
                            }
                            controller.library.playlists.forEach { pl ->
                                if (pl.songs.isNotEmpty()) add(PaletteEntry("Putar playlist ${pl.name}", "${pl.songs.size} lagu") { controller.playFrom(pl.songs, 0) })
                            }
                        }
                    val hits = if (q.isEmpty()) all else all.filter { it.label.contains(q, ignoreCase = true) }
                    if (q.isEmpty()) hits else hits + PaletteEntry("Cari \"$q\"", "YouTube Music") { search(q) }
                },
                onClose = { onPalette(false) },
            )
        }
    }
    }
}

@Composable
private fun Sidebar(dest: Dest, onGithub: () -> Unit, onDest: (Dest) -> Unit) {
    Column(
        Modifier.width(236.dp).fillMaxHeight().padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.padding(start = 12.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(
                remember { androidx.compose.ui.graphics.painter.BitmapPainter(logoBitmap()) },
                contentDescription = null,
                modifier = Modifier.size(44.dp).shadow(14.dp, RoundedCornerShape(12.dp), ambientColor = Color.White, spotColor = Color.White),
            )
            Column {
                Text("Nacitone", style = MaterialTheme.typography.headlineSmall)
                Text("Musik tanpa iklan", style = MaterialTheme.typography.bodySmall, color = MutedText)
            }
        }
        NavItem(Glyph.Home, "Beranda", dest == Dest.Home) { onDest(Dest.Home) }
        NavItem(Glyph.Search, "Cari", dest == Dest.Search) { onDest(Dest.Search) }
        NavItem(Glyph.Explore, "Jelajah", dest == Dest.Explore) { onDest(Dest.Explore) }
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).height(1.dp).background(GlassStroke))
        Text("Pustaka", style = MaterialTheme.typography.labelLarge, color = MutedText, modifier = Modifier.padding(start = 16.dp, bottom = 4.dp))
        NavItem(Glyph.History, "Riwayat", dest == Dest.History) { onDest(Dest.History) }
        NavItem(Glyph.Explore, "Rekap", dest == Dest.Recap) { onDest(Dest.Recap) }
        NavItem(Glyph.Heart, "Disukai", dest == Dest.Liked) { onDest(Dest.Liked) }
        NavItem(Glyph.Plus, "Playlist", dest == Dest.Playlists) { onDest(Dest.Playlists) }
        NavItem(Glyph.Queue, "Antrean", dest == Dest.Queue) { onDest(Dest.Queue) }
        Spacer(Modifier.weight(1f))
        NavItem(Glyph.Settings, "Pengaturan", dest == Dest.Settings) { onDest(Dest.Settings) }
        NavItem(Glyph.Github, "Sumber terbuka", false, onGithub)
    }
}

/** Logo Nacitone dari resource (128 px) untuk ikon jendela dan sidebar. */
fun logoBitmap(): androidx.compose.ui.graphics.ImageBitmap =
    useResource("logo.png") { androidx.compose.ui.res.loadImageBitmap(it) }
