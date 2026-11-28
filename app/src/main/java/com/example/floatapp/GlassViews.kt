package com.example.floatapp

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.random.Random

// زر دائري زجاجي برمز مرسوم (رجوع، كتابة، تطبيقات، إخفاء، إغلاق)
class GlassCircleView(context: Context, private val icon: Int) : View(context) {

    companion object {
        const val BACK = 0
        const val KEYBOARD = 1
        const val TABS = 2
        const val MINUS = 3
        const val CLOSE = 4
        const val MENU = 5
    }

    var active = false
        set(value) {
            field = value
            invalidate()
        }

    private val d = resources.displayMetrics.density
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val base = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB8121218.toInt() }
    private val shine = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * d
    }
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * d
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val rect = RectF()

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(width, height) / 2f - 4f * d

        glow.shader = RadialGradient(
            cx, cy, r + 4f * d,
            intArrayOf(0x40000000, 0x00000000), floatArrayOf(0.75f, 1f), Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, r + 4f * d, glow)
        c.drawCircle(cx, cy, r, base)
        shine.shader = RadialGradient(
            cx - r * 0.35f, cy - r * 0.55f, r * 1.25f,
            0x70FFFFFF, 0x04FFFFFF, Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, r, shine)
        val accent = 0xFF4ADE80.toInt()
        rim.shader = LinearGradient(
            cx - r, cy - r, cx + r, cy + r,
            if (active) accent else 0xDDFFFFFF.toInt(), 0x22FFFFFF, Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, r, rim)

        ink.color = if (active) accent else Color.WHITE
        dot.color = ink.color
        val a = r * 0.42f
        when (icon) {
            BACK -> {
                val p = Path()
                p.moveTo(cx + a * 0.45f, cy - a)
                p.lineTo(cx - a * 0.55f, cy)
                p.lineTo(cx + a * 0.45f, cy + a)
                c.drawPath(p, ink)
            }
            CLOSE -> {
                c.drawLine(cx - a * 0.8f, cy - a * 0.8f, cx + a * 0.8f, cy + a * 0.8f, ink)
                c.drawLine(cx + a * 0.8f, cy - a * 0.8f, cx - a * 0.8f, cy + a * 0.8f, ink)
            }
            MINUS -> c.drawLine(cx - a, cy, cx + a, cy, ink)
            MENU -> {
                c.drawLine(cx - a, cy - a * 0.6f, cx + a, cy - a * 0.6f, ink)
                c.drawLine(cx - a, cy, cx + a, cy, ink)
                c.drawLine(cx - a, cy + a * 0.6f, cx + a * 0.5f, cy + a * 0.6f, ink)
            }
            TABS -> {
                rect.set(cx - a, cy - a * 0.35f, cx + a * 0.45f, cy + a)
                c.drawRoundRect(rect, 3f * d, 3f * d, ink)
                rect.set(cx - a * 0.45f, cy - a, cx + a, cy + a * 0.35f)
                c.drawRoundRect(rect, 3f * d, 3f * d, ink)
            }
            KEYBOARD -> {
                rect.set(cx - a * 1.15f, cy - a * 0.7f, cx + a * 1.15f, cy + a * 0.7f)
                c.drawRoundRect(rect, 3f * d, 3f * d, ink)
                for (i in -1..1) c.drawCircle(cx + i * a * 0.55f, cy - a * 0.2f, 1f * d, dot)
                c.drawLine(cx - a * 0.5f, cy + a * 0.3f, cx + a * 0.5f, cy + a * 0.3f, ink)
            }
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN ->
                animate().scaleX(0.86f).scaleY(0.86f).setStartDelay(0).setDuration(90).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                animate().scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(160).start()
        }
        return super.onTouchEvent(e)
    }
}

// لسان نصف دائري زجاجي يخرج من خلف النافذة عند الزاوية السفلية ويختبئ خلفها
class TabHandleView(context: Context) : View(context) {

    var reveal = 0f
        set(value) {
            field = value
            invalidate()
        }

    private val d = resources.displayMetrics.density
    private val base = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC101014.toInt() }
    private val shine = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.3f * d
    }
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * d
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()

    override fun onDraw(c: Canvas) {
        val r = width / 2f - 2f * d
        val cx = width / 2f
        val cy = -(1f - reveal) * (r + 3f * d)
        rect.set(cx - r, cy - r, cx + r, cy + r)
        c.drawArc(rect, 0f, 180f, true, base)
        shine.shader = LinearGradient(0f, cy, 0f, cy + r, 0x66FFFFFF, 0x08FFFFFF, Shader.TileMode.CLAMP)
        c.drawArc(rect, 0f, 180f, true, shine)
        rim.shader = LinearGradient(
            cx - r, cy, cx + r, cy + r,
            0xFFFFFFFF.toInt(), 0x44C7CBD1, Shader.TileMode.CLAMP
        )
        c.drawArc(rect, 0f, 180f, false, rim)

        val gy = cy + r * 0.5f
        val a = r * 0.2f
        val h = a * 0.9f
        val p = Path()
        p.moveTo(cx - a, gy - a)
        p.lineTo(cx + a, gy + a)
        p.moveTo(cx + a - h, gy + a)
        p.lineTo(cx + a, gy + a)
        p.lineTo(cx + a, gy + a - h)
        p.moveTo(cx - a + h, gy - a)
        p.lineTo(cx - a, gy - a)
        p.lineTo(cx - a, gy - a + h)
        c.drawPath(p, ink)
    }
}

// تأثير الغبار المتلاشي: الأيقونة تتفتت إلى جسيمات تتطاير وتتلاشى
class DustView(context: Context, bmp: Bitmap, private val margin: Int) : View(context) {

    private val g = 22
    private val x0 = FloatArray(g * g)
    private val y0 = FloatArray(g * g)
    private val dx = FloatArray(g * g)
    private val dy = FloatArray(g * g)
    private val delay = FloatArray(g * g)
    private val color = IntArray(g * g)
    private var count = 0
    private var half = 0f
    private var gravity = 0f
    private var progress = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        val d = resources.displayMetrics.density
        val w = bmp.width
        val h = bmp.height
        half = w / g / 2f
        gravity = 40f * d
        val rnd = Random(System.nanoTime())
        for (iy in 0 until g) {
            for (ix in 0 until g) {
                val px = ((ix + 0.5f) * w / g).toInt().coerceIn(0, w - 1)
                val py = ((iy + 0.5f) * h / g).toInt().coerceIn(0, h - 1)
                val col = bmp.getPixel(px, py)
                if ((col ushr 24) > 24) {
                    x0[count] = margin + (ix + 0.5f) * w / g
                    y0[count] = margin + (iy + 0.5f) * h / g
                    dx[count] = (rnd.nextFloat() * 90f - 10f) * d
                    dy[count] = -(rnd.nextFloat() * 70f + 10f) * d
                    delay[count] = ix / g.toFloat() * 0.5f + rnd.nextFloat() * 0.08f
                    color[count] = col
                    count++
                }
            }
        }
    }

    fun start(onEnd: () -> Unit) {
        val anim = ValueAnimator.ofFloat(0f, 1f)
        anim.duration = 1000
        anim.interpolator = LinearInterpolator()
        anim.addUpdateListener {
            progress = it.animatedValue as Float
            invalidate()
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                onEnd()
            }
        })
        anim.start()
    }

    override fun onDraw(c: Canvas) {
        for (i in 0 until count) {
            val t = ((progress - delay[i]) / 0.4f).coerceIn(0f, 1f)
            val x = x0[i] + dx[i] * t
            val y = y0[i] + dy[i] * t + gravity * t * t
            val a = ((1f - t) * 255f).toInt()
            paint.color = (color[i] and 0x00FFFFFF) or (a shl 24)
            if (t <= 0f) {
                c.drawRect(x - half, y - half, x + half, y + half, paint)
            } else {
                c.drawCircle(x, y, half * (1f - 0.55f * t), paint)
            }
        }
    }
}
