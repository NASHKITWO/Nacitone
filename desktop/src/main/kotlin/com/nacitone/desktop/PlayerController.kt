package com.nacitone.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nacitone.innertube.YouTube
import com.nacitone.innertube.models.SongItem
import com.nacitone.innertube.models.WatchEndpoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Menggabungkan antrean, pemutar VLC, dan status layar. Semua perubahan state terjadi di thread UI;
 * kejadian dari VLC diteruskan lewat scope.launch. Setiap pemutaran punya nomor generasi: kejadian VLC
 * (selesai/galat) diabaikan selama lagu baru masih dimuat dan hanya diproses sekali per generasi, jadi
 * lagu lama tidak bisa membatalkan pilihan pengguna dan satu kegagalan tidak melompati dua lagu.
 */
class PlayerController(
    private val scope: CoroutineScope,
    private val audio: AudioPlayer,
    private val history: HistoryStore = HistoryStore(),
    val library: LibraryStore = LibraryStore(),
    val settings: SettingsStore = SettingsStore(),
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
    var volume by mutableFloatStateOf(if (settings.rememberVolume) settings.savedVolume else 80f)
        private set
    var vlcMissing by mutableStateOf(false)
        private set
    var recent by mutableStateOf(history.load())
        private set
    var repeat by mutableStateOf(Repeat.Off)
        private set
    var shuffle by mutableStateOf(false)
        private set

    private var loadJob: Job? = null
    private var generation = 0
    private var handledGeneration = -1
    private var ended = false
    private var originalItems: List<SongItem> = emptyList()
    private val errors = ErrorBudget()

    // Inisialisasi VLC (pencarian pustaka native) bisa lambat: jangan tahan frame pertama.
    private val initJob: Job

    init {
        audio.onFinished = { scope.launch { onVlcFinished() } }
        audio.onError = { scope.launch { onVlcError() } }
        initJob =
            scope.launch {
                val ok = withContext(Dispatchers.IO) { audio.init() }
                if (ok) {
                    audio.setVolume(volume.toInt())
                    audio.setEqualizer(settings.equalizer)
                } else {
                    vlcMissing = true
                    status = VLC_MESSAGE
                }
            }
    }

    fun showStatus(text: String) {
        status = text
    }

    /** Pengubahan antrean harus ikut ke daftar asli supaya mematikan acak tidak membuang perubahan. */
    private fun syncOriginal(edit: (List<SongItem>) -> List<SongItem>) {
        originalItems = edit(originalItems.ifEmpty { queue.items })
    }

    fun playNext(song: SongItem) {
        if (queue.current == null) return playFrom(listOf(song), 0)
        queue = queue.insertNext(song)
        syncOriginal { it + song }
        status = "Diputar berikutnya: ${song.title}"
    }

    fun addToQueue(song: SongItem) {
        if (queue.current == null) return playFrom(listOf(song), 0)
        queue = queue.append(song)
        syncOriginal { it + song }
        status = "Ditambahkan ke antrean: ${song.title}"
    }

    fun removeFromQueue(at: Int) {
        val gone = queue.items.getOrNull(at) ?: return
        val next = queue.removeAt(at)
        if (next === queue) return
        queue = next
        syncOriginal { list -> list.indexOfFirst { it.id == gone.id }.let { i -> if (i < 0) list else list.filterIndexed { j, _ -> j != i } } }
    }

    fun moveInQueue(from: Int, to: Int) {
        val next = queue.move(from, to)
        if (next !== queue) {
            queue = next
            if (!shuffle) originalItems = next.items
        }
    }

    private var radioEndpoint: WatchEndpoint? = null
    private var radioContinuation: String? = null
    private var radioJob: Job? = null

    /** Putar [song] lalu lagu-lagu mirip dari radio YouTube Music; antrean diperpanjang otomatis di dekat akhir. */
    fun startRadio(song: SongItem) {
        radioJob?.cancel()
        status = "Memuat radio dari ${song.title}…"
        radioJob =
            scope.launch {
                val endpoint = WatchEndpoint(videoId = song.id, playlistId = "RDAMVM" + song.id)
                withContext(Dispatchers.IO) { YouTube.next(endpoint) }
                    .onSuccess { page ->
                        val songs = listOf(song) + Taste.rank(page.items.filter { it.id != song.id }, recent, library.liked)
                        radioEndpoint = page.endpoint
                        radioContinuation = page.continuation
                        playFrom(songs, 0)
                        radioActive = true
                    }.onFailure { status = "Radio gagal dimuat: ${it.message ?: "periksa koneksi internet"}" }
            }
    }

    private var radioActive = false

    private fun extendRadioIfNeeded() {
        val cont = radioContinuation ?: return
        val endpoint = radioEndpoint ?: return
        if (!radioActive || radioJob?.isActive == true || queue.items.size - queue.index > 3) return
        radioJob =
            scope.launch {
                withContext(Dispatchers.IO) { YouTube.next(endpoint, cont) }
                    .onSuccess { page ->
                        val known = queue.items.mapTo(HashSet()) { it.id }
                        val fresh = Taste.rank(page.items.filter { known.add(it.id) }, recent, library.liked)
                        radioContinuation = page.continuation
                        radioEndpoint = page.endpoint
                        if (fresh.isNotEmpty()) {
                            queue = queue.copy(items = queue.items + fresh)
                            syncOriginal { it + fresh }
                        }
                    }
            }
    }

    fun toggleLike(song: SongItem) {
        status = if (library.toggleLike(song)) "Disukai: ${song.title}" else "Batal suka: ${song.title}"
    }

    /** Putar [index] dari [songs]; antrean diganti dengan daftar ini. */
    /** Simpan seluruh antrean sebagai playlist lokal baru bernama "Antrean tanggal jam". */
    fun saveQueueAsPlaylist() {
        val stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd-MM HH.mm"))
        val name = library.createPlaylistFrom("Antrean $stamp", queue.items)
        status = if (name != null) "Antrean disimpan: $name" else "Antrean kosong"
    }

    fun playFrom(songs: List<SongItem>, index: Int) {
        val q = PlayQueue(songs, repeat = repeat).jump(index) ?: return
        radioActive = false
        originalItems = songs
        queue = if (shuffle) shuffled(q) else q
        errors.reset()
        load()
    }

    /** Lagu yang sedang diputar tetap di depan, sisanya diacak. */
    private fun shuffled(q: PlayQueue): PlayQueue {
        val current = q.current ?: return q
        val rest = q.items.filterIndexed { i, _ -> i != q.index }.shuffled()
        return q.copy(items = listOf(current) + rest, index = 0)
    }

    fun toggleShuffle() {
        shuffle = !shuffle
        val current = queue.current ?: return
        queue =
            if (shuffle) {
                originalItems = queue.items
                shuffled(queue)
            } else {
                val restored = originalItems.ifEmpty { queue.items }
                queue.copy(items = restored, index = restored.indexOfFirst { it.id == current.id }.coerceAtLeast(0))
            }
    }

    fun cycleRepeat() {
        repeat = Repeat.entries[(repeat.ordinal + 1) % Repeat.entries.size]
        queue = queue.copy(repeat = repeat)
    }

    fun togglePause() {
        if (queue.current == null || isLoading) return
        if (ended) {
            load()
            return
        }
        // Model jadi sumber kebenaran; status VLC baru terbaca setelah lagu benar-benar berjalan.
        val pause = isPlaying
        audio.setPaused(pause)
        isPlaying = !pause
    }

    fun next() = advance(auto = false)

    fun previous() {
        if (queue.current == null) return
        // Lebih dari 3 detik berjalan: ulang lagu ini dulu, seperti pemutar umumnya.
        if (positionMs > 3000L || !queue.hasPrevious) {
            if (isLoading || ended || lengthMs == 0L) {
                errors.reset()
                load()
            } else {
                audio.seek(0f)
                positionMs = 0L
            }
            return
        }
        queue = queue.previous()
        errors.reset()
        load()
    }

    fun seek(fraction: Float) {
        if (lengthMs > 0 && fraction.isFinite()) {
            val f = fraction.coerceIn(0f, 1f)
            audio.seek(f)
            positionMs = (lengthMs * f).toLong()
        }
    }

    /** Lompat ke [ms] milidetik, mis. dari klik baris lirik. */
    fun seekToMs(ms: Long) {
        if (lengthMs > 0) seek(ms.toFloat() / lengthMs)
    }

    fun changeVolume(value: Float) {
        if (!value.isFinite()) return
        volume = value.coerceIn(0f, 100f)
        audio.setVolume(volume.toInt())
        settings.updateVolume(volume)
    }

    fun equalizerPresets(): List<String> = audio.equalizerPresets()

    fun chooseEqualizer(name: String?) {
        settings.updateEqualizer(name)
        audio.setEqualizer(name)
    }

    /** Waktu (ms epoch) saat timer tidur menghentikan lagu; null = timer mati. */
    var sleepEndsAtMs by mutableStateOf<Long?>(null)
        private set
    private var sleepJob: Job? = null

    /** Hentikan putar setelah [minutes] menit; 0 mematikan timer. */
    fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            sleepEndsAtMs = null
            return
        }
        val ms = minutes * 60_000L
        sleepEndsAtMs = System.currentTimeMillis() + ms
        sleepJob =
            scope.launch {
                kotlinx.coroutines.delay(ms)
                sleepEndsAtMs = null
                if (isPlaying) togglePause()
                status = "Timer tidur selesai: pemutaran dijeda"
            }
    }

    /** Dipanggil berkala oleh UI untuk menyegarkan posisi dan status putar. */
    fun refresh() {
        if (vlcMissing || isLoading || ended || queue.current == null) return
        runCatching {
            val time = audio.timeMs().coerceAtLeast(0L)
            val length = audio.lengthMs().coerceAtLeast(0L)
            positionMs = time
            lengthMs = length
            // Saat VLC masih membuka/menyangga (waktu 0, panjang belum ada) pertahankan status model.
            if (time > 0L || length > 0L) isPlaying = audio.isPlaying
        }
    }

    fun shutdown() {
        loadJob?.cancel()
        initJob.cancel()
        audio.release()
    }

    private fun onVlcFinished() {
        if (isLoading || handledGeneration == generation) return
        handledGeneration = generation
        if (repeat == Repeat.One && queue.current != null) {
            errors.reset()
            load()
        } else {
            advance(auto = true)
        }
    }

    private fun onVlcError() {
        if (isLoading || handledGeneration == generation) return
        handledGeneration = generation
        onPlaybackError("Pemutar melaporkan kesalahan")
    }

    private fun advance(auto: Boolean) {
        val nextQueue = queue.next()
        if (nextQueue == null) {
            if (auto && repeat == Repeat.Off && queue.current != null) {
                // Antrean habis: lanjutkan otomatis dengan radio yang disesuaikan selera.
                startRadio(queue.current!!)
                return
            }
            if (auto) {
                ended = true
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
        extendRadioIfNeeded()
        loadJob?.cancel()
        generation++
        ended = false
        isLoading = true
        isPlaying = false
        positionMs = 0L
        lengthMs = 0L
        status = "Memuat ${song.title}…"
        // Hentikan lagu lama segera supaya tidak terus terdengar di bawah judul baru.
        if (!vlcMissing) runCatching { audio.stop() }
        loadJob =
            scope.launch {
                try {
                    initJob.join()
                    if (vlcMissing) {
                        isLoading = false
                        status = VLC_MESSAGE
                        return@launch
                    }
                    val stream = withContext(Dispatchers.IO) { Streams.resolve(song.id, settings.quality) }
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
        if (errors.failAndCanSkip() && queue.canAdvance) {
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
