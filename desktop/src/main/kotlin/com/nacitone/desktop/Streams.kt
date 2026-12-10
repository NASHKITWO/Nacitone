package com.nacitone.desktop

import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.PoTokenResult
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.extraction.TokenProviderCapabilities
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.generateClientPlaybackNonce
import com.nacitone.innertube.YouTube
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.Properties

/** Alamat stream audio dan header yang harus ikut dikirim ke pemutar. */
class ResolvedStream(
    val url: String,
    val headers: Map<String, String>,
    val client: String,
)

/**
 * Mencari alamat stream audio sebuah lagu lewat InnerTubeX, sama seperti aplikasi Android, tetapi tanpa PoToken
 * (di Android PoToken dibuat lewat WebView; di desktop belum ada). Klien yang tidak butuh PoToken dipakai lebih dulu.
 */
object Streams {
    private const val PLAYER_CONFIG_URL =
        "https://raw.githubusercontent.com/ZemerTeam/zemer-cipher/master/library/src/main/assets/player_configs.json"

    private val mutex = Mutex()
    private class Holder(val extractor: InnerTubeExtractor, val generation: Long)

    @Volatile
    private var holder: Holder? = null

    private val logger = InnerTubeLogger { event ->
        if (System.getenv("NACITONE_DEBUG") != null) System.err.println("[${event.level}] ${event.tag}: ${event.message}")
    }

    private val config =
        object : PlayerConfigRepository {
            private val file = File(System.getProperty("user.home"), ".nacitone/player_config.properties")
            private val props =
                Properties().also { p -> runCatching { if (file.exists()) file.inputStream().use(p::load) } }

            @Synchronized
            private fun save() {
                runCatching {
                    file.parentFile.mkdirs()
                    val tmp = File(file.parentFile, file.name + ".tmp")
                    tmp.outputStream().use { props.store(it, null) }
                    java.nio.file.Files.move(
                        tmp.toPath(),
                        file.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    )
                }
            }

            override val enabled: Boolean = true
            override val sourceUrl: String = PLAYER_CONFIG_URL
            override val defaultSourceUrl: String = PLAYER_CONFIG_URL
            override var cachedJson: String
                get() = props.getProperty("json", "")
                set(value) { props.setProperty("json", value); save() }
            override var cachedAtMs: Long
                get() = props.getProperty("cached_at_ms", "0").toLongOrNull() ?: 0L
                set(value) { props.setProperty("cached_at_ms", value.toString()); save() }
            override var cachedSourceUrl: String
                get() = props.getProperty("source_url", "")
                set(value) { props.setProperty("source_url", value); save() }
            override var cachedEtag: String
                get() = props.getProperty("etag", "")
                set(value) { props.setProperty("etag", value); save() }
        }

    private val tokenProvider =
        object : TokenProvider {
            override val capabilities = TokenProviderCapabilities(providers = emptySet(), usesWebView = false)

            override suspend fun getPoToken(videoId: String, visitorData: String, cookie: String?): PoTokenResult? = null

            override suspend fun close() {}
        }

    private suspend fun extractor(): InnerTubeExtractor {
        val transport = YouTube.extractionTransport()
        holder?.takeIf { it.generation == transport.generation }?.let { return it.extractor }
        return mutex.withLock {
            val latest = YouTube.extractionTransport()
            holder?.takeIf { it.generation == latest.generation }?.let { return@withLock it.extractor }
            val store = RemotePlayerConfigStore(latest.httpClient, config, logger)
            val cipher = YouTubeCipherService(latest.httpClient, store, logger)
            InnerTubeExtractor(
                configParser = YtConfigParserImpl(latest.httpClient, latest.innerTube, store, logger),
                cipherService = cipher,
                innerTube = latest.innerTube,
                tokenProvider = tokenProvider,
                logger = logger,
            ).also { holder = Holder(it, latest.generation) }
        }
    }

    suspend fun resolve(videoId: String, quality: QualityPref = QualityPref.AUTO): Result<ResolvedStream> =
        runCatching {
            val hints = ContentHints().withStreamCapabilities(allowHls = false, allowSabr = false, allowBoundedRange = true)
            val stream =
                requireNotNull(
                    extractor().extract(
                        videoId = videoId,
                        hints = hints,
                        excludedClients = emptySet(),
                        audioQuality = AudioQuality.entries.firstOrNull { it.name == quality.name } ?: AudioQuality.AUTO,
                        clientPlaybackNonce = generateClientPlaybackNonce(),
                    ),
                ) { "Tidak ada stream yang bisa diputar" }
            check(stream.sabrBootstrap == null) { "Stream SABR belum didukung di desktop" }
            ResolvedStream(stream.audioUrl, stream.headers, stream.clientName)
        }
}
