package com.amritradhe.chat.data

import android.content.Context
import androidx.work.*
import com.amritradhe.chat.App
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit

/**
 * 5 MB chunks through the Supabase bucket, each deleted once the other phone has saved it. At most 50 MB sits there.
 * pair/xfer/{id}: up = chunks uploaded, got = chunks the receiver saved. Both sides resume from these.
 */
class Transfer(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        val app = applicationContext as App
        val dao = app.db.dao()
        val id = inputData.getString("id")!!
        val m = dao.get(id) ?: return Result.success()
        app.engine.start()
        return try {
            val node = app.engine.pair.child("xfer/$id")
            val total = ((m.size + CHUNK - 1) / CHUNK).toInt()
            var idle = 0
            while (true) {
                val s = node.get().await()
                val up = s.child("up").value?.toString()?.toInt() ?: 0
                val got = s.child("got").value?.toString()?.toInt() ?: 0
                val done = if (m.mine) up else got
                dao.setProgress(id, done * 100 / total)
                if (done >= total) break
                val ready = if (m.mine) up - got < WINDOW else up > got
                if (!ready) {
                    if (++idle > 60) return Result.retry()      // peer is away: come back later
                    delay(2000); continue
                }
                idle = 0
                val part = "$id/$done"
                if (m.mine) {
                    val buf = ByteArray(minOf(CHUNK.toLong(), m.size - done.toLong() * CHUNK).toInt())
                    RandomAccessFile(m.path, "r").use { it.seek(done.toLong() * CHUNK); it.readFully(buf) }
                    Api.upload(part, buf)
                    node.child("up").setValue(done + 1).await()
                } else {
                    val bytes = Api.download(part)
                    val file = File(app.filesDir, "media/$id-" + m.name.replace('/', '_'))
                    file.parentFile!!.mkdirs()
                    RandomAccessFile(file, "rw").use { it.seek(done.toLong() * CHUNK); it.write(bytes); it.fd.sync() }
                    if (done + 1 == total) dao.get(id)?.let { dao.update(it.copy(path = file.path)) }
                    // saved on this phone: only now is the server copy removed
                    node.child("got").setValue(done + 1).await()
                    runCatching { Api.remove(part) }
                }
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpError) {
            if (e.code == 400 || e.code == 401 || e.code == 403) {      // bucket policy or key problem
                if (m.mine) dao.setStatus(id, Status.FAILED)
                Result.failure()
            } else Result.retry()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val CHUNK = 5 * 1024 * 1024
        const val MAX = 1024L * 1024 * 1024
        const val WINDOW = 10
        /** restart a waiting transfer now (skips the backoff), leave a running one alone */
        suspend fun resume(c: Context, id: String) {
            val infos = WorkManager.getInstance(c).getWorkInfosForUniqueWorkFlow("xfer-$id").first()
            if (infos.none { it.state == WorkInfo.State.RUNNING }) start(c, id)
        }

        fun start(c: Context, id: String) = WorkManager.getInstance(c).enqueueUniqueWork(
            "xfer-$id", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<Transfer>().setInputData(workDataOf("id" to id))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.LINEAR, 20, TimeUnit.SECONDS).build()
        )
    }
}
