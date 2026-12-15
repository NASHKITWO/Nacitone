package com.nacitone.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Satu baris di palet perintah: [label] ditampilkan, [hint] penjelasan singkat di kanan. */
class PaletteEntry(val label: String, val hint: String, val run: () -> Unit)

/**
 * Palet perintah (Ctrl+K): ketik untuk menyaring, panah atas/bawah untuk memilih, Enter menjalankan,
 * Esc menutup. [entries] dipanggil ulang setiap teks berubah.
 */
@Composable
fun CommandPalette(entries: (String) -> List<PaletteEntry>, onClose: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(0) }
    val list = entries(text)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(text) { selected = 0 }

    fun runAt(i: Int) {
        val e = list.getOrNull(i) ?: return
        onClose()
        e.run()
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(onClick = onClose),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.padding(top = 96.dp).width(560.dp).glass(RoundedCornerShape(20.dp)).clickable(enabled = false) {}.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 16.sp),
                cursorBrush = SolidColor(Color.White),
                modifier =
                    Modifier.fillMaxWidth()
                        .focusRequester(focus)
                        .semantics { contentDescription = "Ketik perintah atau judul lagu" }
                        .onPreviewKeyEvent {
                            if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (it.key) {
                                Key.Escape -> onClose()
                                Key.DirectionDown -> selected = (selected + 1).coerceAtMost((list.size - 1).coerceAtLeast(0))
                                Key.DirectionUp -> selected = (selected - 1).coerceAtLeast(0)
                                Key.Enter, Key.NumPadEnter -> runAt(selected)
                                else -> return@onPreviewKeyEvent false
                            }
                            true
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                decorationBox = { inner ->
                    Box {
                        if (text.isEmpty()) Text("Ketik perintah, halaman, atau cari lagu…", color = MutedText, fontSize = 16.sp)
                        inner()
                    }
                },
            )
            LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                itemsIndexed(list) { i, e ->
                    val on = i == selected
                    Row(
                        Modifier.fillMaxWidth()
                            .background(if (on) Color.White.copy(alpha = 0.12f) else Color.Transparent, RoundedCornerShape(12.dp))
                            .border(1.dp, if (on) Color.White.copy(alpha = 0.18f) else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable { runAt(i) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(e.label, color = Color.White, maxLines = 1)
                        Text(e.hint, color = MutedText, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}
