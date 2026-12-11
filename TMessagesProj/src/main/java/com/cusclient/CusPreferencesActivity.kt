package com.cusclient

import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.DialogObject
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CusPreferencesActivity : BasePreferencesActivity() {

    enum class Item {
        SAVE_DELETED,
        SAVE_EDITS,
        ONLINE_LOG,
        DELETED_LIST,
        DELETED_CLEAR,
        QUIET_HOURS,
        QUIET_FROM,
        QUIET_TO;

        val id: Int = ordinal + 1
    }

    private val fmt = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())

    override fun getTitle(): String = "Сохранение и тихие часы"

    private fun hhmm(min: Int) = String.format(Locale.US, "%02d:%02d", min / 60, min % 60)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asHeader("Сохранение"))
        if (PLUS) {
            items.add(uCheck(Item.SAVE_DELETED, "Сохранять удалённые", saveDeleted, subtext = "Сообщение остаётся в чате, у времени значок корзины", searchable = false))
            items.add(uCheck(Item.SAVE_EDITS, "История правок", saveEdits, subtext = "Долгое нажатие на сообщение → «История правок»", searchable = false))
        }
        items.add(uCheck(Item.ONLINE_LOG, "Лог онлайна", onlineLog, subtext = "Когда заходили и выходили, 14 дней. В чате: ⋮ → «Лог онлайна»", searchable = false))
        if (PLUS) {
            items.add(uButton(Item.DELETED_LIST, "Удалённые сообщения", R.drawable.msg_delete, searchable = false))
            items.add(uButton(Item.DELETED_CLEAR, "Очистить список удалённых", searchable = false, red = true))
        }
        items.add(UItem.asShadow())

        items.add(UItem.asHeader("Уведомления"))
        items.add(uCheck(Item.QUIET_HOURS, "Тихие часы", quietHours, subtext = "Уведомления без звука и вибрации", icon = R.drawable.msg_mute, searchable = false))
        items.add(uButton(Item.QUIET_FROM, "С", value = hhmm(quietFrom), searchable = false))
        items.add(uButton(Item.QUIET_TO, "До", value = hhmm(quietTo), searchable = false))
        items.add(UItem.asShadow())
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > Item.entries.size) return
        when (Item.entries[item.id - 1]) {
            Item.SAVE_DELETED -> toggleBooleanSettingAndRefresh(item) { saveDeleted = it }
            Item.SAVE_EDITS -> toggleBooleanSettingAndRefresh(item) { saveEdits = it }
            Item.ONLINE_LOG -> toggleBooleanSettingAndRefresh(item) { onlineLog = it }
            Item.QUIET_HOURS -> toggleBooleanSettingAndRefresh(item) { quietHours = it }
            Item.DELETED_LIST -> showDeleted()
            Item.DELETED_CLEAR -> CusStore.get(currentAccount).clearDeleted {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Список очищен").show()
            }
            Item.QUIET_FROM -> pickHour(item, "Тихие часы с", quietFrom) { quietFrom = it }
            Item.QUIET_TO -> pickHour(item, "Тихие часы до", quietTo) { quietTo = it }
        }
    }

    private fun pickHour(item: UItem, title: String, current: Int, set: (Int) -> Unit) {
        val hours = Array<CharSequence>(24) { hhmm(it * 60) }
        showListDialog(item, hours, title, current / 60) { i -> set(i * 60) }
    }

    private fun chatName(uid: Long): String {
        val mc = messagesController
        return if (DialogObject.isUserDialog(uid)) {
            mc.getUser(uid)?.let { org.telegram.messenger.UserObject.getUserName(it) } ?: uid.toString()
        } else {
            mc.getChat(-uid)?.title ?: uid.toString()
        }
    }

    private fun showDeleted() {
        CusStore.get(currentAccount).loadDeleted(150) { list ->
            val ctx = parentActivity ?: return@loadDeleted
            val sb = StringBuilder()
            if (list.isEmpty()) sb.append("Пока ничего не удаляли.")
            for (d in list) {
                sb.append(fmt.format(Date(d.deletedAt))).append(" · ").append(chatName(d.uid))
                if (d.fromId != d.uid && d.fromId > 0) sb.append(" · ").append(chatName(d.fromId))
                sb.append('\n').append(d.text.ifEmpty { "(без текста)" }).append("\n\n")
            }
            showDialog(
                AlertDialog.Builder(ctx)
                    .setTitle("Удалённые сообщения")
                    .setMessage(sb.toString())
                    .setPositiveButton("ОК", null)
                    .create()
            )
        }
    }
}
