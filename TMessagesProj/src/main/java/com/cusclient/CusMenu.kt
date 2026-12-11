package com.cusclient

import org.telegram.messenger.DialogObject
import org.telegram.messenger.MessageObject
import org.telegram.messenger.R
import org.telegram.messenger.UserObject
import org.telegram.ui.ActionBar.ActionBarMenu
import org.telegram.ui.ActionBar.ActionBarMenuItem
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.ChatActivity
import org.telegram.ui.Components.BulletinFactory
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Пункты меню Umagramm в чате и в шапке чата. */
object CusMenu {

    // id пунктов меню сообщения (у Telegram заняты меньшие)
    const val OPTION_EDIT_HISTORY = 9301

    // id пунктов шапки
    const val HEADER_ONLINE_LOG = 9151

    private val fmt = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())

    // ---------- меню сообщения ----------

    @JvmStatic
    fun addItems(fragment: ChatActivity, msg: MessageObject?, items: ArrayList<CharSequence>, options: ArrayList<Int>, icons: ArrayList<Int>) {
        msg ?: return
        if (PLUS && CusStore.get(fragment.currentAccount).hasEdits(msg.dialogId, msg.id)) {
            items.add("История правок")
            options.add(OPTION_EDIT_HISTORY)
            icons.add(R.drawable.msg_recent)
        }
    }

    @JvmStatic
    fun onOption(fragment: ChatActivity, option: Int, msg: MessageObject?): Boolean {
        msg ?: return false
        when (option) {
            OPTION_EDIT_HISTORY -> showEditHistory(fragment, msg)
            else -> return false
        }
        return true
    }

    private fun showEditHistory(fragment: ChatActivity, msg: MessageObject) {
        CusStore.get(fragment.currentAccount).loadEdits(msg.dialogId, msg.id) { list ->
            val ctx = fragment.parentActivity ?: return@loadEdits
            val sb = StringBuilder()
            for (e in list) {
                sb.append(fmt.format(Date(e.editDate * 1000L))).append('\n')
                sb.append(e.text.ifEmpty { "(пусто)" }).append("\n\n")
            }
            sb.append("Сейчас:\n").append(msg.messageOwner.message ?: "")
            val dialog = AlertDialog.Builder(ctx)
                .setTitle("История правок")
                .setMessage(sb.toString())
                .setPositiveButton("ОК", null)
                .create()
            fragment.showDialog(dialog)
        }
    }

    // ---------- шапка чата ----------

    @JvmStatic
    fun addHeaderItems(fragment: ChatActivity, headerItem: ActionBarMenuItem?) {
        headerItem ?: return
        val did = fragment.dialogId
        if (DialogObject.isEncryptedDialog(did) || did == 0L) return
        if (DialogObject.isUserDialog(did)) {
            headerItem.lazilyAddSubItem(HEADER_ONLINE_LOG, R.drawable.msg_online, "Лог онлайна")
        }
    }

    @JvmStatic
    fun onHeaderItem(fragment: ChatActivity, id: Int): Boolean {
        when (id) {
            HEADER_ONLINE_LOG -> showOnlineLog(fragment, fragment.dialogId)
            else -> return false
        }
        return true
    }

    @JvmStatic
    fun showOnlineLog(fragment: BaseFragment, userId: Long) {
        CusStore.get(fragment.currentAccount).loadOnline(userId, 300) { list ->
            val ctx = fragment.parentActivity ?: return@loadOnline
            val user = fragment.messagesController.getUser(userId)
            val sb = StringBuilder()
            if (list.isEmpty()) {
                sb.append("Пока пусто. Лог пишется, пока клиент получает обновления (последние 14 дней).")
            } else {
                for (m in list) {
                    sb.append(fmt.format(Date(m.ts))).append(if (m.online) "  — в сети\n" else "  — вышел\n")
                }
            }
            val dialog = AlertDialog.Builder(ctx)
                .setTitle("Онлайн: " + (user?.let { UserObject.getUserName(it) } ?: userId.toString()))
                .setMessage(sb.toString())
                .setPositiveButton("ОК", null)
                .create()
            fragment.showDialog(dialog)
        }
    }

}
