package com.amritradhe.chat.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import com.amritradhe.chat.App
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

object Media {
    fun decode(c: Context, uri: Uri, max: Int): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val s = max.toFloat() / maxOf(info.size.width, info.size.height)
            if (s < 1) d.setTargetSize((info.size.width * s).toInt().coerceAtLeast(1), (info.size.height * s).toInt().coerceAtLeast(1))
        }

    fun jpeg(b: Bitmap, q: Int): ByteArray = ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, q, it) }.toByteArray()

    private fun tiny(b: Bitmap): String {
        val s = 32f / maxOf(b.width, b.height)
        val t = Bitmap.createScaledBitmap(b, (b.width * s).toInt().coerceAtLeast(1), (b.height * s).toInt().coerceAtLeast(1), true)
        return Base64.encodeToString(jpeg(t, 50), Base64.NO_WRAP)
    }

    /** Copy into app storage first, so retry works even if the gallery file disappears. */
    suspend fun send(app: App, chat: String, uri: Uri, album: String = ""): Unit = withContext(Dispatchers.IO) {
        val mime = app.contentResolver.getType(uri) ?: ""
        var name = "file"
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) name = it.getString(0) ?: name
        }
        val type = when { mime.startsWith("image/") && !mime.endsWith("gif") -> "image"; mime.startsWith("video/") -> "video"; else -> "file" }
        val id = app.engine.newId()
        val file = File(app.filesDir, "media/$id-" + name.replace('/', '_')).apply { parentFile!!.mkdirs() }
        var thumb = ""
        if (type == "image") {
            val bmp = decode(app, uri, 1600)
            file.writeBytes(jpeg(bmp, 82)); thumb = tiny(bmp)
        } else {
            app.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
            if (type == "video") runCatching {
                val r = MediaMetadataRetriever()
                r.setDataSource(file.path); r.frameAtTime?.let { thumb = tiny(it) }; r.release()
            }
        }
        if (file.length() == 0L) return@withContext
        if (chat == Chats.PEER && file.length() > Transfer.MAX) {
            file.delete()
            withContext(Dispatchers.Main) { android.widget.Toast.makeText(app, "1 GB se badi file nahi ja sakti", android.widget.Toast.LENGTH_LONG).show() }
            return@withContext
        }
        val local = chat == Chats.SAVED || chat == Chats.SELF
        val m = Message(id, chat, true, type, "", System.currentTimeMillis(), if (local) Status.READ else Status.PENDING,
            path = file.path, thumb = thumb, name = name, size = file.length(), album = album, progress = if (local) 100 else 0)
        app.db.dao().insert(m)
        if (chat == Chats.PEER) { app.engine.envelope(app.engine.msgData(m), id); Transfer.start(app, id) }
    }

    suspend fun sendVoice(app: App, chat: String, file: File): Unit = withContext(Dispatchers.IO) {
        if (file.length() == 0L) return@withContext
        val local = chat == Chats.SAVED || chat == Chats.SELF
        val m = Message(app.engine.newId(), chat, true, "audio", "", System.currentTimeMillis(), if (local) Status.READ else Status.PENDING,
            path = file.path, name = file.name, size = file.length(), progress = if (local) 100 else 0)
        app.db.dao().insert(m)
        if (chat == Chats.PEER) { app.engine.envelope(app.engine.msgData(m), m.id); Transfer.start(app, m.id) }
    }

    fun saveToDownloads(c: Context, path: String, name: String) {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Chat")
        }
        val uri = c.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
        c.contentResolver.openOutputStream(uri)!!.use { out -> File(path).inputStream().use { it.copyTo(out) } }
    }
}
