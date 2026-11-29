package com.nacitone.music.playback

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.nacitone.music.R
import timber.log.Timber
import kotlin.math.abs

/**
 * Jendela lirik mengambang di atas aplikasi lain.
 *
 * Dua bentuk: kartu kaca (judul, baris sebelumnya, baris aktif, baris berikutnya) dan gelembung kecil "♪"
 * saat diminimalkan. Bisa digeser bebas; posisi dan bentuk terakhir diingat. Memakai View biasa
 * (bukan Compose) supaya tidak butuh LifecycleOwner di dalam Service.
 */
class LyricsOverlay(
    private val context: Context,
    /** Sembunyikan sampai Nacitone dibuka lagi (fitur tetap menyala di pengaturan). */
    private val onDismiss: () -> Unit,
    private val onOpenApp: () -> Unit = {},
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val prefs = context.getSharedPreferences("lyrics_overlay", Context.MODE_PRIVATE)

    private var root: FrameLayout? = null
    private var card: LinearLayout? = null
    private var bubble: View? = null
    private var bubbleCover: ImageView? = null
    private var bubbleLogo: ImageView? = null
    private var backdrop: ImageView? = null
    private var coverView: ImageView? = null
    private var titleView: TextView? = null
    private var artistView: TextView? = null
    private var prevView: TextView? = null
    private var currentView: TextView? = null
    private var nextView: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private var coverBitmap: Bitmap? = null
    private var progressFill: View? = null
    private var progressRest: View? = null
    private var lastProgress = -1f
    private var collapsed = prefs.getBoolean("collapsed", false)

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    val isShowing: Boolean get() = root != null

    private fun blurSupported(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && windowManager.isCrossWindowBlurEnabled

    private fun cardWidth(): Int = (context.resources.displayMetrics.widthPixels * 0.92f).toInt()

    /** Kaca: dasar gelap agak tembus, kilau putih tipis dari atas, dan garis tepi terang. */
    private fun glass(radiusPx: Float): LayerDrawable {
        // Dengan blur latar sistem, dasarnya boleh lebih tembus; tanpa blur dibuat lebih pekat agar tetap terbaca.
        val baseColor = if (blurSupported()) 0xB3101114.toInt() else 0xE6141518.toInt()
        val base =
            GradientDrawable().apply {
                setColor(baseColor)
                cornerRadius = radiusPx
                setStroke(dp(1), 0x40FFFFFF)
            }
        val sheen =
            GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x24FFFFFF, 0x04FFFFFF)).apply {
                cornerRadius = radiusPx
            }
        return LayerDrawable(arrayOf(base, sheen))
    }

    private fun textLine(sizeSp: Float, color: Int, bold: Boolean, maxLines: Int) =
        TextView(context).apply {
            setTextColor(color)
            textSize = sizeSp
            gravity = Gravity.CENTER
            this.maxLines = maxLines
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = false
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun roundedImage(radiusPx: Int) =
        ImageView(context).apply {
            clipToOutline = true
            outlineProvider =
                object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, radiusPx.toFloat())
                    }
                }
        }

    private fun headerButton(label: String, onClick: () -> Unit) =
        TextView(context).apply {
            text = label
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(0xE6FFFFFF.toInt())
            // Area sentuh 44dp supaya mudah ditekan.
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            setOnClickListener { onClick() }
        }

    private fun clamp(lp: WindowManager.LayoutParams, view: View) {
        val dm = context.resources.displayMetrics
        val viewWidth = if (lp.width > 0) lp.width else view.width.coerceAtLeast(dp(48))
        val viewHeight = if (view.height > 0) view.height else dp(120)
        val maxX = ((dm.widthPixels - viewWidth) / 2).coerceAtLeast(0)
        val maxY = (dm.heightPixels - viewHeight - dp(24)).coerceAtLeast(0)
        lp.x = lp.x.coerceIn(-maxX, maxX)
        lp.y = lp.y.coerceIn(0, maxY)
    }

    private fun applyMode(animate: Boolean = false) {
        val container = root ?: return
        val lp = params ?: return
        card?.visibility = if (collapsed) View.GONE else View.VISIBLE
        bubble?.visibility = if (collapsed) View.VISIBLE else View.GONE
        lp.width = if (collapsed) WindowManager.LayoutParams.WRAP_CONTENT else cardWidth()
        container.background = glass(if (collapsed) dp(28).toFloat() else dp(24).toFloat())
        container.invalidateOutline()
        if (animate) {
            container.alpha = 0f
            container.animate().alpha(1f).setDuration(160).start()
        }
        container.post {
            // WRAP_CONTENT belum punya ukuran sebelum diukur: jaga posisi setelah layout.
            clamp(lp, container)
            runCatching { windowManager.updateViewLayout(container, lp) }
        }
        runCatching { windowManager.updateViewLayout(container, lp) }
    }

    private fun setCollapsed(value: Boolean) {
        collapsed = value
        prefs.edit().putBoolean("collapsed", value).apply()
        applyMode(animate = true)
    }

    /** Dipanggil saat konfigurasi berubah (rotasi, ukuran layar lipat). */
    fun onConfigurationChanged() {
        val view = root ?: return
        val lp = params ?: return
        if (!collapsed) lp.width = cardWidth()
        clamp(lp, view)
        runCatching { windowManager.updateViewLayout(view, lp) }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (root != null) return

        val brandLogo =
            ImageView(context).apply {
                setImageResource(R.drawable.app_logo)
                layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(8) }
            }
        val brandName =
            TextView(context).apply {
                text = "NACITONE"
                textSize = 11f
                letterSpacing = 0.28f
                setTextColor(0xCCDDE6F5.toInt())
                setTypeface(typeface, Typeface.BOLD)
            }
        val header =
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(brandLogo)
                addView(brandName, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                addView(headerButton("–") { setCollapsed(true) })
                addView(headerButton("✕") { onDismiss() })
            }

        // Baris lagu: sampul bersudut bulat + judul + artis.
        val cover =
            roundedImage(dp(12)).apply {
                layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)).apply { marginEnd = dp(12) }
                setImageResource(R.drawable.app_logo)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setBackgroundColor(0x22FFFFFF)
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }
        val title =
            textLine(15f, 0xFFFFFFFF.toInt(), true, 1).apply {
                gravity = Gravity.START
                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.MARQUEE
                marqueeRepeatLimit = -1
                isSelected = true
            }
        val artist =
            textLine(12f, 0xB3FFFFFF.toInt(), false, 1).apply {
                gravity = Gravity.START
                setPadding(0, dp(2), 0, 0)
            }
        val nowPlaying =
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(cover)
                addView(
                    LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(title)
                        addView(artist)
                    },
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(12) },
                )
            }
        val divider =
            View(context).apply {
                setBackgroundColor(0x26FFFFFF)
                layoutParams =
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply {
                        topMargin = dp(12)
                        marginEnd = dp(12)
                    }
            }

        val prev = textLine(13f, 0x73FFFFFF.toInt(), false, 1)
        val current =
            textLine(22f, 0xFFFFFFFF.toInt(), true, 3).apply {
                setPadding(0, dp(10), 0, dp(10))
                setShadowLayer(dp(8).toFloat(), 0f, 0f, 0x66FFFFFF)
            }
        val next = textLine(13f, 0x73FFFFFF.toInt(), false, 1)

        // Bar progres tipis di dasar kartu: isi putih, sisa kaca.
        val fill = View(context).apply { setBackgroundColor(0xE6FFFFFF.toInt()) }
        val rest = View(context).apply { setBackgroundColor(0x26FFFFFF) }
        val progress =
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                clipToOutline = true
                outlineProvider =
                    object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, dp(2).toFloat())
                        }
                    }
                addView(fill, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0f))
                addView(rest, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
            }

        val cardView =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(18), dp(8), dp(6), dp(16))
                addView(header)
                addView(nowPlaying, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })
                addView(divider)
                // Baris lirik diberi margin kanan agar tampak seimbang dengan padding kiri.
                val lineParams = { LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(12) } }
                addView(prev, lineParams().apply { topMargin = dp(10) })
                addView(current, lineParams())
                addView(next, lineParams())
                addView(progress, lineParams().apply { height = dp(3); topMargin = dp(14) })
            }

        // Gelembung: sampul lagu bulat; logo bila sampul belum ada.
        val bubbleCoverView =
            roundedImage(dp(26)).apply {
                layoutParams = FrameLayout.LayoutParams(dp(52), dp(52))
                visibility = View.GONE
            }
        val bubbleLogoView =
            ImageView(context).apply {
                setImageResource(R.drawable.app_logo)
                layoutParams = FrameLayout.LayoutParams(dp(52), dp(52))
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }
        val bubbleView =
            FrameLayout(context).apply {
                addView(bubbleLogoView)
                addView(bubbleCoverView)
            }

        // Latar kabur dari sampul, di bawah semua isi.
        val backdropView =
            ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                alpha = 0.32f
                visibility = View.GONE
            }

        val container =
            FrameLayout(context).apply {
                addView(backdropView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                addView(cardView)
                addView(bubbleView)
                elevation = dp(8).toFloat()
                clipToOutline = true
                outlineProvider =
                    object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, if (collapsed) dp(28).toFloat() else dp(24).toFloat())
                        }
                    }
            }

        val flags =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        val lp =
            WindowManager.LayoutParams(
                if (collapsed) WindowManager.LayoutParams.WRAP_CONTENT else cardWidth(),
                WindowManager.LayoutParams.WRAP_CONTENT,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                },
                flags,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                x = prefs.getInt("x", 0)
                y = prefs.getInt("y", dp(96))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurSupported()) {
                    // Blur latar sungguhan (Android 12+) = efek kaca yang sebenarnya.
                    this.flags = this.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                    blurBehindRadius = dp(24)
                }
            }

        // Geser bebas dengan satu jari; ketukan singkat membuka aplikasi (atau mengembangkan gelembung).
        var startX = 0
        var startY = 0
        var downX = 0f
        var downY = 0f
        var downTime = 0L
        var moved = false
        container.setOnTouchListener { _: View, event: MotionEvent ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x
                    startY = lp.y
                    downX = event.rawX
                    downY = event.rawY
                    downTime = event.eventTime
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (!moved && (abs(dx) > dp(8) || abs(dy) > dp(8))) moved = true
                    if (moved) {
                        lp.x = (startX + dx).toInt()
                        lp.y = (startY + dy).toInt()
                        clamp(lp, container)
                        runCatching { windowManager.updateViewLayout(container, lp) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        prefs.edit().putInt("x", lp.x).putInt("y", lp.y).apply()
                    } else if (event.eventTime - downTime < 400L) {
                        if (collapsed) setCollapsed(false) else onOpenApp()
                    }
                    true
                }
                else -> false
            }
        }

        try {
            container.background = glass(if (collapsed) dp(28).toFloat() else dp(24).toFloat())
            cardView.visibility = if (collapsed) View.GONE else View.VISIBLE
            bubbleView.visibility = if (collapsed) View.VISIBLE else View.GONE
            windowManager.addView(container, lp)
            root = container
            params = lp
            card = cardView
            bubble = bubbleView
            bubbleCover = bubbleCoverView
            bubbleLogo = bubbleLogoView
            backdrop = backdropView
            coverView = cover
            titleView = title
            artistView = artist
            prevView = prev
            currentView = current
            nextView = next
            progressFill = fill
            progressRest = rest
            lastProgress = -1f
            applyCover()
        } catch (e: Exception) {
            // Izin hilang atau jendela ditolak sistem: jangan sampai menjatuhkan layanan musik.
            Timber.w(e, "LyricsOverlay: gagal menampilkan jendela")
        }
    }

    private fun TextView.setTextAnimated(value: String) {
        if (text.toString() == value) return
        text = value
        alpha = 0f
        animate().alpha(1f).setDuration(180).start()
    }

    /** Sampul lagu saat ini; null = tampilkan logo Nacitone. */
    fun setCover(bitmap: Bitmap?) {
        coverBitmap = bitmap
        applyCover()
    }

    private fun applyCover() {
        if (root == null) return
        val bitmap = coverBitmap
        val has = bitmap != null
        coverView?.apply {
            if (has) {
                setPadding(0, 0, 0, 0)
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageBitmap(bitmap)
            } else {
                setPadding(dp(12), dp(12), dp(12), dp(12))
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setImageResource(R.drawable.app_logo)
            }
        }
        bubbleCover?.apply {
            visibility = if (has) View.VISIBLE else View.GONE
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageBitmap(bitmap)
        }
        bubbleLogo?.visibility = if (has) View.GONE else View.VISIBLE
        backdrop?.apply {
            visibility = if (has) View.VISIBLE else View.GONE
            // Diperkecil lalu dibentangkan = kabur murah tanpa RenderEffect.
            if (bitmap != null) setImageBitmap(Bitmap.createScaledBitmap(bitmap, 24, 24, true))
        }
    }

    /** Posisi lagu 0..1; hanya menata ulang bar bila bergeser cukup jauh. */
    fun setProgress(fraction: Float) {
        val f = fraction.coerceIn(0f, 1f)
        if (kotlin.math.abs(f - lastProgress) < 0.004f) return
        lastProgress = f
        (progressFill?.layoutParams as? LinearLayout.LayoutParams)?.weight = f
        (progressRest?.layoutParams as? LinearLayout.LayoutParams)?.weight = 1f - f
        progressFill?.requestLayout()
    }

    fun update(title: String?, artist: String, previous: String, current: String, next: String) {
        if (root == null) return
        titleView?.text = title.orEmpty()
        artistView?.text = artist
        prevView?.text = previous
        currentView?.setTextAnimated(current)
        nextView?.text = next
    }

    fun hide() {
        val view = root ?: return
        runCatching { windowManager.removeViewImmediate(view) }
        root = null
        card = null
        bubble = null
        progressFill = null
        progressRest = null
        bubbleCover = null
        bubbleLogo = null
        backdrop = null
        coverView = null
        artistView = null
        params = null
        titleView = null
        prevView = null
        currentView = null
        nextView = null
    }
}
