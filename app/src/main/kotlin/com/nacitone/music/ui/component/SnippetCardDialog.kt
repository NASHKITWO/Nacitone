/**
 * Nacitone (C) 2026
 * Licensed under GPL-3.0
 */

package com.nacitone.music.ui.component

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.nacitone.music.R
import com.nacitone.music.constants.LyricVideoLength
import com.nacitone.music.constants.LyricVideoStyle
import com.nacitone.music.constants.LyricVideoStyleKey
import com.nacitone.music.lyrics.LyricsUtils
import com.nacitone.music.lyrics.lyricsTextLooksSynced
import com.nacitone.music.models.MediaMetadata
import com.nacitone.music.utils.LyricVideoRenderer
import com.nacitone.music.utils.rememberEnumPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

/**
 * Kartu cuplikan lagu: satu ketukan dari layar pemutar menghasilkan gambar 1080x1920
 * (sampul + baris lirik yang sedang dinyanyikan) atau video 15 detik, memakai gaya Video lirik tersimpan.
 */
@Composable
fun SnippetCardDialog(
    mediaMetadata: MediaMetadata,
    lyricsRaw: String,
    positionMs: Long,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val style by rememberEnumPreference(LyricVideoStyleKey, LyricVideoStyle.GLASS)
    var showVideo by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val artist = remember(mediaMetadata) { mediaMetadata.artists.joinToString { it.name } }
    val synced = remember(lyricsRaw) { lyricsTextLooksSynced(lyricsRaw) }
    val lines =
        remember(lyricsRaw) {
            if (synced) LyricsUtils.parseLyrics(lyricsRaw).filter { it.text.isNotBlank() && !it.isBackground } else emptyList()
        }
    val cover by produceState<Bitmap?>(null, mediaMetadata.thumbnailUrl) {
        value =
            mediaMetadata.thumbnailUrl?.let { url ->
                runCatching {
                    val request = ImageRequest.Builder(context).data(url).allowHardware(false).build()
                    SingletonImageLoader.get(context).execute(request).image?.toBitmap()
                }.getOrNull()
            }
    }

    // Waktu kartu: baris yang sedang dinyanyikan, digeser sedikit agar sorotan karaoke sudah terlihat.
    val cardTimeMs =
        remember(lines, positionMs) {
            if (lines.isEmpty()) 0L else {
                val index = LyricsUtils.findCurrentLineIndex(lines, positionMs).coerceAtLeast(0)
                lines[index].time + 1200
            }
        }

    suspend fun renderCard(width: Int, height: Int): Bitmap =
        withContext(Dispatchers.Default) {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            LyricVideoRenderer(
                context, width, height, style, mediaMetadata.title, artist, cover, lines,
                (cardTimeMs - 1200).coerceAtLeast(0), cardTimeMs + 30_000,
            ).draw(Canvas(bitmap), cardTimeMs)
            bitmap
        }

    val preview by produceState<Bitmap?>(null, lines, cover, style, cardTimeMs) {
        value = if (lines.isEmpty()) null else renderCard(360, 640)
    }

    if (showVideo) {
        LyricVideoDialog(
            mediaMetadata = mediaMetadata,
            lyricsRaw = lyricsRaw,
            startPositionMs = positionMs,
            onDismiss = {
                showVideo = false
                onDismiss()
            },
            quick = true,
            lengthOverride = LyricVideoLength.SHORT,
        )
        return
    }

    BasicAlertDialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(28.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            colors = glassPanelColors(),
            border = glassCardBorder(),
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(R.string.snippet_card),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                val shown = preview
                if (!synced || lines.isEmpty() || shown == null) {
                    Text(stringResource(R.string.lyric_video_need_synced), style = MaterialTheme.typography.bodyMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
                    }
                    return@Column
                }
                Image(
                    bitmap = shown.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(320.dp).clip(RoundedCornerShape(16.dp)),
                )
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            busy = true
                            scope.launch {
                                runCatching {
                                    val file =
                                        withContext(Dispatchers.IO) {
                                            val bitmap = renderCard(1080, 1920)
                                            val dir = File(context.cacheDir, "snippet_cards").apply { mkdirs() }
                                            dir.listFiles()?.forEach { it.delete() }
                                            File(dir, "nacitone_${mediaMetadata.id}.png").also { f ->
                                                f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                                            }
                                        }
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
                                    context.startActivity(
                                        Intent
                                            .createChooser(
                                                Intent(Intent.ACTION_SEND).apply {
                                                    type = "image/png"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                },
                                                null,
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }.onFailure { Timber.tag("SnippetCard").e(it, "Gagal membagikan kartu") }
                                busy = false
                            }
                        },
                    ) { Text(stringResource(R.string.snippet_card_image)) }
                    OutlinedButton(
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                        onClick = { showVideo = true },
                    ) { Text(stringResource(R.string.snippet_card_video)) }
                }
            }
        }
    }
}
