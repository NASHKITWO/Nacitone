package com.nacitone.music.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nacitone.music.R
import com.nacitone.music.utils.ApkInstaller
import com.nacitone.music.utils.UpdateInstallState

/** Teks status pembaruan dalam aplikasi, atau null bila tidak ada yang berjalan. */
@Composable
fun updateInstallStatusText(): String? {
    val state by ApkInstaller.state.collectAsState()
    return when (val s = state) {
        UpdateInstallState.Idle -> null
        is UpdateInstallState.Downloading ->
            if (s.percent >= 0) {
                stringResource(R.string.update_download_progress, s.percent)
            } else {
                stringResource(R.string.update_downloading)
            }
        UpdateInstallState.Verifying -> stringResource(R.string.update_verifying)
        UpdateInstallState.Installing -> stringResource(R.string.update_installing)
        is UpdateInstallState.Failed ->
            when (s.reason) {
                UpdateInstallState.Reason.NEED_PERMISSION -> stringResource(R.string.update_need_permission)
                UpdateInstallState.Reason.DOWNLOAD -> stringResource(R.string.update_failed_download)
                UpdateInstallState.Reason.VERIFY -> stringResource(R.string.update_failed_verify, s.detail.orEmpty())
                UpdateInstallState.Reason.INSTALL -> stringResource(R.string.update_failed_install, s.detail.orEmpty())
            }
    }
}

@Composable
fun UpdateInstallProgress(modifier: Modifier = Modifier) {
    val state by ApkInstaller.state.collectAsState()
    when (val s = state) {
        is UpdateInstallState.Downloading ->
            if (s.percent >= 0) {
                LinearProgressIndicator(progress = { s.percent / 100f }, modifier = modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(modifier = modifier.fillMaxWidth())
            }
        UpdateInstallState.Verifying, UpdateInstallState.Installing ->
            LinearProgressIndicator(modifier = modifier.fillMaxWidth())
        else -> Unit
    }
}

/** Blok status + progres untuk dialog pembaruan. */
@Composable
fun UpdateInstallBlock(modifier: Modifier = Modifier) {
    val text = updateInstallStatusText() ?: return
    val state by ApkInstaller.state.collectAsState()
    Column(modifier = modifier.padding(top = 12.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color =
                if (state is UpdateInstallState.Failed) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
        )
        UpdateInstallProgress(Modifier.padding(top = 6.dp))
    }
}

/** Satu baris changelog yang sudah dipilah: judul bagian, butir, atau teks biasa. */
internal sealed interface ChangelogLine {
    data class Heading(val text: String) : ChangelogLine

    data class Bullet(val text: String) : ChangelogLine

    data class Plain(val text: String) : ChangelogLine
}

internal fun parseChangelog(raw: String): List<ChangelogLine> =
    raw.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { line ->
        when {
            line.startsWith("#") -> ChangelogLine.Heading(line.trimStart('#').trim())
            line.startsWith("- ") || line.startsWith("* ") -> ChangelogLine.Bullet(line.drop(2).trim())
            else -> ChangelogLine.Plain(line)
        }
    }

/**
 * Kartu pembaruan: logo, versi lama ke versi baru, changelog yang rapi, status pemasangan dengan progres,
 * dan tombol utama. Bila pemasangan dalam aplikasi gagal muncul jalan keluar "Buka di browser".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateCard(
    currentVersion: String,
    newVersion: String,
    changelog: String,
    onUpdate: () -> Unit,
    onLater: () -> Unit,
    onOpenBrowser: () -> Unit,
) {
    val state by ApkInstaller.state.collectAsState()
    val busy = state is UpdateInstallState.Downloading || state is UpdateInstallState.Verifying || state is UpdateInstallState.Installing
    val failed = state is UpdateInstallState.Failed
    val lines = remember(changelog) { parseChangelog(changelog) }

    BasicAlertDialog(onDismissRequest = { if (!busy) onLater() }) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = glassPanelColors(),
            border = glassCardBorder(),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp)),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.app_logo),
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Column(modifier = Modifier.padding(start = 14.dp)) {
                        Text(
                            text = stringResource(R.string.update_available_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "v$currentVersion",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "  →  ",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Box(
                                modifier =
                                    Modifier
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                            ) {
                                Text(
                                    text = "v$newVersion",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (lines.isEmpty()) {
                        Text(stringResource(R.string.changelog_empty), style = MaterialTheme.typography.bodySmall)
                    }
                    lines.forEach { line ->
                        when (line) {
                            is ChangelogLine.Heading ->
                                Text(
                                    line.text,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            is ChangelogLine.Bullet ->
                                Row {
                                    Text("•", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(14.dp))
                                    Text(line.text, style = MaterialTheme.typography.bodySmall)
                                }
                            is ChangelogLine.Plain -> Text(line.text, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                UpdateInstallBlock()

                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onUpdate,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(stringResource(R.string.update_action), fontWeight = FontWeight.Bold)
                }
                if (failed) {
                    OutlinedButton(
                        onClick = onOpenBrowser,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    ) {
                        Text(stringResource(R.string.update_open_browser))
                    }
                }
                TextButton(
                    onClick = onLater,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) {
                    Text(stringResource(R.string.kmp_upgrade_later))
                }
            }
        }
    }
}


/** Daftar changelog yang rapi: judul bagian berwarna, butir dengan titik aksen. */
@Composable
fun ChangelogList(raw: String, modifier: Modifier = Modifier) {
    val lines = remember(raw) { parseChangelog(raw) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (lines.isEmpty()) {
            Text(stringResource(R.string.changelog_empty), style = MaterialTheme.typography.bodySmall)
        }
        lines.forEach { line ->
            when (line) {
                is ChangelogLine.Heading ->
                    Text(
                        line.text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                is ChangelogLine.Bullet ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier
                                .padding(top = 7.dp, end = 10.dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)),
                        )
                        Text(line.text, style = MaterialTheme.typography.bodyMedium)
                    }
                is ChangelogLine.Plain -> Text(line.text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
