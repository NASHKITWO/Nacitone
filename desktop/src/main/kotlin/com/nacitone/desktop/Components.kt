package com.nacitone.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Glyph { Play, Pause, Next, Previous, Search, Queue, Volume, Github, Home, Explore, Library, Back, Close, Lyrics, Shuffle, Repeat, RepeatOne, History }

/** Ikon digambar dengan Canvas supaya tidak perlu pustaka ikon tambahan. */
@Composable
fun GlyphIcon(glyph: Glyph, tint: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round)

        fun tri(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) =
            Path().apply {
                moveTo(w * x1, h * y1)
                lineTo(w * x2, h * y2)
                lineTo(w * x3, h * y3)
                close()
            }
        when (glyph) {
            Glyph.Play -> drawPath(tri(0.3f, 0.18f, 0.82f, 0.5f, 0.3f, 0.82f), tint)
            Glyph.Pause -> {
                drawRect(tint, Offset(w * 0.24f, h * 0.18f), Size(w * 0.18f, h * 0.64f))
                drawRect(tint, Offset(w * 0.58f, h * 0.18f), Size(w * 0.18f, h * 0.64f))
            }
            Glyph.Next -> {
                drawPath(tri(0.2f, 0.2f, 0.68f, 0.5f, 0.2f, 0.8f), tint)
                drawRect(tint, Offset(w * 0.72f, h * 0.2f), Size(w * 0.1f, h * 0.6f))
            }
            Glyph.Previous -> {
                drawPath(tri(0.8f, 0.2f, 0.32f, 0.5f, 0.8f, 0.8f), tint)
                drawRect(tint, Offset(w * 0.18f, h * 0.2f), Size(w * 0.1f, h * 0.6f))
            }
            Glyph.Search -> {
                drawCircle(tint, radius = w * 0.26f, center = Offset(w * 0.44f, h * 0.44f), style = stroke)
                drawLine(tint, Offset(w * 0.64f, h * 0.64f), Offset(w * 0.84f, h * 0.84f), stroke.width, StrokeCap.Round)
            }
            Glyph.Queue -> {
                for (i in 0..2) {
                    val y = h * (0.28f + 0.22f * i)
                    drawLine(tint, Offset(w * 0.2f, y), Offset(w * if (i == 2) 0.5f else 0.8f, y), stroke.width, StrokeCap.Round)
                }
            }
            Glyph.Volume -> {
                val p =
                    Path().apply {
                        moveTo(w * 0.14f, h * 0.4f)
                        lineTo(w * 0.34f, h * 0.4f)
                        lineTo(w * 0.54f, h * 0.22f)
                        lineTo(w * 0.54f, h * 0.78f)
                        lineTo(w * 0.34f, h * 0.6f)
                        lineTo(w * 0.14f, h * 0.6f)
                        close()
                    }
                drawPath(p, tint)
                drawArc(tint, -45f, 90f, false, Offset(w * 0.46f, h * 0.3f), Size(w * 0.4f, h * 0.4f), style = stroke)
            }
            Glyph.Home -> {
                val roof =
                    Path().apply {
                        moveTo(w * 0.14f, h * 0.5f)
                        lineTo(w * 0.5f, h * 0.18f)
                        lineTo(w * 0.86f, h * 0.5f)
                        moveTo(w * 0.24f, h * 0.44f)
                        lineTo(w * 0.24f, h * 0.82f)
                        lineTo(w * 0.76f, h * 0.82f)
                        lineTo(w * 0.76f, h * 0.44f)
                    }
                drawPath(roof, tint, style = stroke)
            }
            Glyph.Explore -> {
                drawCircle(tint, radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawPath(tri(0.5f, 0.28f, 0.62f, 0.62f, 0.38f, 0.62f), tint)
            }
            Glyph.Library -> {
                drawLine(tint, Offset(w * 0.22f, h * 0.24f), Offset(w * 0.78f, h * 0.24f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.16f, h * 0.4f), Offset(w * 0.84f, h * 0.4f), stroke.width, StrokeCap.Round)
                drawRoundRect(tint, Offset(w * 0.14f, h * 0.54f), Size(w * 0.72f, h * 0.3f), androidx.compose.ui.geometry.CornerRadius(w * 0.08f), style = stroke)
            }
            Glyph.Back -> {
                drawLine(tint, Offset(w * 0.78f, h * 0.5f), Offset(w * 0.22f, h * 0.5f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.22f, h * 0.5f), Offset(w * 0.46f, h * 0.26f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.22f, h * 0.5f), Offset(w * 0.46f, h * 0.74f), stroke.width, StrokeCap.Round)
            }
            Glyph.Close -> {
                drawLine(tint, Offset(w * 0.26f, h * 0.26f), Offset(w * 0.74f, h * 0.74f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.74f, h * 0.26f), Offset(w * 0.26f, h * 0.74f), stroke.width, StrokeCap.Round)
            }
            Glyph.Lyrics -> {
                drawCircle(tint, radius = w * 0.07f, center = Offset(w * 0.2f, h * 0.3f))
                drawLine(tint, Offset(w * 0.36f, h * 0.3f), Offset(w * 0.84f, h * 0.3f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.2f, h * 0.52f), Offset(w * 0.7f, h * 0.52f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.2f, h * 0.74f), Offset(w * 0.58f, h * 0.74f), stroke.width, StrokeCap.Round)
            }
            Glyph.History -> {
                drawCircle(tint, radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.3f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.64f, h * 0.58f), stroke.width, StrokeCap.Round)
            }
            Glyph.Shuffle -> {
                drawLine(tint, Offset(w * 0.18f, h * 0.3f), Offset(w * 0.78f, h * 0.7f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.18f, h * 0.7f), Offset(w * 0.78f, h * 0.3f), stroke.width, StrokeCap.Round)
                drawPath(tri(0.74f, 0.2f, 0.9f, 0.3f, 0.74f, 0.4f), tint)
                drawPath(tri(0.74f, 0.6f, 0.9f, 0.7f, 0.74f, 0.8f), tint)
            }
            Glyph.Repeat, Glyph.RepeatOne -> {
                drawRoundRect(tint, Offset(w * 0.16f, h * 0.28f), Size(w * 0.68f, h * 0.44f), androidx.compose.ui.geometry.CornerRadius(w * 0.14f), style = stroke)
                drawPath(tri(0.62f, 0.14f, 0.8f, 0.28f, 0.62f, 0.42f), tint)
                if (glyph == Glyph.RepeatOne) drawCircle(tint, radius = w * 0.07f, center = Offset(w * 0.5f, h * 0.5f))
            }
            Glyph.Github -> {
                drawCircle(tint, radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawCircle(tint, radius = w * 0.1f, center = Offset(w * 0.5f, h * 0.5f))
            }
        }
    }
}

/** Tombol bulat. [filled] = putih penuh (aksi utama), selain itu kaca. */
@Composable
fun RoundIconButton(
    glyph: Glyph,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    filled: Boolean = false,
    active: Boolean = false,
    size: Dp = 44.dp,
) {
    val container = if (filled) MaterialTheme.colorScheme.primary else GlassFill
    val content = if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Box(
        modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .background(container)
            .then(if (filled) Modifier else Modifier.glass(CircleShape, selected = active))
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, content, size * 0.5f) }
}

/** Tombol pil teks: putih penuh untuk CTA utama, kaca untuk sekunder. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .then(if (primary) Modifier.background(MaterialTheme.colorScheme.primary) else Modifier.glass(shape))
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontWeight = FontWeight.SemiBold,
            color = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Chip kaca untuk saran pencarian. */
@Composable
fun GlassChip(text: String, selected: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier.clip(shape).glass(shape, selected).hoverGlow(shape).pointerHoverIcon(PointerIcon.Hand).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** Item menu samping. */
@Composable
fun NavItem(glyph: Glyph, label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (selected) Modifier.glass(shape, selected = true) else Modifier)
            .hoverGlow(shape)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        GlyphIcon(glyph, if (selected) MaterialTheme.colorScheme.primary else MutedText)
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MutedText,
        )
    }
}

/** Item rel navigasi seperti NavigationRail di Android: ikon dengan pil kaca saat aktif, label di bawah. */
@Composable
fun RailItem(glyph: Glyph, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(18.dp)).hoverGlow(RoundedCornerShape(18.dp)).pointerHoverIcon(PointerIcon.Hand).clickable(onClick = onClick).padding(vertical = 6.dp, horizontal = 6.dp).width(72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier
                .width(56.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(50))
                .then(if (selected) Modifier.glass(RoundedCornerShape(50), selected = true) else Modifier),
            contentAlignment = Alignment.Center,
        ) { GlyphIcon(glyph, if (selected) MaterialTheme.colorScheme.primary else MutedText) }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MutedText,
        )
    }
}
