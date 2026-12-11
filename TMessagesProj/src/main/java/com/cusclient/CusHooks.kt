package com.cusclient

import org.telegram.messenger.FileLog
import org.telegram.messenger.MessageObject
import org.telegram.messenger.MessagesStorage
import org.telegram.messenger.UserConfig
import org.telegram.tgnet.TLRPC
import org.telegram.tgnet.tl.TL_update

/**
 * Перехват входящих обновлений (вставка в MessagesController.processUpdateArray).
 * true = обновление съедено и дальше не обрабатывается.
 */
object CusHooks {

    @JvmStatic
    fun onUpdate(account: Int, update: TLRPC.Update?): Boolean {
        try {
            when (update) {
                is TL_update.TL_updateDeleteMessages -> if (PLUS && saveDeleted && update.messages.isNotEmpty()) {
                    captureDeleted(account, 0, ArrayList(update.messages))
                    return true
                }
                is TL_update.TL_updateDeleteChannelMessages -> if (PLUS && saveDeleted && update.messages.isNotEmpty()) {
                    captureDeleted(account, update.channel_id, ArrayList(update.messages))
                    return true
                }
                is TL_update.TL_updateEditMessage -> if (PLUS && saveEdits) captureEdit(account, update.message)
                is TL_update.TL_updateEditChannelMessage -> if (PLUS && saveEdits) captureEdit(account, update.message)
                is TL_update.TL_updateUserStatus -> if (onlineLog) logStatus(account, update.user_id, update.status)
                else -> {}
            }
        } catch (e: Throwable) {
            FileLog.e(e)
        }
        return false
    }

    /** Сообщение остаётся в чате, а его копия с пометкой — в нашей базе. */
    private fun captureDeleted(account: Int, channelId: Long, mids: List<Int>) {
        val storage = MessagesStorage.getInstance(account)
        storage.storageQueue.postRunnable {
            val rows = ArrayList<CusStore.Deleted>()
            try {
                val ids = mids.joinToString(",")
                val sql = if (channelId != 0L) {
                    "SELECT mid, uid, date, data FROM messages_v2 WHERE uid = ${-channelId} AND mid IN ($ids)"
                } else {
                    "SELECT mid, uid, date, data FROM messages_v2 WHERE mid IN ($ids) AND (is_channel = 0 OR is_channel IS NULL)"
                }
                val cursor = storage.database.queryFinalized(sql)
                val now = System.currentTimeMillis()
                while (cursor.next()) {
                    val mid = cursor.intValue(0)
                    val uid = cursor.longValue(1)
                    val date = cursor.intValue(2)
                    var text = ""
                    var fromId = uid
                    var skip = false
                    val data = cursor.byteBufferValue(3)
                    if (data != null) {
                        val msg = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false)
                        data.reuse()
                        if (msg != null) {
                            skip = msg.ttl_period != 0 || (msg.media?.ttl_seconds ?: 0) != 0
                            text = describe(msg)
                            fromId = MessageObject.getFromChatId(msg).takeIf { it != 0L } ?: uid
                        }
                    }
                    if (skip) continue
                    rows.add(CusStore.Deleted(uid, mid, date, now, fromId, text))
                }
                cursor.dispose()
            } catch (e: Throwable) {
                FileLog.e(e)
            }
            CusStore.get(account).putDeleted(rows)
        }
    }

    /** Старый текст читается из базы до того, как Telegram её перезапишет (та же очередь, раньше). */
    private fun captureEdit(account: Int, newMsg: TLRPC.Message?) {
        newMsg ?: return
        val uid = MessageObject.getDialogId(newMsg)
        val mid = newMsg.id
        if (uid == 0L || mid == 0) return
        val newText = newMsg.message ?: ""
        val storage = MessagesStorage.getInstance(account)
        storage.storageQueue.postRunnable {
            try {
                val cursor = storage.database.queryFinalized("SELECT data FROM messages_v2 WHERE uid = $uid AND mid = $mid")
                if (cursor.next()) {
                    val data = cursor.byteBufferValue(0)
                    if (data != null) {
                        val old = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false)
                        data.reuse()
                        val oldText = old?.message ?: ""
                        if (old != null && oldText != newText) {
                            val when_ = if (old.edit_date != 0) old.edit_date else old.date
                            CusStore.get(account).putEdit(uid, mid, when_, oldText)
                        }
                    }
                }
                cursor.dispose()
            } catch (e: Throwable) {
                FileLog.e(e)
            }
        }
    }

    private fun logStatus(account: Int, userId: Long, status: TLRPC.UserStatus?) {
        if (userId == UserConfig.getInstance(account).getClientUserId()) return
        when (status) {
            is TLRPC.TL_userStatusOnline -> CusStore.get(account).logOnline(userId, true)
            is TLRPC.TL_userStatusOffline -> CusStore.get(account).logOnline(userId, false)
            else -> {}
        }
    }

    private fun describe(msg: TLRPC.Message): String {
        val text = msg.message ?: ""
        val media = when (msg.media) {
            null, is TLRPC.TL_messageMediaEmpty -> null
            is TLRPC.TL_messageMediaPhoto -> "[фото]"
            is TLRPC.TL_messageMediaDocument -> "[файл]"
            is TLRPC.TL_messageMediaGeo -> "[место]"
            is TLRPC.TL_messageMediaContact -> "[контакт]"
            is TLRPC.TL_messageMediaPoll -> "[опрос]"
            else -> "[медиа]"
        }
        return when {
            media != null && text.isNotEmpty() -> "$media $text"
            media != null -> media
            else -> text
        }
    }
}
