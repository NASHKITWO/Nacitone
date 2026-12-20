package com.nacitone.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import java.io.File

private const val VERSION = "1.4.20"

@Composable
private fun Section(title: String, hint: String? = null, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).glass(shape).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (hint != null) Text(hint, style = MaterialTheme.typography.bodyMedium, color = MutedText)
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.SettingsScreen(controller: PlayerController, account: AccountSession) {
    val s = controller.settings
    Text("Pengaturan", style = MaterialTheme.typography.headlineSmall)
    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GroupTitle("Akun")
        Section("Akun YouTube Music", if (account.loggedIn) null else "Masuk supaya Beranda dan Pustaka memakai rekomendasi dan koleksi akunmu.") {
            if (account.loggedIn) {
                Text(account.info?.name ?: "Sudah masuk", style = MaterialTheme.typography.bodyLarge)
                account.info?.email?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MutedText) }
                PillButton("Keluar", onClick = account::logout, primary = false)
            } else {
                var cookie by remember { mutableStateOf("") }
                Text(
                    "Cara: buka music.youtube.com di browser dan masuk, tekan F12, tab Network, muat ulang halaman, klik permintaan apa saja ke music.youtube.com, " +
                        "lalu salin nilai header Cookie ke kolom ini. Cookie hanya disimpan di komputer ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                )
                OutlinedTextField(
                    value = cookie,
                    onValueChange = { cookie = it },
                    minLines = 2,
                    maxLines = 3,
                    visualTransformation = PasswordVisualTransformation(),
                    placeholder = { Text("Tempel cookie di sini", color = MutedText) },
                    shape = RoundedCornerShape(20.dp),
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = GlassFill,
                            unfocusedContainerColor = GlassFill,
                            focusedBorderColor = GlassStrokeStrong,
                            unfocusedBorderColor = GlassStroke,
                            cursorColor = MaterialTheme.colorScheme.primary,
                        ),
                    modifier = Modifier.fillMaxWidth(),
                )
                PillButton(if (account.busy) "Memeriksa…" else "Masuk", onClick = { account.login(cookie) }, enabled = !account.busy && cookie.isNotBlank())
                account.error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
            }
        }
        GroupTitle("Tampilan")
        Section("Warna aksen", "Mewarnai tombol utama, slider, dan cahaya latar.") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AccentPref.entries.forEach { a -> GlassChip(a.label, selected = s.accent == a, onClick = { s.updateAccent(a) }) }
            }
        }
        GroupTitle("Pemutar dan audio")
        Section("Kualitas audio", s.quality.hint) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QualityPref.entries.forEach { GlassChip(it.label, selected = s.quality == it) { s.updateQuality(it) } }
            }
            Text("Berlaku mulai lagu berikutnya.", style = MaterialTheme.typography.bodySmall, color = MutedText)
        }
        Section("Volume", "Ingat volume terakhir saat aplikasi dibuka lagi.") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassChip("Ingat volume", selected = s.rememberVolume) { s.updateRememberVolume(true) }
                GlassChip("Selalu 80%", selected = !s.rememberVolume) { s.updateRememberVolume(false) }
            }
        }
        Section("Equalizer", "Preset bawaan VLC; berlaku langsung.") {
            val presets = remember { controller.equalizerPresets() }
            if (presets.isEmpty()) {
                Text("Equalizer muncul setelah VLC siap.", color = MutedText)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassChip("Mati", selected = s.equalizer == null) { controller.chooseEqualizer(null) }
                    presets.forEach { name -> GlassChip(name, selected = s.equalizer == name) { controller.chooseEqualizer(name) } }
                }
            }
        }
        Section("Timer tidur", "Jeda pemutaran setelah beberapa menit.") {
            val now by produceState(System.currentTimeMillis(), controller.sleepEndsAtMs) {
                while (true) {
                    value = System.currentTimeMillis()
                    kotlinx.coroutines.delay(1000)
                }
            }
            val ends = controller.sleepEndsAtMs
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassChip("Mati", selected = ends == null) { controller.setSleepTimer(0) }
                listOf(15, 30, 45, 60, 90).forEach { m -> GlassChip("$m menit") { controller.setSleepTimer(m) } }
            }
            if (ends != null) {
                val left = ((ends - now) / 1000).coerceAtLeast(0)
                Text("Sisa ${formatTime(left * 1000)}", color = MutedText)
            }
        }
        GroupTitle("Privasi dan keamanan")
        Section("Kebijakan privasi", "Cookie akun hanya disimpan di komputer ini dan dipakai untuk berbicara dengan YouTube Music.") {
            PillButton("Baca kebijakan privasi", onClick = { openUrl(PRIVACY_URL) }, primary = false)
        }
        GroupTitle("Penyimpanan dan data")
        Section("Folder data", "Riwayat, playlist, dan pengaturan tersimpan di sini.") {
            Text(File(System.getProperty("user.home"), ".nacitone").path, style = MaterialTheme.typography.bodyMedium, color = MutedText)
        }
        GroupTitle("Sistem dan tentang")
        Section("Versi", "Nacitone Desktop $VERSION") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Cek pembaruan", onClick = { openUrl("https://github.com/NASHKITWO/Nacitone/releases/latest") }, primary = false)
                PillButton("Daftar perubahan", onClick = { openUrl("https://github.com/NASHKITWO/Nacitone/blob/main/changelog.md") }, primary = false)
            }
        }
        AboutCard()
        Section("Kontak") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Instagram @ikhsan2.1", onClick = { openUrl("https://instagram.com/ikhsan2.1") }, primary = false)
                PillButton("Email ican3192@gmail.com", onClick = { openUrl("mailto:ican3192@gmail.com") }, primary = false)
                PillButton("GitHub NASHKITWO", onClick = { openUrl("https://github.com/NASHKITWO") }, primary = false)
            }
        }
        Section("Komunitas dan info") {
            Text("Perangkat lunak bebas dan terbuka. Boleh dipakai, dipelajari, dibagikan, dan diperbaiki.", style = MaterialTheme.typography.bodyMedium, color = MutedText)
            PillButton("Lisensi GNU GPL v3.0", onClick = { openUrl("https://www.gnu.org/licenses/gpl-3.0.html") }, primary = false)
        }
        Text("Proyek ini mendukung Palestina.", style = MaterialTheme.typography.labelLarge, color = MutedText, modifier = Modifier.padding(vertical = 18.dp))
    }
}

private const val PRIVACY_URL = "https://github.com/NASHKITWO/Nacitone/blob/main/PRIVACY.md"
private const val SUPPORT_URL = "https://sociabuzz.com/nacitwo/tribe"

@Composable
private fun GroupTitle(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MutedText, modifier = Modifier.padding(start = 6.dp, top = 12.dp))
}

/** Kartu pendiri dan pengembang, sama isinya dengan layar Tentang di Android. */
@Composable
private fun AboutCard() {
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).glass(shape).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Image(
                remember { BitmapPainter(logoBitmap()) },
                contentDescription = null,
                modifier = Modifier.size(88.dp).clip(RoundedCornerShape(24.dp)),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Muhammad Ikhsan", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Text("Founder dan Developer", style = MaterialTheme.typography.titleMedium, color = Color(0xFFB9C2FF), fontWeight = FontWeight.SemiBold)
                Text("Teknik Informatika, Universitas Pamulang", style = MaterialTheme.typography.bodyMedium, color = MutedText)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Dukung Muhammad Ikhsan", onClick = { openUrl(SUPPORT_URL) })
            PillButton("Website", onClick = { openUrl("https://nacitone.xo.je") }, primary = false)
            PillButton("Laporkan masalah", onClick = { openUrl("https://github.com/NASHKITWO/Nacitone/issues") }, primary = false)
        }
    }
}
