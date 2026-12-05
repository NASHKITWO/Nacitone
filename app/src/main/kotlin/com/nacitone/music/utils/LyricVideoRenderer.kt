/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.nacitone.music.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.LinearGradient
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.nacitone.music.R
import com.nacitone.music.constants.LyricVideoStyle
import com.nacitone.music.lyrics.LyricsEntry
import com.nacitone.music.lyrics.LyricsUtils
import kotlin.math.PI
import kotlin.math.cos

/**
 * Menggambar satu frame video lirik 9:16: hanya teks. Judul dan artis di atas, lirik besar rata kiri di tengah,
 * garis progres tipis di bawah. Tanpa grafik hias (tanpa bar, partikel, cahaya, atau bentuk dekoratif).
 * Koordinat dirancang di kanvas logis 720x1280 lalu diskalakan, jadi satu kode melayani 720p dan 1080p.
 * Frame murni fungsi dari waktu lagu.
 */
class LyricVideoRenderer(
    context: Context,
    private val width: Int,
    private val height: Int,
    private val style: LyricVideoStyle,
    private val title: String,
    private val artist: String,
    private val cover: Bitmap?,
    private val lines: List<LyricsEntry>,
    private val startMs: Long,
    private val endMs: Long,
) {
    private val scale = width / LOGICAL_W
    private val appName = context.getString(R.string.app_name)
    private val small: Bitmap? =
        cover?.takeIf { it.width > 0 && it.height > 0 }?.let { Bitmap.createScaledBitmap(it, 32, 32, true) }
    private val tint: Int = averageColor(small)

    private val layoutCache = HashMap<Int, Layouts>()

    private class Layouts(val dim: StaticLayout, val bright: StaticLayout)

    fun draw(canvas: Canvas, tMs: Long) {
        canvas.save()
        canvas.scale(scale, scale)
        drawBackground(canvas)
        drawHeader(canvas)
        drawLyrics(canvas, tMs)
        drawProgress(canvas, tMs)
        canvas.restore()
        drawFades(canvas, tMs)
    }

    private fun drawBackground(c: Canvas) {
        when (style) {
            LyricVideoStyle.COVER -> {
                c.drawColor(0xFF000000.toInt())
                small?.let {
                    c.drawBitmap(
                        it,
                        Rect(0, 0, it.width, it.height),
                        RectF(0f, 0f, LOGICAL_W, LOGICAL_H),
                        Paint().apply { isFilterBitmap = true },
                    )
                }
                c.drawColor(0xB8000000.toInt())
            }
            LyricVideoStyle.POSTER -> {
                val hsv = FloatArray(3)
                Color.colorToHSV(tint, hsv)
                hsv[1] = hsv[1].coerceIn(0.35f, 0.7f)
                hsv[2] = 0.42f
                c.drawColor(Color.HSVToColor(hsv))
            }
            else -> c.drawColor(0xFF0C0C0E.toInt())
        }
    }

    private fun drawHeader(c: Canvas) {
        var textX = MARGIN
        val src = cover
        if (src != null && src.width > 0 && src.height > 0) {
            val box = RectF(MARGIN, 120f, MARGIN + 96f, 216f)
            val side = minOf(src.width, src.height)
            val rect = Rect((src.width - side) / 2, (src.height - side) / 2, (src.width + side) / 2, (src.height + side) / 2)
            val save = c.save()
            c.clipPath(Path().apply { addRoundRect(box, 16f, 16f, Path.Direction.CW) })
            c.drawBitmap(src, rect, box, Paint().apply { isAntiAlias = true; isFilterBitmap = true })
            c.restoreToCount(save)
            textX = MARGIN + 96f + 24f
        }
        val room = LOGICAL_W - MARGIN - textX
        val titlePaint = text(30f, Color.WHITE, bold = true)
        c.drawText(ellipsize(title, titlePaint, room), textX, 160f, titlePaint)
        val artistPaint = text(24f, 0x9EFFFFFF.toInt(), bold = false, medium = true)
        c.drawText(ellipsize(artist, artistPaint, room), textX, 198f, artistPaint)
    }

    private fun drawLyrics(c: Canvas, t: Long) {
        val index = LyricsUtils.findCurrentLineIndex(lines, t)

        if (index < 0) {
            // Sebelum lirik pertama: tampilkan baris pertama, redup.
            if (lines.isNotEmpty()) {
                val first = layoutsFor(0)
                c.save()
                c.translate(MARGIN, ANCHOR_Y - first.dim.height / 2f)
                first.dim.draw(c)
                c.restore()
            }
            return
        }

        val start = lines[index].time
        val nextTime = lines.getOrNull(index + 1)?.time ?: (start + 4000)
        val transition = easeOut(((t - start) / 380f).coerceIn(0f, 1f))
        val layouts = layoutsFor(index)
        val blockHeight = layouts.dim.height.toFloat()
        // Seluruh isi bergeser naik sejauh tinggi baris sebelumnya, jadi pergantian baris terasa menggulung halus.
        val shift =
            (1f - transition) *
                if (index > 0) (layoutsFor(index - 1).dim.height + blockHeight) / 2f + 40f else 28f
        val top = ANCHOR_Y - blockHeight / 2 + shift

        lines.getOrNull(index - 1)?.let { drawSideLine(c, it.text, top - 40f, 0.34f) }
        lines.getOrNull(index - 2)?.let { drawSideLine(c, it.text, top - 40f - 56f, 0.14f) }
        lines.getOrNull(index + 1)?.let { drawSideLine(c, it.text, top + blockHeight + 68f, 0.44f) }
        lines.getOrNull(index + 2)?.let { drawSideLine(c, it.text, top + blockHeight + 68f + 56f, 0.18f) }

        c.save()
        c.translate(MARGIN, top)
        c.saveLayerAlpha(0f, -20f, layouts.dim.width.toFloat(), blockHeight + 20f, (transition * 255).toInt())
        layouts.dim.draw(c)
        // Sorot karaoke: bagian yang sudah dinyanyikan menjadi putih penuh.
        val span = (nextTime - start).coerceAtLeast(600L).coerceAtMost(7000L)
        val fraction = easeInOut(((t - start).toFloat() / span).coerceIn(0f, 1f))
        var total = 0f
        for (i in 0 until layouts.bright.lineCount) total += layouts.bright.getLineWidth(i)
        var filled = fraction * total
        for (i in 0 until layouts.bright.lineCount) {
            val lineWidth = layouts.bright.getLineWidth(i)
            val part = filled.coerceIn(0f, lineWidth)
            filled -= lineWidth
            if (part <= 0f) continue
            val left = layouts.bright.getLineLeft(i)
            val rect = RectF(left, layouts.bright.getLineTop(i).toFloat(), left + lineWidth + 2f, layouts.bright.getLineBottom(i).toFloat())
            c.save()
            c.clipRect(rect)
            if (part >= lineWidth - 0.5f) {
                layouts.bright.draw(c)
            } else {
                // Tepi sorotan memudar lembut (48px) alih-alih terpotong tajam.
                c.saveLayer(rect, null)
                layouts.bright.draw(c)
                val edge = left + part
                c.drawRect(
                    rect,
                    Paint().apply {
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                        shader =
                            LinearGradient(
                                edge - 48f, 0f, edge, 0f,
                                Color.WHITE, Color.TRANSPARENT,
                                Shader.TileMode.CLAMP,
                            )
                    },
                )
                c.restore()
            }
            c.restore()
        }
        c.restore()
        c.restore()
    }

    private fun drawSideLine(c: Canvas, text: String, baseline: Float, alpha: Float) {
        val p = text(30f, withAlpha(Color.WHITE, (alpha * 255).toInt()), bold = false, medium = true)
        c.drawText(ellipsize(text, p, TEXT_W), MARGIN, baseline, p)
    }

    private fun drawProgress(c: Canvas, t: Long) {
        val y = 1190f
        c.drawRect(MARGIN, y, LOGICAL_W - MARGIN, y + 2f, Paint().apply { color = 0x2EFFFFFF })
        val f = ((t - startMs).toFloat() / (endMs - startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
        c.drawRect(MARGIN, y, MARGIN + (LOGICAL_W - 2 * MARGIN) * f, y + 2f, Paint().apply { color = Color.WHITE })
        c.drawText(appName, MARGIN, y + 46f, text(22f, 0x66FFFFFF, bold = false, medium = true).apply { letterSpacing = 0.12f })
    }

    private fun drawFades(c: Canvas, t: Long) {
        val fadeIn = (1f - (t - startMs) / 450f).coerceIn(0f, 1f)
        val fadeOut = (1f - (endMs - t) / 600f).coerceIn(0f, 1f)
        val a = maxOf(fadeIn, fadeOut)
        if (a > 0f) c.drawColor(withAlpha(Color.BLACK, (a * 255).toInt()))
    }

    private fun layoutsFor(index: Int): Layouts =
        layoutCache.getOrPut(index) {
            val text = lines[index].text
            val size = if (text.length > 80) 38f else if (text.length > 50) 44f else if (text.length > 28) 52f else 62f

            fun build(color: Int): StaticLayout {
                val paint = text(size, color, bold = true, serif = style == LyricVideoStyle.POSTER)
                return StaticLayout.Builder
                    .obtain(text, 0, text.length, paint, TEXT_W.toInt())
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED)
                    .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
                    .setLineSpacing(4f, 1.02f)
                    .build()
            }
            Layouts(build(0x66FFFFFF), build(Color.WHITE))
        }

    private fun text(size: Float, color: Int, bold: Boolean, medium: Boolean = false, serif: Boolean = false) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            typeface =
                when {
                    serif -> Typeface.create(Typeface.SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
                    bold -> Typeface.create("sans-serif", Typeface.BOLD)
                    medium -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    else -> Typeface.DEFAULT
                }
            letterSpacing = if (bold && !serif) -0.01f else 0f
        }

    private fun ellipsize(text: String, paint: TextPaint, max: Float) =
        TextUtils.ellipsize(text, paint, max, TextUtils.TruncateAt.END).toString()

    private fun withAlpha(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    private fun easeOut(x: Float) = 1f - (1f - x) * (1f - x) * (1f - x)

    private fun easeInOut(x: Float) = (0.5f - 0.5f * cos(PI.toFloat() * x))

    private fun averageColor(bmp: Bitmap?): Int {
        if (bmp == null) return 0xFF3A6EA5.toInt()
        var r = 0
        var g = 0
        var b = 0
        val n = bmp.width * bmp.height
        for (x in 0 until bmp.width) {
            for (y in 0 until bmp.height) {
                val px = bmp.getPixel(x, y)
                r += Color.red(px)
                g += Color.green(px)
                b += Color.blue(px)
            }
        }
        return Color.rgb(r / n, g / n, b / n)
    }

    companion object {
        const val LOGICAL_W = 720f
        const val LOGICAL_H = 1280f
        private const val MARGIN = 64f
        private const val TEXT_W = LOGICAL_W - 2 * MARGIN
        private const val ANCHOR_Y = 660f
    }
}
