package com.cusclient

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import org.telegram.messenger.AndroidUtilities.dp
import org.telegram.ui.ActionBar.ActionBar
import org.telegram.ui.Components.AnimatedEmojiDrawable
import org.telegram.ui.Components.LayoutHelper

/** Чиби-персонаж рядом с названием в шапке главного экрана. */
object CusChibi {
    @JvmField
    val LIST = emptyList<Pair<String, String>>()

    private const val TAG = "cus_chibi"
    private var last: java.lang.ref.WeakReference<ActionBar>? = null

    /** Пересадить чиби после смены в настройках. */
    @JvmStatic
    fun refresh() { last?.get()?.let { attach(it) } }

    /** Выбранные персонажи по порядку, без пустых мест (до трёх). */
    @JvmStatic
    fun selected(): List<String> = listOf(headerChibi, headerChibi2, headerChibi3).filter { it.isNotEmpty() }

    const val USER = "u_"

    @JvmStatic
    fun userDir(ctx: android.content.Context) = java.io.File(ctx.filesDir, "cus_chibi")

    /** Свои спрайты, загруженные с телефона (ключи с префиксом u_). */
    @JvmStatic
    fun userList(ctx: android.content.Context): List<Pair<String, String>> {
        val files = userDir(ctx).listFiles { f -> f.isFile && f.name.endsWith(".png") } ?: return emptyList()
        return files.sortedBy { it.name }.map { it.name.removeSuffix(".png") to "" }
    }

    /** Все доступные персонажи: встроенные + свои. */
    @JvmStatic
    fun all(ctx: android.content.Context): List<Pair<String, String>> = LIST + userList(ctx)

    fun bitmap(ctx: android.content.Context, key: String): Bitmap? = try {
        if (key.startsWith(USER))
            java.io.File(userDir(ctx), "$key.png").inputStream().use { BitmapFactory.decodeStream(it) }
        else
            ctx.assets.open("cus_chibi/$key.png").use { BitmapFactory.decodeStream(it) }
    } catch (e: Exception) { null }

    /** Сохранить картинку из галереи как свой спрайт. Возвращает ключ или null. */
    @JvmStatic
    fun addUserSprite(ctx: android.content.Context, uri: android.net.Uri): String? {
        return try {
            val src = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
            val max = 512
            val scale = minOf(1f, max.toFloat() / maxOf(src.width, src.height))
            val bmp = if (scale < 1f)
                Bitmap.createScaledBitmap(src, (src.width * scale).toInt(), (src.height * scale).toInt(), true)
            else src
            val dir = userDir(ctx).apply { mkdirs() }
            val key = USER + System.currentTimeMillis().toString(36)
            java.io.File(dir, "$key.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            key
        } catch (e: Exception) { null }
    }

    /** Удалить файл своего спрайта. */
    @JvmStatic
    fun removeUserSprite(ctx: android.content.Context, key: String): Boolean {
        if (!key.startsWith(USER)) return false
        return java.io.File(userDir(ctx), "$key.png").delete()
    }

    @JvmStatic
    fun attach(actionBar: ActionBar?) {
        if (actionBar == null) return
        last = java.lang.ref.WeakReference(actionBar)
        actionBar.findViewWithTag<View>(TAG)?.let { actionBar.removeView(it) }
        val bmps = selected().mapNotNull { bitmap(actionBar.context, it) }
        if (bmps.isEmpty()) return
        val view = HeaderView(actionBar, bmps, chibiBig)
        view.tag = TAG
        view.alpha = 0f
        actionBar.addView(view, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 74, Gravity.BOTTOM or Gravity.LEFT))

        var appearStart = 0L
        val listener = object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (view.parent == null) {
                    actionBar.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
                val title = actionBar.titleTextView
                if (title == null || title.visibility != View.VISIBLE || title.text.isNullOrEmpty()) {
                    view.visibility = View.GONE
                    return true
                }
                view.place(title)
                val a = title.alpha * ((title.parent as? View)?.alpha ?: 1f)
                if (view.visibility != View.VISIBLE) view.visibility = View.VISIBLE
                if (appearStart == 0L && a > 0f) {
                    appearStart = System.currentTimeMillis()
                    view.scaleX = 0.8f; view.scaleY = 0.8f; view.pivotY = dp(74f).toFloat(); view.pivotX = view.anchor()
                    view.animate().alpha(a).scaleX(1f).scaleY(1f).setDuration(380)
                        .setInterpolator(org.telegram.ui.Components.CubicBezierInterpolator.EASE_OUT_BACK).start()
                } else if (appearStart != 0L && System.currentTimeMillis() - appearStart > 400 && view.alpha != a) {
                    view.alpha = a
                }
                return true
            }
        }
        actionBar.viewTreeObserver.addOnPreDrawListener(listener)
    }

    /**
     * Слой шапки с чиби. Обычный вид — в полный рост (74dp), крупный — 124dp от макушки,
     * ноги и поясница уходят под список чатов (обрезает нижний край вида).
     */
    private class HeaderView(private val bar: ActionBar, private val bmps: List<Bitmap>, private val big: Boolean) : View(bar.context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val dst = RectF()
        private val loc = IntArray(2)
        private val base = IntArray(2)
        private val xs = FloatArray(3)
        private var imgH = 0f

        fun anchor() = xs[0] + wOf(0) / 2f

        private fun wOf(i: Int) = imgH * bmps[i].width / bmps[i].height

        fun place(title: org.telegram.ui.ActionBar.SimpleTextView) {
            title.getLocationInWindow(loc)
            bar.getLocationInWindow(base)
            // getTextStartX() уже включает left самого вида
            val start = (loc[0] - base[0] + title.textStartX - title.left).toFloat()
            var end = start + title.textWidth * title.scaleX
            val status = title.rightDrawable
            if (status is AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable && status.drawable != null) end += dp(30f)
            val gap = dp(4f).toFloat()
            val right = menuLeft()
            val n = bmps.size
            var h = dp(if (big) 124f else 74f).toFloat()
            if (n == 2) h *= .9f else if (n >= 3) h *= .8f
            val maxRatio = bmps.maxOf { it.width.toFloat() / it.height }
            val centered = kotlin.math.abs((start + end) / 2f - bar.width / 2f) < dp(14f)
            val ox = FloatArray(3)
            if (centered && n > 1) {
                // название по центру — расставляем по бокам: справа, слева, справа
                val room = right - end - gap
                val onRight = if (n == 3) 1.5f else 1f
                h = minOf(h, maxOf(dp(52f).toFloat(), (room + dp(10f)) / (onRight * maxRatio)))
                imgH = h
                ox[0] = end + gap
                ox[1] = start - gap - wOf(1)
                if (n >= 3) ox[2] = ox[0] + wOf(0) * .5f
            } else {
                val room = right - end - gap + dp(10f)
                val total = 1f + .5f * (n - 1)
                if (h * maxRatio * total > room) h = maxOf(dp(if (big) 84f else 50f).toFloat(), room / (maxRatio * total))
                imgH = h
                var x = end + gap
                for (i in 0 until n) { ox[i] = x; x += wOf(i) * (if (n == 1) 1f else spread(room, n)) }
            }
            if (!ox.contentEquals(xs)) { ox.copyInto(xs); invalidate() }
        }

        /** Шаг между чиби в долях ширины: встык, если место есть, иначе внахлёст. */
        private fun spread(room: Float, n: Int): Float {
            val w = imgH * bmps.maxOf { it.width.toFloat() / it.height }
            return ((room - w) / ((n - 1) * w)).coerceIn(.5f, .95f)
        }

        private fun menuLeft(): Float {
            val m = bar.menu ?: return bar.width.toFloat()
            var l = bar.width.toFloat()
            for (i in 0 until m.childCount) {
                val c = m.getChildAt(i)
                if (c.visibility == VISIBLE && c.width > 0) l = minOf(l, m.x + c.x)
            }
            return l
        }

        override fun onDraw(canvas: Canvas) {
            if (imgH <= 0f) return
            // задние рисуем первыми, чтобы первая выбранная была спереди
            for (i in bmps.indices.reversed()) {
                val b = bmps[i]
                // крупный вид: видно верх тела, остальное уходит под край шапки
                val top = if (big) maxOf(dp(2f).toFloat(), height - imgH * .6f) else height - imgH
                dst.set(xs[i], top, xs[i] + wOf(i), top + imgH)
                canvas.drawBitmap(b, null, dst, paint)
            }
        }
    }

    /** Значок вкладки «Профиль»: чиби в розовом круге, как в макете. */
    @JvmStatic
    fun navAvatar(ctx: android.content.Context): android.graphics.drawable.Drawable? {
        val key = headerChibi.ifEmpty { selected().firstOrNull() ?: "" }
        if (key.isEmpty()) return null
        val bmp = bitmap(ctx, key) ?: return null
        return object : android.graphics.drawable.Drawable() {
            private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
            private val clip = android.graphics.Path()
            override fun draw(canvas: android.graphics.Canvas) {
                val b = bounds
                val r = b.width().coerceAtMost(b.height()) / 2f
                val cx = b.exactCenterX(); val cy = b.exactCenterY()
                paint.shader = android.graphics.LinearGradient(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(),
                    0xFFF59AB4.toInt(), 0xFFE5487A.toInt(), android.graphics.Shader.TileMode.CLAMP)
                canvas.drawCircle(cx, cy, r, paint)
                paint.shader = null
                clip.reset(); clip.addCircle(cx, cy, r, android.graphics.Path.Direction.CW)
                canvas.save(); canvas.clipPath(clip)
                val w = r * 2f * 1.15f
                val h = w * bmp.height / bmp.width
                val left = cx - w / 2f
                val top = cy - r - r * 0.04f
                canvas.drawBitmap(bmp, null, android.graphics.RectF(left, top, left + w, top + h), paint)
                canvas.restore()
            }
            override fun setAlpha(alpha: Int) { paint.alpha = alpha }
            override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
            @Deprecated("Deprecated in Java")
            override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
        }
    }
}
