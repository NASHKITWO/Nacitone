/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.nacitone.music.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.ContextCompat
import com.nacitone.music.R
import com.nacitone.music.constants.LyricVideoStyle
import com.nacitone.music.lyrics.LyricsEntry
import com.nacitone.music.lyrics.LyricsUtils
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Menggambar satu frame video lirik 9:16. Semua koordinat dirancang di kanvas logis 720x1280 lalu diskalakan,
 * jadi satu kode melayani 720p dan 1080p. Frame murni fungsi dari waktu lagu, tanpa keadaan yang berubah.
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
    private val logo = ContextCompat.getDrawable(context, R.drawable.app_logo)
    private val appName = context.getString(R.string.app_name).uppercase()
    private val blur: Bitmap? =
        cover?.takeIf { it.width > 0 && it.height > 0 }?.let { Bitmap.createScaledBitmap(it, 32, 32, true) }
    private val accents: IntArray = pickAccents(blur)

    private val poster = style == LyricVideoStyle.POSTER
    private val vinyl = style == LyricVideoStyle.VINYL
    private val accentBar = style == LyricVideoStyle.NEON || style == LyricVideoStyle.AURORA || style == LyricVideoStyle.VINYL
    private val posterBase: Int =
        FloatArray(3).also { Color.colorToHSV(accents[0], it); it[1] = 0.75f; it[2] = 0.55f }.let { Color.HSVToColor(it) }

    private val layoutCache = HashMap<Int, Layouts>()
    private val ice = 0xFFDDE6F5.toInt()

    private class Layouts(val dim: StaticLayout, val bright: StaticLayout)

    fun draw(canvas: Canvas, tMs: Long) {
        canvas.save()
        canvas.scale(scale, scale)
        drawBackground(canvas, tMs)
        if (!poster) drawParticles(canvas, tMs)
        drawHeader(canvas)
        drawCoverCard(canvas, tMs)
        drawLyrics(canvas, tMs)
        drawBars(canvas, tMs)
        drawProgress(canvas, tMs)
        canvas.restore()
        drawFades(canvas, tMs)
    }

    private fun drawBackground(c: Canvas, t: Long) {
        c.drawColor(0xFF000000.toInt())
        val seconds = t / 1000f
        when (style) {
            LyricVideoStyle.AURORA -> {
                c.drawColor(0xFF05060A.toInt())
                for (i in 0 until 3) {
                    val cx = LOGICAL_W * (0.5f + 0.38f * sin(seconds * 0.55f + i * 2.1f))
                    val cy = LOGICAL_H * (0.22f + 0.24f * i + 0.12f * cos(seconds * 0.45f + i * 1.7f))
                    val paint =
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            shader =
                                RadialGradient(
                                    cx, cy, 560f,
                                    withAlpha(accents[i % accents.size], 0xB0), 0x00000000,
                                    Shader.TileMode.CLAMP,
                                )
                        }
                    c.drawRect(0f, 0f, LOGICAL_W, LOGICAL_H, paint)
                }
            }
            LyricVideoStyle.POSTER -> {
                c.drawColor(0xFF000000.toInt())
                val sway = 0.5f + 0.5f * sin(seconds * 0.5f)
                c.drawRect(
                    0f, 0f, LOGICAL_W, LOGICAL_H,
                    Paint().apply {
                        shader =
                            LinearGradient(
                                0f, 0f, LOGICAL_W * (0.6f + 0.4f * sway), LOGICAL_H,
                                intArrayOf(posterBase, withAlpha(posterBase, 0xAA), 0xFF050507.toInt()),
                                floatArrayOf(0f, 0.45f, 1f),
                                Shader.TileMode.CLAMP,
                            )
                    },
                )
            }
            LyricVideoStyle.NEON -> {
                c.drawColor(0xFF040406.toInt())
                glow(c, 120f, 260f, 640f, accents[0], 0x99)
                glow(c, 620f, 1050f, 660f, accents[1 % accents.size], 0x88)
            }
            else -> {
                val b = blur
                if (b != null) {
                    val zoom = 1.12f + 0.04f * sin(seconds * 0.4f)
                    c.save()
                    c.scale(zoom, zoom, LOGICAL_W / 2, LOGICAL_H / 2)
                    c.drawBitmap(
                        b, null, RectF(-160f, -220f, LOGICAL_W + 160f, LOGICAL_H + 220f),
                        Paint().apply {
                            isFilterBitmap = true
                            alpha = if (this@LyricVideoRenderer.style == LyricVideoStyle.COVER) 215 else 95
                        },
                    )
                    c.restore()
                }
            }
        }
        if (poster) return
        val scrimTop = if (style == LyricVideoStyle.COVER) 0x40000000 else 0x66000000
        c.drawRect(
            0f, 0f, LOGICAL_W, LOGICAL_H,
            Paint().apply {
                shader =
                    LinearGradient(
                        0f, 0f, 0f, LOGICAL_H,
                        intArrayOf(scrimTop, 0x8C000000.toInt(), 0xF2000000.toInt()),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP,
                    )
            },
        )
    }

    private fun glow(c: Canvas, cx: Float, cy: Float, radius: Float, color: Int, alpha: Int) {
        c.drawRect(
            0f, 0f, LOGICAL_W, LOGICAL_H,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx, cy, radius, withAlpha(color, alpha), 0x00000000, Shader.TileMode.CLAMP)
            },
        )
    }

    /** Batang visualizer hiasan: gerak deterministik dari waktu, bukan analisis audio sungguhan. */
    private fun drawBars(c: Canvas, t: Long) {
        val count = 36
        val gap = 6f
        val barWidth = (600f - gap * (count - 1)) / count
        val baseline = 1166f
        val neon = style == LyricVideoStyle.NEON || style == LyricVideoStyle.AURORA || vinyl
        for (i in 0 until count) {
            val wave = kotlin.math.abs(sin(t / (240f + i * 11f) + i * 0.7f))
            val breathe = 0.6f + 0.4f * sin(t / 900f + i * 0.5f)
            val h = 6f + 40f * wave * breathe
            val x = 60f + i * (barWidth + gap)
            val color = if (neon) withAlpha(accents[i % accents.size], 0xB0) else 0x4DFFFFFF
            c.drawRoundRect(
                RectF(x, baseline - h, x + barWidth, baseline),
                barWidth / 2, barWidth / 2,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color },
            )
        }
    }

    private fun drawHeader(c: Canvas) {
        logo?.let {
            it.setBounds(48, 62, 48 + 44, 62 + 44)
            it.draw(c)
        }
        val p = text(24f, ice, bold = true).apply { letterSpacing = 0.3f }
        c.drawText(appName, 104f, 94f, p)
    }

    private fun drawParticles(c: Canvas, t: Long) {
        val seconds = t / 1000f
        for (i in 0 until 16) {
            val x = (i * 137.5f) % LOGICAL_W + 14f * sin(seconds * 1.1f + i)
            val y = LOGICAL_H - ((seconds * (18f + (i % 5) * 9f) + i * 83f) % (LOGICAL_H + 40f))
            val r = 2f + (i % 3)
            c.drawCircle(x, y, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accents[i % accents.size], 0x59) })
        }
    }

    private fun drawVinyl(c: Canvas, t: Long) {
        val cx = LOGICAL_W / 2
        val cy = 400f
        val radius = 232f
        c.drawCircle(
            cx, cy, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0B0B0D.toInt()
                setShadowLayer(60f, 0f, 26f, 0xAA000000.toInt())
            },
        )
        c.save()
        c.rotate(t * 0.06f, cx, cy)
        for (i in 0 until 11) {
            val rr = 112f + i * 11f
            c.drawCircle(
                cx, cy, rr,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = 1.5f
                    color = 0x1FFFFFFF
                },
            )
        }
        c.drawCircle(
            cx, cy, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader =
                    SweepGradient(
                        cx, cy,
                        intArrayOf(0x00FFFFFF, 0x38FFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x38FFFFFF, 0x00FFFFFF, 0x00FFFFFF),
                        floatArrayOf(0f, 0.1f, 0.2f, 0.5f, 0.6f, 0.7f, 1f),
                    )
            },
        )
        val label = RectF(cx - 92f, cy - 92f, cx + 92f, cy + 92f)
        val src = cover
        if (src != null && src.width > 0 && src.height > 0) {
            val side = minOf(src.width, src.height)
            val rect = Rect((src.width - side) / 2, (src.height - side) / 2, (src.width + side) / 2, (src.height + side) / 2)
            val save = c.save()
            c.clipPath(Path().apply { addCircle(cx, cy, 92f, Path.Direction.CW) })
            c.drawBitmap(src, rect, label, Paint().apply { isAntiAlias = true; isFilterBitmap = true })
            c.restoreToCount(save)
        } else {
            c.drawCircle(cx, cy, 92f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accents[0] })
        }
        c.drawCircle(cx, cy, 92f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.STROKE; strokeWidth = 3f; color = 0x55FFFFFF })
        c.drawCircle(cx, cy, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF050506.toInt() })
        c.restore()
        c.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.STROKE; strokeWidth = 2f; color = 0x33FFFFFF })
    }

    private fun drawPosterHeader(c: Canvas) {
        val box = RectF(60f, 150f, 210f, 300f)
        c.drawRoundRect(box, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33000000; setShadowLayer(30f, 0f, 14f, 0x88000000.toInt()) })
        val src = cover
        if (src != null && src.width > 0 && src.height > 0) {
            val side = minOf(src.width, src.height)
            val rect = Rect((src.width - side) / 2, (src.height - side) / 2, (src.width + side) / 2, (src.height + side) / 2)
            val save = c.save()
            c.clipPath(Path().apply { addRoundRect(box, 28f, 28f, Path.Direction.CW) })
            c.drawBitmap(src, rect, box, Paint().apply { isAntiAlias = true; isFilterBitmap = true })
            c.restoreToCount(save)
        } else {
            logo?.let { it.setBounds(85, 175, 185, 275); it.draw(c) }
        }
        val titlePaint = text(40f, Color.WHITE, bold = true, serif = true)
        c.drawText(ellipsize(title, titlePaint, 450f), 236f, 218f, titlePaint)
        val artistPaint = text(28f, 0xCCFFFFFF.toInt(), bold = false)
        c.drawText(ellipsize(artist, artistPaint, 450f), 236f, 264f, artistPaint)
        c.drawRect(60f, 340f, 140f, 346f, Paint().apply { color = 0xE6FFFFFF.toInt() })
    }

    private fun drawCoverCard(c: Canvas, t: Long) {
        if (poster) {
            drawPosterHeader(c)
            return
        }
        if (vinyl) {
            drawVinyl(c, t)
            val tp = text(40f, Color.WHITE, bold = true, serif = true).apply { textAlign = Paint.Align.CENTER }
            c.drawText(ellipsize(title, tp, 620f), LOGICAL_W / 2, 700f, tp)
            val ap = text(28f, 0xB3FFFFFF.toInt(), bold = false).apply { textAlign = Paint.Align.CENTER }
            c.drawText(ellipsize(artist, ap, 620f), LOGICAL_W / 2, 746f, ap)
            return
        }
        val pulse = 1f + 0.012f * sin(t / 600f)
        val size = 400f
        val box = RectF(LOGICAL_W / 2 - size / 2, 170f, LOGICAL_W / 2 + size / 2, 170f + size)
        c.save()
        c.scale(pulse, pulse, box.centerX(), box.centerY())
        c.drawRoundRect(
            box, 40f, 40f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF111214.toInt()
                setShadowLayer(60f, 0f, 26f, 0xAA000000.toInt())
            },
        )
        val src = cover
        if (src != null && src.width > 0 && src.height > 0) {
            val side = minOf(src.width, src.height)
            val rect = Rect((src.width - side) / 2, (src.height - side) / 2, (src.width + side) / 2, (src.height + side) / 2)
            val save = c.save()
            c.clipPath(Path().apply { addRoundRect(box, 40f, 40f, Path.Direction.CW) })
            c.drawBitmap(src, rect, box, Paint().apply { isAntiAlias = true; isFilterBitmap = true })
            c.restoreToCount(save)
        } else {
            logo?.let {
                it.setBounds((box.centerX() - 80).toInt(), (box.centerY() - 80).toInt(), (box.centerX() + 80).toInt(), (box.centerY() + 80).toInt())
                it.draw(c)
            }
        }
        c.drawRoundRect(
            box, 40f, 40f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                if (this@LyricVideoRenderer.style == LyricVideoStyle.NEON) {
                    strokeWidth = 5f
                    color = accents[0]
                    setShadowLayer(26f, 0f, 0f, withAlpha(accents[0], 0xCC))
                } else {
                    strokeWidth = 2f
                    color = 0x55FFFFFF
                }
            },
        )
        c.restore()

        val titlePaint = text(40f, Color.WHITE, bold = true, serif = true).apply { textAlign = Paint.Align.CENTER }
        c.drawText(ellipsize(title, titlePaint, 620f), LOGICAL_W / 2, 650f, titlePaint)
        val artistPaint = text(28f, 0xB3FFFFFF.toInt(), bold = false).apply { textAlign = Paint.Align.CENTER }
        c.drawText(ellipsize(artist, artistPaint, 620f), LOGICAL_W / 2, 696f, artistPaint)
    }

    private fun drawLyrics(c: Canvas, t: Long) {
        val index = LyricsUtils.findCurrentLineIndex(lines, t)
        val anchorY = if (poster) 720f else if (vinyl) 960f else 930f

        if (index < 0) {
            // Intro instrumental: tiga titik yang berdenyut bergantian.
            for (i in 0 until 3) {
                val a = 0.35f + 0.55f * (0.5f + 0.5f * sin(t / 260f - i * 0.9f))
                c.drawCircle(LOGICAL_W / 2 + (i - 1) * 46f, anchorY, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(Color.WHITE, (a * 255).toInt()) })
            }
            lines.firstOrNull()?.let { drawSideLine(c, it.text, anchorY + 90f, 0.4f, below = true) }
            return
        }

        val start = lines[index].time
        val nextTime = lines.getOrNull(index + 1)?.time ?: (start + 4000)
        val transition = easeOut(((t - start) / 380f).coerceIn(0f, 1f))
        val layouts = layoutsFor(index)
        val height = layouts.dim.height.toFloat()
        val top = anchorY - height / 2 + (1f - transition) * 36f

        // Garis sebelumnya naik dan memudar, baris berikutnya menunggu di bawah.
        lines.getOrNull(index - 1)?.let { drawSideLine(c, it.text, top - 30f - (1f - transition) * 10f, 0.30f + 0.10f * (1f - transition), below = false) }
        lines.getOrNull(index + 1)?.let { drawSideLine(c, it.text, top + height + 56f, 0.42f, below = true) }

        c.save()
        c.translate(LOGICAL_W / 2 - layouts.dim.width / 2f, top)
        val alpha = (transition * 255).toInt()
        c.saveLayerAlpha(0f, -20f, layouts.dim.width.toFloat(), height + 20f, alpha)
        layouts.dim.draw(c)
        // Sorot karaoke: bagian yang sudah dinyanyikan menyala putih, dihitung dari lebar tiap baris layout.
        val fraction = easeInOut(((t - start).toFloat() / (nextTime - start).coerceAtLeast(600L).coerceAtMost(7000L)).coerceIn(0f, 1f))
        var total = 0f
        for (i in 0 until layouts.bright.lineCount) total += layouts.bright.getLineWidth(i)
        var filled = fraction * total
        for (i in 0 until layouts.bright.lineCount) {
            val lineWidth = layouts.bright.getLineWidth(i)
            val part = filled.coerceIn(0f, lineWidth)
            filled -= lineWidth
            if (part <= 0f) continue
            val left = layouts.bright.getLineLeft(i)
            c.save()
            c.clipRect(left, layouts.bright.getLineTop(i).toFloat(), left + part, layouts.bright.getLineBottom(i).toFloat())
            layouts.bright.draw(c)
            c.restore()
        }
        c.restore()
        c.restore()
    }

    private fun drawSideLine(c: Canvas, text: String, baseline: Float, alpha: Float, below: Boolean) {
        val p = text(if (poster) 34f else 30f, withAlpha(Color.WHITE, (alpha * 255).toInt()), bold = false).apply {
            textAlign = if (poster) Paint.Align.LEFT else Paint.Align.CENTER
        }
        val y = if (below) baseline else baseline
        c.drawText(ellipsize(text, p, 600f), if (poster) 60f else LOGICAL_W / 2, y, p)
    }

    private fun drawProgress(c: Canvas, t: Long) {
        val left = 60f
        val right = LOGICAL_W - 60f
        val y = 1196f
        val track = RectF(left, y, right, y + 6f)
        c.drawRoundRect(track, 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF })
        val f = ((t - startMs).toFloat() / (endMs - startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
        c.drawRoundRect(RectF(left, y, left + (right - left) * f, y + 6f), 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (accentBar) accents[0] else 0xE6FFFFFF.toInt() })
        val small = text(22f, 0x99FFFFFF.toInt(), bold = false)
        c.drawText(format(t), left, y + 38f, small)
        small.textAlign = Paint.Align.RIGHT
        c.drawText(format(endMs), right, y + 38f, small)
        val footer = text(20f, 0x66FFFFFF, bold = true).apply { textAlign = Paint.Align.CENTER; letterSpacing = 0.18f }
        c.drawText("$appName", LOGICAL_W / 2, 1250f, footer)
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
            val size =
                if (poster) {
                    if (text.length > 70) 44f else if (text.length > 40) 54f else 66f
                } else {
                    if (text.length > 70) 36f else if (text.length > 40) 42f else 50f
                }
            fun build(color: Int, glow: Boolean): StaticLayout {
                val paint =
                    text(size, color, bold = true, serif = true).apply {
                        if (glow) {
                            setShadowLayer(18f, 0f, 0f, if (this@LyricVideoRenderer.style == LyricVideoStyle.NEON) withAlpha(accents[0], 0xDD) else 0x66FFFFFF)
                        }
                    }
                return StaticLayout.Builder
                    .obtain(text, 0, text.length, paint, 600)
                    .setAlignment(if (poster) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER)
                    .setLineSpacing(6f, 1f)
                    .build()
            }
            Layouts(build(if (poster) 0x66FFFFFF else 0x8CFFFFFF.toInt(), false), build(Color.WHITE, true))
        }

    private fun text(size: Float, color: Int, bold: Boolean, serif: Boolean = false) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            typeface =
                when {
                    serif && bold -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    serif -> Typeface.SERIF
                    bold -> Typeface.DEFAULT_BOLD
                    else -> Typeface.DEFAULT
                }
        }

    private fun ellipsize(text: String, paint: TextPaint, max: Float) =
        TextUtils.ellipsize(text, paint, max, TextUtils.TruncateAt.END).toString()

    private fun format(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(total / 60, total % 60)
    }

    private fun withAlpha(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    private fun easeOut(x: Float) = 1f - (1f - x) * (1f - x) * (1f - x)

    private fun easeInOut(x: Float) = (0.5f - 0.5f * cos(PI.toFloat() * x))

    /** Tiga warna aksen dari sampul: cuplikan blok kecil, saturasi dan kecerahan dinaikkan agar tidak kusam. */
    private fun pickAccents(bmp: Bitmap?): IntArray {
        if (bmp == null) return intArrayOf(0xFF3A6EA5.toInt(), 0xFF7A4FA0.toInt(), 0xFF2E8B8B.toInt())
        val spots = arrayOf(8 to 8, 24 to 10, 16 to 24)
        return IntArray(3) { i ->
            var r = 0
            var g = 0
            var b = 0
            var n = 0
            val (cx, cy) = spots[i]
            for (x in cx - 3..cx + 3) {
                for (y in cy - 3..cy + 3) {
                    val px = bmp.getPixel(x.coerceIn(0, bmp.width - 1), y.coerceIn(0, bmp.height - 1))
                    r += Color.red(px)
                    g += Color.green(px)
                    b += Color.blue(px)
                    n++
                }
            }
            val hsv = FloatArray(3)
            Color.RGBToHSV(r / n, g / n, b / n, hsv)
            hsv[1] = maxOf(hsv[1], 0.55f)
            hsv[2] = maxOf(hsv[2], 0.75f)
            Color.HSVToColor(hsv)
        }
    }

    companion object {
        const val LOGICAL_W = 720f
        const val LOGICAL_H = 1280f
    }
}
