package com.nacitone.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nacitone.innertube.YouTube
import com.nacitone.innertube.models.AccountInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Sesi akun YouTube Music lewat cookie yang ditempel pengguna (desktop tidak punya WebView untuk login).
 * Cookie disimpan di ~/.nacitone/account.properties dengan izin file khusus pemilik bila sistem mendukung.
 */
class AccountSession(
    private val scope: CoroutineScope,
    private val file: File = File(System.getProperty("user.home"), ".nacitone/account.properties"),
) {
    var info by mutableStateOf<AccountInfo?>(null)
        private set
    var loggedIn by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Naik setiap kali status masuk berubah, supaya layar yang bergantung akun memuat ulang. */
    var version by mutableStateOf(0)
        private set

    init {
        val saved = runCatching { if (file.exists()) java.util.Properties().also { p -> file.inputStream().use(p::load) }.getProperty("cookie") else null }.getOrNull()
        if (!saved.isNullOrBlank() && apply(saved)) {
            loggedIn = true
            scope.launch { refreshInfo() }
        }
    }

    private fun apply(cookie: String?): Boolean = runCatching { YouTube.cookie = cookie }.isSuccess

    private suspend fun refreshInfo() {
        info = withContext(Dispatchers.IO) { YouTube.accountInfo() }.getOrNull()
    }

    fun login(raw: String) {
        val cookie = normalize(raw)
        if (cookie == null) {
            error = "Cookie tidak valid: harus memuat SAPISID. Salin seluruh nilai header Cookie dari music.youtube.com."
            return
        }
        if (busy) return
        busy = true
        error = null
        scope.launch {
            if (!apply(cookie)) {
                busy = false
                error = "Cookie tidak bisa dibaca."
                return@launch
            }
            val result = withContext(Dispatchers.IO) { YouTube.accountInfo() }
            busy = false
            result
                .onSuccess {
                    info = it
                    loggedIn = true
                    persist(cookie)
                    version++
                }.onFailure {
                    apply(null)
                    error = "Gagal masuk: ${it.message ?: "cookie ditolak atau sudah kedaluwarsa"}"
                }
        }
    }

    fun logout() {
        apply(null)
        loggedIn = false
        info = null
        error = null
        runCatching { file.delete() }
        version++
    }

    private fun persist(cookie: String) {
        runCatching {
            file.parentFile?.mkdirs()
            val props = java.util.Properties().apply { setProperty("cookie", cookie) }
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.outputStream().use { props.store(it, null) }
            runCatching {
                java.nio.file.Files.setPosixFilePermissions(tmp.toPath(), java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"))
            }
            java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
    }

    companion object {
        /** Buang awalan "Cookie:" dan baris baru; null bila tidak memuat cookie masuk (SAPISID). */
        fun normalize(raw: String): String? {
            val c = raw.replace(Regex("^\\s*cookie:\\s*", RegexOption.IGNORE_CASE), "").replace(Regex("\\s+"), " ").trim()
            return c.takeIf { it.contains("SAPISID=") }
        }
    }
}
