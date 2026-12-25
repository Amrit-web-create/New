package com.amritradhe.chat.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.amritradhe.chat.App
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** One zip with chats and media; share it to MEGA, restore it from any file picker. */
object Backup {
    suspend fun share(app: App, screen: Context) {
        val file = withContext(Dispatchers.IO) {
            val out = File(app.cacheDir, "chat-backup.zip")
            ZipOutputStream(out.outputStream()).use { zip ->
                val list = JSONArray()
                app.db.dao().all().forEach { m ->
                    val f = File(m.path)
                    val has = m.path.isNotEmpty() && f.exists()
                    list.put(JSONObject().put("id", m.id).put("chat", m.chat).put("mine", m.mine).put("type", m.type).put("body", m.body)
                        .put("time", m.time).put("status", m.status).put("reply", m.replyTo).put("my", m.myReact).put("peer", m.peerReact)
                        .put("thumb", m.thumb).put("name", m.name).put("size", m.size).put("album", m.album).put("file", if (has) f.name else ""))
                    if (has) { zip.putNextEntry(ZipEntry("media/" + f.name)); f.inputStream().use { it.copyTo(zip) }; zip.closeEntry() }
                }
                zip.putNextEntry(ZipEntry("messages.json")); zip.write(list.toString().toByteArray()); zip.closeEntry()
            }
            out
        }
        val uri = FileProvider.getUriForFile(app, "com.amritradhe.chat.files", file)
        val send = Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        screen.startActivity(Intent.createChooser(send, "Backup (MEGA choose karo)"))
    }

    suspend fun restore(app: App, uri: Uri): Unit = withContext(Dispatchers.IO) {
        val media = File(app.filesDir, "media").apply { mkdirs() }
        var json = ""
        ZipInputStream(app.contentResolver.openInputStream(uri)!!).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.name == "messages.json") json = zip.readBytes().decodeToString()
                else if (e.name.startsWith("media/")) File(media, File(e.name).name).outputStream().use { zip.copyTo(it) }
            }
        }
        if (json.isEmpty()) return@withContext
        val list = JSONArray(json)
        for (i in 0 until list.length()) {
            val o = list.getJSONObject(i)
            val f = o.optString("file")
            app.db.dao().insert(Message(o.getString("id"), o.getString("chat"), o.getBoolean("mine"), o.getString("type"), o.getString("body"),
                o.getLong("time"), o.getInt("status"), o.optString("reply"), o.optString("my"), o.optString("peer"),
                if (f.isEmpty()) "" else File(media, File(f).name).path, o.optString("thumb"), o.optString("name"), o.optLong("size"), o.optString("album")))
        }
    }
}
