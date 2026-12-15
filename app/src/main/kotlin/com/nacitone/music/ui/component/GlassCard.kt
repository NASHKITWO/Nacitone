package com.nacitone.music.ui.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val GLASS_FILL_ALPHA = 0.08f
private const val GLASS_STROKE_ALPHA = 0.18f

/** Penanda tema aktif; diisi oleh NacitoneTheme. Dibaca sebagai state supaya gambar kaca ikut berganti. */
object GlassPalette {
    var light by mutableStateOf(false)
}

/** Warna kaca bening: putih transparan di tema gelap, biru tinta tipis di tema putih. */
val GlassTint: Color get() = if (GlassPalette.light) Color(0xFF0E1420) else Color.White

/** Isi transparan bening: semua kartu memakai satu nada yang sama. */
@Composable
fun glassCardColors(tint: Color = GlassTint): CardColors =
    CardDefaults.cardColors(
        containerColor = if (GlassPalette.light) Color.White.copy(alpha = 0.62f) else tint.copy(alpha = GLASS_FILL_ALPHA),
        contentColor = MaterialTheme.colorScheme.onSurface,
    )

/** Same glass look for list rows that can be selected: a stronger tint and border when [selected]. */
@Composable
fun glassSelectableColors(selected: Boolean): CardColors =
    CardDefaults.cardColors(
        containerColor =
            if (GlassPalette.light) {
                Color.White.copy(alpha = if (selected) 0.92f else 0.62f)
            } else {
                GlassTint.copy(alpha = if (selected) 0.20f else GLASS_FILL_ALPHA)
            },
        contentColor = MaterialTheme.colorScheme.onSurface,
    )

@Composable
fun glassSelectableBorder(selected: Boolean): BorderStroke = liquidRim(GlassTint, if (selected) 0.85f else 0.5f)

/** Tepi liquid glass: terang di sisi datangnya cahaya (kiri atas), memudar di tengah, memantul tipis di kanan bawah. */
private fun liquidRim(tint: Color, strength: Float): BorderStroke = BorderStroke(1.dp, liquidRimBrush(tint, strength))

/** Gradasi tepi liquid glass; dipakai langsung oleh Modifier.border pada permukaan selain kartu. */
fun liquidRimBrush(tint: Color = GlassTint, strength: Float = 0.5f): Brush =
    if (GlassPalette.light) {
        // Tema putih: sisi cahaya putih terang, sisi bayangan tinta tipis.
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = (strength * 1.8f).coerceAtMost(1f)),
                Color(0xFF0E1420).copy(alpha = 0.06f),
                Color(0xFF0E1420).copy(alpha = 0.05f),
                Color(0xFF0E1420).copy(alpha = 0.16f * (strength * 2f).coerceAtMost(1.2f)),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                tint.copy(alpha = strength),
                tint.copy(alpha = 0.07f),
                tint.copy(alpha = 0.05f),
                tint.copy(alpha = strength * 0.4f),
            ),
        )
    }

/**
 * Kilau spekular liquid glass: sorot cahaya di sudut kiri atas dan lapisan terang tipis di separuh atas,
 * digambar di atas isi permukaan yang sudah berlatar.
 */
fun Modifier.liquidSheen(
    shape: Shape,
    strength: Float = 1f,
): Modifier =
    drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val boost = if (GlassPalette.light) 3.2f else 1f
        val spot =
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = (0.16f * strength * boost).coerceAtMost(0.9f)), Color.Transparent),
                center = Offset(size.width * 0.12f, 0f),
                radius = size.width.coerceAtLeast(1f) * 0.75f,
            )
        val top = Brush.verticalGradient(listOf(Color.White.copy(alpha = (0.08f * strength * boost).coerceAtMost(0.7f)), Color.Transparent), endY = size.height * 0.55f)
        onDrawWithContent {
            drawContent()
            drawOutline(outline, spot)
            drawOutline(outline, top)
        }
    }

/** Opaque variant for cards inside dialogs, where a see-through fill would show the screen behind. */
@Composable
fun glassPanelColors(): CardColors =
    CardDefaults.cardColors(
        containerColor =
            GlassTint
                .copy(alpha = GLASS_FILL_ALPHA)
                .compositeOver(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentColor = MaterialTheme.colorScheme.onSurface,
    )

@Composable
fun glassCardBorder(tint: Color = GlassTint): BorderStroke = liquidRim(tint, 0.5f)

/** Fades and slides the element up a few dp once, when it first enters composition. */
fun Modifier.softEnter(delayMillis: Int = 0): Modifier =
    composed {
        val progress = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            if (delayMillis > 0) delay(delayMillis.toLong())
            progress.animateTo(1f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
        }
        graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 18.dp.toPx()
        }
    }


/** Muncul membesar dengan pantulan pegas halus; dipakai untuk elemen kecil seperti avatar dan kotak kode. */
fun Modifier.popIn(delayMillis: Int = 0): Modifier =
    composed {
        val progress = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            if (delayMillis > 0) delay(delayMillis.toLong())
            progress.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
            )
        }
        graphicsLayer {
            val p = progress.value
            alpha = p.coerceIn(0f, 1f)
            scaleX = 0.6f + 0.4f * p
            scaleY = 0.6f + 0.4f * p
        }
    }

/** Bentuk pil-bulat untuk field teks kaca. */
val GlassFieldShape = RoundedCornerShape(20.dp)

/** Warna field teks terisi: kaca bening, tanpa garis bawah; menebal saat fokus. */
@Composable
fun glassTextFieldColors(): TextFieldColors =
    TextFieldDefaults.colors(
        focusedContainerColor = GlassTint.copy(alpha = 0.14f),
        unfocusedContainerColor = GlassTint.copy(alpha = 0.08f),
        disabledContainerColor = GlassTint.copy(alpha = 0.04f),
        errorContainerColor = GlassTint.copy(alpha = 0.08f),
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        errorIndicatorColor = Color.Transparent,
    )

/** Warna field teks bergaris: tepi kaca, tepi utama saat fokus. */
@Composable
fun glassOutlinedTextFieldColors(): TextFieldColors =
    TextFieldDefaults.colors(
        focusedContainerColor = GlassTint.copy(alpha = 0.08f),
        unfocusedContainerColor = GlassTint.copy(alpha = 0.04f),
        focusedIndicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
        unfocusedIndicatorColor = GlassTint.copy(alpha = 0.22f),
    )


/** Menyusut sedikit saat ditekan lalu memantul kembali; tidak mengonsumsi sentuhan. */
fun Modifier.pressScale(pressedScale: Float = 0.97f): Modifier =
    composed {
        var pressed by remember { mutableStateOf(false) }
        val scale by animateFloatAsState(
            targetValue = if (pressed) pressedScale else 1f,
            animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
            label = "pressScale",
        )
        this
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    waitForUpOrCancellation()
                    pressed = false
                }
            }.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    }


/**
 * Cahaya latar netral yang sangat tipis (putih kebiruan, tanpa warna) agar kaca di atas
 * hitam pekat punya sesuatu untuk dibiaskan.
 */
fun Modifier.ambientGlow(): Modifier =
    drawWithCache {
        val r = size.maxDimension
        val top =
            Brush.radialGradient(
                listOf(if (GlassPalette.light) Color(0xFF9DB7E8).copy(alpha = 0.30f) else Color(0xFFDDE6F5).copy(alpha = 0.11f), Color.Transparent),
                center = Offset(size.width * 0.10f, size.height * 0.03f),
                radius = r * 0.70f,
            )
        val bottom =
            Brush.radialGradient(
                listOf(if (GlassPalette.light) Color(0xFFC8B6F2).copy(alpha = 0.22f) else Color(0xFFFFFFFF).copy(alpha = 0.06f), Color.Transparent),
                center = Offset(size.width * 0.95f, size.height * 0.97f),
                radius = r * 0.65f,
            )
        onDrawBehind {
            drawRect(top)
            drawRect(bottom)
        }
    }


/**
 * Cahaya aksen lembut di pojok kiri atas dan kanan bawah, untuk kartu yang perlu menonjol
 * (dukungan, catatan rilis). Dipasang setelah clip bentuk kartu agar cahaya tidak keluar dari sudut bulat.
 */
fun Modifier.accentGlow(color: Color): Modifier =
    drawWithCache {
        val r = size.maxDimension
        val a =
            Brush.radialGradient(
                listOf(color.copy(alpha = 0.26f), Color.Transparent),
                center = Offset(size.width * 0.08f, size.height * 0.05f),
                radius = r * 0.75f,
            )
        val b =
            Brush.radialGradient(
                listOf(color.copy(alpha = 0.12f), Color.Transparent),
                center = Offset(size.width * 0.98f, size.height * 1.0f),
                radius = r * 0.6f,
            )
        onDrawBehind {
            drawRect(a)
            drawRect(b)
        }
    }


/**
 * Video loop dari warna sampul: tiga cahaya melingkar pelan mengitari layar dalam satu putaran 24 detik,
 * lalu mulai lagi tanpa sambungan terlihat. Digambar langsung di kanvas, tanpa blur, jadi ringan.
 */
@Composable
fun Modifier.auroraLoop(colors: List<Color>): Modifier {
    val transition = rememberInfiniteTransition(label = "auroraLoop")
    val phase =
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing)),
            label = "auroraPhase",
        )
    return drawBehind {
        if (colors.isEmpty()) return@drawBehind
        val a = phase.value * 2f * Math.PI.toFloat()
        val reach = maxOf(size.width, size.height) * 0.75f
        colors.take(3).forEachIndexed { i, c ->
            val angle = a + i * 2.0944f
            val center =
                Offset(
                    size.width * (0.5f + 0.42f * kotlin.math.cos(angle)),
                    size.height * (0.5f + 0.36f * kotlin.math.sin(angle + i)),
                )
            drawRect(Brush.radialGradient(listOf(c.copy(alpha = 0.55f), Color.Transparent), center = center, radius = reach))
        }
    }
}
