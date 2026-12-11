package com.cusclient

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.Drawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.style.CharacterStyle
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.Emoji
import org.telegram.messenger.MessageObject
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.Theme
import java.util.Calendar

object CusRender {

    private const val RED = 0xFFF23F43.toInt()
    private const val DELETED_ALPHA = 200
    private const val DELETED_TINT = 0x4DF23F43
    private const val OLD_ALPHA = 0.5f
    private const val MAX_OLD = 10

    private var trash: Drawable? = null
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // ---------- удалённые ----------

    @JvmStatic
    fun isDeleted(msg: MessageObject?): Boolean =
        PLUS && msg != null && saveDeleted && msg.id > 0 && CusStore.get(msg.currentAccount).isDeleted(msg.dialogId, msg.id)

    /** Всё сообщение рисуется в полупрозрачный слой… */
    @JvmStatic
    fun beginDeleted(canvas: Canvas, width: Int, height: Int): Int =
        canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), DELETED_ALPHA)

    /** …и подкрашивается красным ровно по своей форме. */
    @JvmStatic
    fun endDeleted(canvas: Canvas, save: Int) {
        canvas.drawColor(DELETED_TINT, PorterDuff.Mode.SRC_ATOP)
        canvas.restoreToCount(save)
    }

    /** Красная корзина с центром в (cx, cy); badge — на тёмном кружке (поверх фото, стикеров, файлов). */
    @JvmStatic
    fun drawTrash(canvas: Canvas, cx: Float, cy: Float, badge: Boolean) {
        val d = trash ?: ApplicationLoader.applicationContext.getDrawable(R.drawable.cus_trash)!!.mutate().also {
            it.colorFilter = PorterDuffColorFilter(RED, PorterDuff.Mode.SRC_IN)
            trash = it
        }
        if (badge) {
            badgePaint.color = 0xB3000000.toInt()
            canvas.drawCircle(cx, cy, AndroidUtilities.dp(10f).toFloat(), badgePaint)
        }
        val r = AndroidUtilities.dp(7f)
        d.setBounds(cx.toInt() - r, cy.toInt() - r, cx.toInt() + r, cy.toInt() + r)
        d.draw(canvas)
    }

    // ---------- изменённые ----------

    /** Прежние версии полупрозрачно над текущим текстом. */
    @JvmStatic
    fun withOldTexts(msg: MessageObject?, text: CharSequence?): CharSequence? {
        if (!PLUS || msg == null || text == null || !saveEdits || msg.id <= 0 || msg.translated || msg.summarized) return text
        val old = CusStore.get(msg.currentAccount).editTexts(msg.dialogId, msg.id).filter { it.isNotBlank() }
        if (old.isEmpty()) return text
        val sb = SpannableStringBuilder()
        for (t in old.takeLast(MAX_OLD)) {
            sb.append(Emoji.replaceEmoji(t, Theme.chat_msgTextPaint.fontMetricsInt, false)).append('\n')
        }
        sb.setSpan(OldTextSpan(), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return sb.append(text)
    }

    private class OldTextSpan : CharacterStyle() {
        override fun updateDrawState(tp: TextPaint) {
            tp.alpha = (tp.alpha * OLD_ALPHA).toInt()
        }
    }

    // ---------- прочее ----------

    /** Тихие часы: уведомления приходят без звука и вибрации. */
    @JvmStatic
    fun isQuietNow(): Boolean {
        if (!quietHours) return false
        val c = Calendar.getInstance()
        val now = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
        val from = quietFrom
        val to = quietTo
        return if (from <= to) now in from until to else now >= from || now < to
    }
}
