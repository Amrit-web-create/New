package com.amritradhe.chat.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

object Status { const val FAILED = 0; const val PENDING = 1; const val SENT = 2; const val DELIVERED = 3; const val READ = 4 }
object Chats { const val PEER = "peer"; const val SAVED = "saved"; const val SELF = "self"; const val TG = "tg" }

/** type: text, gift, image, video, file, location, doodle, system */
@Entity(tableName = "messages", indices = [Index("chat", "id")])
data class Message(
    @PrimaryKey val id: String, val chat: String, val mine: Boolean, val type: String, val body: String,
    val time: Long, val status: Int,
    val replyTo: String = "", val myReact: String = "", val peerReact: String = "",
    val path: String = "", val thumb: String = "", val name: String = "", val size: Long = 0,
    val album: String = "", val progress: Int = 100
)

@Entity(tableName = "outbox")
data class Out(@PrimaryKey val id: String, val json: String, val msgId: String = "", val failed: Boolean = false)

@Dao
interface ChatDao {
    @Query("SELECT * FROM messages WHERE chat = :chat ORDER BY id DESC LIMIT :limit") fun observe(chat: String, limit: Int): Flow<List<Message>>
    @Query("SELECT * FROM messages WHERE id IN (SELECT MAX(id) FROM messages GROUP BY chat)") fun lastPerChat(): Flow<List<Message>>
    @Query("SELECT COUNT(*) FROM messages WHERE chat = :chat AND mine = 0 AND type != 'system' AND id > :after") suspend fun unread(chat: String, after: String): Int
    @Query("SELECT id FROM messages WHERE chat = 'peer' AND progress < 100 AND status > 0") suspend fun unfinished(): List<String>
    @Query("SELECT * FROM messages ORDER BY id") suspend fun all(): List<Message>
    @Query("SELECT * FROM messages WHERE id = :id") suspend fun get(id: String): Message?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(m: Message): Long
    @Update suspend fun update(m: Message)
    @Query("DELETE FROM messages WHERE id = :id") suspend fun delete(id: String)
    @Query("UPDATE messages SET status = :s WHERE id = :id AND mine = 1 AND status < :s") suspend fun upgrade(id: String, s: Int)
    @Query("UPDATE messages SET status = :s WHERE id = :id") suspend fun setStatus(id: String, s: Int)
    @Query("UPDATE messages SET progress = :p WHERE id = :id") suspend fun setProgress(id: String, p: Int)
    @Query("UPDATE messages SET status = 4 WHERE chat = 'peer' AND mine = 1 AND id <= :upTo AND status IN (2, 3)") suspend fun readUpTo(upTo: String)
    @Query("SELECT * FROM messages WHERE chat = 'tg' AND mine = 1 AND status = 1 ORDER BY id") suspend fun pendingTg(): List<Message>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(o: Out)
    @Query("SELECT * FROM outbox WHERE failed = 0 ORDER BY id") suspend fun outbox(): List<Out>
    @Query("SELECT COUNT(*) FROM outbox WHERE msgId = :msgId") suspend fun queued(msgId: String): Int
    @Query("DELETE FROM outbox WHERE id = :id") suspend fun sent(id: String)
    @Query("UPDATE outbox SET failed = :f WHERE msgId = :msgId") suspend fun setFailed(msgId: String, f: Boolean)
}

@Database(entities = [Message::class, Out::class], version = 1, exportSchema = false)
abstract class Db : RoomDatabase() { abstract fun dao(): ChatDao }
