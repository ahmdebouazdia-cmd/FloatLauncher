package com.example.floatapp

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

// عنصر في الشريط الجانبي: اسم + دالة ترسم أيقونته (الأخيرة تعرف إن كان خلفه أبيض)
class SideItem(val label: String, val icon: (Canvas, Float, Float, Float, Boolean) -> Unit)

// شريط جانبي زجاجي: ينطوي إلى حبة أيقونات وينفتح بالأسماء، والمؤشر الأبيض سائل ينزلق بين العناصر
class LiquidSidebarView(context: Context) : View(context) {

    var items: List<SideItem> = emptyList()
        set(value) {
            field = value
            requestLayout()
            invalidate()
        }
    var onSelect: ((Int) -> Unit)? = null
    var onLong: ((Int) -> Unit)? = null
    var expand = 0f
        private set

    private val d = resources.displayMetrics.density
    private val rowH = 46f * d
    private val pad = 8f * d
    private val cell = 40f * d
    private val wC = pad * 2 + cell
    private val wE = 190f * d
    private val barW = 12f * d

    private var selPos = -1f
    private var selTarget = -1
    private var selAnim: ValueAnimator? = null
    private var expAnim: ValueAnimator? = null

    private val base = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xD9121317.toInt() }
    private val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.3f * d
    }
    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF3F4F6.toInt() }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 15f * d }
    private val rect = RectF()
    private val path = Path()

    private val ui = Handler(Looper.getMainLooper())
    private var downIdx = -1
    private var longFired = false
    private val longRun = Runnable {
        if (downIdx >= 0) {
            longFired = true
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onLong?.invoke(downIdx)
        }
    }

    fun panelW() = wC + (wE - wC) * expand
    fun panelH() = pad * 2 + rowH * items.size

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        setMeasuredDimension((panelW() + 4f * d).toInt(), (panelH() + 4f * d).toInt())
    }

    // يحرّك المؤشر الأبيض إلى العنصر (-1 = بدون مؤشر)
    fun select(i: Int, animate: Boolean = true) {
        selTarget = i
        selAnim?.cancel()
        if (i < 0) {
            selPos = -1f
            invalidate()
            return
        }
        if (!animate || selPos < 0f) {
            selPos = i.toFloat()
            invalidate()
            return
        }
        val a = ValueAnimator.ofFloat(selPos, i.toFloat())
        a.duration = 460
        a.interpolator = OvershootInterpolator(0.9f)
        a.addUpdateListener {
            selPos = it.animatedValue as Float
            invalidate()
        }
        selAnim = a
        a.start()
    }

    fun setExpanded(on: Boolean, animate: Boolean = true, onEnd: (() -> Unit)? = null) {
        expAnim?.cancel()
        val to = if (on) 1f else 0f
        if (!animate) {
            expand = to
            requestLayout()
            invalidate()
            onEnd?.invoke()
            return
        }
        val a = ValueAnimator.ofFloat(expand, to)
        a.duration = if (on) 420L else 320L
        a.interpolator = DecelerateInterpolator(1.6f)
        a.addUpdateListener {
            expand = it.animatedValue as Float
            requestLayout()
            invalidate()
        }
        a.addListener(object : AnimatorListenerAdapter() {
            var cancelled = false
            override fun onAnimationCancel(animation: Animator) {
                cancelled = true
            }

            override fun onAnimationEnd(animation: Animator) {
                if (!cancelled) onEnd?.invoke()
            }
        })
        expAnim = a
        a.start()
    }

    private fun indexAt(y: Float): Int {
        val i = ((y - 2f * d - pad) / rowH).toInt()
        return if (y >= 2f * d + pad && i in items.indices) i else -1
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downIdx = indexAt(e.y)
                longFired = false
                if (downIdx >= 0) ui.postDelayed(longRun, 550)
            }
            MotionEvent.ACTION_UP -> {
                ui.removeCallbacks(longRun)
                val i = indexAt(e.y)
                if (!longFired && i >= 0 && i == downIdx) {
                    select(i)
                    onSelect?.invoke(i)
                }
                downIdx = -1
            }
            MotionEvent.ACTION_CANCEL -> {
                ui.removeCallbacks(longRun)
                downIdx = -1
            }
        }
        return true
    }

    override fun onDetachedFromWindow() {
        ui.removeCallbacks(longRun)
        selAnim?.cancel()
        expAnim?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(c: Canvas) {
        val pw = panelW()
        val ph = panelH()
        val n = items.size
        c.save()
        c.translate(2f * d, 2f * d)

        // اللوح الزجاجي
        rect.set(0f, 0f, pw, ph)
        val rad = minOf(26f * d, pw / 2f)
        c.drawRoundRect(rect, rad, rad, base)
        sheen.shader = LinearGradient(0f, 0f, pw, ph, 0x44FFFFFF, 0x06FFFFFF, Shader.TileMode.CLAMP)
        c.drawRoundRect(rect, rad, rad, sheen)
        rim.shader = LinearGradient(0f, 0f, pw, ph, 0xCCFFFFFF.toInt(), 0x1AFFFFFF, Shader.TileMode.CLAMP)
        c.drawRoundRect(rect, rad, rad, rim)

        // الشريط الأبيض على الحافة
        val barLeft = pw - pad - barW * expand
        val barRight = pw - pad
        if (expand > 0.02f) {
            rect.set(barLeft, pad, barRight, ph - pad)
            white.alpha = (expand * 255f).toInt()
            c.drawRoundRect(rect, barW / 2f, barW / 2f, white)
            white.alpha = 255
        }

        // المؤشر الأبيض السائل: حبة تمتد حتى الشريط بتقعّرات منحنية أعلاها وأسفلها
        if (selPos >= -0.5f && n > 0) {
            val yc = pad + rowH * (selPos + 0.5f)
            val stretch = minOf(abs(selTarget - selPos), 1.6f) * 9f * d
            val th = cell + stretch
            val top = yc - th / 2f
            val bot = yc + th / 2f
            val left = pad
            val rightC = pad + cell
            val right = rightC + (barLeft + 1f - rightC) * expand
            val r = th / 2f
            val rr = r * (1f - expand)
            rect.set(left, top, right, bot)
            path.reset()
            path.addRoundRect(rect, floatArrayOf(r, r, rr, rr, rr, rr, r, r), Path.Direction.CW)
            c.drawPath(path, white)
            if (expand > 0.5f) {
                val fr = 11f * d * (expand - 0.5f) * 2f
                path.reset()
                path.moveTo(barLeft, top - fr)
                path.lineTo(barLeft, top)
                path.lineTo(barLeft - fr, top)
                path.quadTo(barLeft, top, barLeft, top - fr)
                path.close()
                c.drawPath(path, white)
                path.reset()
                path.moveTo(barLeft, bot + fr)
                path.lineTo(barLeft, bot)
                path.lineTo(barLeft - fr, bot)
                path.quadTo(barLeft, bot, barLeft, bot + fr)
                path.close()
                c.drawPath(path, white)
            }
        }

        // الأيقونات والأسماء (تظهر تباعاً أثناء الانفتاح)
        for (i in 0 until n) {
            val yc = pad + rowH * (i + 0.5f)
            val sel = abs(i - selPos) < 0.5f
            items[i].icon(c, pad + cell / 2f, yc, cell * 0.27f, sel)
            val a = (expand * 2f - 0.5f - i * 0.12f).coerceIn(0f, 1f)
            if (a > 0.02f) {
                val x = pad + cell + 6f * d + (1f - a) * 14f * d
                val maxW = barLeft - 8f * d - x
                if (maxW > 10f * d) {
                    val s = items[i].label
                    val cnt = text.breakText(s, true, maxW, null)
                    val str = if (cnt < s.length) s.substring(0, maxOf(0, cnt - 1)) + "…" else s
                    text.color = if (sel) 0xFF0E0F12.toInt() else 0xFFEDEEF1.toInt()
                    text.alpha = (a * 255f).toInt()
                    val ty = yc - (text.descent() + text.ascent()) / 2f
                    c.drawText(str, x, ty, text)
                }
            }
        }
        c.restore()
    }
}

// نافذة اختيار الموقع بشعارات فضية زجاجية
fun showSitePicker(a: Activity, current: Int, onPick: (Int) -> Unit) {
    val d = a.resources.displayMetrics.density
    fun dp(v: Int) = (v * d).toInt()
    fun label(t: String, size: Float, color: Int, bold: Boolean) = TextView(a).apply {
        text = t
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }
    val dlg = Dialog(a)
    dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val panel = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        setPadding(dp(18), dp(20), dp(18), dp(16))
        background = GradientDrawable().apply {
            setColor(0xF2101114.toInt())
            cornerRadius = dp(28).toFloat()
        }
        foreground = GlassPanelDrawable(dp(28).toFloat())
    }
    panel.addView(label("اختر الموقع", 18f, Color.WHITE, true))
    panel.addView(View(a), LinearLayout.LayoutParams(1, dp(12)))
    val sites = FloatingService.SITES
    var i = 0
    while (i < sites.size) {
        val line = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        for (k in i until minOf(i + 3, sites.size)) {
            val col = LinearLayout(a).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(6), dp(6), dp(6), dp(8))
            }
            val box = FrameLayout(a).apply {
                setPadding(dp(4), dp(4), dp(4), dp(4))
                if (k == current) background = GlassPanelDrawable(dp(24).toFloat())
            }
            val img = ImageView(a).apply { setImageDrawable(SiteGlassDrawable(k)) }
            box.addView(img, FrameLayout.LayoutParams(dp(64), dp(64)))
            col.addView(box)
            col.addView(label(sites[k].first, 12f, if (k == current) Color.WHITE else 0xFF9A9CA3.toInt(), false).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, 0)
            })
            col.setOnClickListener {
                onPick(k)
                dlg.dismiss()
            }
            col.setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN ->
                        v.animate().scaleX(0.94f).scaleY(0.94f).setStartDelay(0).setDuration(90).start()
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        v.animate().scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(180).start()
                }
                false
            }
            col.layoutParams = LinearLayout.LayoutParams(dp(94), LinearLayout.LayoutParams.WRAP_CONTENT)
            line.addView(col)
        }
        panel.addView(line)
        i += 3
    }
    dlg.setContentView(panel)
    dlg.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setDimAmount(0.7f)
        setLayout(dp(330), WindowManager.LayoutParams.WRAP_CONTENT)
    }
    panel.alpha = 0f
    panel.scaleX = 0.9f
    panel.scaleY = 0.9f
    dlg.setOnShowListener {
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260)
            .setInterpolator(DecelerateInterpolator()).start()
    }
    dlg.show()
}

// شعارات المواقع مرسومة بالكود بلون فضي زجاجي (بلا صور خارجية)
object SiteGlyph {
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val solid = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val rect = RectF()
    private val path = Path()

    private fun letter(c: Canvas, s: String, cx: Float, cy: Float, size: Float) {
        text.textSize = size
        val y = cy - (text.descent() + text.ascent()) / 2f
        c.drawText(s, cx, y, text)
    }

    fun draw(c: Canvas, site: Int, cx: Float, cy: Float, r: Float, dark: Boolean = false) {
        val sh = LinearGradient(
            cx - r, cy - r, cx + r, cy + r,
            if (dark) 0xFF101114.toInt() else 0xFFFFFFFF.toInt(),
            if (dark) 0xFF4B4E56.toInt() else 0xFFB4B8C0.toInt(), Shader.TileMode.CLAMP
        )
        line.shader = sh
        solid.shader = sh
        text.shader = sh
        line.strokeWidth = maxOf(r * 0.17f, 1.3f)
        when (site) {
            0 -> {
                rect.set(cx - r * 0.85f, cy - r * 0.85f, cx + r * 0.85f, cy + r * 0.85f)
                c.drawRoundRect(rect, r * 0.5f, r * 0.5f, line)
                c.drawCircle(cx, cy, r * 0.38f, line)
                c.drawCircle(cx + r * 0.5f, cy - r * 0.5f, r * 0.09f, solid)
            }
            1 -> letter(c, "f", cx, cy, r * 2.3f)
            2 -> {
                rect.set(cx - r * 0.95f, cy - r * 0.68f, cx + r * 0.95f, cy + r * 0.68f)
                c.drawRoundRect(rect, r * 0.38f, r * 0.38f, line)
                path.reset()
                path.moveTo(cx - r * 0.2f, cy - r * 0.32f)
                path.lineTo(cx + r * 0.38f, cy)
                path.lineTo(cx - r * 0.2f, cy + r * 0.32f)
                path.close()
                c.drawPath(path, solid)
            }
            3 -> {
                c.drawCircle(cx - r * 0.22f, cy + r * 0.48f, r * 0.32f, line)
                c.drawLine(cx + r * 0.1f, cy + r * 0.48f, cx + r * 0.1f, cy - r * 0.8f, line)
                path.reset()
                path.moveTo(cx + r * 0.1f, cy - r * 0.8f)
                path.cubicTo(cx + r * 0.1f, cy - r * 0.45f, cx + r * 0.4f, cy - r * 0.3f, cx + r * 0.8f, cy - r * 0.3f)
                c.drawPath(path, line)
            }
            4 -> {
                c.drawLine(cx - r * 0.75f, cy - r * 0.85f, cx + r * 0.75f, cy + r * 0.85f, line)
                val w = line.strokeWidth
                line.strokeWidth = w * 0.55f
                c.drawLine(cx + r * 0.75f, cy - r * 0.85f, cx - r * 0.75f, cy + r * 0.85f, line)
                line.strokeWidth = w
            }
            5 -> {
                path.reset()
                path.moveTo(cx - r * 0.95f, cy - r * 0.05f)
                path.lineTo(cx + r * 0.95f, cy - r * 0.8f)
                path.lineTo(cx + r * 0.35f, cy + r * 0.85f)
                path.lineTo(cx - r * 0.1f, cy + r * 0.12f)
                path.close()
                c.drawPath(path, line)
                c.drawLine(cx - r * 0.1f, cy + r * 0.12f, cx + r * 0.95f, cy - r * 0.8f, line)
            }
            6 -> letter(c, "G", cx, cy, r * 2.1f)
        }
    }
}

// مربع زجاجي فضي بداخله شعار الموقع
class SiteGlassDrawable(private val site: Int) : Drawable() {
    private val base = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE0141519.toInt() }
    private val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rect = RectF()

    override fun draw(c: Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        if (w <= 0f) return
        val inset = w * 0.04f
        rect.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset)
        val rad = rect.width() * 0.28f
        c.drawRoundRect(rect, rad, rad, base)
        sheen.shader = LinearGradient(
            rect.left, rect.top, rect.right, rect.bottom,
            0x66FFFFFF, 0x0DFFFFFF, Shader.TileMode.CLAMP
        )
        c.drawRoundRect(rect, rad, rad, sheen)
        rim.strokeWidth = maxOf(1.2f, w * 0.02f)
        rim.shader = LinearGradient(
            rect.left, rect.top, rect.right, rect.bottom,
            0xEEFFFFFF.toInt(), 0x33C7CBD1, Shader.TileMode.CLAMP
        )
        c.drawRoundRect(rect, rad, rad, rim)
        SiteGlyph.draw(c, site, rect.centerX(), rect.centerY(), rect.width() * 0.28f)
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(colorFilter: ColorFilter?) {}

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
