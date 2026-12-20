/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.nacitone.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import com.nacitone.music.constants.ThemeMode
import com.nacitone.music.ui.component.GlassPalette
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.nacitone.music.constants.AccentColor
import androidx.palette.graphics.Palette
import com.materialkolor.score.Score

private val NacitoneColorScheme =
    darkColorScheme(
        primary = Color(0xFFE8EEF7),
        onPrimary = Color(0xFF0A0A0B),
        primaryContainer = Color(0xFF2A2D33),
        onPrimaryContainer = Color(0xFFF2F5FA),
        secondary = Color(0xFFC9CDD3),
        onSecondary = Color(0xFF101114),
        secondaryContainer = Color(0x33FFFFFF),
        onSecondaryContainer = Color(0xFFF0F2F5),
        tertiary = Color(0xFFA9C7D8),
        onTertiary = Color(0xFF0E1A21),
        tertiaryContainer = Color(0xFF23323B),
        onTertiaryContainer = Color(0xFFDDEEF7),
        background = Color(0xFF000000),
        onBackground = Color(0xFFF2F2F2),
        surface = Color(0xFF000000),
        onSurface = Color(0xFFF2F2F2),
        surfaceVariant = Color(0xFF1E1F22),
        onSurfaceVariant = Color(0xFFB4B7BC),
        surfaceTint = Color(0xFFE8EEF7),
        outline = Color(0xFF8B8E93),
        outlineVariant = Color(0x2EFFFFFF),
        surfaceContainerLowest = Color(0xFF000000),
        surfaceContainerLow = Color(0xFF0A0A0B),
        surfaceContainer = Color(0xFF111113),
        surfaceContainerHigh = Color(0xFF18181B),
        surfaceContainerHighest = Color(0xFF202024),
    )

private val NacitoneLightColorScheme =
    lightColorScheme(
        primary = Color(0xFF151A2E),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE2E6FF),
        onPrimaryContainer = Color(0xFF0E1230),
        secondary = Color(0xFF4B5BE0),
        onSecondary = Color.White,
        secondaryContainer = Color(0x2E4B5BE0),
        onSecondaryContainer = Color(0xFF1A2370),
        tertiary = Color(0xFF7A4FE0),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFE9DEFF),
        onTertiaryContainer = Color(0xFF2A1060),
        background = Color(0xFFF1F2FA),
        onBackground = Color(0xFF0E1220),
        surface = Color(0xFFF1F2FA),
        onSurface = Color(0xFF0E1220),
        surfaceVariant = Color(0xFFE3E5F3),
        onSurfaceVariant = Color(0xFF454B61),
        surfaceTint = Color(0xFF4B5BE0),
        outline = Color(0xFF767B92),
        outlineVariant = Color(0x330E1220),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF7F8FD),
        surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFF3F4FB),
        surfaceContainerHighest = Color(0xFFEBEDF7),
    )

/** Tema Nacitone: hitam pekat dengan kaca bening, atau putih dengan kaca terang. */
@Composable
fun NacitoneTheme(
    mode: ThemeMode = ThemeMode.DARK,
    accent: AccentColor = AccentColor.MONO,
    content: @Composable () -> Unit,
) {
    val light = mode == ThemeMode.LIGHT || (mode == ThemeMode.SYSTEM && !isSystemInDarkTheme())
    // Diisi sebelum isi tema dikomposisi supaya semua permukaan kaca membaca nilai yang sama.
    GlassPalette.light = light
    MaterialTheme(
        colorScheme = (if (light) NacitoneLightColorScheme else NacitoneColorScheme).withAccent(accent, light),
        typography = NacitoneTypography,
        shapes = NacitoneShapes,
        content = content,
    )
}

/** Mengganti warna utama dengan aksen pilihan; versi terang untuk tema gelap, versi pekat untuk tema putih. */
private fun androidx.compose.material3.ColorScheme.withAccent(
    accent: AccentColor,
    light: Boolean,
): androidx.compose.material3.ColorScheme {
    if (accent == AccentColor.MONO) return this
    val (dark, bright) =
        when (accent) {
            AccentColor.INDIGO -> Color(0xFF3F4FD6) to Color(0xFFA3AEFF)
            AccentColor.VIOLET -> Color(0xFF7A3FE0) to Color(0xFFCBA6FF)
            AccentColor.ROSE -> Color(0xFFD6336C) to Color(0xFFFF9DBD)
            AccentColor.EMERALD -> Color(0xFF0E8F63) to Color(0xFF7DE8BC)
            else -> Color(0xFFB86A00) to Color(0xFFFFCB6B)
        }
    val main = if (light) dark else bright
    val on = if (light) Color.White else Color(0xFF0B0F1E)
    return copy(
        primary = main,
        onPrimary = on,
        primaryContainer = main.copy(alpha = if (light) 0.18f else 0.28f).compositeOver(surface),
        onPrimaryContainer = if (light) dark else bright,
        secondary = main,
        onSecondary = on,
        secondaryContainer = main.copy(alpha = 0.22f).compositeOver(surface),
        onSecondaryContainer = if (light) dark else bright,
        surfaceTint = main,
    )
}

internal fun Palette.rankedColors(
    desiredColorCount: Int,
    fallbackColor: Int,
): List<Int> = Score.score(
    swatches.associate { it.rgb to it.population },
    desiredColorCount,
    fallbackColor,
    true,
)


