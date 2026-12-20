package com.nacitone.desktop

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Rekap dari riwayat putar: lagu terbaru sebagai kartu utama, lalu artis yang paling sering muncul. */
@Composable
fun RecapScreen(controller: PlayerController) {
    val songs = controller.recent
    if (songs.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.Center) {
            Text("Rekap", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            Text("Putar beberapa lagu dulu. Rekapmu muncul di sini.", style = MaterialTheme.typography.bodyLarge, color = MutedText)
        }
        return
    }
    val top = songs.first()
    val artists =
        remember(songs) {
            songs
                .flatMap { it.artists }
                .groupingBy { it.name }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(6)
        }
    val cover = rememberCover(top.thumbnail)
    val base = remember(cover) { cover?.let { dominantColor(it) } ?: Color(0xFF5B8CFF) }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Spacer(Modifier.height(28.dp))
            Text("Rekap", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
            Text("${songs.size} lagu terakhir kamu dengarkan", style = MaterialTheme.typography.bodyMedium, color = MutedText)
            Spacer(Modifier.height(16.dp))
            val shape = RoundedCornerShape(28.dp)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(shape)
                    .background(Color(0xFF0B0C10))
                    .border(1.dp, Brush.linearGradient(listOf(GlassStrokeStrong, Color.White.copy(alpha = 0.05f), base.copy(alpha = 0.5f))), shape)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable { controller.playFrom(songs, 0) },
            ) {
                AuroraLoop(base, Modifier.fillMaxSize())
                Row(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoverImage(cover, 172.dp, RoundedCornerShape(22.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Terakhir diputar", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.8f))
                        Text(top.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(top.artists.joinToString { it.name }, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("Artis teratas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        itemsIndexed(artists) { i, (name, count) ->
            val shape = RoundedCornerShape(20.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape).glass(shape).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(base.copy(alpha = 0.28f)).border(1.dp, base.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${i + 1}", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge)
                }
                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$count lagu", style = MaterialTheme.typography.bodySmall, color = MutedText, modifier = Modifier.width(64.dp))
            }
        }
        item { Spacer(Modifier.height(32.dp)) }
    }
}
