package com.cusclient

import android.view.View
import android.view.ViewPropertyAnimator
import org.telegram.ui.Cells.ChatMessageCell

/** Мягкое появление новых сообщений и фото: лёгкое увеличение от края пузыря + проявление. */
object CusAnim {
    private const val START_SCALE = 0.88f

    /** Вызывается из ChatListItemAnimator.animateAddImpl, если для сообщения нет своей анимации (текст из поля ввода, голосовое). */
    @JvmStatic
    fun softAppear(view: View, cell: ChatMessageCell?, animation: ViewPropertyAnimator) {
        if (cell == null || !cell.transitionParams.messageEntering || cell.transitionParams.ignoreAlpha) return
        val msg = cell.messageObject ?: return
        if (view.width <= 0 || view.height <= 0) return
        view.pivotX = if (msg.isOutOwner) view.width.toFloat() else 0f
        view.pivotY = view.height.toFloat()
        view.scaleX = START_SCALE
        view.scaleY = START_SCALE
        view.alpha = 0f
        animation.scaleX(1f).scaleY(1f).alpha(1f)
    }

    @JvmStatic
    fun reset(view: View) {
        view.scaleX = 1f
        view.scaleY = 1f
        view.alpha = 1f
    }
}
