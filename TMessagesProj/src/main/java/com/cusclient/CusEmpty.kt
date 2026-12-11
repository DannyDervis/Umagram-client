package com.cusclient

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.TextPaint
import android.view.View
import org.telegram.messenger.AndroidUtilities

/** Хвост короткого списка чатов: персонаж из шапки с репликой вместо голого места. */
object CusEmpty {
    private val bubble = RectF()
    private val dst = RectF()
    private val tail = Path()
    private val img = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private var bmpKey = ""
    private var bmp: Bitmap? = null
    private val lines = arrayOf("Пока тихо.", "Кому напишем?")

    /** Фон под чатами; 0 — тема не наша. */
    @JvmStatic
    fun page(): Int = CusStyle.pal()?.page ?: 0

    /** [top]..[bottom] — свободное место под последним чатом. */
    @JvmStatic
    fun draw(view: View, canvas: Canvas, top: Float, bottom: Float) {
        val p = CusStyle.pal() ?: return
        val w = view.width.toFloat()
        val h = bottom - top
        if (w <= 0 || h < CusStyle.dp(170f)) return

        val key = CusChibi.selected().firstOrNull() ?: ""
        if (key != bmpKey) {
            bmpKey = key
            bmp = CusChibi.bitmap(view.context, key)
        }
        val b = bmp ?: return
        val ih = minOf(CusStyle.dp(150f), h - CusStyle.dp(30f))
        val iw = ih * b.width / b.height

        text.typeface = AndroidUtilities.bold()
        text.textSize = CusStyle.dp(15f)
        text.color = p.text
        val tw = lines.maxOf { text.measureText(it) }
        val bw = tw + CusStyle.dp(32f)
        val bh = CusStyle.dp(64f)
        val gap = CusStyle.dp(12f)
        val left = (w - iw - gap - bw) / 2f
        val base = top + (h + ih) / 2f
        dst.set(left, base - ih, left + iw, base)
        canvas.drawBitmap(b, null, dst, img)

        bubble.set(dst.right + gap, dst.top + CusStyle.dp(6f), dst.right + gap + bw, dst.top + CusStyle.dp(6f) + bh)
        val ty = bubble.top + bh * .55f
        tail.rewind()
        tail.moveTo(bubble.left + CusStyle.dp(6f), ty - CusStyle.dp(7f))
        tail.lineTo(bubble.left - CusStyle.dp(9f), ty + CusStyle.dp(4f))
        tail.lineTo(bubble.left + CusStyle.dp(6f), ty + CusStyle.dp(9f))
        tail.close()
        fill.color = p.k1
        canvas.drawPath(tail, fill)
        CusStyle.surface(canvas, bubble, CusStyle.dp(16f), CusStyle.Kind.CARD, p)
        val x = bubble.left + CusStyle.dp(16f)
        canvas.drawText(lines[0], x, bubble.top + CusStyle.dp(27f), text)
        canvas.drawText(lines[1], x, bubble.top + CusStyle.dp(47f), text)
    }
}
