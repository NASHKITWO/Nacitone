package com.nacitone.desktop

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Palet yang sama dengan aplikasi Android: hitam pekat, teks putih kebiruan, kaca transparan. */
val NacitoneColors =
    darkColorScheme(
        primary = Color(0xFFE8EEF7),
        onPrimary = Color(0xFF0A0A0B),
        secondary = Color(0xFFC9CDD3),
        tertiary = Color(0xFFA9C7D8),
        background = Color(0xFF000000),
        onBackground = Color(0xFFF2F2F2),
        surface = Color(0xFF000000),
        onSurface = Color(0xFFF2F2F2),
        surfaceVariant = Color(0xFF1E1F22),
        onSurfaceVariant = Color(0xFFB4B7BC),
        outline = Color(0xFF8B8E93),
        outlineVariant = Color(0x2EFFFFFF),
    )

val GlassFill = Color.White.copy(alpha = 0.08f)
val GlassFillStrong = Color.White.copy(alpha = 0.18f)
val GlassStroke = Color.White.copy(alpha = 0.18f)
val GlassStrokeStrong = Color.White.copy(alpha = 0.45f)
val MutedText = Color(0xFFB4B7BC)

/**
 * Liquid glass: isi bergradien (terang di atas, redup di bawah), kilau spekular di sudut kiri atas,
 * dan garis tepi bergradien yang terang di sisi datangnya cahaya lalu memudar.
 */
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(24.dp),
    selected: Boolean = false,
): Modifier {
    val top = if (selected) 0.26f else 0.14f
    val bottom = if (selected) 0.12f else 0.04f
    val rim = if (selected) 0.85f else 0.55f
    return this
        .drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(outline, Brush.verticalGradient(listOf(Color.White.copy(alpha = top), Color.White.copy(alpha = bottom))))
            drawOutline(
                outline,
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = if (selected) 0.30f else 0.18f), Color.Transparent),
                    center = Offset(size.width * 0.12f, 0f),
                    radius = size.width.coerceAtLeast(1f) * 0.7f,
                ),
            )
        }.border(
            1.dp,
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = rim), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = rim * 0.4f)),
            ),
            shape,
        )
}

/** Skema bawaan dengan warna utama diganti aksen pilihan (kecuali MONO). */
fun androidx.compose.material3.ColorScheme.withAccent(accent: AccentPref): androidx.compose.material3.ColorScheme =
    if (accent == AccentPref.MONO) this else copy(primary = accent.color, onPrimary = Color(0xFF0B0F1E), secondary = accent.color, tertiary = accent.color)

/** Warna cahaya latar: aksen pilihan, atau [fallback] bila MONO. */
fun accentGlow(accent: AccentPref, fallback: Color): Color = if (accent == AccentPref.MONO) fallback else accent.color
