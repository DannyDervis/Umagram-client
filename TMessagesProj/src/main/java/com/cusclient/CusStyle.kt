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
import org.telegram.messenger.AndroidUtilities
import org.telegram.ui.ActionBar.Theme

/**
 * Дизайн-система Umagramm — один в один с макетом mockup/screens.html.
 * Палитры = CSS-переменные тем umaW / umaD / clsW / clsD, примитивы = .shards / .dia / .facet / фаска box-shadow.
 */
object CusStyle {

    class Pal(
        val page: Int, val bar1: Int, val bar2: Int, val sep: Int, val panel: Int,
        val k1: Int, val k2: Int, val kBevel: Int, val pin1: Int, val pin2: Int,
        val shard: Int, val pat: Int, val text: Int, val sub: Int, val acc: Int, val check: Int,
        val s1: Int, val s2: Int, val sBevel: Int, val facet: Int,
        val p1: Int, val p2: Int, val pBevel: Int, val pFacet: Int, val pText: Int,
        val wall1: Int, val wall2: Int, val wallPat: Int,
        val out1: Int, val out2: Int, val outBevel: Int, val outText: Int, val outSub: Int, val repBg: Int,
        val fadeTop: Int, val dark: Boolean,
    )

    private fun c(hex: Long) = hex.toInt()
    private fun rgba(r: Int, g: Int, b: Int, a: Float) = Color.argb((a * 255).toInt().coerceIn(0, 255), r, g, b)

    private val UMA_W = Pal(
        page = c(0xFFEEECF3), bar1 = c(0xFFFFFFFF), bar2 = c(0xFFF3F1F7), sep = rgba(90, 60, 30, .16f), panel = c(0xFFE9E6EF),
        k1 = c(0xFFFFFFFF), k2 = c(0xFFF6F4F9), kBevel = c(0xFFDEDAE5), pin1 = c(0xFFF6FBEC), pin2 = c(0xFFEEF6E0),
        shard = rgba(120, 100, 160, .07f), pat = rgba(120, 190, 20, .185f), text = c(0xFF5A3A20), sub = c(0xFF9C8672), acc = c(0xFF5FB30A), check = c(0xFF5FB30A),
        s1 = c(0xFFFEFCFD), s2 = c(0xFFE4E2E7), sBevel = c(0xFF8D8A9C), facet = rgba(0, 0, 0, .04f),
        p1 = c(0xFFA0E003), p2 = c(0xFF64BD09), pBevel = c(0xFF2E6F01), pFacet = rgba(255, 255, 255, .16f), pText = Color.WHITE,
        wall1 = c(0xFFF3F6E6), wall2 = c(0xFFE9E6F0), wallPat = rgba(120, 190, 20, .084f),
        out1 = c(0xFFE8F9CB), out2 = c(0xFFD7F1B0), outBevel = c(0xFFB3D687), outText = c(0xFF4A3018), outSub = c(0xFF6F9A3A), repBg = rgba(95, 179, 10, .10f),
        fadeTop = rgba(240, 242, 232, .97f), dark = false,
    )
    private val UMA_D = Pal(
        page = c(0xFF1C1714), bar1 = c(0xFF362D27), bar2 = c(0xFF2E2621), sep = rgba(0, 0, 0, .55f), panel = c(0xFF161210),
        k1 = c(0xFF2E2621), k2 = c(0xFF28211D), kBevel = c(0xFF120E0C), pin1 = c(0xFF2F2A1F), pin2 = c(0xFF29241B),
        shard = rgba(255, 235, 210, .045f), pat = rgba(142, 211, 8, .134f), text = c(0xFFF3E3CC), sub = c(0xFFA8957F), acc = c(0xFF93D51A), check = c(0xFF93D51A),
        s1 = c(0xFF4C4038), s2 = c(0xFF3A302A), sBevel = c(0xFF120E0C), facet = rgba(255, 255, 255, .04f),
        p1 = c(0xFF8ED308), p2 = c(0xFF56A206), pBevel = c(0xFF1F4501), pFacet = rgba(255, 255, 255, .14f), pText = Color.WHITE,
        wall1 = c(0xFF211B16), wall2 = c(0xFF1A1511), wallPat = rgba(142, 211, 8, .048f),
        out1 = c(0xFF3E5A1C), out2 = c(0xFF334B16), outBevel = c(0xFF16220A), outText = c(0xFFF4F0DC), outSub = c(0xFFA9C77A), repBg = rgba(147, 213, 26, .10f),
        fadeTop = rgba(33, 27, 22, .97f), dark = true,
    )
    private val CLS_W = Pal(
        page = c(0xFFEFEFF2), bar1 = c(0xFFFFFFFF), bar2 = c(0xFFF4F4F6), sep = rgba(0, 0, 0, .13f), panel = c(0xFFE8E8EC),
        k1 = c(0xFFFFFFFF), k2 = c(0xFFF7F7F9), kBevel = c(0xFFDCDCE0), pin1 = c(0xFFF4F4F6), pin2 = c(0xFFEDEDF0),
        shard = rgba(0, 0, 0, .035f), pat = rgba(0, 0, 0, .059f), text = c(0xFF1C1C1E), sub = c(0xFF8A8A8F), acc = c(0xFF3A3A3E), check = c(0xFF3A3A3E),
        s1 = c(0xFFFFFFFF), s2 = c(0xFFE8E8EB), sBevel = c(0xFF9A9AA0), facet = rgba(0, 0, 0, .035f),
        p1 = c(0xFF505055), p2 = c(0xFF2B2B2E), pBevel = c(0xFF0D0D0E), pFacet = rgba(255, 255, 255, .09f), pText = Color.WHITE,
        wall1 = c(0xFFF2F2F4), wall2 = c(0xFFE6E6EA), wallPat = rgba(0, 0, 0, .03f),
        out1 = c(0xFFE4E4E8), out2 = c(0xFFD8D8DD), outBevel = c(0xFFB9B9BE), outText = c(0xFF1C1C1E), outSub = c(0xFF76767C), repBg = rgba(0, 0, 0, .05f),
        fadeTop = rgba(241, 241, 243, .97f), dark = false,
    )
    private val CLS_D = Pal(
        page = c(0xFF141416), bar1 = c(0xFF2A2A2E), bar2 = c(0xFF232326), sep = rgba(0, 0, 0, .6f), panel = c(0xFF101012),
        k1 = c(0xFF222225), k2 = c(0xFF1D1D20), kBevel = c(0xFF0A0A0B), pin1 = c(0xFF26262A), pin2 = c(0xFF212124),
        shard = rgba(255, 255, 255, .035f), pat = rgba(255, 255, 255, .059f), text = c(0xFFEDEDEF), sub = c(0xFF8E8E94), acc = c(0xFFE6E6E9), check = c(0xFFE6E6E9),
        s1 = c(0xFF37373B), s2 = c(0xFF2B2B2E), sBevel = c(0xFF0A0A0B), facet = rgba(255, 255, 255, .04f),
        p1 = c(0xFFFFFFFF), p2 = c(0xFFD2D2D6), pBevel = c(0xFF7E7E84), pFacet = rgba(0, 0, 0, .05f), pText = c(0xFF1C1C1E),
        wall1 = c(0xFF18181B), wall2 = c(0xFF121214), wallPat = rgba(255, 255, 255, .024f),
        out1 = c(0xFF3A3A3F), out2 = c(0xFF303034), outBevel = c(0xFF0A0A0B), outText = c(0xFFEDEDEF), outSub = c(0xFF9A9AA0), repBg = rgba(255, 255, 255, .06f),
        fadeTop = rgba(24, 24, 27, .97f), dark = true,
    )

    /** Палитра активной темы Umagramm или null, если включена чужая тема. */
    @JvmStatic
    fun pal(): Pal? = when (Theme.getActiveTheme()?.name) {
        "UmaWhite" -> UMA_W
        "UmaDark" -> UMA_D
        "Classic White" -> CLS_W
        "Classic Dark" -> CLS_D
        else -> null
    }

    @JvmStatic
    fun on(): Boolean = pal() != null

    /** Палитра для своих экранов: в чужой теме берём UmaWhite/UmaDark по яркости. */
    @JvmStatic
    fun palOrDefault(): Pal = pal() ?: if (Theme.isCurrentThemeDark()) UMA_D else UMA_W

    @JvmStatic
    fun dp(v: Float): Float = AndroidUtilities.dp(v).toFloat()

    // ---------- примитивы ----------

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    /** .shards — косые полупрозрачные осколки (в долях прямоугольника), alpha × базовый цвет. */
    private val SHARDS = arrayOf(
        floatArrayOf(.55f, 0f, 0f, .30f, 0f, .14f, 1f, 0f, 1f),
        floatArrayOf(.25f, .30f, 0f, .40f, 0f, .20f, .70f),
        floatArrayOf(.40f, .58f, 0f, .72f, 0f, .60f, 1f, .44f, 1f),
        floatArrayOf(.65f, .84f, 0f, 1f, 0f, 1f, 1f, .74f, 1f),
        floatArrayOf(.20f, .72f, 0f, .84f, 0f, .78f, .40f),
    )

    @JvmStatic
    fun drawShards(canvas: Canvas, r: RectF, color: Int) {
        val baseA = Color.alpha(color) / 255f
        for (s in SHARDS) {
            path.rewind()
            var i = 1
            path.moveTo(r.left + s[i] * r.width(), r.top + s[i + 1] * r.height()); i += 2
            while (i < s.size) { path.lineTo(r.left + s[i] * r.width(), r.top + s[i + 1] * r.height()); i += 2 }
            path.close()
            fill.shader = null
            fill.color = color
            fill.alpha = (baseA * s[0] * 255).toInt()
            canvas.drawPath(path, fill)
        }
    }

    /** Полуразмеры ромбов в ряду .dia (CSS px), шаг 14. */
    private val DIA = floatArrayOf(4.30f, 3.97f, 3.65f, 3.33f, 3.01f, 2.70f, 2.39f, 2.09f, 1.79f, 1.50f, 1.22f, 0.94f, 0.68f)

    /** .dia — ряды ромбиков, крупные у края и мельче к середине. mirror = справа налево (обои чата). */
    @JvmStatic
    fun drawDia(canvas: Canvas, r: RectF, color: Int, mirror: Boolean = false) {
        val step = dp(14f)
        path.rewind()
        var y = r.top + step / 2f
        while (y - step / 2f < r.bottom) {
            for (i in DIA.indices) {
                val off = step / 2f + i * step
                val cx = if (mirror) r.right - off else r.left + off
                val h = dp(DIA[i])
                path.moveTo(cx, y - h); path.lineTo(cx + h, y); path.lineTo(cx, y + h); path.lineTo(cx - h, y); path.close()
            }
            y += step
        }
        fill.shader = null
        fill.color = color
        canvas.drawPath(path, fill)
    }

    /** .facet — косая светлая полоса (left 66%, width 16%, skewX(-22deg)). */
    @JvmStatic
    fun drawFacet(canvas: Canvas, r: RectF, color: Int, left: Float = .66f, width: Float = .16f) {
        val k = 0.404f * r.height() / 2f
        val l = r.left + r.width() * left
        val w = r.width() * width
        path.rewind()
        path.moveTo(l + k, r.top); path.lineTo(l + w + k, r.top); path.lineTo(l + w - k, r.bottom); path.lineTo(l - k, r.bottom); path.close()
        fill.shader = null
        fill.color = color
        canvas.drawPath(path, fill)
    }

    enum class Kind { CARD, PIN, PRIMARY, SECONDARY, BAR, OUT }

    private val shapePath = Path()
    private val tmp = RectF()

    /**
     * Поверхность макета: фаска снизу (bevel px) + градиент c1→c2 + узоры, обрезанные по форме.
     * r — внешний прямоугольник вместе с фаской; radius < 0 = полностью круглый край.
     */
    @JvmStatic
    @JvmOverloads
    fun surface(canvas: Canvas, r: RectF, radius: Float, kind: Kind, p: Pal, bevel: Float = dp(2f), patterns: Boolean = true, topOnly: Boolean = false) {
        val (c1, c2, bv) = when (kind) {
            Kind.CARD -> Triple(p.k1, p.k2, p.kBevel)
            Kind.PIN -> Triple(p.pin1, p.pin2, p.kBevel)
            Kind.PRIMARY -> Triple(p.p1, p.p2, p.pBevel)
            Kind.SECONDARY -> Triple(p.s1, p.s2, p.sBevel)
            Kind.BAR -> Triple(p.bar1, p.bar2, p.kBevel)
            Kind.OUT -> Triple(p.out1, p.out2, p.outBevel)
        }
        val body = tmp.apply { set(r.left, r.top, r.right, r.bottom - bevel) }
        val rad = if (radius < 0) body.height() / 2f else radius
        val radii = if (topOnly) floatArrayOf(rad, rad, rad, rad, 0f, 0f, 0f, 0f) else null
        if (bevel > 0) {
            fill.shader = null
            fill.color = bv
            if (radii != null) {
                shapePath.rewind()
                shapePath.addRoundRect(r.left, r.top + bevel, r.right, r.bottom, radii, Path.Direction.CW)
                canvas.drawPath(shapePath, fill)
            } else {
                canvas.drawRoundRect(r.left, r.top + bevel, r.right, r.bottom, rad, rad, fill)
            }
        }
        fill.alpha = 255
        fill.shader = LinearGradient(0f, body.top, 0f, body.bottom, c1, c2, Shader.TileMode.CLAMP)
        if (radii != null) {
            shapePath.rewind()
            shapePath.addRoundRect(body, radii, Path.Direction.CW)
            canvas.drawPath(shapePath, fill)
        } else {
            canvas.drawRoundRect(body, rad, rad, fill)
        }
        fill.shader = null
        if (!patterns) return
        canvas.save()
        shapePath.rewind()
        if (radii != null) shapePath.addRoundRect(body, radii, Path.Direction.CW)
        else shapePath.addRoundRect(body, rad, rad, Path.Direction.CW)
        canvas.clipPath(shapePath)
        val b = RectF(body)
        when (kind) {
            Kind.PRIMARY -> drawFacet(canvas, b, p.pFacet)
            Kind.SECONDARY -> drawFacet(canvas, b, p.facet)
            else -> { drawShards(canvas, b, p.shard); drawDia(canvas, b, p.pat) }
        }
        canvas.restore()
    }

    /** Мягкая тень под плавающими элементами (вместо CSS box-shadow 0 4px 12px). */
    @JvmStatic
    fun softShadow(canvas: Canvas, r: RectF, radius: Float, color: Int, spread: Float = dp(6f)) {
        val a = Color.alpha(color)
        val steps = 6
        for (i in steps downTo 1) {
            val e = spread * i / steps
            fill.shader = null
            fill.color = color
            fill.alpha = (a * (1f - i.toFloat() / (steps + 1)) / steps * 2f).toInt().coerceIn(0, 255)
            val rad = if (radius < 0) (r.height() + e * 2) / 2f else radius + e
            canvas.drawRoundRect(r.left - e, r.top - e + spread / 2f, r.right + e, r.bottom + e + spread / 2f, rad, rad, fill)
        }
    }

    /** Глянец аватарки: .av::after linear-gradient(135deg, rgba(255,255,255,.25), transparent 60%). */
    @JvmStatic
    fun avatarGloss(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        val l = cx - radius; val t = cy - radius
        fill.shader = LinearGradient(l, t, l + radius * 2f * .6f, t + radius * 2f * .6f, 0x40FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, radius, fill)
        fill.shader = null
    }

    /** Заголовок секции .shead: косая полоска 5×12 перед текстом. */
    @JvmStatic
    fun drawHeadMark(canvas: Canvas, x: Float, cy: Float, color: Int) {
        val h = dp(12f); val w = dp(5f); val k = 0.404f * h / 2f
        path.rewind()
        path.moveTo(x + k, cy - h / 2); path.lineTo(x + w + k, cy - h / 2); path.lineTo(x + w - k, cy + h / 2); path.lineTo(x - k, cy + h / 2); path.close()
        fill.shader = null
        fill.color = color
        fill.alpha = (Color.alpha(color) * .8f).toInt()
        canvas.drawPath(path, fill)
    }

    /** Drawable-обёртка для фонов View. */
    class Surface @JvmOverloads constructor(
        private val kind: Kind,
        private val radius: Float = -1f,
        private val bevel: Float = dp(2f),
        private val shadow: Boolean = false,
        private val patterns: Boolean = true,
    ) : Drawable() {
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val p = pal() ?: return
            r.set(bounds)
            if (shadow) {
                r.inset(dp(4f), dp(2f)); r.bottom -= dp(6f)
                softShadow(canvas, r, radius, p.sep)
            }
            surface(canvas, r, radius, kind, p, bevel, patterns)
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /** Фон шапки .bar: градиент bar1→bar2, узоры, акцентная линия снизу, тонкая фаска. */
    class Bar : Drawable() {
        private val r = RectF()
        private val line = Paint()
        override fun draw(canvas: Canvas) {
            val p = pal() ?: return
            r.set(bounds)
            fill.shader = LinearGradient(0f, r.top, 0f, r.bottom, p.bar1, p.bar2, Shader.TileMode.CLAMP)
            canvas.drawRect(r, fill)
            fill.shader = null
            canvas.save()
            canvas.clipRect(r)
            drawShards(canvas, r, p.shard)
            drawDia(canvas, r, p.pat)
            canvas.restore()
            val lh = dp(2f)
            line.shader = LinearGradient(r.left, 0f, r.left + r.width() * .85f, 0f,
                (p.acc and 0x00FFFFFF) or (0x8C shl 24), p.acc and 0x00FFFFFF, Shader.TileMode.CLAMP)
            canvas.drawRect(r.left, r.bottom - lh, r.right, r.bottom, line)
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.OPAQUE
    }

    /** Подложка нижней панели: в темах Umagramm — карточка-пилюля с тенью, иначе исходная. */
    class NavBg(private val fallback: Drawable, private val inset: Int) : Drawable() {
        private val r = RectF()
        init {
            fallback.callback = object : Callback {
                override fun invalidateDrawable(who: Drawable) = invalidateSelf()
                override fun scheduleDrawable(who: Drawable, what: Runnable, `when`: Long) = scheduleSelf(what, `when`)
                override fun unscheduleDrawable(who: Drawable, what: Runnable) = unscheduleSelf(what)
            }
        }
        override fun onBoundsChange(b: android.graphics.Rect) { fallback.bounds = b }
        override fun draw(canvas: Canvas) {
            val p = pal()
            if (p == null) { fallback.draw(canvas); return }
            // пилюля только сверху: бока и верх с отступом, низ — заподлицо с краем экрана без нижней фаски
            r.set(bounds)
            r.left += inset; r.top += inset; r.right -= inset
            if (r.width() <= 0f || r.height() <= 0f) return
            val topRad = dp(22f).coerceAtMost(r.height() / 2f)
            // мягкая тень вверх/вбок без ухода под нижний край экрана
            val spread = dp(5f)
            val baseA = 0x26
            val steps = 5
            for (i in steps downTo 1) {
                val e = spread * i / steps
                fill.shader = null
                fill.color = Color.BLACK
                fill.alpha = (baseA * (1f - i.toFloat() / (steps + 1)) / steps * 2f).toInt().coerceIn(0, 255)
                val sr = topRad + e
                shapePath.rewind()
                shapePath.addRoundRect(
                    r.left - e, r.top - e, r.right + e, r.bottom,
                    floatArrayOf(sr, sr, sr, sr, 0f, 0f, 0f, 0f), Path.Direction.CW
                )
                canvas.drawPath(shapePath, fill)
            }
            fill.alpha = 255
            surface(canvas, r, topRad, Kind.CARD, p, 0f, true, topOnly = true)
        }
        override fun setAlpha(alpha: Int) { fallback.alpha = alpha }
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bubbleM = android.graphics.Matrix()
    private var bubblePal: Pal? = null
    private var shIn: LinearGradient? = null
    private var shOut: LinearGradient? = null

    /** Пузырь сообщения по макету: градиент + 2dp-скос снизу. false — тема не наша, рисовать как обычно. */
    @JvmStatic
    fun bubble(canvas: Canvas, path: Path, top: Float, bottom: Float, out: Boolean, selected: Boolean, alpha: Int): Boolean {
        val p = pal() ?: return false
        if (bubblePal !== p) {
            bubblePal = p
            shIn = LinearGradient(0f, 0f, 0f, 1f, p.k1, p.k2, Shader.TileMode.CLAMP)
            shOut = LinearGradient(0f, 0f, 0f, 1f, p.out1, p.out2, Shader.TileMode.CLAMP)
        }
        val bev = dp(2f)
        bubblePaint.shader = null
        bubblePaint.color = if (out) p.outBevel else p.kBevel
        bubblePaint.alpha = Color.alpha(bubblePaint.color) * alpha / 255
        canvas.save(); canvas.translate(0f, bev); canvas.drawPath(path, bubblePaint); canvas.restore()
        val sh = (if (out) shOut else shIn)!!
        bubbleM.setScale(1f, (bottom - top).coerceAtLeast(1f)); bubbleM.postTranslate(0f, top)
        sh.setLocalMatrix(bubbleM)
        bubblePaint.shader = sh
        bubblePaint.alpha = alpha
        canvas.drawPath(path, bubblePaint)
        bubblePaint.shader = null
        if (selected) {
            bubblePaint.color = p.acc
            bubblePaint.alpha = 0x2E * alpha / 255
            canvas.drawPath(path, bubblePaint)
        }
        return true
    }
}
