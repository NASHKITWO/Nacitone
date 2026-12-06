package com.nacitone.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

/** Permukaan kaca: isi putih transparan + garis tepi tipis, sama dengan kartu di Android. */
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(24.dp),
    selected: Boolean = false,
): Modifier =
    this
        .background(if (selected) GlassFillStrong else GlassFill, shape)
        .border(1.dp, if (selected) GlassStrokeStrong else GlassStroke, shape)
