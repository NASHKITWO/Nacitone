/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.nacitone.music.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.ContentMetadata
import com.nacitone.music.constants.AudioQuality
import com.nacitone.music.constants.LyricVideoQuality
import com.nacitone.music.constants.LyricVideoStyle
import com.nacitone.music.di.DownloadCache
import com.nacitone.music.di.PlayerCache
import com.nacitone.music.lyrics.LyricsEntry
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

@EntryPoint
@InstallIn(SingletonComponent::class)
interface LyricVideoEntryPoint {
    @PlayerCache
    fun playerCache(): Cache

    @DownloadCache
    fun downloadCache(): Cache
}

/**
 * Membuat video lirik MP4 (H.264 + AAC) langsung di perangkat tanpa pustaka tambahan.
 * Audio diambil dari cache pemutar atau diunduh, dipotong sesuai rentang, lalu di-encode ulang ke AAC
 * supaya format sumber apa pun (Opus/WebM atau AAC/M4A) tetap bisa masuk ke MP4.
 * Frame digambar dengan Canvas ke Bitmap lalu dikonversi ke YUV dengan stempel waktu eksplisit,
 * jadi durasi video tepat dan tidak bergantung pada kecepatan render.
 */
@OptIn(UnstableApi::class)
object LyricVideoEncoder {
    const val FPS = 30
    private const val MAX_DOWNLOAD_BYTES = 40L * 1024 * 1024
    private const val TIMEOUT_US = 10_000L

    enum class Phase { AUDIO, VIDEO, FINISH }

    class Config(
        val songId: String,
        val title: String,
        val artist: String,
        val cover: Bitmap?,
        val lines: List<LyricsEntry>,
        val startMs: Long,
        val durationMs: Long,
        val style: LyricVideoStyle,
        val quality: LyricVideoQuality,
    )

    class Result(val file: File, val galleryUri: Uri?)

    private class Sample(val data: ByteArray, val ptsUs: Long, val flags: Int)

    suspend fun create(
        context: Context,
        config: Config,
        onProgress: (Phase, Float) -> Unit,
    ): Result =
        withContext(Dispatchers.IO) {
            val job = currentCoroutineContext().job
            val check = { job.ensureActive() }
            val dir = File(context.cacheDir, "lyric_videos").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val audioFile = File(dir, "audio.tmp")
            val safeName = config.title.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifBlank { "lirik" }.take(40)
            val output = File(dir, "Nacitone - $safeName.mp4")
            try {
                onProgress(Phase.AUDIO, 0f)
                fetchAudio(context, config.songId, audioFile, check) { onProgress(Phase.AUDIO, it * 0.5f) }
                val (audioFormat, audioSamples) =
                    transcodeAudio(audioFile, config.startMs * 1000, config.durationMs * 1000, check) {
                        onProgress(Phase.AUDIO, 0.5f + it * 0.5f)
                    }
                encodeVideoAndMux(context, config, output, audioFormat, audioSamples, check) { onProgress(Phase.VIDEO, it) }
                onProgress(Phase.FINISH, 0f)
                val gallery = saveToGallery(context, output)
                Result(output, gallery)
            } catch (t: Throwable) {
                output.delete()
                throw t
            } finally {
                audioFile.delete()
            }
        }

    // ---------------------------------------------------------------- audio source

    private fun isFullyCached(cache: Cache, key: String): Boolean {
        val length = ContentMetadata.getContentLength(cache.getContentMetadata(key))
        return length > 0 && cache.isCached(key, 0, length)
    }

    private fun copyFromCache(cache: Cache, key: String, out: File, check: () -> Unit) {
        val source =
            CacheDataSource
                .Factory()
                .setCache(cache)
                .setCacheWriteDataSinkFactory(null)
                .createDataSource()
        try {
            source.open(DataSpec.Builder().setUri(Uri.parse("https://cache.local/$key")).setKey(key).build())
            FileOutputStream(out).use { os ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    check()
                    val n = source.read(buffer, 0, buffer.size)
                    if (n < 0) break
                    os.write(buffer, 0, n)
                }
            }
        } finally {
            runCatching { source.close() }
        }
    }

    private suspend fun fetchAudio(
        context: Context,
        songId: String,
        out: File,
        check: () -> Unit,
        onProgress: (Float) -> Unit,
    ) {
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, LyricVideoEntryPoint::class.java)
        for (cache in listOf(entry.playerCache(), entry.downloadCache())) {
            if (runCatching { isFullyCached(cache, songId) }.getOrDefault(false)) {
                val copied = runCatching { copyFromCache(cache, songId, out, check) }
                if (copied.isSuccess && out.length() > 0) {
                    onProgress(1f)
                    return
                }
                out.delete()
            }
        }
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val data =
            InnerTubeXPlayer
                .playerResponseForPlayback(
                    videoId = songId,
                    audioQuality = AudioQuality.AUTO,
                    connectivityManager = cm,
                ).getOrThrow()
        var position = 0L
        var total = Long.MAX_VALUE
        val chunk = if (data.rangeChunkSizeBytes > 0) data.rangeChunkSizeBytes else 10L * 1024 * 1024
        FileOutputStream(out).use { os ->
            while (position < total && position < MAX_DOWNLOAD_BYTES) {
                check()
                val connection = URL(data.streamUrl).openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = 15_000
                    connection.readTimeout = 20_000
                    data.streamHeaders.forEach { (k, v) -> connection.setRequestProperty(k, v) }
                    if (data.useRangeChunks || position > 0) {
                        val end = if (data.useRangeChunks) (position + chunk - 1).toString() else ""
                        connection.setRequestProperty("Range", "bytes=$position-$end")
                    }
                    val code = connection.responseCode
                    if (code !in 200..299) throw IOException("HTTP $code")
                    val contentRange = connection.getHeaderField("Content-Range")
                    if (contentRange != null) {
                        total = contentRange.substringAfter('/').toLongOrNull() ?: Long.MAX_VALUE
                    }
                    val buffer = ByteArray(64 * 1024)
                    connection.inputStream.use { input ->
                        while (true) {
                            check()
                            val n = input.read(buffer)
                            if (n < 0) break
                            os.write(buffer, 0, n)
                            position += n
                            if (total != Long.MAX_VALUE) onProgress((position.toFloat() / total).coerceIn(0f, 1f))
                            if (position >= MAX_DOWNLOAD_BYTES) break
                        }
                    }
                    if (contentRange == null) break // seluruh isi sudah diterima dalam satu respons
                } finally {
                    connection.disconnect()
                }
            }
        }
        onProgress(1f)
        if (out.length() == 0L) throw IOException("audio kosong")
    }

    // ---------------------------------------------------------------- audio transcode

    private fun transcodeAudio(
        file: File,
        startUs: Long,
        durationUs: Long,
        check: () -> Unit,
        onProgress: (Float) -> Unit,
    ): Pair<MediaFormat, List<Sample>> {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        try {
            extractor.setDataSource(file.path)
            val track =
                (0 until extractor.trackCount).firstOrNull {
                    extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
                } ?: throw IOException("tidak ada trek audio")
            extractor.selectTrack(track)
            val inputFormat = extractor.getTrackFormat(track)
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            decoder = MediaCodec.createDecoderByType(inputFormat.getString(MediaFormat.KEY_MIME)!!)
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()

            val samples = ArrayList<Sample>()
            var outputFormat: MediaFormat? = null
            var sampleRate = 0
            var channels = 0
            var pcmSamplesFed = 0L
            var inputDone = false
            var decoderDone = false
            var encoderInputEos = false
            var encoderDone = false
            val info = MediaCodec.BufferInfo()
            val encInfo = MediaCodec.BufferInfo()

            fun drainEncoder() {
                val enc = encoder ?: return
                while (true) {
                    val index = enc.dequeueOutputBuffer(encInfo, 0)
                    when {
                        index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> outputFormat = enc.outputFormat
                        index >= 0 -> {
                            val buf = enc.getOutputBuffer(index)!!
                            if (encInfo.size > 0 && encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                                val bytes = ByteArray(encInfo.size)
                                buf.position(encInfo.offset)
                                buf.get(bytes)
                                samples.add(Sample(bytes, encInfo.presentationTimeUs, encInfo.flags))
                            }
                            if (encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) encoderDone = true
                            enc.releaseOutputBuffer(index, false)
                        }
                        else -> return
                    }
                }
            }

            fun queueEncoder(data: java.nio.ByteBuffer, size: Int, eos: Boolean) {
                val enc = encoder ?: return
                var offset = 0
                if (size == 0 && eos) {
                    while (true) {
                        val i = enc.dequeueInputBuffer(TIMEOUT_US)
                        if (i >= 0) {
                            enc.queueInputBuffer(i, 0, 0, pcmSamplesFed * 1_000_000 / sampleRate, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            encoderInputEos = true
                            return
                        }
                        drainEncoder()
                    }
                }
                while (offset < size) {
                    val i = enc.dequeueInputBuffer(TIMEOUT_US)
                    if (i < 0) {
                        drainEncoder()
                        continue
                    }
                    val target = enc.getInputBuffer(i)!!
                    target.clear()
                    val n = minOf(size - offset, target.capacity())
                    val slice = data.duplicate()
                    slice.position(offset)
                    slice.limit(offset + n)
                    target.put(slice)
                    enc.queueInputBuffer(i, 0, n, pcmSamplesFed * 1_000_000 / sampleRate, 0)
                    pcmSamplesFed += n / (2L * channels)
                    offset += n
                    drainEncoder()
                }
            }

            while (!encoderDone) {
                check()
                if (!inputDone) {
                    val i = decoder.dequeueInputBuffer(TIMEOUT_US)
                    if (i >= 0) {
                        val buf = decoder.getInputBuffer(i)!!
                        val size = extractor.readSampleData(buf, 0)
                        val time = extractor.sampleTime
                        if (size < 0 || time > startUs + durationUs + 500_000) {
                            decoder.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(i, 0, size, time, 0)
                            extractor.advance()
                        }
                    }
                }
                if (!decoderDone) {
                    val index = decoder.dequeueOutputBuffer(info, TIMEOUT_US)
                    when {
                        index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val f = decoder.outputFormat
                            sampleRate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtMost(2)
                            if (encoder == null) {
                                val aac = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels)
                                aac.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                                aac.setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                                aac.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
                                encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                                encoder!!.configure(aac, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                                encoder!!.start()
                            }
                        }
                        index >= 0 -> {
                            val eos = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                            val relative = info.presentationTimeUs - startUs
                            val usable = info.size > 0 && relative >= 0 && encoder != null
                            if (usable && relative < durationUs) {
                                queueEncoder(decoder.getOutputBuffer(index)!!.also { it.position(info.offset).limit(info.offset + info.size) }, info.size, false)
                                onProgress((relative.toFloat() / durationUs).coerceIn(0f, 1f))
                            }
                            decoder.releaseOutputBuffer(index, false)
                            if (eos || relative >= durationUs) {
                                decoderDone = true
                                if (encoder != null && !encoderInputEos) queueEncoder(java.nio.ByteBuffer.allocate(0), 0, true)
                            }
                        }
                    }
                } else {
                    if (encoder == null) throw IOException("audio tidak bisa didekode")
                    drainEncoder()
                }
            }
            val format = outputFormat ?: throw IOException("encoder audio tidak menghasilkan format")
            if (samples.isEmpty()) throw IOException("audio tidak menghasilkan data")
            return format to samples
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            extractor.release()
        }
    }

    // ---------------------------------------------------------------- video + mux

    private fun encodeVideoAndMux(
        context: Context,
        config: Config,
        output: File,
        audioFormat: MediaFormat,
        audioSamples: List<Sample>,
        check: () -> Unit,
        onProgress: (Float) -> Unit,
    ) {
        val width = config.quality.width
        val height = config.quality.height
        val format =
            MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, config.quality.bitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val muxer = MediaMuxer(output.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerStarted = false
        var videoTrack = -1
        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()
            val info = MediaCodec.BufferInfo()

            fun startMuxerIfReady(outputFormat: MediaFormat) {
                videoTrack = muxer.addTrack(outputFormat)
                val audioTrack = muxer.addTrack(audioFormat)
                muxer.start()
                muxerStarted = true
                val ai = MediaCodec.BufferInfo()
                for (s in audioSamples) {
                    ai.set(0, s.data.size, s.ptsUs, s.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM.inv())
                    muxer.writeSampleData(audioTrack, java.nio.ByteBuffer.wrap(s.data), ai)
                }
            }

            fun drain(untilEos: Boolean): Boolean {
                while (true) {
                    check()
                    val index = encoder.dequeueOutputBuffer(info, if (untilEos) TIMEOUT_US else 0)
                    when {
                        index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> startMuxerIfReady(encoder.outputFormat)
                        index >= 0 -> {
                            val buf = encoder.getOutputBuffer(index)!!
                            if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && muxerStarted) {
                                buf.position(info.offset)
                                buf.limit(info.offset + info.size)
                                muxer.writeSampleData(videoTrack, buf, info)
                            }
                            val eos = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                            encoder.releaseOutputBuffer(index, false)
                            if (eos) return true
                        }
                        index == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!untilEos) return false
                        else -> if (!untilEos) return false
                    }
                }
            }

            val renderer =
                LyricVideoRenderer(
                    context = context,
                    width = width,
                    height = height,
                    style = config.style,
                    title = config.title,
                    artist = config.artist,
                    cover = config.cover,
                    lines = config.lines,
                    startMs = config.startMs,
                    endMs = config.startMs + config.durationMs,
                )
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val pixels = IntArray(width * height)
            val totalFrames = (config.durationMs * FPS / 1000).toInt().coerceAtLeast(1)

            for (frame in 0 until totalFrames) {
                check()
                renderer.draw(canvas, config.startMs + frame * 1000L / FPS)
                bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
                var index: Int
                while (true) {
                    index = encoder.dequeueInputBuffer(TIMEOUT_US)
                    if (index >= 0) break
                    drain(false)
                    check()
                }
                fillYuv(encoder.getInputImage(index)!!, pixels, width, height)
                encoder.queueInputBuffer(index, 0, width * height * 3 / 2, frame * 1_000_000L / FPS, 0)
                drain(false)
                if (frame % 5 == 0) onProgress(frame.toFloat() / totalFrames)
            }
            bitmap.recycle()

            while (true) {
                val index = encoder.dequeueInputBuffer(TIMEOUT_US)
                if (index >= 0) {
                    encoder.queueInputBuffer(index, 0, 0, totalFrames * 1_000_000L / FPS, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    break
                }
                drain(false)
            }
            drain(true)
            onProgress(1f)
        } finally {
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun fillYuv(image: android.media.Image, pixels: IntArray, width: Int, height: Int) {
        val planes = image.planes
        val yBuf = planes[0].buffer
        val yStride = planes[0].rowStride
        val yPixel = planes[0].pixelStride
        val uBuf = planes[1].buffer
        val uStride = planes[1].rowStride
        val uPixel = planes[1].pixelStride
        val vBuf = planes[2].buffer
        val vStride = planes[2].rowStride
        val vPixel = planes[2].pixelStride
        val row = ByteArray(width)
        for (y in 0 until height) {
            val base = y * width
            for (x in 0 until width) {
                val p = pixels[base + x]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                row[x] = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).toByte()
            }
            if (yPixel == 1) {
                yBuf.position(y * yStride)
                yBuf.put(row, 0, width)
            } else {
                for (x in 0 until width) yBuf.put(y * yStride + x * yPixel, row[x])
            }
            if (y % 2 == 0) {
                val cy = y / 2
                for (x in 0 until width / 2) {
                    val p = pixels[base + x * 2]
                    val r = (p shr 16) and 0xFF
                    val g = (p shr 8) and 0xFF
                    val b = p and 0xFF
                    uBuf.put(cy * uStride + x * uPixel, (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).toByte())
                    vBuf.put(cy * vStride + x * vPixel, (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).toByte())
                }
            }
        }
    }

    // ---------------------------------------------------------------- gallery

    private fun saveToGallery(context: Context, file: File): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val resolver = context.contentResolver
            val values =
                ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Nacitone")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            uri
        }.onFailure { Timber.tag("LyricVideo").w(it, "Gagal menyimpan ke galeri") }.getOrNull()
    }
}
