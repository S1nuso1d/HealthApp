package com.example.healtapp.data.healthconnect

import android.content.Context
import android.util.AtomicFile
import com.example.healtapp.core.security.SecureText
import com.google.gson.Gson
import java.io.File
import java.time.Instant

/** One bounded, encrypted in-flight page per owner/type. Never persist an unsealed fallback. */
internal class HealthConnectSyncStateStore(context: Context) {
    private val prefs = context.getSharedPreferences("hc_sync_v2", Context.MODE_PRIVATE)
    private val dir = context.noBackupFilesDir
    private val gson = Gson()

    fun linked(owner: Int) = prefs.getInt("linked", -1) == owner
    fun link(owner: Int) = check(prefs.edit().putInt("linked", owner).commit())
    fun disconnect(owner: Int) {
        if (linked(owner)) check(prefs.edit().remove("linked").commit())
    }
    fun success(owner: Int) = prefs.getString("$owner.success", null)?.let(Instant::parse)
    fun complete(owner: Int) = check(prefs.edit().putString("$owner.success", Instant.now().toString()).commit())

    fun cursor(key: String) = prefs.getString(key, null)?.let {
        gson.fromJson(SecureText.decrypt(it), FeedCursor::class.java)
    }

    private fun sealed(value: Any) = SecureText.encrypt(gson.toJson(value)).also {
        check(it.startsWith("enc1:"))
    }

    fun save(key: String, cursor: FeedCursor) {
        check(prefs.edit().putString(key, sealed(cursor)).commit())
        file(key).delete()
    }

    private fun file(key: String) = AtomicFile(File(dir, "hc-$key.page"))
    fun pending(key: String): FeedPage? {
        val file = file(key)
        if (!file.baseFile.exists()) return null
        val plain = SecureText.decrypt(file.readFully().toString(Charsets.UTF_8))
        check(plain.isNotEmpty())
        return checkNotNull(gson.fromJson(plain, FeedPage::class.java))
    }

    fun stage(key: String, page: FeedPage) {
        val bytes = sealed(page).toByteArray()
        val file = file(key)
        val out = file.startWrite()
        try {
            out.write(bytes)
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }

    fun forget(owner: Int) {
        disconnect(owner)
        val editor = prefs.edit().remove("$owner.success")
        HealthConnectMapping.types.values.forEach { name ->
            editor.remove("$owner.$name")
            file("$owner.$name").delete()
        }
        check(editor.commit())
    }
}
