/**
 * Nacitone (C) 2026
 * Licensed under GPL-3.0
 */

package com.nacitone.music.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nacitone.music.R
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.map
import com.nacitone.music.utils.dataStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.datastore.preferences.core.edit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.nacitone.music.constants.SupportBannerDismissedAtKey

/** Tautan dukungan untuk pengembang (Sociabuzz). Satu-satunya tempat URL ini didefinisikan. */
const val SUPPORT_URL = "https://sociabuzz.com/nacitwo/tribe"

private const val SUPPORT_BANNER_COOLDOWN_MS = 30L * 24 * 60 * 60 * 1000

/** Lencana bulat dengan halo: logo Nacitone di tengah, dipakai di banner dan pop-up dukungan. */
@Composable
fun SupportBadge(sizeDp: Int = 56) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier =
            Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(listOf(primary.copy(alpha = 0.34f), primary.copy(alpha = 0.08f))),
                ).border(1.dp, primary.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(R.drawable.small_icon),
            contentDescription = null,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(primary),
            modifier = Modifier.size((sizeDp * 0.5f).dp),
        )
    }
}

/** Tiga lencana kecil: gratis, tanpa iklan, sumber terbuka. */
@Composable
fun SupportChips(modifier: Modifier = Modifier, center: Boolean = false) {
    val labels =
        listOf(
            R.string.support_chip_free,
            R.string.support_chip_noads,
            R.string.support_chip_open,
        )
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp, if (center) Alignment.CenterHorizontally else Alignment.Start),
    ) {
        labels.forEach { res ->
            Text(
                text = stringResource(res),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

/** Isi kartu dukungan; [centered] dipakai pop-up, rata kiri dipakai banner Beranda. */
@Composable
private fun SupportContent(centered: Boolean, onSupport: () -> Unit, onLater: () -> Unit) {
    val align = if (centered) Alignment.CenterHorizontally else Alignment.Start
    Column(horizontalAlignment = align) {
        if (centered) {
            SupportBadge(72)
            Spacer(Modifier.height(14.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!centered) {
                SupportBadge(48)
                Spacer(Modifier.width(14.dp))
            }
            Text(
                text = stringResource(R.string.support_banner_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = if (centered) androidx.compose.ui.text.style.TextAlign.Center else null,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.support_banner_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = if (centered) androidx.compose.ui.text.style.TextAlign.Center else null,
        )
        Spacer(Modifier.height(12.dp))
        SupportChips(center = centered)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onSupport,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().pressScale(0.98f),
        ) {
            androidx.compose.material3.Icon(
                painter = androidx.compose.ui.res.painterResource(R.drawable.buymeacoffee),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.support_founder), fontWeight = FontWeight.ExtraBold)
        }
        TextButton(onClick = onLater, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.support_banner_later))
        }
    }
}

/** Banner dukungan di Beranda. Setelah ditutup, tidak tampil lagi selama 30 hari. */
@Composable
fun SupportBanner(modifier: Modifier = Modifier) {
    val (dismissedAt, setDismissedAt) = rememberLoadedLong(SupportBannerDismissedAtKey)
    val uriHandler = LocalUriHandler.current

    // Sebelum DataStore selesai dibaca (null), jangan tampilkan: mencegah kedipan banner.
    if (dismissedAt == null || System.currentTimeMillis() - dismissedAt < SUPPORT_BANNER_COOLDOWN_MS) return

    val shape = RoundedCornerShape(28.dp)
    Card(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .softEnter()
                .clip(shape)
                .accentGlow(MaterialTheme.colorScheme.primary),
        shape = shape,
        colors = glassCardColors(),
        border = glassCardBorder(),
    ) {
        Box(Modifier.padding(20.dp)) {
            SupportContent(
                centered = false,
                onSupport = {
                    setDismissedAt(System.currentTimeMillis())
                    uriHandler.openUri(SUPPORT_URL)
                },
                onLater = { setDismissedAt(System.currentTimeMillis()) },
            )
        }
    }
}

/** Jeda minimal antar pop-up dukungan. */
private const val SUPPORT_POPUP_INTERVAL_MS = 24L * 60 * 60 * 1000

/** Pop-up hanya dijadwalkan sekali per proses aplikasi, supaya tidak mengganggu saat berpindah layar. */
@Volatile
private var supportPopupShownThisProcess = false

/**
 * Status tampil disimpan di luar composable: kalau Beranda dibuat ulang (mis. layar dirender ulang
 * setelah antrean dipulihkan), pop-up tidak hilang begitu saja.
 */
private var supportPopupVisible by androidx.compose.runtime.mutableStateOf(false)

/**
 * Pop-up dukungan untuk pengembang. Muncul di Beranda paling cepat setiap 24 jam (dan saat pertama
 * kali membuka aplikasi), sekali per pembukaan aplikasi. Waktu dicatat saat pengguna menutupnya.
 */
@Composable
fun SupportPopup() {
    val (shownAt, setShownAt) = rememberLoadedLong(com.nacitone.music.constants.SupportPopupShownAtKey)
    val uriHandler = LocalUriHandler.current

    androidx.compose.runtime.LaunchedEffect(shownAt) {
        if (shownAt != null &&
            !supportPopupShownThisProcess &&
            System.currentTimeMillis() - shownAt >= SUPPORT_POPUP_INTERVAL_MS
        ) {
            kotlinx.coroutines.delay(2500)
            supportPopupShownThisProcess = true
            supportPopupVisible = true
        }
    }

    if (!supportPopupVisible) return
    val close = {
        supportPopupVisible = false
        setShownAt(System.currentTimeMillis())
    }
    androidx.compose.material3.BasicAlertDialog(onDismissRequest = { close() }) {
        val shape = RoundedCornerShape(32.dp)
        Card(
            shape = shape,
            colors = glassPanelColors(),
            border = glassCardBorder(),
            modifier = Modifier.padding(16.dp).fillMaxWidth().clip(shape).accentGlow(MaterialTheme.colorScheme.primary),
        ) {
            Box(Modifier.padding(24.dp)) {
                SupportContent(
                    centered = true,
                    onSupport = {
                        close()
                        uriHandler.openUri(SUPPORT_URL)
                    },
                    onLater = { close() },
                )
            }
        }
    }
}

/**
 * Seperti rememberPreference, tetapi bernilai null sampai DataStore selesai dibaca, sehingga
 * tidak ada keputusan yang diambil dari nilai bawaan sementara (mencegah kedipan/pop-up salah).
 */
@Composable
private fun rememberLoadedLong(key: androidx.datastore.preferences.core.Preferences.Key<Long>): Pair<Long?, (Long) -> Unit> {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val flow = androidx.compose.runtime.remember {
        context.dataStore.data.map<androidx.datastore.preferences.core.Preferences, Long?> { it[key] ?: 0L }
    }
    val value by flow.collectAsStateWithLifecycle(initialValue = null)
    return value to { newValue: Long ->
        scope.launch { context.dataStore.edit { it[key] = newValue } }
        Unit
    }
}
