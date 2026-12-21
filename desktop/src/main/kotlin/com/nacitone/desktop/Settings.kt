package com.nacitone.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.Properties

/** Pilihan kualitas audio; namanya cocok dengan AudioQuality milik InnerTubeX. */
enum class QualityPref(val label: String, val hint: String) {
    AUTO("Otomatis", "Dipilih mengikuti stream yang tersedia"),
    HIGH("Tertinggi", "Bitrate terbesar, pemakaian data lebih banyak"),
    LOW("Hemat data", "Bitrate kecil untuk koneksi lambat"),
}

/** Warna aksen pilihan; MONO memakai palet bawaan. */
enum class AccentPref(val label: String, val color: androidx.compose.ui.graphics.Color) {
    MONO("Monokrom", androidx.compose.ui.graphics.Color(0xFFE8EEF7)),
    INDIGO("Indigo", androidx.compose.ui.graphics.Color(0xFFA3AEFF)),
    VIOLET("Violet", androidx.compose.ui.graphics.Color(0xFFCBA6FF)),
    ROSE("Rose", androidx.compose.ui.graphics.Color(0xFFFF9DBD)),
    EMERALD("Emerald", androidx.compose.ui.graphics.Color(0xFF7DE8BC)),
    AMBER("Amber", androidx.compose.ui.graphics.Color(0xFFFFCB6B)),
}

/** Pengaturan pengguna di ~/.nacitone/settings.properties. Gagal baca/tulis diabaikan. */
class SettingsStore(
    private val file: File = File(System.getProperty("user.home"), ".nacitone/settings.properties"),
) {
    private val props = Properties().also { p -> runCatching { if (file.exists()) file.inputStream().use(p::load) } }

    var quality by mutableStateOf(QualityPref.entries.firstOrNull { it.name == props.getProperty("quality") } ?: QualityPref.AUTO)
        private set
    var rememberVolume by mutableStateOf(props.getProperty("remember_volume", "true") == "true")
        private set
    var savedVolume by mutableStateOf(props.getProperty("volume")?.toFloatOrNull()?.coerceIn(0f, 100f) ?: 80f)
        private set

    /** Nama preset equalizer VLC; null = mati. */
    var equalizer by mutableStateOf(props.getProperty("equalizer")?.takeIf { it.isNotBlank() })
        private set

    var accent by mutableStateOf(AccentPref.entries.firstOrNull { it.name == props.getProperty("accent") } ?: AccentPref.MONO)
        private set

    fun updateAccent(value: AccentPref) {
        accent = value
        save()
    }

    fun updateQuality(value: QualityPref) {
        quality = value
        save()
    }

    fun updateRememberVolume(value: Boolean) {
        rememberVolume = value
        save()
    }

    fun updateVolume(value: Float) {
        savedVolume = value.coerceIn(0f, 100f)
        if (rememberVolume) save()
    }

    fun updateEqualizer(value: String?) {
        equalizer = value
        save()
    }

    @Synchronized
    private fun save() {
        runCatching {
            props.setProperty("quality", quality.name)
            props.setProperty("accent", accent.name)
            props.setProperty("remember_volume", rememberVolume.toString())
            props.setProperty("volume", savedVolume.toInt().toString())
            props.setProperty("equalizer", equalizer.orEmpty())
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.outputStream().use { props.store(it, null) }
            java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
