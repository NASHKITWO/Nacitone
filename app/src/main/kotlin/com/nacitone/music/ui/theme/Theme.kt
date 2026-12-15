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
        primary = Color(0xFF1A2230),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE3E9F2),
        onPrimaryContainer = Color(0xFF0E1520),
        secondary = Color(0xFF4A5565),
        onSecondary = Color.White,
        secondaryContainer = Color(0x261A2230),
        onSecondaryContainer = Color(0xFF14202E),
        tertiary = Color(0xFF2F6F8F),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFD5E8F2),
        onTertiaryContainer = Color(0xFF0C2230),
        background = Color(0xFFF4F6FA),
        onBackground = Color(0xFF0F141B),
        surface = Color(0xFFF4F6FA),
        onSurface = Color(0xFF0F141B),
        surfaceVariant = Color(0xFFE4E8EF),
        onSurfaceVariant = Color(0xFF48505C),
        surfaceTint = Color(0xFF1A2230),
        outline = Color(0xFF7B8492),
        outlineVariant = Color(0x2E0F141B),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF8FAFC),
        surfaceContainer = Color(0xFFEEF1F6),
        surfaceContainerHigh = Color(0xFFE8ECF2),
        surfaceContainerHighest = Color(0xFFE1E6EE),
    )

/** Tema Nacitone: hitam pekat dengan kaca bening, atau putih dengan kaca terang. */
@Composable
fun NacitoneTheme(
    mode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val light = mode == ThemeMode.LIGHT || (mode == ThemeMode.SYSTEM && !isSystemInDarkTheme())
    // Diisi sebelum isi tema dikomposisi supaya semua permukaan kaca membaca nilai yang sama.
    GlassPalette.light = light
    MaterialTheme(
        colorScheme = if (light) NacitoneLightColorScheme else NacitoneColorScheme,
        typography = NacitoneTypography,
        shapes = NacitoneShapes,
        content = content,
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


