package com.cusclient

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.ActionBar
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.LayoutHelper
import java.io.File

/** Экран «Оформление» Umagramm — по макету appearance(k) из screens.html. */
class CusAppearanceActivity : BaseFragment() {

    private lateinit var root: LinearLayout
    private var previewView: PreviewView? = null

    private fun p(): CusStyle.Pal = CusStyle.palOrDefault()
    private fun dp(v: Float) = AndroidUtilities.dp(v)
    private fun dpf(v: Float) = AndroidUtilities.dpf2(v)

    override fun createView(context: Context): View {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back)
        actionBar.setAllowOverlayTitle(true)
        actionBar.setTitle("Оформление")
        actionBar.setActionBarMenuOnItemClick(object : ActionBar.ActionBarMenuOnItemClick() {
            override fun onItemClick(id: Int) {
                if (id == -1) finishFragment()
            }
        })
        val scroll = ScrollView(context)
        scroll.isFillViewport = true
        root = LinearLayout(context)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(0, dp(6f), 0, dp(28f))
        scroll.addView(root)
        fragmentView = scroll
        rebuild()
        return scroll
    }

    private fun rebuild() {
        val ctx = root.context
        val p = p()
        fragmentView?.setBackgroundColor(p.page)
        root.removeAllViews()

        // ---- Персонаж в шапке ----
        root.addView(Head(ctx, "Персонажи в шапке"), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 34))
        val chibiCard = card(ctx)
        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(dp(8f), dp(12f), dp(8f), dp(14f))
        val slots = listOf(headerChibi, headerChibi2, headerChibi3)
        slots.forEachIndexed { i, key ->
            addTile(row, Tile(ctx, key.ifEmpty { null }, if (key.isEmpty()) "+" else null, key.isNotEmpty()) { pickAllChibi(i) })
        }
        chibiCard.addView(row)
        val hint = TextView(ctx)
        hint.text = if (CusChibi.selected().size >= 3)
            "Три сразу перегружают шапку, лучше один или два. Нажми на место, чтобы сменить или убрать."
        else "Нажми на место и выбери персонажа. Можно до трёх, но лучше один."
        hint.setTextColor(p.sub)
        hint.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f)
        hint.setPadding(dp(16f), 0, dp(16f), dp(12f))
        chibiCard.addView(hint)
        chibiCard.addView(spriteRow(ctx))
        chibiCard.addView(bigRow(ctx))
        root.addView(chibiCard, cardParams())

        // ---- Предпросмотр шрифта ----
        root.addView(Head(ctx, "Предпросмотр"), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 34))
        val pv = PreviewView(ctx)
        previewView = pv
        root.addView(pv, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 150, 12f, 0f, 12f, 4f))

        // ---- Шрифты ----
        root.addView(Head(ctx, "Рекомендуемые шрифты"), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 34))
        val fonts = card(ctx)
        CusFonts.RECOMMENDED.forEachIndexed { i, f -> fonts.addView(fontRow(ctx, f.id, f.name, f.desc, i > 0)) }
        fonts.addView(sepTitle(ctx, "Шрифты"))
        CusFonts.BASE.forEachIndexed { i, f -> fonts.addView(fontRow(ctx, f.id, f.name, f.desc, i > 0)) }
        val file = CusFonts.customFile()
        if (file.exists() && file.length() > 0) {
            fonts.addView(customRow(ctx))
        }
        fonts.addView(addRow(ctx))
        root.addView(fonts, cardParams())

        val info = TextView(ctx)
        info.text = "Шрифт меняется во всём приложении после перезапуска. Темы UmaWhite, UmaDark и классические выбираются в Настройки → Оформление.\n\nИконка приложения приспособлена к Nothing OS и тематическим значкам Android 13+: в чёрно-белом режиме показывается её двухцветная версия."
        info.setTextColor(p.sub)
        info.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f)
        info.setPadding(dp(22f), dp(10f), dp(22f), 0)
        root.addView(info)
    }

    // ---------- chibi ----------

    private fun addTile(row: LinearLayout, tile: Tile) {
        val wrap = FrameLayout(row.context)
        wrap.addView(tile, LayoutHelper.createFrame(56, 56, Gravity.CENTER))
        row.addView(wrap, LinearLayout.LayoutParams(0, dp(56f), 1f))
    }

    private fun setChibi(slot: Int, key: String) {
        when (slot) {
            0 -> headerChibi = key
            1 -> headerChibi2 = key
            else -> headerChibi3 = key
        }
        CusChibi.refresh()
        rebuild()
    }

    private fun bigRow(ctx: Context): View {
        val p = p()
        val row = Row(ctx, true)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(16f), dp(11f), dp(16f), dp(12f))
        row.background = Theme.getSelectorDrawable(false)
        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        val t = TextView(ctx)
        t.text = "Крупный вид"
        t.setTextColor(p.text)
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15f)
        t.typeface = AndroidUtilities.bold()
        col.addView(t)
        val d = TextView(ctx)
        d.text = "Лицо больше, ноги прячутся за списком чатов"
        d.setTextColor(p.sub)
        d.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f)
        col.addView(d)
        row.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(Radio(ctx, chibiBig), LayoutHelper.createLinear(20, 20, Gravity.CENTER_VERTICAL, 10, 0, 0, 0))
        row.setOnClickListener {
            chibiBig = !chibiBig
            CusChibi.refresh()
            rebuild()
        }
        return row
    }

    private fun pickAllChibi(slot: Int) {
        val ctx = parentActivity ?: return
        val p = p()
        val items = listOf("" to "Нет") + CusChibi.all(ctx)
        val current = when (slot) { 0 -> headerChibi; 1 -> headerChibi2; else -> headerChibi3 }
        var dlg: AlertDialog? = null
        val grid = android.widget.GridView(ctx)
        grid.numColumns = 4
        grid.verticalSpacing = dp(10f)
        grid.horizontalSpacing = dp(8f)
        grid.setPadding(dp(14f), dp(4f), dp(14f), dp(8f))
        grid.clipToPadding = false
        grid.selector = android.graphics.drawable.ColorDrawable(0)
        val small = android.util.LruCache<String, Bitmap>(48)
        grid.adapter = object : android.widget.BaseAdapter() {
            override fun getCount() = items.size
            override fun getItem(i: Int) = items[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, convert: View?, parent: android.view.ViewGroup?): View {
                val cell = (convert as? GridCell) ?: GridCell(ctx)
                val (key, name) = items[i]
                var bmp: Bitmap? = null
                if (key.isNotEmpty()) {
                    bmp = small.get(key) ?: CusChibi.bitmap(ctx, key)?.also { small.put(key, it) }
                }
                cell.bind(bmp, name, key == current, key.isEmpty())
                return cell
            }
        }
        grid.setOnItemClickListener { _, _, i, _ ->
            dlg?.dismiss()
            setChibi(slot, items[i].first)
        }
        grid.setOnItemLongClickListener { _, _, i, _ ->
            val key = items[i].first
            if (key.startsWith(CusChibi.USER)) {
                AlertDialog.Builder(ctx)
                    .setTitle("Удалить свой спрайт?")
                    .setPositiveButton("Удалить") { _, _ ->
                        if (headerChibi == key) headerChibi = ""
                        if (headerChibi2 == key) headerChibi2 = ""
                        if (headerChibi3 == key) headerChibi3 = ""
                        CusChibi.removeUserSprite(ctx, key)
                        CusChibi.refresh()
                        dlg?.dismiss()
                        rebuild()
                    }
                    .setNegativeButton("Отмена", null)
                    .create().show()
                true
            } else false
        }
        val sel = items.indexOfFirst { it.first == current }
        if (sel > 3) grid.setSelection(sel - 4)
        val frame = FrameLayout(ctx)
        frame.addView(grid, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, (AndroidUtilities.displaySize.y * 0.62f).toInt()))
        dlg = AlertDialog.Builder(ctx)
            .setTitle("Место ${slot + 1}")
            .setView(frame)
            .setNegativeButton("Закрыть", null)
            .create()
        showDialog(dlg)
    }

    /** Клетка сетки выбора персонажа: картинка в карточке и имя под ней. */
    private inner class GridCell(ctx: Context) : View(ctx) {
        private var bmp: Bitmap? = null
        private var name = ""
        private var selected0 = false
        private var none = false
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = dpf(10.5f); textAlign = Paint.Align.CENTER }
        private val r = RectF()
        private val dst = RectF()
        private val clip = Path()

        fun bind(b: Bitmap?, n: String, sel: Boolean, isNone: Boolean) {
            bmp = b; name = n; selected0 = sel; none = isNone
            contentDescription = n
            invalidate()
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val w = MeasureSpec.getSize(widthMeasureSpec)
            setMeasuredDimension(w, w + dp(28f))
        }

        override fun onDraw(canvas: Canvas) {
            val p = p()
            val rad = dpf(14f)
            val w = width.toFloat()
            r.set(0f, 0f, w, w)
            fill.shader = LinearGradient(0f, 0f, 0f, w, p.wall1, p.wall2, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, fill)
            clip.reset()
            clip.addRoundRect(r, rad, rad, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(clip)
            CusStyle.drawDia(canvas, r, p.wallPat, true)
            bmp?.let {
                val avail = w - dpf(6f)
                val s = minOf(avail / it.height, (w - dpf(8f)) / it.width)
                val bw = it.width * s
                val bh = it.height * s
                dst.set(r.centerX() - bw / 2f, w - bh, r.centerX() + bw / 2f, w)
                canvas.drawBitmap(it, null, dst, null)
            }
            canvas.restore()
            if (none) {
                text.color = p.sub
                text.typeface = AndroidUtilities.bold()
                text.textSize = dpf(13f)
                canvas.drawText("Нет", r.centerX(), r.centerY() + dpf(4f), text)
            }
            val sw = if (selected0) dpf(2.5f) else dpf(1.5f)
            stroke.strokeWidth = sw
            stroke.color = if (selected0) p.acc else p.kBevel
            r.inset(sw / 2f, sw / 2f)
            canvas.drawRoundRect(r, rad - sw / 2f, rad - sw / 2f, stroke)
            if (!none) {
                text.typeface = if (selected0) AndroidUtilities.bold() else null
                text.textSize = dpf(10.5f)
                text.color = if (selected0) p.acc else p.text
                val label = android.text.TextUtils.ellipsize(name, text, w, android.text.TextUtils.TruncateAt.END)
                canvas.drawText(label, 0, label.length, w / 2f, w + dpf(17f), text)
            }
        }
    }

    private val bitmaps = HashMap<String, Bitmap?>()
    private fun chibiBitmap(ctx: Context, key: String): Bitmap? = bitmaps.getOrPut(key) {
        try {
            ctx.assets.open("cus_chibi/$key.png").use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            null
        }
    }

    private inner class Tile(
        ctx: Context,
        val key: String?,
        val label: String?,
        val selected: Boolean,
        val onTap: () -> Unit,
    ) : View(ctx) {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = AndroidUtilities.bold()
            textSize = dpf(12f)
            textAlign = Paint.Align.CENTER
        }
        private val r = RectF()
        private val clip = Path()
        private val bmp: Bitmap? = key?.let { chibiBitmap(ctx, it) }

        init {
            setOnClickListener { onTap() }
            contentDescription = label ?: CusChibi.LIST.firstOrNull { it.first == key }?.second
        }

        override fun onDraw(canvas: Canvas) {
            val p = p()
            val rad = dpf(14f)
            r.set(0f, 0f, width.toFloat(), height.toFloat())
            fill.shader = LinearGradient(0f, 0f, 0f, r.bottom, p.wall1, p.wall2, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, fill)
            clip.reset()
            clip.addRoundRect(r, rad, rad, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(clip)
            CusStyle.drawDia(canvas, r, p.wallPat, true)
            bmp?.let {
                val avail = r.height() - dpf(6f)
                val s = avail / it.height
                val w = it.width * s
                val left = r.centerX() - w / 2f
                canvas.drawBitmap(it, null, RectF(left, r.bottom - avail, left + w, r.bottom), null)
            }
            canvas.restore()
            label?.let {
                text.color = p.sub
                val lines = it.split('\n')
                val lh = dpf(14f)
                var y = r.centerY() - (lines.size - 1) * lh / 2f + dpf(4f)
                for (l in lines) {
                    canvas.drawText(l, r.centerX(), y, text)
                    y += lh
                }
            }
            val sw = if (selected) dpf(2.5f) else dpf(1.5f)
            stroke.strokeWidth = sw
            stroke.color = if (selected) p.acc else p.kBevel
            r.inset(sw / 2f, sw / 2f)
            canvas.drawRoundRect(r, rad - sw / 2f, rad - sw / 2f, stroke)
        }
    }

    // ---------- шрифты ----------

    private fun fontRow(ctx: Context, id: Int, name: String, desc: String, divider: Boolean): View {
        val p = p()
        val row = Row(ctx, divider)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(16f), dp(11f), dp(16f), dp(11f))
        row.background = Theme.getSelectorDrawable(false)
        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        val t = TextView(ctx)
        t.text = name
        t.setTextColor(p.text)
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15f)
        t.typeface = CusFonts.preview(id, true)
        col.addView(t)
        val d = TextView(ctx)
        d.text = desc
        d.setTextColor(p.sub)
        d.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f)
        col.addView(d)
        row.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(Radio(ctx, appFont == id), LayoutHelper.createLinear(20, 20, Gravity.CENTER_VERTICAL, 10, 0, 0, 0))
        row.setOnClickListener { selectFont(id) }
        return row
    }

    private fun customRow(ctx: Context): View {
        val p = p()
        val row = fontRow(ctx, CusFonts.CUSTOM, "Свой файл · ${CusFonts.nameOf(CusFonts.CUSTOM)}", "Загружен с телефона", true) as LinearLayout
        val del = TextView(ctx)
        del.text = "Удалить"
        del.setTextColor(0xFFE5484D.toInt())
        del.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f)
        del.typeface = AndroidUtilities.bold()
        del.setPadding(dp(10f), dp(6f), dp(4f), dp(6f))
        del.setOnClickListener { deleteCustom() }
        row.addView(del, 1, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL))
        del.setTextColor(0xFFE5484D.toInt())
        if (p.dark) del.alpha = .9f
        return row
    }

    private fun addRow(ctx: Context): View {
        val p = p()
        val row = Row(ctx, true)
        row.orientation = LinearLayout.VERTICAL
        row.setPadding(dp(16f), dp(11f), dp(16f), dp(12f))
        row.background = Theme.getSelectorDrawable(false)
        val t = TextView(ctx)
        t.text = "+ Добавить свой шрифт"
        t.setTextColor(p.acc)
        t.typeface = AndroidUtilities.bold()
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15f)
        row.addView(t)
        val d = TextView(ctx)
        d.text = "Файл .ttf или .otf"
        d.setTextColor(p.sub)
        d.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f)
        row.addView(d)
        row.setOnClickListener { pickFontFile() }
        return row
    }

    private fun sepTitle(ctx: Context, title: String): View {
        val p = p()
        val t = Row(ctx, true)
        t.orientation = LinearLayout.VERTICAL
        val tv = TextView(ctx)
        tv.text = title
        tv.setTextColor(p.sub)
        tv.typeface = AndroidUtilities.bold()
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f)
        tv.setPadding(dp(16f), dp(12f), dp(16f), dp(4f))
        t.addView(tv)
        return t
    }

    private fun selectFont(id: Int) {
        if (appFont == id) return
        appFont = id
        rebuild()
        BulletinFactory.of(this).createSimpleBulletin(R.raw.info, "Перезапустите приложение, чтобы сменить шрифт везде").show()
    }

    private fun deleteCustom() {
        CusFonts.customFile().delete()
        CusFonts.dropCustomCache()
        customFontName = ""
        if (appFont == CusFonts.CUSTOM) appFont = CusFonts.TELEGRAM
        rebuild()
    }

    private fun spriteRow(ctx: Context): View {
        val p = p()
        val row = Row(ctx, true)
        row.orientation = LinearLayout.VERTICAL
        row.setPadding(dp(16f), dp(11f), dp(16f), dp(12f))
        row.background = Theme.getSelectorDrawable(false)
        val t = TextView(ctx)
        t.text = "+ Добавить свой спрайт"
        t.setTextColor(p.acc)
        t.typeface = AndroidUtilities.bold()
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15f)
        row.addView(t)
        val d = TextView(ctx)
        d.text = "Картинка PNG с телефона. Долгое нажатие в списке удаляет свой спрайт."
        d.setTextColor(p.sub)
        d.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f)
        row.addView(d)
        row.setOnClickListener { pickSpriteFile() }
        return row
    }

    private fun pickSpriteFile() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "image/*"
        try {
            startActivityForResult(i, REQ_SPRITE)
        } catch (e: Exception) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Не нашлось приложения для выбора картинки").show()
        }
    }

    private fun pickFontFile() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "*/*"
        i.putExtra(
            Intent.EXTRA_MIME_TYPES,
            arrayOf("font/ttf", "font/otf", "font/*", "application/x-font-ttf", "application/x-font-otf", "application/font-sfnt", "application/octet-stream")
        )
        try {
            startActivityForResult(i, REQ_FONT)
        } catch (e: Exception) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Не нашлось приложения для выбора файла").show()
        }
    }

    override fun onActivityResultFragment(requestCode: Int, resultCode: Int, data: Intent?) {
        if (resultCode != Activity.RESULT_OK) return
        val uri = data?.data ?: return
        val ctx = parentActivity ?: return
        if (requestCode == REQ_SPRITE) {
            Thread {
                val key = CusChibi.addUserSprite(ctx, uri)
                AndroidUtilities.runOnUIThread {
                    if (key != null) {
                        if (fragmentView != null) rebuild()
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Спрайт добавлен").show()
                    } else {
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Не удалось загрузить картинку").show()
                    }
                }
            }.start()
            return
        }
        if (requestCode != REQ_FONT) return
        Thread {
            val ok = importFont(ctx, uri)
            AndroidUtilities.runOnUIThread {
                if (ok) {
                    appFont = CusFonts.CUSTOM
                    if (fragmentView != null) rebuild()
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Шрифт добавлен. Перезапустите приложение").show()
                } else {
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Это не файл шрифта .ttf или .otf").show()
                }
            }
        }.start()
    }

    private fun importFont(ctx: Context, uri: Uri): Boolean {
        val tmp = File(ctx.filesDir, "cus_font.tmp")
        return try {
            ctx.contentResolver.openInputStream(uri)?.use { input -> tmp.outputStream().use { input.copyTo(it) } } ?: return false
            val tf = try { Typeface.createFromFile(tmp) } catch (e: Exception) { null }
            if (tf == null || tf == Typeface.DEFAULT || tmp.length() < 1024) {
                tmp.delete()
                return false
            }
            val dst = CusFonts.customFile()
            dst.delete()
            if (!tmp.renameTo(dst)) {
                tmp.copyTo(dst, true)
                tmp.delete()
            }
            var name = "файл"
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) name = c.getString(0) ?: name
            }
            customFontName = name.substringBeforeLast('.')
            CusFonts.dropCustomCache()
            true
        } catch (e: Exception) {
            tmp.delete()
            false
        }
    }

    // ---------- мелкие виды ----------

    private fun card(ctx: Context): LinearLayout {
        val l = LinearLayout(ctx)
        l.orientation = LinearLayout.VERTICAL
        l.background = CardDrawable()
        l.setPadding(0, 0, 0, dp(3f))
        return l
    }

    private fun cardParams() = LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 12f, 0f, 12f, 4f)

    private inner class CardDrawable : Drawable() {
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            r.set(bounds)
            CusStyle.surface(canvas, r, dpf(16f), CusStyle.Kind.CARD, p(), dpf(2f), false)
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /** Строка карточки с тонким разделителем сверху. */
    private inner class Row(ctx: Context, private val divider: Boolean) : LinearLayout(ctx) {
        private val paint = Paint().apply { strokeWidth = 1f }
        init { setWillNotDraw(false) }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!divider) return
            paint.color = p().sep
            canvas.drawLine(dpf(16f), 0.5f, width - dpf(16f), 0.5f, paint)
        }
    }

    private inner class Radio(ctx: Context, private val on: Boolean) : View(ctx) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            val p = p()
            val cx = width / 2f
            val cy = height / 2f
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dpf(2f)
            paint.color = if (on) p.acc else p.sub
            canvas.drawCircle(cx, cy, cx - dpf(1f), paint)
            if (on) {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, dpf(5f), paint)
            }
        }
    }

    private inner class Head(ctx: Context, title: String) : TextView(ctx) {
        init {
            text = title
            setTextColor(p().acc)
            typeface = AndroidUtilities.bold()
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(34f), dp(6f), dp(16f), 0)
        }
        override fun onDraw(canvas: Canvas) {
            CusStyle.drawHeadMark(canvas, dpf(20f), (height + dpf(6f)) / 2f, p().acc)
            super.onDraw(canvas)
        }
    }

    /** Предпросмотр: стена чата и два сообщения выбранным шрифтом (fprev в макете). */
    private inner class PreviewView(ctx: Context) : View(ctx) {
        private val wall = Paint(Paint.ANTI_ALIAS_FLAG)
        private val name = TextPaint(Paint.ANTI_ALIAS_FLAG)
        private val body = TextPaint(Paint.ANTI_ALIAS_FLAG)
        private val time = TextPaint(Paint.ANTI_ALIAS_FLAG)
        private val check = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        private val r = RectF()
        private val b = RectF()
        private val clip = Path()

        override fun onDraw(canvas: Canvas) {
            val p = p()
            val rad = dpf(16f)
            r.set(0f, 0f, width.toFloat(), height.toFloat())
            wall.shader = LinearGradient(0f, 0f, r.width() * .34f, r.bottom, p.wall1, p.wall2, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, wall)
            clip.reset()
            clip.addRoundRect(r, rad, rad, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(clip)
            CusStyle.drawDia(canvas, r, p.wallPat, true)

            val font = appFont
            body.typeface = CusFonts.preview(font, false)
            body.textSize = dpf(14.5f)
            name.typeface = CusFonts.preview(font, true)
            name.textSize = dpf(13.5f)
            time.typeface = CusFonts.preview(font, false)
            time.textSize = dpf(11.5f)
            val maxW = (r.width() * .72f).toInt()

            // входящее
            body.color = p.text
            val inL = layout("Завтра тренировка в 7! Hello, Trainer!", body, maxW)
            val padH = dpf(12f)
            val nameH = dpf(18f)
            val inW = maxOf(inL.width.toFloat(), name.measureText("Саша")) + padH * 2
            val inH = nameH + inL.height + dpf(16f) + dpf(14f)
            b.set(dpf(12f), dpf(12f), dpf(12f) + inW, dpf(12f) + inH)
            CusStyle.surface(canvas, b, rad, CusStyle.Kind.CARD, p, dpf(1.5f), false)
            name.color = 0xFFE5487A.toInt()
            canvas.drawText("Саша", b.left + padH, b.top + dpf(18f), name)
            canvas.save()
            canvas.translate(b.left + padH, b.top + dpf(6f) + nameH)
            inL.draw(canvas)
            canvas.restore()
            time.color = p.sub
            canvas.drawText("12:28", b.right - padH - time.measureText("12:28"), b.bottom - dpf(8f), time)

            // исходящее
            body.color = p.outText
            val outL = layout("Понял, буду вовремя", body, maxW)
            val outW = outL.width + padH * 2 + dpf(52f)
            val outH = outL.height + dpf(16f)
            b.set(r.right - dpf(12f) - outW, r.bottom - dpf(14f) - outH, r.right - dpf(12f), r.bottom - dpf(14f))
            CusStyle.surface(canvas, b, rad, CusStyle.Kind.OUT, p, dpf(1.5f), false)
            canvas.save()
            canvas.translate(b.left + padH, b.top + dpf(8f))
            outL.draw(canvas)
            canvas.restore()
            time.color = p.outSub
            val tx = b.right - padH - dpf(14f) - time.measureText("12:30")
            canvas.drawText("12:30", tx, b.bottom - dpf(8f), time)
            check.color = p.check
            check.strokeWidth = dpf(1.6f)
            val cx = b.right - padH - dpf(11f)
            val cy = b.bottom - dpf(12f)
            canvas.drawLine(cx, cy, cx + dpf(3f), cy + dpf(3f), check)
            canvas.drawLine(cx + dpf(3f), cy + dpf(3f), cx + dpf(9f), cy - dpf(4f), check)
            canvas.restore()
        }

        private fun layout(s: String, paint: TextPaint, maxW: Int): StaticLayout {
            val w = minOf(maxW, paint.measureText(s).toInt() + 1)
            return StaticLayout.Builder.obtain(s, 0, s.length, paint, w).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
        }
    }

    companion object {
        private const val REQ_FONT = 4711
        private const val REQ_SPRITE = 4712
    }
}
