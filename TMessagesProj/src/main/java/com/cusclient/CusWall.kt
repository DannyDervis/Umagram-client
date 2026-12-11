package com.cusclient

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.SystemClock
import org.telegram.messenger.LiteMode
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * Фон чата .wall из макета: градиент 160° + зеркальные ряды ромбов (.dia),
 * поверх — живой след ромбиков за невидимым «курсором» (mockup/anim.html: S=18, R=100, GROW=6, FADE=.4).
 */
class CusWall(private val pal: CusStyle.Pal) : Drawable() {
    private val bg = Paint()
    private val trail = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val r = RectF()

    private var cols = 0
    private var rows = 0
    private var v = FloatArray(0)
    private var t = 0f
    private var last = 0L
    private val seed = (Math.random() * 10).toFloat()

    /** Вид, который перерисовывать: у фона чата нет Drawable.Callback. */
    @JvmField
    var host: java.lang.ref.WeakReference<android.view.View>? = null

    private fun animOn() = LiteMode.isEnabled(LiteMode.FLAG_CHAT_BACKGROUND)

    private fun s() = CusStyle.dp(18f)

    override fun onBoundsChange(b: android.graphics.Rect) {
        super.onBoundsChange(b)
        val w = b.width().toFloat(); val h = b.height().toFloat()
        if (w <= 0 || h <= 0) return
        // 160deg CSS: сверху-слева вниз-вправо
        bg.shader = LinearGradient(b.left + w * .33f, b.top.toFloat(), b.left + w * .67f, b.bottom.toFloat(), pal.wall1, pal.wall2, Shader.TileMode.CLAMP)
        val nc = kotlin.math.ceil(w / s()).toInt(); val nr = kotlin.math.ceil(h / s()).toInt()
        if (nc != cols || nr != rows) {
            cols = nc; rows = nr; v = FloatArray(cols * rows)
            repeat(240) { step(1f / 60f) } // прогрев: при открытии след уже есть
        }
    }

    private fun step(dt: Float) {
        val b = bounds
        val w = b.width().toFloat(); val h = b.height().toFloat()
        val S = s(); val R = CusStyle.dp(100f)
        t += dt * .9f
        val tt = t + seed
        val cx = w * (.5f + .45f * sin(tt * .41f) * cos(tt * .17f))
        val cy = h * (.5f + .45f * sin(tt * .29f + 1.3f))
        val grow = minOf(1f, dt * 6f)
        for (j in 0 until rows) for (i in 0 until cols) {
            val n = j * cols + i
            val d = hypot(i * S + S / 2 - cx, j * S + S / 2 - cy)
            val tg = if (d < R) (1f - d / R).pow(.8f) else 0f
            v[n] = if (tg > v[n]) v[n] + (tg - v[n]) * grow else maxOf(0f, v[n] - dt * .4f)
        }
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        r.set(b)
        canvas.drawRect(r, bg)
        canvas.save()
        canvas.clipRect(r)
        CusStyle.drawDia(canvas, r, pal.wallPat, mirror = true)
        canvas.restore()
        if (!animOn() || cols == 0) return
        val now = SystemClock.uptimeMillis()
        if (last != 0L) step(minOf(.05f, (now - last) / 1000f))
        last = now
        val S = s()
        path.rewind()
        for (j in 0 until rows) for (i in 0 until cols) {
            val rr = v[j * cols + i] * S * .42f
            if (rr < .4f) continue
            val x = b.left + i * S + S / 2; val y = b.top + j * S + S / 2
            path.moveTo(x, y - rr); path.lineTo(x + rr, y); path.lineTo(x, y + rr); path.lineTo(x - rr, y); path.close()
        }
        val a = (Color.alpha(pal.wallPat) * 1.6f).toInt().coerceIn(0, 255)
        trail.color = pal.wallPat
        trail.alpha = a
        canvas.drawPath(path, trail)
        invalidateSelf()
        host?.get()?.let { if (it.isAttachedToWindow) it.postInvalidateOnAnimation() }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE

    companion object {
        /** Фон чата для активной темы Umagramm или null. */
        @JvmStatic
        fun forTheme(): Drawable? {
            val p = CusStyle.pal() ?: return null
            cached?.let { if (it.first === p) return it.second }
            return CusWall(p).also { cached = p to it }
        }

        private var cached: Pair<CusStyle.Pal, CusWall>? = null
    }
}
