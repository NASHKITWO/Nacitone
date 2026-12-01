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
import android.view.ScaleGestureDetector
import android.view.ViewConfiguration
import android.widget.Toast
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

/**
 * Jendela lirik mengambang di atas aplikasi lain.
 *
 * Dua bentuk: kartu kaca penuh dan gelembung logo Nacitone saat disembunyikan. Pengguna bebas mengatur sendiri:
 * seret di mana saja pada kartu untuk memindahkan, tarik sudut kanan bawah atau cubit dua jari untuk mengubah ukuran.
 * Gelembung bisa diseret dan menempel ke tepi layar terdekat. Posisi, ukuran, dan bentuk terakhir diingat.
 * Ada tombol sebelumnya, putar/jeda, dan berikutnya. Memakai View biasa (bukan Compose) supaya tidak butuh
 * LifecycleOwner di dalam Service.
 */
class LyricsOverlay(
    private val context: Context,
    private val onTogglePlay: () -> Unit,
    private val onPrevious: () -> Unit,
    private val onNext: () -> Unit,
    private val onOpenApp: () -> Unit = {},
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val prefs = context.getSharedPreferences("lyrics_overlay", Context.MODE_PRIVATE)

    private var root: FrameLayout? = null
    private var card: LinearLayout? = null
    private var bubble: View? = null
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
    private var playButton: ImageView? = null
    private var lastPlaying: Boolean? = null
    private var progressRest: View? = null
    private var lastProgress = -1f
    private var collapsed = prefs.getBoolean("collapsed", false)
    private var factor = prefs.getFloat("scale", 1.0f).coerceIn(MIN_SCALE, MAX_SCALE)
    private val scalers = mutableListOf<() -> Unit>()
    private var resizeHandle: View? = null
    private var lastTitle: String? = null
    private var lastArtist = ""
    private var lastLines = Triple("", "", "")

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    val isShowing: Boolean get() = root != null

    private fun blurSupported(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && windowManager.isCrossWindowBlurEnabled

    private fun screenW(): Int = context.resources.displayMetrics.widthPixels

    private fun screenH(): Int = context.resources.displayMetrics.heightPixels

    private fun cardWidth(): Int = (screenW() * BASE_WIDTH * factor).toInt().coerceIn(dp(190), screenW() - dp(16))

    /** Ukuran dp yang ikut skala ukuran kartu. */
    private fun sdp(value: Int): Int = dp((value * factor).toInt())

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
            textSize = sizeSp * factor
            gravity = Gravity.CENTER
            this.maxLines = maxLines
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = false
            if (bold) setTypeface(typeface, Typeface.BOLD)
            scalers += { textSize = sizeSp * factor }
        }

    /** Ubah ukuran tampilan di tempat (tanpa membangun ulang) saat faktor skala berubah. */
    private fun scaleSize(view: View, widthDp: Int, heightDp: Int, padDp: Int = -1) {
        scalers +=
            {
                view.layoutParams?.let {
                    it.width = sdp(widthDp)
                    it.height = sdp(heightDp)
                }
                if (padDp >= 0) {
                    val pad = sdp(padDp)
                    view.setPadding(pad, pad, pad, pad)
                }
                view.requestLayout()
            }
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

    private fun statusBarHeight(): Int {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) context.resources.getDimensionPixelSize(id) else dp(24)
    }

    private fun applyMode(animate: Boolean = false) {
        val container = root ?: return
        val lp = params ?: return
        card?.visibility = if (collapsed) View.GONE else View.VISIBLE
        bubble?.visibility = if (collapsed) View.VISIBLE else View.GONE
        resizeHandle?.visibility = if (collapsed) View.GONE else View.VISIBLE
        val w = if (collapsed) dp(52) else cardWidth()
        lp.width = if (collapsed) WindowManager.LayoutParams.WRAP_CONTENT else w
        lp.gravity = Gravity.TOP or Gravity.START
        val key = if (collapsed) "bubble" else "card"
        val defaultX = if (collapsed) screenW() - w - dp(12) else (screenW() - w) / 2
        val defaultY = statusBarHeight() + dp(8)
        lp.x = prefs.getInt("${key}_x", defaultX).coerceIn(0, maxOf(0, screenW() - w))
        lp.y = prefs.getInt("${key}_y", defaultY).coerceIn(0, maxOf(0, screenH() - dp(120)))
        container.background = glass(if (collapsed) dp(28).toFloat() else dp(24).toFloat())
        container.invalidateOutline()
        if (animate) {
            container.alpha = 0f
            container.animate().alpha(1f).setDuration(160).start()
        }
        runCatching { windowManager.updateViewLayout(container, lp) }
    }

    /** Ubah skala kartu secara langsung (cubit atau tarik sudut). Teks, sampul, dan tombol ikut membesar/mengecil. */
    private fun setScale(value: Float, persist: Boolean) {
        factor = value.coerceIn(MIN_SCALE, MAX_SCALE)
        scalers.forEach { it() }
        val lp = params
        val container = root
        if (lp != null && container != null && !collapsed) {
            lp.width = cardWidth()
            lp.x = lp.x.coerceIn(0, maxOf(0, screenW() - lp.width))
            runCatching { windowManager.updateViewLayout(container, lp) }
        }
        if (persist) prefs.edit().putFloat("scale", factor).apply()
    }

    private fun moveTo(x: Int, y: Int) {
        val lp = params ?: return
        val container = root ?: return
        val w = if (collapsed) dp(52) else lp.width
        lp.x = x.coerceIn(0, maxOf(0, screenW() - w))
        lp.y = y.coerceIn(0, maxOf(0, screenH() - maxOf(container.height, dp(52))))
        runCatching { windowManager.updateViewLayout(container, lp) }
    }

    /** Selesai menyeret: gelembung menempel ke tepi terdekat, lalu posisi disimpan. */
    private fun finishDrag() {
        val lp = params ?: return
        if (collapsed) {
            val w = dp(52)
            lp.x = if (lp.x + w / 2 < screenW() / 2) dp(8) else screenW() - w - dp(8)
            root?.let { runCatching { windowManager.updateViewLayout(it, lp) } }
        }
        val key = if (collapsed) "bubble" else "card"
        prefs.edit().putInt("${key}_x", lp.x).putInt("${key}_y", lp.y).apply()
    }

    /** Wadah yang bisa diseret di mana saja dan dicubit untuk ubah ukuran; tombol di dalamnya tetap bisa diketuk. */
    private inner class OverlayFrame(ctx: Context) : FrameLayout(ctx) {
        private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var dragging = false
        private var scaled = false
        private val scaleDetector =
            ScaleGestureDetector(
                ctx,
                object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    override fun onScale(detector: ScaleGestureDetector): Boolean {
                        if (!collapsed) {
                            scaled = true
                            setScale(factor * detector.scaleFactor, persist = false)
                        }
                        return true
                    }
                },
            )

        private fun rebase(ev: MotionEvent) {
            downX = ev.rawX
            downY = ev.rawY
            startX = params?.x ?: 0
            startY = params?.y ?: 0
        }

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
            if (!collapsed) scaleDetector.onTouchEvent(ev)
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    rebase(ev)
                    dragging = false
                    scaled = false
                }
                MotionEvent.ACTION_POINTER_DOWN -> if (!collapsed) return true
                MotionEvent.ACTION_MOVE ->
                    if (!dragging && kotlin.math.hypot(ev.rawX - downX, ev.rawY - downY) > slop) {
                        dragging = true
                        return true
                    }
            }
            return dragging
        }

        override fun onTouchEvent(ev: MotionEvent): Boolean {
            if (!collapsed) scaleDetector.onTouchEvent(ev)
            when (ev.actionMasked) {
                MotionEvent.ACTION_POINTER_UP -> {
                    // Satu jari terangkat: lanjut menyeret dari posisi sekarang tanpa melompat.
                    val remaining = if (ev.actionIndex == 0) 1 else 0
                    downX = ev.rawX - ev.getX(0) + ev.getX(remaining)
                    downY = ev.rawY - ev.getY(0) + ev.getY(remaining)
                    startX = params?.x ?: 0
                    startY = params?.y ?: 0
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (scaleDetector.isInProgress || ev.pointerCount > 1) return true
                    if (!dragging && kotlin.math.hypot(ev.rawX - downX, ev.rawY - downY) > slop) dragging = true
                    if (dragging) {
                        moveTo(startX + (ev.rawX - downX).toInt(), startY + (ev.rawY - downY).toInt())
                        return true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (scaled) prefs.edit().putFloat("scale", factor).apply()
                    if (dragging) {
                        dragging = false
                        finishDrag()
                        return true
                    }
                    if (scaled) {
                        scaled = false
                        return true
                    }
                }
            }
            return super.onTouchEvent(ev)
        }
    }

    private fun setCollapsed(value: Boolean) {
        collapsed = value
        prefs.edit().putBoolean("collapsed", value).apply()
        applyMode(animate = true)
    }

    /** Dipanggil saat konfigurasi berubah (rotasi, ukuran layar lipat). */
    fun onConfigurationChanged() {
        applyMode()
    }

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (root != null) return
        scalers.clear()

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
            }

        // Baris lagu: sampul bersudut bulat + judul + artis.
        val cover =
            roundedImage(dp(12)).apply {
                layoutParams = LinearLayout.LayoutParams(sdp(56), sdp(56)).apply { marginEnd = dp(12) }
                setImageResource(R.drawable.app_logo)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setBackgroundColor(0x22FFFFFF)
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }
        scaleSize(cover, 56, 56)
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
        // Tombol kendali: lingkaran kaca dengan ikon putih; ketukan tidak ikut membuka aplikasi.
        fun control(iconRes: Int, sizeDp: Int, description: String, onClick: () -> Unit) =
            ImageView(context).apply {
                setImageResource(iconRes)
                setColorFilter(0xFFFFFFFF.toInt())
                val pad = sdp(sizeDp / 4)
                setPadding(pad, pad, pad, pad)
                background =
                    GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(0x33FFFFFF)
                        setStroke(dp(1), 0x66FFFFFF)
                    }
                contentDescription = description
                setOnClickListener { onClick() }
            }
        val prevButton = control(R.drawable.skip_previous, 44, "Previous") { onPrevious() }
        scaleSize(prevButton, 44, 44, 11)
        val play =
            control(R.drawable.play, 52, "Play / Pause") {
                onTogglePlay()
                // Ikon langsung berganti; putaran pembaruan berikutnya mengoreksi bila perlu.
                setPlaying(lastPlaying != true)
            }
        scaleSize(play, 52, 52, 13)
        val nextButton = control(R.drawable.skip_next, 44, "Next") { onNext() }
        scaleSize(nextButton, 44, 44, 11)
        val controls =
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                addView(prevButton, LinearLayout.LayoutParams(sdp(44), sdp(44)))
                addView(play, LinearLayout.LayoutParams(sdp(52), sdp(52)).apply { marginStart = dp(20); marginEnd = dp(20) })
                addView(nextButton, LinearLayout.LayoutParams(sdp(44), sdp(44)))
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
                setPadding(dp(18), dp(6), dp(6), dp(16))
                addView(
                    View(context).apply {
                        background = GradientDrawable().apply { setColor(0x59FFFFFF); cornerRadius = dp(2).toFloat() }
                    },
                    LinearLayout.LayoutParams(dp(36), dp(4)).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                        marginEnd = dp(12)
                    },
                )
                addView(header)
                addView(nowPlaying, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })
                addView(divider)
                // Baris lirik diberi margin kanan agar tampak seimbang dengan padding kiri.
                val lineParams = { LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(12) } }
                addView(prev, lineParams().apply { topMargin = dp(10) })
                addView(current, lineParams())
                addView(next, lineParams())
                addView(controls, lineParams().apply { topMargin = dp(12) })
                addView(progress, lineParams().apply { height = dp(3); topMargin = dp(14) })
            }

        // Gelembung: logo Nacitone; ketuk untuk menampilkan kartu lagi.
        val bubbleView =
            ImageView(context).apply {
                setImageResource(R.drawable.app_logo)
                layoutParams = FrameLayout.LayoutParams(dp(52), dp(52))
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }

        // Latar kabur dari sampul, di bawah semua isi.
        val backdropView =
            ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                alpha = 0.32f
                visibility = View.GONE
            }

        // Pegangan ukuran di sudut kanan bawah: tarik untuk membesarkan atau mengecilkan kartu.
        var gripStartX = 0f
        var gripStartFactor = 1f
        val resizeGrip =
            TextView(context).apply {
                text = "◢"
                textSize = 14f
                setTextColor(0x99FFFFFF.toInt())
                gravity = Gravity.BOTTOM or Gravity.END
                setPadding(0, 0, dp(10), dp(8))
                layoutParams = FrameLayout.LayoutParams(dp(44), dp(44), Gravity.BOTTOM or Gravity.END)
                setOnTouchListener { v, ev ->
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            gripStartX = ev.rawX
                            gripStartFactor = factor
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            setScale(gripStartFactor + (ev.rawX - gripStartX) / (screenW() * BASE_WIDTH), persist = false)
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            prefs.edit().putFloat("scale", factor).apply()
                            true
                        }
                        else -> false
                    }
                }
            }

        val container =
            OverlayFrame(context).apply {
                addView(backdropView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                addView(cardView)
                addView(bubbleView)
                addView(resizeGrip)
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
                gravity = Gravity.TOP or Gravity.START
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurSupported()) {
                    // Blur latar sungguhan (Android 12+) = efek kaca yang sebenarnya.
                    this.flags = this.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                    blurBehindRadius = dp(24)
                }
            }

        // Ketukan pada kartu membuka aplikasi, ketukan pada logo menampilkan kartu; seret untuk memindahkan.
        container.setOnClickListener { if (collapsed) setCollapsed(false) else onOpenApp() }

        try {
            container.background = glass(if (collapsed) dp(28).toFloat() else dp(24).toFloat())
            cardView.visibility = if (collapsed) View.GONE else View.VISIBLE
            bubbleView.visibility = if (collapsed) View.VISIBLE else View.GONE
            windowManager.addView(container, lp)
            root = container
            params = lp
            resizeHandle = resizeGrip
            card = cardView
            bubble = bubbleView
            backdrop = backdropView
            coverView = cover
            titleView = title
            artistView = artist
            prevView = prev
            currentView = current
            nextView = next
            progressFill = fill
            playButton = play
            lastPlaying = null
            progressRest = rest
            lastProgress = -1f
            applyMode()
            scalers.forEach { it() }
            applyCover()
            showHintOnce()
            titleView?.text = lastTitle.orEmpty()
            artistView?.text = lastArtist
            prevView?.text = lastLines.first
            currentView?.text = lastLines.second
            nextView?.text = lastLines.third
        } catch (e: Exception) {
            // Izin hilang atau jendela ditolak sistem: jangan sampai menjatuhkan layanan musik.
            Timber.w(e, "LyricsOverlay: gagal menampilkan jendela")
        }
    }

    private fun showHintOnce() {
        if (collapsed || prefs.getBoolean("hint_shown", false)) return
        prefs.edit().putBoolean("hint_shown", true).apply()
        runCatching { Toast.makeText(context, R.string.lyrics_overlay_hint, Toast.LENGTH_LONG).show() }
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
        backdrop?.apply {
            visibility = if (has) View.VISIBLE else View.GONE
            // Diperkecil lalu dibentangkan = kabur murah tanpa RenderEffect.
            if (bitmap != null) setImageBitmap(Bitmap.createScaledBitmap(bitmap, 24, 24, true))
        }
    }

    fun setPlaying(playing: Boolean) {
        if (playing == lastPlaying) return
        lastPlaying = playing
        playButton?.setImageResource(if (playing) R.drawable.pause else R.drawable.play)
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
        lastTitle = title
        lastArtist = artist
        lastLines = Triple(previous, current, next)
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
        resizeHandle = null
        scalers.clear()
        card = null
        bubble = null
        progressFill = null
        playButton = null
        progressRest = null
        backdrop = null
        coverView = null
        artistView = null
        params = null
        titleView = null
        prevView = null
        currentView = null
        nextView = null
    }

    private companion object {
        const val MIN_SCALE = 0.75f
        const val MAX_SCALE = 1.4f

        /** Lebar kartu pada skala 1.0, sebagai pecahan lebar layar. */
        const val BASE_WIDTH = 0.7f
    }
}
