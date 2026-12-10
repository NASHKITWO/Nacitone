package com.nacitone.desktop

import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter

/**
 * Pemutar audio berbasis VLC (vlcj). VLC harus terpasang di komputer; ketiadaannya dilaporkan lewat [init],
 * bukan crash. Callback VLC datang dari thread asli dan tidak boleh memanggil VLC lagi, jadi hanya meneruskan
 * kejadian ke [onFinished] dan [onError].
 */
class AudioPlayer {
    private val lock = Any()
    @Volatile
    private var factory: MediaPlayerFactory? = null

    @Volatile
    private var player: MediaPlayer? = null

    @Volatile
    private var released = false

    var onFinished: () -> Unit = {}
    var onError: () -> Unit = {}

    /** True bila VLC ditemukan dan pemutar siap. Aman dipanggil berulang. */
    fun init(): Boolean =
        synchronized(lock) {
            if (released) return false
            if (player != null) return true
            try {
                if (!NativeDiscovery().discover()) return false
                val f = MediaPlayerFactory("--no-video", "--quiet")
                val p = f.mediaPlayers().newMediaPlayer()
                p.events().addMediaPlayerEventListener(
                    object : MediaPlayerEventAdapter() {
                        override fun finished(mediaPlayer: MediaPlayer) = onFinished()

                        override fun error(mediaPlayer: MediaPlayer) = onError()
                    },
                )
                factory = f
                player = p
                true
            } catch (_: Throwable) {
                false
            }
        }

    fun play(stream: ResolvedStream) {
        // Satu kunci dengan release(): jendela ditutup saat memuat tidak boleh membebaskan libvlc di tengah play().
        synchronized(lock) {
            check(!released) { "Pemutar sudah ditutup" }
            val p = checkNotNull(player) { "VLC belum siap" }
            val options = mutableListOf<String>()
            stream.headers.forEach { (name, value) ->
                when (name.lowercase()) {
                    "user-agent" -> options += ":http-user-agent=$value"
                    "referer", "referrer" -> options += ":http-referrer=$value"
                }
            }
            check(p.media().play(stream.url, *options.toTypedArray())) { "VLC menolak stream ini" }
        }
    }

    fun setPaused(paused: Boolean) {
        player?.controls()?.setPause(paused)
    }

    fun stop() {
        player?.controls()?.stop()
    }

    val isPlaying: Boolean get() = player?.status()?.isPlaying == true

    fun timeMs(): Long = player?.status()?.time() ?: 0L

    fun lengthMs(): Long = player?.status()?.length() ?: 0L

    /** [fraction] 0.0..1.0 dari panjang lagu. */
    fun seek(fraction: Float) {
        player?.controls()?.setPosition(fraction.coerceIn(0f, 1f))
    }

    /** [percent] 0..100. */
    fun setVolume(percent: Int) {
        player?.audio()?.setVolume(percent.coerceIn(0, 100))
    }

    /** Nama preset equalizer bawaan VLC; kosong bila VLC belum siap. */
    fun equalizerPresets(): List<String> = runCatching { factory?.equalizer()?.presets().orEmpty().toList() }.getOrDefault(emptyList())

    /** Pasang preset [name], atau matikan equalizer bila null. */
    fun setEqualizer(name: String?) {
        runCatching {
            val p = player ?: return
            val f = factory ?: return
            p.audio().setEqualizer(if (name == null) null else f.equalizer().newEqualizer(name))
        }
    }

    fun release() {
        synchronized(lock) {
            released = true
            runCatching { player?.release() }
            runCatching { factory?.release() }
            player = null
            factory = null
        }
    }
}
