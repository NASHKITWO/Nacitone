package com.nacitone.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Panel "Sedang diputar" di sisi kanan: sampul besar, judul, bilah putar, dan baris lirik yang sedang dinyanyikan.
 * Hanya tampil bila ada lagu dan jendela cukup lebar.
 */
@Composable
fun NowPlayingPanel(controller: PlayerController, onOpen: () -> Unit) {
    val song = controller.queue.current ?: return
    val cover = rememberCover(song.thumbnail)
    val base = remember(cover) { cover?.let { dominantColor(it) } ?: Color(0xFF8A8F9C) }
    val lyrics by produceState<Lyrics?>(null, song.id) {
        value = null
        value = LyricsClient.fetch(song.title, song.artists.firstOrNull()?.name.orEmpty(), song.duration)
    }
    val line =
        lyrics?.let { l ->
            if (l.synced) LrcParser.activeIndex(l.lines, controller.positionMs).let { i -> if (i >= 0) l.lines[i].text else null } else null
        }
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier
            .width(300.dp)
            .fillMaxHeight()
            .padding(top = 24.dp, bottom = 12.dp, end = 24.dp)
            .clip(shape)
            .background(Color(0xFF0B0C10))
            .border(1.dp, Brush.linearGradient(listOf(GlassStrokeStrong, Color.White.copy(alpha = 0.05f), base.copy(alpha = 0.45f))), shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))) {
            AuroraLoop(base, Modifier.matchParentSizeCompat())
            Box(Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.shadow(24.dp, RoundedCornerShape(20.dp), ambientColor = Color.Black, spotColor = Color.Black)) {
                    CoverImage(cover, 232.dp, RoundedCornerShape(20.dp))
                }
            }
        }
        Text(song.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(song.artists.joinToString { it.name }, style = MaterialTheme.typography.bodyMedium, color = MutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(18.dp)).glass(RoundedCornerShape(18.dp)).padding(16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                line ?: if (lyrics == null) "Memuat lirik…" else "Tanpa lirik tersinkron",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (line != null) FontWeight.Bold else FontWeight.Normal,
                color = if (line != null) Color.White else MutedText,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PillButton("Buka pemutar penuh", onClick = onOpen, primary = false, modifier = Modifier.fillMaxWidth())
    }
}

private fun Modifier.matchParentSizeCompat(): Modifier = this.fillMaxWidth().height(260.dp)
