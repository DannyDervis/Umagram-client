package com.cusclient

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.text.TextPaint
import android.view.View
import org.telegram.messenger.AndroidUtilities
import org.telegram.ui.ActionBar.Theme

/** Список чатов как в макете (.crow / .badge): пилюли с узорами, глянцевые бейджи, глянец аватарок. */
object CusPills {
    private val pagePaint = Paint()
    private val rect = RectF()
    private const val PAD_X = 8f
    private const val PAD_T = 3f
    private const val PAD_B = 3f

    @JvmStatic
    fun enabled(): Boolean = CusStyle.on()

    @JvmStatic
    fun draw(cell: View, canvas: Canvas, pinned: Boolean) {
        val p = CusStyle.pal() ?: return
        val w = cell.measuredWidth.toFloat()
        val h = cell.measuredHeight.toFloat()
        if (w <= 0 || h <= 0) return
        pagePaint.color = p.page
        canvas.drawRect(0f, 0f, w, h, pagePaint)
        rect.set(CusStyle.dp(PAD_X), CusStyle.dp(PAD_T), w - CusStyle.dp(PAD_X), h - CusStyle.dp(PAD_B))
        CusStyle.surface(canvas, rect, -1f, if (pinned) CusStyle.Kind.PIN else CusStyle.Kind.CARD, p)
    }

    private val clipPath = Path()
    private val clipRect = RectF()

    /** Подсветка нажатия — только внутри пилюли. */
    @JvmStatic
    fun clipSelector(canvas: Canvas, b: Rect) {
        clipRect.set(b.left + CusStyle.dp(PAD_X), b.top + CusStyle.dp(PAD_T), b.right - CusStyle.dp(PAD_X), b.bottom - CusStyle.dp(PAD_B) - CusStyle.dp(2f))
        val r = clipRect.height() / 2f
        clipPath.rewind()
        clipPath.addRoundRect(clipRect, r, r, Path.Direction.CW)
        canvas.clipPath(clipPath)
    }

    @JvmStatic
    fun avatarGloss(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        if (!enabled()) return
        CusStyle.avatarGloss(canvas, cx, cy, radius)
    }

    private val badgeRect = RectF()

    /**
     * .badge: скруглённый прямоугольник 19dp, мин. ширина 28dp, градиент p1→p2 + фаска + косая полоса.
     * Вызывается вместо отрисовки кружка счётчика; rect — то, что посчитал DialogCell (центр сохраняем).
     * Возвращает цвет текста, которым нужно рисовать число.
     */
    @JvmStatic
    fun drawBadge(canvas: Canvas, r: RectF, muted: Boolean, textPaint: TextPaint?): Int {
        val p = CusStyle.pal() ?: return 0
        val h = CusStyle.dp(19f)
        val w = maxOf(r.width() + CusStyle.dp(6f), CusStyle.dp(28f))
        val cx = r.centerX(); val cy = r.centerY()
        badgeRect.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f + CusStyle.dp(1.5f))
        CusStyle.surface(canvas, badgeRect, CusStyle.dp(10f), if (muted) CusStyle.Kind.SECONDARY else CusStyle.Kind.PRIMARY, p, CusStyle.dp(1.5f))
        val tc = if (muted) p.sub else p.pText
        textPaint?.color = tc
        return tc
    }

    @JvmStatic
    fun dpi(v: Float): Int = AndroidUtilities.dp(v)

    @JvmStatic
    fun themeOk(): Boolean = Theme.getActiveTheme() != null
}
