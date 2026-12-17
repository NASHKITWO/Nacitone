/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.nacitone.music.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightInk = Color(0xFF0E1420)

/** Isi kaca bulat atau pil: terang di atas, redup di bawah; di tema putih kaca susu dengan bayangan tipis. */
private fun glassFill(): Brush =
    if (GlassPalette.light) {
        Brush.verticalGradient(listOf(Color.White, Color.White.copy(alpha = 0.72f)))
    } else {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.05f)))
    }

/** Tombol ikon liquid glass bulat (area sentuh 44 dp) untuk bilah atas dan aksi di atas konten. */
@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = CircleShape
    Box(
        modifier =
            modifier
                .padding(horizontal = 3.dp)
                .size(44.dp)
                .pressScale(0.92f)
                .shadow(
                    elevation = if (GlassPalette.light) 5.dp else 0.dp,
                    shape = shape,
                    ambientColor = LightInk.copy(alpha = 0.18f),
                    spotColor = LightInk.copy(alpha = 0.18f),
                ).clip(shape)
                .background(glassFill())
                .liquidSheen(shape, 0.8f)
                .border(1.dp, liquidRimBrush(strength = 0.6f), shape)
                .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() }
    }
}

/**
 * Chip pil: terpilih berisi penuh warna teks utama (kontras tertinggi, tanpa centang),
 * belum terpilih berupa kaca bening bertepi gradien.
 */
@Composable
fun GlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = CircleShape
    val ink = MaterialTheme.colorScheme.onSurface
    val base =
        modifier
            .height(38.dp)
            .defaultMinSize(minWidth = 52.dp)
            .clip(shape)
    val surface =
        if (selected) {
            base.background(ink)
        } else {
            base
                .background(glassFill())
                .liquidSheen(shape, 0.6f)
                .border(BorderStroke(1.dp, liquidRimBrush(strength = 0.5f)), shape)
        }
    Box(
        modifier = surface.selectable(selected = selected, role = Role.Tab, onClick = onClick).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) MaterialTheme.colorScheme.surface else ink,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}
