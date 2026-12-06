package com.nacitone.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nacitone.innertube.models.SongItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Menggabungkan antrean, pemutar VLC, dan status layar. Semua perubahan state terjadi di thread UI;
 * kejadian dari VLC diteruskan lewat scope.launch. Setiap permintaan putar membatalkan permintaan sebelumnya,
 * jadi klik cepat berulang tidak membuat dua lagu bertumpuk.
 */
class PlayerController(
    private val scope: CoroutineScope,
    private val audio: AudioPlayer,
    private val history: HistoryStore = HistoryStore(),
) {
    var queue by mutableStateOf(PlayQueue())
        private set
    var status by mutableStateOf("Cari lagu untuk mulai.")
        private set
    var isLoading by mutableStateOf(false)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var positionMs by mutableStateOf(0L)
        private set
    var lengthMs by mutableStateOf(0L)
        private set
    var volume by mutableFloatStateOf(80f)
        private set
    var vlcMissing by mutableStateOf(false)
        private set
    var recent by mutableStateOf(history.load())
        private set

    private var loadJob: Job? = null
    private val errors = ErrorBudget()

    init {
        audio.onFinished = { scope.launch { advance(auto = true) } }
        audio.onError = { scope.launch { onPlaybackError("Pemutar melaporkan kesalahan") } }
        vlcMissing = !audio.init()
        if (vlcMissing) status = VLC_MESSAGE
        else audio.setVolume(volume.toInt())
    }

    fun showStatus(text: String) {
        status = text
    }

    /** Putar [index] dari [songs]; antrean diganti dengan daftar ini. */
    fun playFrom(songs: List<SongItem>, index: Int) {
        val q = PlayQueue(songs).jump(index) ?: return
        queue = q
        errors.reset()
        load()
    }

    fun togglePause() {
        if (queue.current == null || isLoading) return
        val shouldPause = audio.isPlaying
        audio.setPaused(shouldPause)
        isPlaying = !shouldPause
    }

    fun next() = advance(auto = false)

    fun previous() {
        if (queue.current == null) return
        // Lebih dari 3 detik berjalan: ulang lagu ini dulu, seperti pemutar umumnya.
        if (positionMs > 3000L || !queue.hasPrevious) {
            if (positionMs > 3000L) audio.seek(0f) else load()
            return
        }
        queue = queue.previous()
        errors.reset()
        load()
    }

    fun seek(fraction: Float) {
        if (lengthMs > 0) {
            audio.seek(fraction)
            positionMs = (lengthMs * fraction.coerceIn(0f, 1f)).toLong()
        }
    }

    /** Lompat ke [ms] milidetik, mis. dari klik baris lirik. */
    fun seekToMs(ms: Long) {
        if (lengthMs > 0) seek(ms.toFloat() / lengthMs)
    }

    fun changeVolume(value: Float) {
        volume = value.coerceIn(0f, 100f)
        audio.setVolume(volume.toInt())
    }

    /** Dipanggil berkala oleh UI untuk menyegarkan posisi dan status putar. */
    fun refresh() {
        if (vlcMissing || isLoading || queue.current == null) return
        runCatching {
            positionMs = audio.timeMs().coerceAtLeast(0L)
            lengthMs = audio.lengthMs().coerceAtLeast(0L)
            isPlaying = audio.isPlaying
        }
    }

    fun shutdown() {
        loadJob?.cancel()
        audio.release()
    }

    private fun advance(auto: Boolean) {
        val nextQueue = queue.next()
        if (nextQueue == null) {
            if (auto) {
                isPlaying = false
                positionMs = 0L
                status = "Antrean selesai."
            }
            return
        }
        queue = nextQueue
        if (!auto) errors.reset()
        load()
    }

    private fun load() {
        val song = queue.current ?: return
        if (vlcMissing) {
            status = VLC_MESSAGE
            return
        }
        loadJob?.cancel()
        isLoading = true
        isPlaying = false
        positionMs = 0L
        lengthMs = 0L
        status = "Memuat ${song.title}…"
        loadJob =
            scope.launch {
                try {
                    val stream = withContext(Dispatchers.IO) { Streams.resolve(song.id) }
                    ensureActive()
                    val resolved = stream.getOrElse { return@launch onPlaybackError(it.message ?: "stream tidak tersedia") }
                    withContext(Dispatchers.IO) { audio.play(resolved) }
                    ensureActive()
                    errors.reset()
                    isLoading = false
                    isPlaying = true
                    status = "Memutar: ${song.title}"
                    recent = withContext(Dispatchers.IO) { history.add(song) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    onPlaybackError(e.message ?: e::class.simpleName.orEmpty())
                }
            }
    }

    private fun onPlaybackError(reason: String) {
        isLoading = false
        isPlaying = false
        if (errors.failAndCanSkip() && queue.hasNext) {
            status = "Gagal memutar, lanjut ke lagu berikutnya ($reason)"
            queue = queue.next() ?: return
            load()
        } else {
            status = "Gagal memutar: $reason"
        }
    }

    companion object {
        const val VLC_MESSAGE = "VLC belum terpasang. Pasang VLC dari videolan.org, lalu buka ulang aplikasi."
    }
}
