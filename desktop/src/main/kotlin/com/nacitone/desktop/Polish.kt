package com.nacitone.desktop

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.border
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.composed
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nacitone.innertube.models.SongItem

/** Skala tipografi dengan hierarki yang jelas: judul halaman tegas, isi baris tenang, label tidak di bawah 12sp. */
val NacitoneTypography =
    Typography().copy(
        headlineMedium = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
        headlineSmall = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
        titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    )

/** Menyorot permukaan saat kursor di atasnya, supaya jelas mana yang bisa diklik. */
@Composable
fun Modifier.hoverGlow(shape: Shape): Modifier {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    return this.hoverable(source).background(if (hovered) Color.White.copy(alpha = 0.07f) else Color.Transparent, shape)
}

/**
 * Warna khas sampul: rata-rata piksel yang dibobot oleh kejenuhan, lalu dijinakkan supaya selalu pas
 * sebagai cahaya latar di atas hitam. Sampul abu-abu menghasilkan cahaya netral.
 */
fun dominantColor(bitmap: ImageBitmap): Color? =
    runCatching {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null
        val pixels = IntArray(w * h)
        bitmap.readPixels(pixels, 0, 0, w, h, 0, w)
        val hsv = FloatArray(3)
        var rSum = 0.0
        var gSum = 0.0
        var bSum = 0.0
        var weightSum = 0.0
        var i = 0
        while (i < pixels.size) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            java.awt.Color.RGBtoHSB(r, g, b, hsv)
            val weight = hsv[1] * hsv[2] + 0.04
            rSum += r * weight
            gSum += g * weight
            bSum += b * weight
            weightSum += weight
            i += 7
        }
        if (weightSum == 0.0) return null
        java.awt.Color.RGBtoHSB((rSum / weightSum).toInt(), (gSum / weightSum).toInt(), (bSum / weightSum).toInt(), hsv)
        if (hsv[1] < 0.12f) Color.hsv(0f, 0f, 0.62f) else Color.hsv(hsv[0] * 360f, hsv[1].coerceIn(0.45f, 0.85f), hsv[2].coerceIn(0.55f, 0.85f))
    }.getOrNull()

/** Tiga batang ekualiser: bergerak saat lagu diputar, diam saat dijeda. */
@Composable
fun EqBars(active: Boolean, color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition()
    val a by transition.animateFloat(0.3f, 1f, infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse))
    val b by transition.animateFloat(0.25f, 1f, infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse))
    val c by transition.animateFloat(0.35f, 1f, infiniteRepeatable(tween(640, easing = LinearEasing), RepeatMode.Reverse))
    Canvas(modifier.size(20.dp)) {
        val levels = if (active) listOf(a, b, c) else listOf(0.35f, 0.35f, 0.35f)
        val barW = size.width * 0.22f
        val gap = (size.width - barW * 3) / 2
        levels.forEachIndexed { i, level ->
            val barH = size.height * level
            drawRoundRect(
                color,
                Offset(i * (barW + gap), size.height - barH),
                Size(barW, barH),
                CornerRadius(barW / 2),
            )
        }
    }
}

@Composable
private fun shimmer(): Color {
    val transition = rememberInfiniteTransition()
    val alpha by transition.animateFloat(0.05f, 0.14f, infiniteRepeatable(tween(900), RepeatMode.Reverse))
    return Color.White.copy(alpha = alpha)
}

@Composable
private fun Bar(color: Color, w: Int, h: Int) = Box(Modifier.width(w.dp).height(h.dp).background(color, RoundedCornerShape(50)))

/** Kerangka daftar saat memuat, menggantikan teks "Memuat…". */
@Composable
fun SkeletonRows(count: Int = 6) {
    val color = shimmer()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) {
            Row(
                Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(Modifier.size(52.dp).background(color, RoundedCornerShape(14.dp)))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bar(color, 220, 14)
                    Bar(color, 140, 12)
                }
            }
        }
    }
}

/** Kerangka baris kartu (Beranda, Jelajah) saat memuat. */
@Composable
fun SkeletonCards(sections: Int = 2) {
    val color = shimmer()
    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        repeat(sections) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Bar(color, 180, 20)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(5) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(6.dp)) {
                            Box(Modifier.size(160.dp).background(color, RoundedCornerShape(20.dp)))
                            Bar(color, 112, 14)
                            Bar(color, 72, 12)
                        }
                    }
                }
            }
        }
    }
}

/** Kartu pembuka Beranda: langsung menawarkan hal paling relevan, yaitu lagu yang terakhir didengar. */
@Composable
fun HeroCard(song: SongItem, onPlay: () -> Unit) {
    val cover = rememberCover(song.thumbnail)
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier.fillMaxWidth().glass(shape).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        CoverImage(cover, 132.dp, RoundedCornerShape(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Terakhir diputar", style = MaterialTheme.typography.labelLarge, color = MutedText)
            Text(song.title, style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(song.artists.joinToString { it.name }, style = MaterialTheme.typography.titleMedium, color = MutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.height(6.dp))
            PillButton("Putar lagi", onClick = onPlay)
        }
    }
}

/** Cincin fokus papan ketik: garis 2dp terang hanya saat elemen sedang difokus (Tab). Letakkan sebelum clickable. */
fun Modifier.focusRing(shape: androidx.compose.ui.graphics.Shape): Modifier =
    composed {
        var focused by remember { mutableStateOf(false) }
        this
            .onFocusChanged { focused = it.isFocused }
            .then(if (focused) Modifier.border(2.dp, Color.White.copy(alpha = 0.9f), shape) else Modifier)
    }

/**
 * Video loop dari sampul: tiga cahaya berwarna sampul mengorbit pelan dalam satu putaran 24 detik
 * lalu mengulang mulus. Tanpa blur per bingkai, jadi ringan.
 */
@Composable
fun AuroraLoop(base: Color, modifier: Modifier = Modifier) {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "auroraLoop")
    val phase =
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                androidx.compose.animation.core.infiniteRepeatable(
                    androidx.compose.animation.core.tween(24_000, easing = androidx.compose.animation.core.LinearEasing),
                ),
            label = "auroraPhase",
        )
    val colors = listOf(base, androidx.compose.ui.graphics.lerp(base, Color.White, 0.35f), androidx.compose.ui.graphics.lerp(base, Color(0xFF8A8F9C), 0.5f))
    androidx.compose.foundation.Canvas(modifier) {
        val a = phase.value * 2f * Math.PI.toFloat()
        val reach = maxOf(size.width, size.height) * 0.75f
        colors.forEachIndexed { i, c ->
            val angle = a + i * 2.0944f
            val center =
                androidx.compose.ui.geometry.Offset(
                    size.width * (0.5f + 0.42f * kotlin.math.cos(angle)),
                    size.height * (0.5f + 0.36f * kotlin.math.sin(angle + i)),
                )
            drawRect(
                androidx.compose.ui.graphics.Brush.radialGradient(listOf(c.copy(alpha = 0.5f), Color.Transparent), center = center, radius = reach),
            )
        }
    }
}
