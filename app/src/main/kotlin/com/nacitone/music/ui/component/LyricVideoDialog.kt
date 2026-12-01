/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.nacitone.music.ui.component

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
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
import com.nacitone.music.constants.LyricVideoLengthKey
import com.nacitone.music.constants.LyricVideoQuality
import com.nacitone.music.constants.LyricVideoQualityKey
import com.nacitone.music.constants.LyricVideoStyle
import com.nacitone.music.constants.LyricVideoStyleKey
import com.nacitone.music.lyrics.LyricsUtils
import com.nacitone.music.lyrics.lyricsTextLooksSynced
import com.nacitone.music.models.MediaMetadata
import com.nacitone.music.utils.LyricVideoEncoder
import com.nacitone.music.utils.LyricVideoRenderer
import com.nacitone.music.utils.rememberEnumPreference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

private sealed interface VideoState {
    data object Idle : VideoState

    class Working(val phase: LyricVideoEncoder.Phase, val progress: Float) : VideoState

    class Done(val result: LyricVideoEncoder.Result) : VideoState

    class Failed(val message: String) : VideoState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricVideoDialog(
    mediaMetadata: MediaMetadata,
    lyricsRaw: String,
    startPositionMs: Long,
    onDismiss: () -> Unit,
    quick: Boolean = false,
    lengthOverride: LyricVideoLength? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var style by rememberEnumPreference(LyricVideoStyleKey, LyricVideoStyle.GLASS)
    var length by rememberEnumPreference(LyricVideoLengthKey, LyricVideoLength.MEDIUM)
    var quality by rememberEnumPreference(LyricVideoQualityKey, LyricVideoQuality.HD)
    var fromNow by remember { mutableStateOf(true) }
    var customIndex by remember { mutableStateOf<Int?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var state by remember { mutableStateOf<VideoState>(VideoState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }

    val synced = remember(lyricsRaw) { lyricsTextLooksSynced(lyricsRaw) }
    val lines =
        remember(lyricsRaw) {
            if (synced) LyricsUtils.parseLyrics(lyricsRaw).filter { it.text.isNotBlank() && !it.isBackground } else emptyList()
        }
    val artist = remember(mediaMetadata) { mediaMetadata.artists.joinToString { it.name } }

    val cover by produceState<Bitmap?>(null, mediaMetadata.thumbnailUrl) {
        value =
            mediaMetadata.thumbnailUrl?.let { url ->
                runCatching {
                    val request = ImageRequest.Builder(context).data(url).allowHardware(false).build()
                    SingletonImageLoader.get(context).execute(request).image?.toBitmap()
                }.getOrNull()
            }
    }

    // Rentang klip: dari baris yang sedang dinyanyikan (atau baris pertama), dibatasi sisa durasi lagu.
    val startMs =
        remember(lines, fromNow, startPositionMs, customIndex) {
            if (lines.isEmpty()) {
                0L
            } else {
                val index =
                    customIndex?.coerceIn(0, lines.lastIndex)
                        ?: if (fromNow) LyricsUtils.findCurrentLineIndex(lines, startPositionMs).coerceAtLeast(0) else 0
                (lines[index].time - 400).coerceAtLeast(0)
            }
        }
    val songMs = mediaMetadata.duration * 1000L
    val durationMs =
        remember(length, lengthOverride, startMs, songMs) {
            val wanted = (lengthOverride ?: length).seconds * 1000L
            if (songMs > 0) wanted.coerceAtMost((songMs - startMs).coerceAtLeast(5000L)) else wanted
        }

    // Pratinjau memakai penggambar yang sama dengan video, jadi yang terlihat di sini adalah hasil akhirnya.
    // Pratinjau hidup: potongan 8 detik pertama diputar berulang, jadi sorotan karaoke dan visualizer terlihat bergerak.
    val previewBitmap = remember { Bitmap.createBitmap(360, 640, Bitmap.Config.ARGB_8888) }
    var previewTick by remember { mutableStateOf(0) }
    val busy = state is VideoState.Working
    LaunchedEffect(style, cover, lines, startMs, busy) {
        // Saat video dibuat, pratinjau berhenti supaya tidak berebut CPU dengan encoder.
        if (lines.isEmpty() || busy) return@LaunchedEffect
        val renderer =
            LyricVideoRenderer(context, 360, 640, style, mediaMetadata.title, artist, cover, lines, startMs, startMs + 30_000)
        val canvas = Canvas(previewBitmap)
        val began = System.currentTimeMillis()
        while (true) {
            val t = startMs + 600 + (System.currentTimeMillis() - began) % 8000
            withContext(Dispatchers.Default) { renderer.draw(canvas, t) }
            previewTick++
            kotlinx.coroutines.delay(90)
        }
    }

    fun start() {
        state = VideoState.Working(LyricVideoEncoder.Phase.AUDIO, 0f)
        job =
            scope.launch {
                try {
                    val result =
                        LyricVideoEncoder.create(
                            context,
                            LyricVideoEncoder.Config(
                                songId = mediaMetadata.id,
                                title = mediaMetadata.title,
                                artist = artist,
                                cover = cover,
                                lines = lines,
                                startMs = startMs,
                                durationMs = durationMs,
                                style = style,
                                quality = quality,
                            ),
                        ) { phase, progress -> state = VideoState.Working(phase, progress) }
                    state = VideoState.Done(result)
                } catch (e: CancellationException) {
                    state = VideoState.Idle
                    throw e
                } catch (e: Throwable) {
                    Timber.tag("LyricVideo").e(e, "Gagal membuat video lirik")
                    state = VideoState.Failed(e.message ?: e.javaClass.simpleName)
                }
            }
    }

    // Mode cepat: pakai gaya, panjang, dan kualitas tersimpan, lalu langsung mulai membuat video.
    if (quick) {
        LaunchedEffect(synced, lines.isNotEmpty()) {
            if (!synced || lines.isEmpty() || state !is VideoState.Idle) return@LaunchedEffect
            if (mediaMetadata.thumbnailUrl != null) {
                kotlinx.coroutines.withTimeoutOrNull(4000) { snapshotFlow { cover }.first { it != null } }
            }
            if (state is VideoState.Idle) start()
        }
    }

    if (showPicker) {
        BasicAlertDialog(onDismissRequest = { showPicker = false }) {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = glassPanelColors(),
                border = glassCardBorder(),
                modifier = Modifier.padding(16.dp).fillMaxWidth(),
            ) {
                Column(Modifier.padding(vertical = 16.dp)) {
                    Text(
                        stringResource(R.string.lyric_video_pick_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                    androidx.compose.foundation.lazy.LazyColumn(Modifier.height(360.dp)) {
                        itemsIndexed(lines) { index, line ->
                            val seconds = line.time / 1000
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        customIndex = index
                                        showPicker = false
                                    }.padding(horizontal = 20.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    "%d:%02d".format(seconds / 60, seconds % 60),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.width(44.dp),
                                )
                                Text(line.text, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                            }
                        }
                    }
                }
            }
        }
    }

    BasicAlertDialog(onDismissRequest = {
        job?.cancel()
        onDismiss()
    }) {
        Card(
            shape = RoundedCornerShape(28.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            colors = glassPanelColors(),
            border = glassCardBorder(),
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.lyric_video),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))

                if (!synced || lines.isEmpty()) {
                    Text(stringResource(R.string.lyric_video_need_synced), style = MaterialTheme.typography.bodyMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
                    }
                    return@Column
                }

                Box(
                    modifier = Modifier.height(300.dp).width(169.dp).clip(RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    val tick = previewTick
                    key(tick) {
                        Image(bitmap = previewBitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(14.dp))

                val working = state is VideoState.Working
                when (val s = state) {
                    is VideoState.Working -> {
                        val label =
                            stringResource(
                                when (s.phase) {
                                    LyricVideoEncoder.Phase.AUDIO -> R.string.lyric_video_phase_audio
                                    LyricVideoEncoder.Phase.VIDEO -> R.string.lyric_video_phase_video
                                    LyricVideoEncoder.Phase.FINISH -> R.string.lyric_video_phase_finish
                                },
                            )
                        val overall =
                            when (s.phase) {
                                LyricVideoEncoder.Phase.AUDIO -> s.progress * 0.2f
                                LyricVideoEncoder.Phase.VIDEO -> 0.2f + s.progress * 0.78f
                                LyricVideoEncoder.Phase.FINISH -> 0.99f
                            }
                        Text("$label ${(overall * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { overall }, modifier = Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { job?.cancel() }) { Text(stringResource(R.string.cancel)) }
                        }
                    }

                    is VideoState.Done -> {
                        Text(stringResource(R.string.lyric_video_done), fontWeight = FontWeight.Bold)
                        if (s.result.galleryUri != null) {
                            Text(stringResource(R.string.lyric_video_saved), style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val uri = s.result.galleryUri ?: fileUri(context, s.result.file)
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW)
                                                .setDataAndType(uri, "video/mp4")
                                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                                        )
                                    }
                                },
                            ) { Text(stringResource(R.string.lyric_video_play)) }
                            Button(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val send =
                                        Intent(Intent.ACTION_SEND)
                                            .setType("video/mp4")
                                            .putExtra(Intent.EXTRA_STREAM, fileUri(context, s.result.file))
                                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    context.startActivity(Intent.createChooser(send, null))
                                },
                            ) { Text(stringResource(R.string.lyric_video_share)) }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
                        }
                    }

                    else -> {
                        if (s is VideoState.Failed) {
                            Text(
                                stringResource(R.string.lyric_video_error, s.message),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        OptionRow(stringResource(R.string.lyric_video_style)) {
                            LyricVideoStyle.entries.forEach {
                                FilterChip(
                                    selected = style == it,
                                    onClick = { style = it },
                                    label = { Text(stringResource(styleLabel(it))) },
                                )
                            }
                        }
                        OptionRow(stringResource(R.string.lyric_video_length)) {
                            LyricVideoLength.entries.forEach {
                                FilterChip(
                                    selected = length == it,
                                    onClick = { length = it },
                                    label = { Text(stringResource(R.string.lyric_video_seconds, it.seconds)) },
                                )
                            }
                        }
                        OptionRow(stringResource(R.string.lyric_video_quality)) {
                            LyricVideoQuality.entries.forEach {
                                FilterChip(
                                    selected = quality == it,
                                    onClick = { quality = it },
                                    label = { Text(stringResource(qualityLabel(it))) },
                                )
                            }
                        }
                        OptionRow(stringResource(R.string.lyric_video_start)) {
                            FilterChip(selected = customIndex == null && fromNow, onClick = { fromNow = true; customIndex = null }, label = { Text(stringResource(R.string.lyric_video_from_now)) })
                            FilterChip(selected = customIndex == null && !fromNow, onClick = { fromNow = false; customIndex = null }, label = { Text(stringResource(R.string.lyric_video_from_first)) })
                            FilterChip(selected = customIndex != null, onClick = { showPicker = true }, label = { Text(stringResource(R.string.lyric_video_pick_line)) })
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                            Spacer(Modifier.width(8.dp))
                            Button(enabled = !working, onClick = { start() }) { Text(stringResource(R.string.lyric_video_create)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionRow(label: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

private fun fileUri(context: android.content.Context, file: java.io.File) =
    FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)

fun styleLabel(style: LyricVideoStyle): Int =
    when (style) {
        LyricVideoStyle.GLASS -> R.string.lyric_video_style_glass
        LyricVideoStyle.COVER -> R.string.lyric_video_style_cover
        LyricVideoStyle.AURORA -> R.string.lyric_video_style_aurora
        LyricVideoStyle.NEON -> R.string.lyric_video_style_neon
        LyricVideoStyle.VINYL -> R.string.lyric_video_style_vinyl
        LyricVideoStyle.POSTER -> R.string.lyric_video_style_poster
    }

fun qualityLabel(quality: LyricVideoQuality): Int =
    when (quality) {
        LyricVideoQuality.HD -> R.string.lyric_video_quality_hd
        LyricVideoQuality.FULL_HD -> R.string.lyric_video_quality_full_hd
    }
