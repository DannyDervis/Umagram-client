package com.cusclient

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.DispatchQueue
import org.telegram.messenger.FileLog
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.UserConfig
import java.util.concurrent.ConcurrentHashMap

/**
 * Своя база на аккаунт: filesDir/cusclient_<n>.db (не чистится вместе с кэшем Telegram).
 * Ключ сообщения везде: uid (id диалога) + mid.
 */
class CusStore private constructor(val account: Int) {

    data class Deleted(val uid: Long, val mid: Int, val date: Int, val deletedAt: Long, val fromId: Long, val text: String)
    data class Edit(val editDate: Int, val text: String)
    data class OnlineMark(val ts: Long, val online: Boolean)

    companion object {
        private val stores = arrayOfNulls<CusStore>(UserConfig.MAX_ACCOUNT_COUNT)
        private const val ONLINE_KEEP_MS = 14L * 24 * 60 * 60 * 1000

        @JvmStatic
        fun get(account: Int): CusStore {
            stores[account]?.let { return it }
            synchronized(stores) {
                return stores[account] ?: CusStore(account).also { stores[account] = it }
            }
        }

        @JvmStatic
        fun key(uid: Long, mid: Int) = "$uid:$mid"
    }

    val queue = DispatchQueue("cusStore$account")

    private val deletedKeys: MutableSet<String> = ConcurrentHashMap.newKeySet()
    /** Прошлые тексты сообщений, от старого к новому. */
    private val editTexts = ConcurrentHashMap<String, List<String>>()
    private val lastOnline = ConcurrentHashMap<Long, Boolean>()

    private val helper = object : SQLiteOpenHelper(ApplicationLoader.applicationContext, "cusclient_$account.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE deleted(uid INTEGER, mid INTEGER, date INTEGER, deleted_at INTEGER, from_id INTEGER, text TEXT, PRIMARY KEY(uid, mid))")
            db.execSQL("CREATE TABLE edits(uid INTEGER, mid INTEGER, edit_date INTEGER, text TEXT, saved_at INTEGER)")
            db.execSQL("CREATE INDEX edits_key ON edits(uid, mid)")
            db.execSQL("CREATE TABLE online(user_id INTEGER, ts INTEGER, online INTEGER)")
            db.execSQL("CREATE INDEX online_user ON online(user_id, ts)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    }

    private val db: SQLiteDatabase? by lazy {
        try {
            helper.writableDatabase
        } catch (e: Throwable) {
            FileLog.e(e); null
        }
    }

    init {
        queue.postRunnable {
            val d = db ?: return@postRunnable
            try {
                d.rawQuery("SELECT uid, mid FROM deleted", null).use { c ->
                    while (c.moveToNext()) deletedKeys.add(key(c.getLong(0), c.getInt(1)))
                }
                d.rawQuery("SELECT uid, mid, text FROM edits ORDER BY saved_at", null).use { c ->
                    while (c.moveToNext()) addEditText(key(c.getLong(0), c.getInt(1)), c.getString(2) ?: "")
                }
                d.delete("online", "ts < ?", arrayOf((System.currentTimeMillis() - ONLINE_KEEP_MS).toString()))
            } catch (e: Throwable) {
                FileLog.e(e)
            }
        }
    }

    fun isDeleted(uid: Long, mid: Int) = deletedKeys.contains(key(uid, mid))
    fun hasEdits(uid: Long, mid: Int) = editTexts.containsKey(key(uid, mid))
    fun editTexts(uid: Long, mid: Int): List<String> = editTexts[key(uid, mid)] ?: emptyList()

    private fun addEditText(key: String, text: String) = synchronized(editTexts) {
        editTexts[key] = (editTexts[key] ?: emptyList()) + text
    }

    /** Открытый чат перерисует эти сообщения. */
    private fun notifyMarked(uid: Long, mids: ArrayList<Int>, delay: Long = 0) = AndroidUtilities.runOnUIThread({
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.cusMessagesMarked, uid, mids)
    }, delay)
    fun hasAnyDeleted() = deletedKeys.isNotEmpty()

    fun putDeleted(rows: List<Deleted>) {
        if (rows.isEmpty()) return
        rows.forEach { deletedKeys.add(key(it.uid, it.mid)) }
        rows.groupBy { it.uid }.forEach { (uid, list) -> notifyMarked(uid, list.mapTo(ArrayList()) { it.mid }) }
        queue.postRunnable {
            val d = db ?: return@postRunnable
            try {
                d.beginTransaction()
                for (r in rows) {
                    val cv = ContentValues()
                    cv.put("uid", r.uid); cv.put("mid", r.mid); cv.put("date", r.date)
                    cv.put("deleted_at", r.deletedAt); cv.put("from_id", r.fromId); cv.put("text", r.text)
                    d.insertWithOnConflict("deleted", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
                }
                d.setTransactionSuccessful()
            } catch (e: Throwable) {
                FileLog.e(e)
            } finally {
                try { d.endTransaction() } catch (_: Throwable) {}
            }
        }
    }

    fun putEdit(uid: Long, mid: Int, editDate: Int, text: String) {
        addEditText(key(uid, mid), text)
        // второй раз — после того как Telegram подменит сообщение новой версией
        notifyMarked(uid, arrayListOf(mid))
        notifyMarked(uid, arrayListOf(mid), 800)
        queue.postRunnable {
            val d = db ?: return@postRunnable
            try {
                val cv = ContentValues()
                cv.put("uid", uid); cv.put("mid", mid); cv.put("edit_date", editDate)
                cv.put("text", text); cv.put("saved_at", System.currentTimeMillis())
                d.insert("edits", null, cv)
            } catch (e: Throwable) {
                FileLog.e(e)
            }
        }
    }

    fun logOnline(userId: Long, online: Boolean) {
        if (lastOnline.put(userId, online) == online) return
        queue.postRunnable {
            val d = db ?: return@postRunnable
            try {
                val cv = ContentValues()
                cv.put("user_id", userId); cv.put("ts", System.currentTimeMillis()); cv.put("online", if (online) 1 else 0)
                d.insert("online", null, cv)
            } catch (e: Throwable) {
                FileLog.e(e)
            }
        }
    }

    // ---------- чтение, ответ на UI-потоке ----------

    fun loadEdits(uid: Long, mid: Int, cb: (List<Edit>) -> Unit) = queue.postRunnable {
        val out = ArrayList<Edit>()
        try {
            db?.rawQuery("SELECT edit_date, text FROM edits WHERE uid = ? AND mid = ? ORDER BY saved_at", arrayOf(uid.toString(), mid.toString()))?.use { c ->
                while (c.moveToNext()) out.add(Edit(c.getInt(0), c.getString(1) ?: ""))
            }
        } catch (e: Throwable) {
            FileLog.e(e)
        }
        AndroidUtilities.runOnUIThread { cb(out) }
    }

    fun loadDeleted(limit: Int, cb: (List<Deleted>) -> Unit) = queue.postRunnable {
        val out = ArrayList<Deleted>()
        try {
            db?.rawQuery("SELECT uid, mid, date, deleted_at, from_id, text FROM deleted ORDER BY deleted_at DESC LIMIT $limit", null)?.use { c ->
                while (c.moveToNext()) out.add(Deleted(c.getLong(0), c.getInt(1), c.getInt(2), c.getLong(3), c.getLong(4), c.getString(5) ?: ""))
            }
        } catch (e: Throwable) {
            FileLog.e(e)
        }
        AndroidUtilities.runOnUIThread { cb(out) }
    }

    fun loadOnline(userId: Long, limit: Int, cb: (List<OnlineMark>) -> Unit) = queue.postRunnable {
        val out = ArrayList<OnlineMark>()
        try {
            db?.rawQuery("SELECT ts, online FROM online WHERE user_id = ? ORDER BY ts DESC LIMIT $limit", arrayOf(userId.toString()))?.use { c ->
                while (c.moveToNext()) out.add(OnlineMark(c.getLong(0), c.getInt(1) == 1))
            }
        } catch (e: Throwable) {
            FileLog.e(e)
        }
        AndroidUtilities.runOnUIThread { cb(out) }
    }

    fun clearDeleted(cb: () -> Unit) = queue.postRunnable {
        try {
            db?.delete("deleted", null, null)
        } catch (e: Throwable) {
            FileLog.e(e)
        }
        deletedKeys.clear()
        AndroidUtilities.runOnUIThread { cb() }
    }
}
