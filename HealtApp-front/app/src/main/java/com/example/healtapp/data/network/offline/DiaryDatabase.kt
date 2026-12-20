package com.example.healtapp.data.network.offline

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.healtapp.core.security.SecureText
import com.google.gson.Gson
import com.google.gson.JsonObject

internal data class DiaryRecord(val slot: Int, val diary: String, val row: DiaryRow) {
    val id get() = row.serverId ?: -slot
}

internal class DiaryDatabase(
    context: Context,
    private val gson: Gson,
    name: String = "diaries.db",
    private val encrypt: (String) -> String = SecureText::encrypt,
    private val decrypt: (String) -> String = SecureText::decrypt,
) : SQLiteOpenHelper(context, name, null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE entry(
                slot INTEGER PRIMARY KEY AUTOINCREMENT, owner INTEGER NOT NULL,
                diary TEXT NOT NULL, remote INTEGER, state INTEGER NOT NULL DEFAULT 0,
                payload TEXT NOT NULL DEFAULT '', UNIQUE(owner, diary, remote))"""
        )
        db.execSQL("CREATE INDEX queue ON entry(owner, state)")
        db.execSQL("CREATE TABLE snapshot(owner INTEGER, diary TEXT, PRIMARY KEY(owner, diary))")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) =
        error("Unsupported diary schema")

    private fun <T> transaction(block: SQLiteDatabase.() -> T): T = with(writableDatabase) {
        beginTransaction()
        try {
            block().also { setTransactionSuccessful() }
        } finally {
            endTransaction()
        }
    }

    private fun SQLiteDatabase.records(owner: Int, where: String, vararg args: String, firstOnly: Boolean = false): List<DiaryRecord> {
        val result = mutableListOf<DiaryRecord>()
        val limit = if (firstOnly) " LIMIT 1" else ""
        rawQuery("SELECT slot,diary,payload FROM entry WHERE owner=? AND $where ORDER BY slot$limit",
            arrayOf(owner.toString(), *args)).use { cursor ->
            while (cursor.moveToNext()) {
                val slot = cursor.getInt(0)
                val diary = cursor.getString(1)
                val sealed = cursor.getString(2)
                check(sealed.startsWith("enc1:"))
                val plain = decrypt(sealed)
                val prefix = "$owner/$diary/$slot/"
                check(plain.startsWith(prefix))
                val row = gson.fromJson(plain.substring(prefix.length), DiaryRow::class.java)
                result += DiaryRecord(slot, diary, row)
            }
        }
        return result
    }

    private fun SQLiteDatabase.allocate(owner: Int, diary: String): Int {
        val slot = insertOrThrow("entry", null, ContentValues().apply {
            put("owner", owner)
            put("diary", diary)
        })
        check(slot in 1..Int.MAX_VALUE.toLong())
        return slot.toInt()
    }

    private fun SQLiteDatabase.save(owner: Int, diary: String, slot: Int, row: DiaryRow?) {
        val where = "owner=? AND diary=? AND slot=?"
        val args = arrayOf(owner.toString(), diary, slot.toString())
        if (row == null) {
            delete("entry", where, args)
            return
        }
        val payload = encrypt("$owner/$diary/$slot/" + gson.toJson(row))
        // SecureText can return its input if Keystore is unavailable. Roll back in that case.
        check(payload.startsWith("enc1:"))
        val values = ContentValues().apply {
            put("remote", row.serverId)
            put("state", when {
                row.conflict != null -> 2
                row.ready -> 1
                else -> 0
            })
            put("payload", payload)
        }
        check(update("entry", values, where, args) == 1)
    }

    fun stage(owner: Int, diary: String, id: Int?, body: JsonObject?): DiaryRecord? = transaction {
        val before = if (id == null) {
            requireNotNull(body)
            DiaryRecord(allocate(owner, diary), diary, DiaryRow())
        } else {
            require(id != 0 && id != Int.MIN_VALUE)
            val column = if (id < 0) "slot" else "remote"
            records(owner, "diary=? AND $column=?", diary, kotlin.math.abs(id).toString()).single()
        }
        if (diary == "hydration" && body != null && !body.has("record_time")) {
            body.add("record_time", requireNotNull(before.row.value?.get("record_time")))
        }
        val next = before.row.stage(body)
        save(owner, diary, before.slot, next)
        next?.let { before.copy(row = it) }
    }

    fun history(owner: Int, diary: String, remote: List<JsonObject>?): List<DiaryRecord>? = transaction {
        val local = records(owner, "diary=?", diary)
        if (remote == null) {
            val known = local.isNotEmpty() || rawQuery("SELECT 1 FROM snapshot WHERE owner=? AND diary=?",
                arrayOf(owner.toString(), diary)).use { it.moveToFirst() }
            return@transaction local.takeIf { known }
        }
        val result = local.filter { it.row.pending.isNotEmpty() }.toMutableList()
        val byId = local.associateBy { it.row.serverId }.toMutableMap()
        for (value in remote) {
            val id = value.get("id").asInt
            check(id > 0 && value.get("user_id").asInt == owner)
            val old = byId.remove(id)
            if (old != null && old.row.pending.isNotEmpty()) continue
            val row = DiaryRow(id, value.get("revision")?.asInt, value)
            val slot = old?.slot ?: allocate(owner, diary)
            if (old?.row != row) save(owner, diary, slot, row)
            result += DiaryRecord(slot, diary, row)
        }
        for (old in byId.values) {
            if (old.row.pending.isEmpty()) save(owner, diary, old.slot, null)
        }
        execSQL("INSERT OR IGNORE INTO snapshot VALUES(?,?)", arrayOf(owner, diary))
        result
    }

    fun next(owner: Int): DiaryRecord? = transaction {
        val record = records(owner, "state=1", firstOnly = true).firstOrNull()
            ?: return@transaction null
        val row = record.row.attempt()
        if (row != record.row) save(owner, record.diary, record.slot, row)
        record.copy(row = row)
    }

    fun finish(owner: Int, sent: DiaryRecord, response: JsonObject?, code: Int? = null) = transaction {
        val current = records(owner, "slot=?", sent.slot.toString()).singleOrNull() ?: return@transaction
        val key = sent.row.pending.first().key
        if (current.row.pending.firstOrNull()?.key != key) return@transaction
        val row = if (code != null) current.row.reject(key, code) else {
            if (response != null) {
                check(response.get("user_id").asInt == owner)
                // A history refresh may already have seen the newly created server row.
                if (sent.row.serverId == null) {
                    delete("entry", "owner=? AND diary=? AND remote=? AND state=0",
                        arrayOf(owner.toString(), sent.diary, response.get("id").asString))
                }
            }
            current.row.acknowledge(key, response)
        }
        save(owner, sent.diary, sent.slot, row)
    }

    fun status(owner: Int): DiarySyncStatus {
        var pending = 0
        var conflicts = 0
        readableDatabase.rawQuery("SELECT state,count(*) FROM entry WHERE owner=? AND state>0 GROUP BY state",
            arrayOf(owner.toString())).use {
            while (it.moveToNext()) {
                if (it.getInt(0) == 1) pending = it.getInt(1) else conflicts = it.getInt(1)
            }
        }
        return DiarySyncStatus(pending, conflicts)
    }

    fun conflicts(owner: Int) = readableDatabase.records(owner, "state=2").map {
        DiaryConflict(it.row.pending.first().key, it.diary, it.id, checkNotNull(it.row.conflict))
    }

    fun discard(owner: Int, key: String): Boolean = transaction {
        val entry = records(owner, "state=2").singleOrNull { it.row.pending.first().key == key }
            ?: return@transaction false
        save(owner, entry.diary, entry.slot, null)
        delete("snapshot", "owner=? AND diary=?", arrayOf(owner.toString(), entry.diary))
        true
    }

    fun clear(owner: Int) = transaction {
        delete("entry", "owner=?", arrayOf(owner.toString()))
        delete("snapshot", "owner=?", arrayOf(owner.toString()))
        Unit
    }
}
