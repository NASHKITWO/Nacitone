package com.nacitone.desktop

import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter

/** Pemutar audio berbasis VLC (vlcj). VLC harus terpasang di komputer. */
class AudioPlayer {
    private var factory: MediaPlayerFactory? = null
    private var player: MediaPlayer? = null

    var onFinished: () -> Unit = {}
    var onError: () -> Unit = {}

    val isAvailable: Boolean
        get() = runCatching { ensure() }.isSuccess

    private fun ensure(): MediaPlayer {
        player?.let { return it }
        val f = MediaPlayerFactory("--no-video")
        factory = f
        return f.mediaPlayers().newMediaPlayer().also { p ->
            p.events().addMediaPlayerEventListener(
                object : MediaPlayerEventAdapter() {
                    override fun finished(mediaPlayer: MediaPlayer) = onFinished()

                    override fun error(mediaPlayer: MediaPlayer) = onError()
                },
            )
            player = p
        }
    }

    fun play(stream: ResolvedStream) {
        val options = mutableListOf<String>()
        stream.headers.forEach { (name, value) ->
            when (name.lowercase()) {
                "user-agent" -> options += ":http-user-agent=$value"
                "referer" -> options += ":http-referrer=$value"
            }
        }
        ensure().media().play(stream.url, *options.toTypedArray())
    }

    fun togglePause() {
        player?.controls()?.pause()
    }

    val isPlaying: Boolean get() = player?.status()?.isPlaying == true

    fun release() {
        player?.release()
        factory?.release()
    }
}
