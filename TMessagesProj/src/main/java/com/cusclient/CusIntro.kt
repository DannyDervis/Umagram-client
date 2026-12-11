package com.cusclient

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.View
import org.telegram.messenger.LocaleController
import org.telegram.ui.ActionBar.Theme
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Экран приветствия Umagramm: свои страницы, чиби на круглой медали и фон из палитры темы. */
object CusIntro {
    private val CHIBI = emptyList<String>()

    private val RU = arrayOf(
        "Umagramm" to "Телеграм с характером.\nТе же чаты, другое настроение.",
        "Свой вид" to "**Значок приложения** и шрифт\nвыбираются в настройках.",
        "Ничего не пропадёт" to "Удалённые сообщения **остаются** у тебя,\nа у изменённых видна история правок.",
        "Свои спрайты" to "Загрузи картинку с телефона\nи поставь её в шапку рядом с названием.",
        "День и ночь" to "**UmaWhite** и **UmaDark** сами переключаются\nвслед за телефоном.",
    )
    private val EN = arrayOf(
        "Umagramm" to "Telegram with character.\nSame chats, different mood.",
        "Your own look" to "Pick the **app icon** and font\nin settings.",
        "Nothing gets lost" to "Deleted messages **stay** with you,\nand edits keep their history.",
        "Your own sprites" to "Upload an image from your phone\nand place it by the title.",
        "Day and night" to "**UmaWhite** and **UmaDark** follow\nyour phone automatically.",
    )

    private fun pages() = if (LocaleController.getInstance().currentLocale?.language == "ru") RU else EN

    @JvmStatic
    fun titles(): Array<CharSequence> = pages().map { it.first as CharSequence }.toTypedArray()

    @JvmStatic
    fun messages(): Array<String> = pages().map { it.second }.toTypedArray()

    /** Фон экрана. Безопасно звать на каждый кадр смены темы. */
    @JvmStatic
    fun applyBackground(v: View) {
        if (v.background is Bg) v.background.invalidateSelf() else v.background = Bg()
    }

    private class Bg : Drawable() {
        private val r = RectF()
        private val paint = Paint()
        override fun draw(canvas: Canvas) {
            r.set(bounds)
            val p = CusStyle.pal()
            if (p == null) {
                paint.shader = null
                paint.color = Theme.getColor(Theme.key_windowBackgroundWhite)
                canvas.drawRect(r, paint)
                return
            }
            paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, p.bar1, p.page, Shader.TileMode.CLAMP)
            canvas.drawRect(r, paint)
            canvas.save()
            canvas.clipRect(r)
            CusStyle.drawShards(canvas, r, p.shard)
            CusStyle.drawDia(canvas, r, p.pat)
            CusStyle.drawDia(canvas, r, p.pat, mirror = true)
            canvas.restore()
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.OPAQUE
    }

    /** Медаль с чиби: страницы листаются вместе с текстом. */
    class Art(context: Context) : View(context) {
        private val bmps = HashMap<Int, Bitmap?>()
        private val r = RectF()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private var pos = 0f

        fun setProgress(page: Int, offset: Float) {
            pos = page + offset
            invalidate()
        }

        private fun bmp(i: Int): Bitmap? = bmps.getOrPut(i) {
            try {
                context.assets.open("cus_chibi/${CHIBI[i]}.png").use { BitmapFactory.decodeStream(it) }
            } catch (e: Exception) { null }
        }

        override fun onDraw(canvas: Canvas) {
            val p = CusStyle.palOrDefault()
            val cx = width / 2f
            val d = min(height.toFloat(), CusStyle.dp(144f))
            val top = height - d
            r.set(cx - d / 2f, top, cx + d / 2f, height.toFloat())
            CusStyle.surface(canvas, r, -1f, CusStyle.Kind.CARD, p, CusStyle.dp(3f))
            ring.strokeWidth = CusStyle.dp(3f)
            ring.color = p.acc
            canvas.drawCircle(cx, r.centerY() - CusStyle.dp(1.5f), d / 2f - CusStyle.dp(6f), ring)
            for (i in CHIBI.indices) {
                val off = i - pos
                if (abs(off) >= 1f) continue
                val b = bmp(i) ?: continue
                val h = height * (1f - .25f * abs(off))
                val w = h * b.width / b.height
                val x = cx + off * width * .6f
                val y = height - CusStyle.dp(8f)
                paint.alpha = (255 * max(0f, 1f - abs(off))).toInt()
                r.set(x - w * .46f, y - h * .92f, x + w * .46f, y)
                canvas.drawBitmap(b, null, r, paint)
            }
        }
    }
}
