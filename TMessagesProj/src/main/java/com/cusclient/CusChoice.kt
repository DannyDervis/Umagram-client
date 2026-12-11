package com.cusclient

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import androidx.core.graphics.ColorUtils

/** Кнопка выбора из диалогов Uma: карточка, справа цветной срез со скошенными гранями. */
class CusChoice {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val clip = Path()
    private val r = RectF()

    fun draw(v: View, canvas: Canvas, color: Int, pressed: Boolean) {
        val p = CusStyle.pal() ?: return
        val bevel = CusStyle.dp(2f)
        val rad = CusStyle.dp(9f)
        val gap = CusStyle.dp(2.5f)
        r.set(CusStyle.dp(12f), gap, v.width - CusStyle.dp(12f), v.height - gap)
        if (pressed) r.offset(0f, CusStyle.dp(1f))
        CusStyle.surface(canvas, r, rad, CusStyle.Kind.CARD, p, bevel, false)
        r.bottom -= bevel

        canvas.save()
        clip.rewind()
        clip.addRoundRect(r, rad, rad, Path.Direction.CW)
        canvas.clipPath(clip)
        val h = r.height()
        val a = if (p.dark) 70 else 56
        fill.color = ColorUtils.setAlphaComponent(color, a)
        path.rewind()
        path.moveTo(r.right, r.top); path.lineTo(r.right, r.bottom); path.lineTo(r.right - h * 1.25f, r.bottom); path.close()
        canvas.drawPath(path, fill)
        fill.color = ColorUtils.setAlphaComponent(color, a + 60)
        path.rewind()
        path.moveTo(r.right, r.top + h * .25f); path.lineTo(r.right, r.bottom); path.lineTo(r.right - h * .55f, r.bottom); path.close()
        canvas.drawPath(path, fill)
        fill.color = color
        canvas.drawRect(r.right - CusStyle.dp(4f), r.top, r.right, r.bottom, fill)
        if (pressed) {
            fill.color = ColorUtils.setAlphaComponent(color, 40)
            canvas.drawRect(r, fill)
        }
        canvas.restore()
    }
}
