package com.nacitone.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun sliderColors() =
    SliderDefaults.colors(
        thumbColor = MaterialTheme.colorScheme.primary,
        activeTrackColor = MaterialTheme.colorScheme.primary,
        inactiveTrackColor = Color.White.copy(alpha = 0.2f),
    )

@Composable
fun SeekRow(controller: PlayerController, modifier: Modifier = Modifier) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf(0f) }
    val fraction = if (controller.lengthMs > 0) (controller.positionMs.toFloat() / controller.lengthMs).coerceIn(0f, 1f) else 0f
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
            colors = sliderColors(),
            modifier = Modifier.weight(1f),
        )
        Text(formatTime(controller.lengthMs), style = MaterialTheme.typography.labelSmall, color = MutedText)
    }
}

@Composable
fun TransportControls(controller: PlayerController) {
    val ready = controller.queue.current != null && !controller.vlcMissing
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        RoundIconButton(Glyph.Shuffle, controller::toggleShuffle, enabled = ready, active = controller.shuffle, size = 36.dp)
        RoundIconButton(Glyph.Previous, controller::previous, enabled = ready)
        RoundIconButton(
            if (controller.isPlaying) Glyph.Pause else Glyph.Play,
            controller::togglePause,
            enabled = ready && !controller.isLoading,
            filled = true,
            size = 56.dp,
        )
        RoundIconButton(Glyph.Next, controller::next, enabled = controller.queue.canAdvance && !controller.vlcMissing)
        RoundIconButton(
            if (controller.repeat == Repeat.One) Glyph.RepeatOne else Glyph.Repeat,
            controller::cycleRepeat,
            enabled = ready,
            active = controller.repeat != Repeat.Off,
            size = 36.dp,
        )
    }
}

/** Bar pemutar selebar jendela: info lagu di kiri, bilah putar di tengah, kontrol di kanan. Klik info atau tombol lirik membuka pemutar penuh. */
@Composable
fun PlayerBar(controller: PlayerController, onOpen: () -> Unit) {
    val song = controller.queue.current
    val cover = rememberCover(song?.thumbnail)
    Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.55f))))) {
        val progress = if (controller.lengthMs > 0) (controller.positionMs.toFloat() / controller.lengthMs).coerceIn(0f, 1f) else 0f
        Box(Modifier.fillMaxWidth().height(2.dp).background(GlassStroke)) {
            Box(Modifier.fillMaxWidth(progress).height(2.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)))
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                Modifier.width(280.dp).clip(RoundedCornerShape(16.dp)).clickable(enabled = song != null, onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CoverImage(cover, 56.dp)
                Column {
                    Text(song?.title ?: "Belum ada lagu", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (song != null) song.artists.joinToString { it.name } else controller.status,
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (song != null && (controller.isLoading || (!controller.isPlaying && controller.lengthMs == 0L))) {
                        Text(controller.status, style = MaterialTheme.typography.labelSmall, color = MutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (song != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { SongActions(song) }
            SeekRow(controller, Modifier.weight(1f))
            TransportControls(controller)
            RoundIconButton(Glyph.Lyrics, onOpen, enabled = song != null, size = 40.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(Glyph.Volume, MutedText)
                Slider(
                    value = controller.volume,
                    onValueChange = controller::changeVolume,
                    valueRange = 0f..100f,
                    colors = sliderColors(),
                    modifier = Modifier.width(100.dp),
                )
            }
        }
    }
}

private sealed interface LyricsState {
    data object Loading : LyricsState

    data object Missing : LyricsState

    data class Ready(val lyrics: Lyrics) : LyricsState
}

/** Pemutar penuh: sampul besar di kiri, lirik tersinkron di kanan, latar dari sampul yang diburamkan. */
@Composable
fun NowPlaying(controller: PlayerController, onClose: () -> Unit) {
    val song = controller.queue.current
    val cover = rememberCover(song?.thumbnail)
    val lyricsState by produceState<LyricsState>(LyricsState.Loading, song?.id) {
        value = LyricsState.Loading
        val s = song
        value =
            if (s == null) {
                LyricsState.Missing
            } else {
                LyricsClient.fetch(s.title, s.artists.firstOrNull()?.name.orEmpty(), s.duration)?.let { LyricsState.Ready(it) } ?: LyricsState.Missing
            }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (cover != null) {
            Image(cover, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().blur(60.dp))
            AuroraLoop(dominantColor(cover) ?: Color(0xFF8A8F9C), Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)))
        Row(Modifier.fillMaxSize().padding(36.dp), horizontalArrangement = Arrangement.spacedBy(48.dp)) {
            Column(Modifier.width(380.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                RoundIconButton(Glyph.Close, onClose)
                Box(Modifier.weight(1f))
                Box(Modifier.shadow(32.dp, RoundedCornerShape(32.dp), ambientColor = Color.Black, spotColor = Color.Black)) { CoverImage(cover, 380.dp, RoundedCornerShape(32.dp)) }
                Text(song?.title ?: "", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(song?.artists?.joinToString { it.name }.orEmpty(), style = MaterialTheme.typography.titleMedium, color = MutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                SeekRow(controller)
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TransportControls(controller) }
                Box(Modifier.weight(1f))
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                when (val state = lyricsState) {
                    LyricsState.Loading -> Text("Memuat lirik…", color = MutedText)
                    LyricsState.Missing -> Text("Lirik tidak ditemukan untuk lagu ini.", color = MutedText)
                    is LyricsState.Ready -> LyricsList(state.lyrics, controller)
                }
            }
        }
    }
}

@Composable
private fun LyricsList(lyrics: Lyrics, controller: PlayerController) {
    val active = if (lyrics.synced) LrcParser.activeIndex(lyrics.lines, controller.positionMs) else -1
    val listState = rememberLazyListState()
    LaunchedEffect(active) {
        if (active >= 0) listState.animateScrollToItem((active - 2).coerceAtLeast(0))
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(vertical = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        itemsIndexed(lyrics.lines) { index, line ->
            val isActive = index == active
            val distance = if (active >= 0) kotlin.math.abs(index - active) else 0
            val targetAlpha = if (!lyrics.synced || isActive) 1f else (0.5f - 0.1f * (distance - 1)).coerceAtLeast(0.22f)
            val alpha by animateFloatAsState(targetAlpha, tween(350))
            val size by animateFloatAsState(if (isActive) 34f else 26f, tween(350))
            Text(
                line.text,
                fontSize = size.sp,
                lineHeight = (size * 1.25f).sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                color = Color.White.copy(alpha = alpha),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .then(if (lyrics.synced) Modifier.clickable { controller.seekToMs(line.timeMs) } else Modifier)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}
