package com.nacitone.desktop

import androidx.compose.foundation.layout.Arrangement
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

private const val VERSION = "1.4.17"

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
        Section("Tentang") {
            Text("Nacitone Desktop $VERSION", style = MaterialTheme.typography.bodyLarge)
            Text("Data tersimpan di ${File(System.getProperty("user.home"), ".nacitone").path}", style = MaterialTheme.typography.bodySmall, color = MutedText)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Sumber terbuka", onClick = { openUrl("https://github.com/NASHKITWO/Nacitone") }, primary = false)
                PillButton("Laporkan masalah", onClick = { openUrl("https://github.com/NASHKITWO/Nacitone/issues") }, primary = false)
            }
        }
    }
}
