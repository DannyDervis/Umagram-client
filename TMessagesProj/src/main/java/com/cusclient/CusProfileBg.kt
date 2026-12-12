package com.cusclient

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.SystemClock
import android.util.LruCache
import android.view.View
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLoader
import org.telegram.messenger.FileLog
import org.telegram.messenger.ImageLoader
import org.telegram.messenger.MessagesController
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.R
import org.telegram.messenger.UserConfig
import org.telegram.messenger.Utilities
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tgnet.TLRPC
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.BulletinFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.ref.WeakReference

/**
 * Фон профиля, который видят все пользователи Umagramm.
 *
 * Своего сервера нет, поэтому картинка лежит в музыке профиля: беззвучный mp3 с меткой в исполнителе,
 * сам фон — обложка внутри файла (ID3 APIC). Показ: если у человека есть музыка профиля, ищем в ней метку.
 */
object CusProfileBg {

    /** Пункт меню ⋮ в своём профиле и код выбора картинки. */
    const val MENU_ID = 7719
    private const val REQUEST_PICK = 7719

    private const val PERFORMER = "Umagram"
    private const val TITLE = "Umagram profile background"
    private const val LEGACY_PERFORMER = "Umagramm"
    private const val LEGACY_TITLE = "Umagramm profile background"
    private const val MAX_FILE = 3L * 1024 * 1024
    private const val MAX_JPEG = 450 * 1024
    private const val MAX_SIDE = 1280
    private const val RECHECK_MS = 60 * 1000L
    private const val KEEP_FILES = 80

    // ---------- метка ----------

    @JvmStatic
    fun isBg(doc: TLRPC.Document?): Boolean {
        val attributes = doc?.attributes ?: return false
        for (a in attributes) {
            if (a is TLRPC.TL_documentAttributeAudio) {
                return (a.performer == PERFORMER && a.title == TITLE) ||
                    (a.performer == LEGACY_PERFORMER && a.title == LEGACY_TITLE)
            }
        }
        return false
    }

    /** Песня в шапке профиля; служебная с фоном — не песня. */
    @JvmStatic
    fun music(info: TLRPC.UserFull?): TLRPC.Document? = info?.saved_music?.takeIf { !isBg(it) }

    // ---------- что уже загружено ----------

    private class Entry {
        var docId = 0L
        var restored = false
        var decoding = false
        var lastCheck = 0L
        var view: WeakReference<View>? = null
    }

    private val entries = HashMap<Long, Entry>()
    private val bitmaps = LruCache<Long, Bitmap>(4)

    private val prefs by lazy {
        ApplicationLoader.applicationContext.getSharedPreferences("cus_profile_bg", Context.MODE_PRIVATE)
    }

    private fun dir() = File(ApplicationLoader.applicationContext.filesDir, "cus_bg").also { it.mkdirs() }
    private fun fileOf(docId: Long) = File(dir(), "$docId.jpg")

    private fun entry(userId: Long): Entry {
        val e = entries.getOrPut(userId) { Entry() }
        if (!e.restored) {
            e.restored = true
            e.docId = prefs.getLong("u$userId", 0L)
        }
        return e
    }

    private fun setDoc(userId: Long, docId: Long) {
        val e = entry(userId)
        if (e.docId == docId) return
        e.docId = docId
        if (docId == 0L) prefs.edit().remove("u$userId").apply() else prefs.edit().putLong("u$userId", docId).apply()
        e.view?.get()?.invalidate()
    }

    private fun isSelf(account: Int, userId: Long) = UserConfig.getInstance(account).getClientUserId() == userId

    /** Картинка из памяти; если её там нет — читаем с диска в фоне. */
    private fun bitmap(e: Entry): Bitmap? {
        val id = e.docId
        if (id == 0L) return null
        bitmaps.get(id)?.let { return it }
        if (!e.decoding) {
            e.decoding = true
            Utilities.globalQueue.postRunnable {
                val f = fileOf(id)
                val b = if (f.exists()) decode(runCatching { f.readBytes() }.getOrNull()) else null
                AndroidUtilities.runOnUIThread {
                    e.decoding = false
                    if (b != null) {
                        bitmaps.put(id, b)
                        e.view?.get()?.invalidate()
                    } else if (e.docId == id) {
                        e.docId = 0L // файл пропал: скачаем заново
                        e.lastCheck = 0L
                    }
                }
            }
        }
        return null
    }

    // ---------- загрузка чужого (и своего) фона ----------

    private fun refresh(account: Int, userId: Long, info: TLRPC.UserFull) {
        val e = entry(userId)
        // без музыки в профиле фона быть не может — лишний раз сервер не спрашиваем
        if (info.saved_music == null && !isSelf(account, userId)) {
            setDoc(userId, 0L)
            e.lastCheck = 0L // музыка могла просто ещё не подгрузиться
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (e.lastCheck != 0L && now - e.lastCheck < RECHECK_MS) return
        e.lastCheck = now
        loadSaved(account, userId) { docs ->
            if (docs == null) {
                e.lastCheck = 0L // ошибка сети — попробуем ещё раз при следующем открытии
                return@loadSaved
            }
            val doc = docs.firstOrNull { isBg(it) }
            when {
                doc == null -> setDoc(userId, 0L)
                fileOf(doc.id).exists() -> setDoc(userId, doc.id)
                doc.size in 1..MAX_FILE -> download(account, userId, doc)
            }
        }
    }

    /** Музыка профиля, первые 100 песен. null — ошибка. */
    private fun loadSaved(account: Int, userId: Long, done: (List<TLRPC.Document>?) -> Unit) {
        val req = TLRPC.TL_getSavedMusic()
        req.id = MessagesController.getInstance(account).getInputUser(userId)
        req.offset = 0
        req.limit = 100
        ConnectionsManager.getInstance(account).sendRequest(req) { res, _ ->
            val docs = (res as? TLRPC.TL_savedMusic)?.let { ArrayList<TLRPC.Document>(it.documents) }
            AndroidUtilities.runOnUIThread { done(docs) }
        }
    }

    private val downloading = HashSet<Long>()

    private fun extractAndApply(userId: Long, doc: TLRPC.Document, src: File) {
        Utilities.globalQueue.postRunnable {
            val jpeg = runCatching { if (src.length() in 1..MAX_FILE) Mp3.cover(src.readBytes()) else null }.getOrNull()
            val b = decode(jpeg)
            val ok = b != null && jpeg != null && runCatching { store(doc.id, jpeg) }.isSuccess
            AndroidUtilities.runOnUIThread {
                downloading.remove(doc.id)
                if (ok) {
                    bitmaps.put(doc.id, b!!)
                    setDoc(userId, doc.id)
                } else {
                    entry(userId).lastCheck = 0L
                }
            }
        }
    }

    private fun download(account: Int, userId: Long, doc: TLRPC.Document) {
        if (!downloading.add(doc.id)) return
        val loader = FileLoader.getInstance(account)
        val cached = loader.getPathToAttach(doc, true)
        if (cached != null && cached.exists() && cached.length() in 1..MAX_FILE) {
            extractAndApply(userId, doc, cached)
            return
        }
        val name = FileLoader.getAttachFileName(doc)
        val center = NotificationCenter.getInstance(account)
        val observer = object : NotificationCenter.NotificationCenterDelegate {
            override fun didReceivedNotification(id: Int, acc: Int, vararg args: Any?) {
                if (args.isEmpty() || args[0] != name) return
                center.removeObserver(this, NotificationCenter.fileLoaded)
                center.removeObserver(this, NotificationCenter.fileLoadFailed)
                val src = (args.getOrNull(1) as? File) ?: loader.getPathToAttach(doc, true)
                if (id != NotificationCenter.fileLoaded || src == null || !src.exists()) {
                    downloading.remove(doc.id)
                    entry(userId).lastCheck = 0L
                    return
                }
                extractAndApply(userId, doc, src)
            }
        }
        center.addObserver(observer, NotificationCenter.fileLoaded)
        center.addObserver(observer, NotificationCenter.fileLoadFailed)
        val parentObj = MessagesController.getInstance(account).getUser(userId)
        loader.loadFile(doc, parentObj, FileLoader.PRIORITY_NORMAL, 1)
    }

    private fun store(docId: Long, jpeg: ByteArray) {
        val tmp = File(dir(), "$docId.tmp")
        tmp.writeBytes(jpeg)
        val to = fileOf(docId)
        to.delete()
        if (!tmp.renameTo(to)) throw IllegalStateException("cus_bg rename")
        val all = dir().listFiles() ?: return
        if (all.size > KEEP_FILES) {
            all.sortedBy { it.lastModified() }.take(all.size - KEEP_FILES).forEach { it.delete() }
        }
    }

    /** Файл пришёл от чужого человека — размеры проверяем до распаковки. */
    private fun decode(jpeg: ByteArray?): Bitmap? {
        if (jpeg == null || jpeg.isEmpty()) return null
        return try {
            val o = BitmapFactory.Options()
            o.inJustDecodeBounds = true
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, o)
            if (o.outWidth !in 1..6000 || o.outHeight !in 1..6000) return null
            var sample = 1
            while (maxOf(o.outWidth, o.outHeight) / sample > MAX_SIDE * 3 / 2) sample *= 2
            val real = BitmapFactory.Options()
            real.inSampleSize = sample
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, real)
        } catch (t: Throwable) {
            FileLog.e(t)
            null
        }
    }

    // ---------- рисование в шапке ----------

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val veilPaint = Paint()
    private val matrix = Matrix()
    private val veilMatrix = Matrix()
    private var veil: LinearGradient? = null
    private var veilHead = 0
    private var veilPage = 0

    /**
     * Картинка от самого верха до низа шапки (y = bottom), снизу плавно уходит в цвет страницы.
     * Под ником и кнопками вуаль цвета шапки (head): под него тема и подбирала цвет текста.
     */
    @JvmStatic
    fun draw(
        canvas: Canvas, view: View, account: Int, userId: Long, info: TLRPC.UserFull?,
        bottom: Int, fullHeight: Int, alpha: Float, head: Int, page: Int,
    ) {
        if (userId <= 0L) return
        val e = entry(userId)
        if (e.view?.get() !== view) e.view = WeakReference(view)
        if (info != null) refresh(account, userId, info)
        if (alpha <= 0f || bottom <= 0 || view.measuredWidth <= 0) return
        val bmp = bitmap(e) ?: return

        val w = view.measuredWidth.toFloat()
        val h = maxOf(bottom, fullHeight).toFloat()
        val a = (255 * alpha).toInt().coerceIn(0, 255)

        canvas.save()
        canvas.clipRect(0f, 0f, w, bottom.toFloat())

        val s = maxOf(w / bmp.width, h / bmp.height)
        matrix.setScale(s, s)
        matrix.postTranslate((w - bmp.width * s) / 2f, (h - bmp.height * s) / 2f + (bottom - h) * .35f)
        paint.alpha = a
        canvas.drawBitmap(bmp, matrix, paint)

        var shader = veil
        if (shader == null || veilHead != head || veilPage != page) {
            fun c(k: Float) = (head and 0xFFFFFF) or ((255 * k).toInt() shl 24)
            shader = LinearGradient(
                0f, 0f, 0f, 1f,
                intArrayOf(c(.34f), c(.10f), c(.12f), c(.60f), c(.76f), c(.90f), page or (0xFF shl 24)),
                floatArrayOf(0f, .24f, .46f, .62f, .72f, .88f, 1f),
                Shader.TileMode.CLAMP,
            )
            veil = shader
            veilHead = head
            veilPage = page
            veilPaint.shader = shader
        }
        veilMatrix.setScale(1f, bottom.toFloat())
        shader.setLocalMatrix(veilMatrix)
        veilPaint.alpha = a
        canvas.drawRect(0f, 0f, w, bottom.toFloat(), veilPaint)
        canvas.restore()
    }

    // ---------- выбор и удаление ----------

    /** Пункт «Фон профиля» в своём профиле. */
    @JvmStatic
    fun openMenu(fragment: BaseFragment) {
        val ctx = fragment.getParentActivity() ?: return
        val account = fragment.getCurrentAccount()
        val self = UserConfig.getInstance(account).getClientUserId()
        val has = entry(self).docId != 0L
        val b = AlertDialog.Builder(ctx, fragment.getResourceProvider())
            .setTitle("Фон профиля")
            .setMessage(
                "Картинка за аватаркой. Её увидят все, у кого Umagram.\n\n" +
                    "Фон хранится в музыке профиля: в обычном Telegram там появится одна беззвучная песня. " +
                    "Если музыка скрыта в приватности, фон тоже не виден."
            )
            .setPositiveButton(if (has) "Сменить" else "Выбрать") { _, _ -> pick(fragment) }
        if (has) {
            b.setNeutralButton("Убрать фон") { _, _ -> remove(fragment) }
        }
        b.setNegativeButton("Отмена", null)
        val dialog = b.create()
        fragment.showDialog(dialog)
        if (has) {
            (dialog.getButton(android.content.DialogInterface.BUTTON_NEUTRAL) as? android.widget.TextView)
                ?.setTextColor(Theme.getColor(Theme.key_text_RedBold))
        }
    }

    private var picker: NotificationCenter.NotificationCenterDelegate? = null

    /** Своя подписка на результат: вкладка профиля внутри главного экрана его не получает. */
    private fun pick(fragment: BaseFragment) {
        val activity = fragment.getParentActivity() ?: return
        val center = NotificationCenter.getGlobalInstance()
        picker?.let { center.removeObserver(it, NotificationCenter.onActivityResultReceived) }
        val observer = object : NotificationCenter.NotificationCenterDelegate {
            override fun didReceivedNotification(id: Int, acc: Int, vararg args: Any?) {
                if (args.size < 3 || args[0] as? Int != REQUEST_PICK) return
                center.removeObserver(this, NotificationCenter.onActivityResultReceived)
                if (picker === this) picker = null
                val uri = (args[2] as? Intent)?.data
                if (args[1] as? Int == Activity.RESULT_OK && uri != null) upload(fragment, uri)
            }
        }
        picker = observer
        center.addObserver(observer, NotificationCenter.onActivityResultReceived)
        try {
            val intent = Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
            activity.startActivityForResult(intent, REQUEST_PICK)
        } catch (t: Throwable) {
            FileLog.e(t)
            center.removeObserver(observer, NotificationCenter.onActivityResultReceived)
            picker = null
            toast(fragment, "Не нашлось, чем открыть картинку", false)
        }
    }

    private fun toast(fragment: BaseFragment, text: String, ok: Boolean) {
        if (fragment.getParentActivity() == null) return
        BulletinFactory.of(fragment).createSimpleBulletin(if (ok) R.raw.done else R.raw.error, text).show()
    }

    private fun spinner(fragment: BaseFragment): AlertDialog? {
        val ctx = fragment.getParentActivity() ?: return null
        val d = AlertDialog(ctx, AlertDialog.ALERT_TYPE_SPINNER, fragment.getResourceProvider())
        d.setCanCancel(false)
        d.showDelayed(200)
        return d
    }

    private fun upload(fragment: BaseFragment, uri: Uri) {
        val account = fragment.getCurrentAccount()
        val progress = spinner(fragment)
        fun end(text: String, ok: Boolean) {
            progress?.dismiss()
            toast(fragment, text, ok)
        }
        Utilities.globalQueue.postRunnable {
            val jpeg = prepare(uri)
            val mp3 = jpeg?.let {
                runCatching {
                    val f = File(ApplicationLoader.applicationContext.cacheDir, "umagramm_bg_${System.currentTimeMillis()}.mp3")
                    f.writeBytes(Mp3.build(TITLE, PERFORMER, it))
                    f
                }.getOrNull()
            }
            AndroidUtilities.runOnUIThread {
                if (jpeg == null || mp3 == null) {
                    end("Не вышло открыть картинку", false)
                    return@runOnUIThread
                }
                send(account, jpeg, mp3) { error ->
                    mp3.delete()
                    if (error == null) end("Фон профиля поставлен", true) else end("Фон не поставился: $error", false)
                }
            }
        }
    }

    private fun send(account: Int, jpeg: ByteArray, mp3: File, done: (String?) -> Unit) {
        val self = UserConfig.getInstance(account).getClientUserId()
        val cm = ConnectionsManager.getInstance(account)
        loadSaved(account, self) { docs ->
            if (docs == null) {
                done("нет связи")
                return@loadSaved
            }
            val old = docs.filter { isBg(it) }
            val firstSong = docs.firstOrNull { !isBg(it) }
            FileLoader.getInstance(account).uploadFile(mp3.absolutePath) { file ->
                if (file == null) {
                    done("файл не отправился")
                    return@uploadFile
                }
                val req = TLRPC.TL_messages_uploadMedia()
                req.peer = MessagesController.getInstance(account).getInputPeer(self)
                val media = TLRPC.TL_inputMediaUploadedDocument()
                media.file = file
                media.mime_type = "audio/mpeg"
                media.attributes.add(TLRPC.TL_documentAttributeAudio().also {
                    it.flags = 3 // есть название и исполнитель
                    it.duration = 3.0
                    it.title = TITLE
                    it.performer = PERFORMER
                })
                media.attributes.add(TLRPC.TL_documentAttributeFilename().also { it.file_name = "umagram.mp3" })
                req.media = media
                cm.sendRequest(req) { res, err ->
                    val doc = (res as? TLRPC.MessageMedia)?.document
                    if (doc == null) {
                        AndroidUtilities.runOnUIThread { done(err?.text ?: "нет ответа") }
                        return@sendRequest
                    }
                    // Сначала сохраняем трек без after_id (как официальный Telegram), а потом сдвигаем за первую песню
                    val save = saveReq(doc, false)
                    cm.sendRequest(save) { r, e ->
                        if (r !is TLRPC.TL_boolTrue) {
                            AndroidUtilities.runOnUIThread { done(e?.text ?: "Telegram отказал") }
                            return@sendRequest
                        }
                        if (firstSong != null) {
                            val move = saveReq(doc, false)
                            move.flags = move.flags or 2
                            move.after_id = inputDoc(firstSong)
                            cm.sendRequest(move) { _, _ -> }
                        }
                        for (o in old) if (o.id != doc.id) cm.sendRequest(saveReq(o, true)) { _, _ -> }
                        Utilities.globalQueue.postRunnable {
                            runCatching { store(doc.id, jpeg) }
                            val b = decode(jpeg)
                            AndroidUtilities.runOnUIThread {
                                if (b != null) bitmaps.put(doc.id, b)
                                setDoc(self, doc.id)
                                entry(self).lastCheck = SystemClock.elapsedRealtime()
                                done(null)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun remove(fragment: BaseFragment) {
        val account = fragment.getCurrentAccount()
        val self = UserConfig.getInstance(account).getClientUserId()
        val cm = ConnectionsManager.getInstance(account)
        val progress = spinner(fragment)
        fun end(text: String, ok: Boolean) {
            progress?.dismiss()
            toast(fragment, text, ok)
        }
        loadSaved(account, self) { docs ->
            val old = docs?.filter { isBg(it) }
            if (old == null) {
                end("Нет связи", false)
                return@loadSaved
            }
            if (old.isEmpty()) {
                setDoc(self, 0L)
                end("Фон убран", true)
                return@loadSaved
            }
            var left = old.size
            var failed = false
            for (o in old) cm.sendRequest(saveReq(o, true)) { r, _ ->
                AndroidUtilities.runOnUIThread {
                    if (r !is TLRPC.TL_boolTrue) failed = true
                    if (--left == 0) {
                        if (!failed) setDoc(self, 0L)
                        end(if (failed) "Фон не убрался" else "Фон убран", !failed)
                    }
                }
            }
        }
    }

    private fun inputDoc(doc: TLRPC.Document): TLRPC.InputDocument = TLRPC.TL_inputDocument().also {
        it.id = doc.id
        it.access_hash = doc.access_hash
        it.file_reference = doc.file_reference ?: ByteArray(0)
    }

    private fun saveReq(doc: TLRPC.Document, remove: Boolean) = TLRPC.TL_account_saveMusic().also {
        it.unsave = remove
        it.id = inputDoc(doc)
    }

    /** Картинка из галереи → JPEG: высокие обрезаем до квадрата, широкие до 2:1 (остальное всё равно за краем шапки). */
    private fun prepare(uri: Uri): ByteArray? = try {
        val src = ImageLoader.loadBitmap(null, uri, MAX_SIDE.toFloat(), MAX_SIDE.toFloat(), false)
        if (src == null) null else {
            val cw = minOf(src.width, src.height * 2)
            val ch = minOf(src.height, cw)
            val k = minOf(1f, MAX_SIDE.toFloat() / cw)
            val m = Matrix().apply { setScale(k, k) }
            val crop = Bitmap.createBitmap(src, (src.width - cw) / 2, (src.height - ch) / 2, cw, ch, m, true)
            // прозрачное — на белое, в JPEG прозрачности нет
            val flat = Bitmap.createBitmap(crop.width, crop.height, Bitmap.Config.ARGB_8888)
            Canvas(flat).apply {
                drawColor(0xFFFFFFFF.toInt())
                drawBitmap(crop, 0f, 0f, null)
            }
            var q = 88
            var out: ByteArray
            do {
                val bos = ByteArrayOutputStream()
                flat.compress(Bitmap.CompressFormat.JPEG, q, bos)
                out = bos.toByteArray()
                q -= 12
            } while (out.size > MAX_JPEG && q > 30)
            out
        }
    } catch (t: Throwable) {
        FileLog.e(t)
        null
    }

    // ---------- mp3 с картинкой внутри ----------

    private object Mp3 {

        private const val FRAME = 104  // MPEG1 Layer III, моно, 32 кбит/с, 44,1 кГц
        private const val FRAMES = 115 // 3 секунды тишины

        fun build(title: String, artist: String, jpeg: ByteArray): ByteArray {
            val body = ByteArrayOutputStream()
            fun frame(id: String, data: ByteArray) {
                body.write(id.toByteArray(Charsets.ISO_8859_1))
                val n = data.size
                body.write(byteArrayOf((n ushr 24).toByte(), (n ushr 16).toByte(), (n ushr 8).toByte(), n.toByte(), 0, 0))
                body.write(data)
            }
            fun text(s: String) = byteArrayOf(0) + s.toByteArray(Charsets.ISO_8859_1)
            frame("TIT2", text(title))
            frame("TPE1", text(artist))
            // кодировка, тип файла, «обложка спереди», пустое описание
            frame("APIC", text("image/jpeg") + byteArrayOf(0, 3, 0) + jpeg)

            val out = ByteArrayOutputStream()
            val n = body.size()
            out.write(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0))
            out.write(byteArrayOf((n ushr 21 and 0x7F).toByte(), (n ushr 14 and 0x7F).toByte(), (n ushr 7 and 0x7F).toByte(), (n and 0x7F).toByte()))
            body.writeTo(out)
            val silent = ByteArray(FRAME)
            silent[0] = 0xFF.toByte()
            silent[1] = 0xFB.toByte()
            silent[2] = 0x10
            silent[3] = 0xC4.toByte()
            repeat(FRAMES) { out.write(silent) }
            return out.toByteArray()
        }

        /** Обложка из ID3v2.3/2.4 или null, если в файле что-то не то. */
        fun cover(f: ByteArray): ByteArray? {
            if (f.size < 10 || f[0] != 'I'.code.toByte() || f[1] != 'D'.code.toByte() || f[2] != '3'.code.toByte()) return null
            val version = f[3].toInt()
            if (version != 3 && version != 4) return null
            fun u(i: Int) = f[i].toInt() and 0xFF
            fun safe(i: Int) = (u(i) and 0x7F shl 21) or (u(i + 1) and 0x7F shl 14) or (u(i + 2) and 0x7F shl 7) or (u(i + 3) and 0x7F)
            val end = minOf(f.size, 10 + safe(6))
            var p = 10
            while (p + 10 <= end) {
                val size = if (version == 4) safe(p + 4) else (u(p + 4) shl 24) or (u(p + 5) shl 16) or (u(p + 6) shl 8) or u(p + 7)
                val from = p + 10
                if (size <= 0 || size > end - from) return null
                val to = from + size
                if (String(f, p, 4, Charsets.ISO_8859_1) == "APIC") {
                    if (u(from) != 0) return null
                    var i = from + 1
                    while (i < to && f[i].toInt() != 0) i++ // тип файла
                    i += 2                                  // ноль и вид обложки
                    while (i < to && f[i].toInt() != 0) i++ // описание
                    i++
                    return if (i < to) f.copyOfRange(i, to) else null
                }
                p = to
            }
            return null
        }
    }
}
