package com.amritradhe.chat.data

import android.content.Context
import com.amritradhe.chat.App
import com.amritradhe.chat.BuildConfig
import com.google.firebase.database.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class Presence(val online: Boolean = false, val lastSeen: Long = 0, val typing: Boolean = false)

class Engine(private val app: App) {
    private val dao get() = app.db.dao()
    private val prefs = app.getSharedPreferences("chat", Context.MODE_PRIVATE)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> android.util.Log.e("Chat", "engine", e) })

    var me: String get() = prefs.getString("me", "")!!; set(v) = prefs.edit().putString("me", v).apply()
    val peerName get() = if (me == "Amrit") "Radhe" else "Amrit"
    /** bumped whenever a setting changes so the UI redraws */
    val version = MutableStateFlow(0)
    fun pref(k: String, def: String = "") = prefs.getString(k, def)!!
    fun setPref(k: String, v: String) { prefs.edit().putString(k, v).apply(); version.value++ }

    val presence = MutableStateFlow(Presence())
    @Volatile var foreground = false
    @Volatile var openChat = ""
    private var started = false
    private val ref by lazy { FirebaseDatabase.getInstance(BuildConfig.DB_URL).reference.child(BuildConfig.ROOM) }
    private val mine get() = ref.child("users").child(me)
    private val theirs get() = ref.child("users").child(peerName)
    val pair get() = ref.child("pair")
    private val transport: Transport by lazy { FirebaseTransport(theirs.child("inbox")) }
    private val inFlight = ConcurrentHashMap.newKeySet<String>()
    private val flushLock = Mutex()
    private val ingestLock = Mutex()
    private val tgLock = Mutex()
    private val root by lazy { FirebaseDatabase.getInstance(BuildConfig.DB_URL).reference }
    private var offset = 0L
    private var peerAt = 0L
    private var peerOn = false
    private var peerTyping = 0L
    private var lastStamp = 0L

    @Synchronized fun newId(): String {
        lastStamp = maxOf(System.currentTimeMillis() + offset, lastStamp + 1, prefs.getLong("stamp", 0) + 1)
        prefs.edit().putLong("stamp", lastStamp).apply()
        return "%012x-%s".format(lastStamp, UUID.randomUUID().toString().take(8))
    }

    fun login(who: String) { me = who; start() }

    // ---------------- sending ----------------
    suspend fun envelope(data: Map<String, Any>, msgId: String = "") {
        dao.put(Out(newId(), JSONObject(data).toString(), msgId))
        flush()
    }

    fun msgData(m: Message): Map<String, Any> = mapOf(
        "k" to "msg", "id" to m.id, "ty" to m.type, "b" to m.body, "t" to m.time, "r" to m.replyTo,
        "th" to m.thumb, "nm" to m.name, "sz" to m.size, "al" to m.album
    )

    suspend fun send(chat: String, type: String, body: String, replyTo: String = "") {
        if (body.isBlank() || body.length > 4000 && type != "doodle") return
        val local = chat == Chats.SAVED || chat == Chats.SELF
        val m = Message(newId(), chat, true, type, body, System.currentTimeMillis(), if (local) Status.READ else Status.PENDING, replyTo)
        dao.insert(m)
        when (chat) {
            Chats.PEER -> { envelope(msgData(m), m.id); touch() }
            Chats.TG -> flush()
        }
    }

    suspend fun retry(m: Message) {
        dao.setStatus(m.id, if (m.chat == Chats.PEER && dao.queued(m.id) == 0) Status.SENT else Status.PENDING)
        dao.setFailed(m.id, false)
        if (m.type in MEDIA) Transfer.start(app, m.id)
        flush()
    }

    suspend fun flush(): Unit = flushLock.withLock {
        if (me.isEmpty()) return@withLock
        for (o in dao.outbox()) {
            if (!inFlight.add(o.id)) continue
            val json = JSONObject(o.json)
            val data = json.keys().asSequence().associateWith { json.get(it) }
            transport.send(o.id, data) { error ->
                inFlight.remove(o.id)
                scope.launch {
                    if (error == null) {
                        dao.sent(o.id)
                        if (o.msgId.isNotEmpty()) {
                            dao.upgrade(o.msgId, Status.SENT)
                            pref("peerRead").takeIf { it.isNotEmpty() }?.let { dao.readUpTo(it) }
                        }
                    } else if (error.message.orEmpty().contains("permission", true) && o.msgId.isNotEmpty()) {
                        dao.setFailed(o.msgId, true); dao.setStatus(o.msgId, Status.FAILED)
                    }
                }
            }
        }
        scope.launch { flushTelegram() }   // own lock, so a slow bot never delays normal messages
    }

    private suspend fun flushTelegram(): Unit = tgLock.withLock {
        if (BuildConfig.TG_TOKEN.isEmpty()) return@withLock
        for (m in dao.pendingTg()) {
            try {
                val chatId = pair.child("tgchat").get().await().value?.toString() ?: break   // send /start to the bot first
                Api.telegram("sendMessage", JSONObject().put("chat_id", chatId).put("text", "$me: ${m.body}"))
                dao.upgrade(m.id, Status.SENT)
                theirs.child("inbox").child(m.id).setValue(mapOf("k" to "tg", "b" to "$me: ${m.body}", "t" to m.time))
            }
            catch (e: HttpError) { if (e.code in 400..499) dao.setStatus(m.id, Status.FAILED) }
            catch (e: Exception) { if (e is CancellationException) throw e }
        }
    }

    /** Only Amrit's phone reads the bot (two readers would clash), then copies to both. */
    private suspend fun pollTelegram() {
        while (true) {
            try {
                val res = Api.telegram("getUpdates", JSONObject().put("timeout", 50).put("offset", pref("tgOffset", "0").toLong()))
                val list = res.getJSONArray("result")
                for (i in 0 until list.length()) {
                    val u = list.getJSONObject(i)
                    val m = u.optJSONObject("message")
                    val text = m?.optString("text").orEmpty()
                    if (m != null && text.isNotEmpty()) {
                        val from = m.getJSONObject("chat").get("id").toString()
                        val saved = pair.child("tgchat").get().await().value?.toString()
                        if (saved == null) pair.child("tgchat").setValue(from)   // first chat that writes owns the bot
                        if (saved == null || saved == from) {
                            val id = newId()
                            val value = mapOf("k" to "tg", "b" to text.take(4000), "t" to m.getLong("date") * 1000)
                            ref.updateChildren(mapOf<String, Any>("users/Amrit/inbox/$id" to value, "users/Radhe/inbox/$id" to value)).await()
                        }
                    }
                    setPref("tgOffset", (u.getLong("update_id") + 1).toString())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                delay(10_000)
            }
        }
    }

    // ---------------- actions on messages ----------------
    suspend fun react(m: Message, emoji: String) {
        val e = if (m.myReact == emoji) "" else emoji
        dao.update(m.copy(myReact = e))
        if (m.chat == Chats.PEER) envelope(mapOf("k" to "react", "ref" to m.id, "b" to e))
    }

    suspend fun delete(m: Message, everyone: Boolean) {
        if (m.path.isNotEmpty()) File(m.path).delete()
        dao.delete(m.id)
        dao.setFailed(m.id, true)   // never send a message the user removed
        if (everyone && m.chat == Chats.PEER && m.mine) envelope(mapOf("k" to "del", "ref" to m.id))
    }

    suspend fun setNickname(name: String) {
        setPref("peerNick", name)
        system("You changed $peerName's nickname to \"$name\"")
        envelope(mapOf("k" to "nick", "b" to name))
    }

    suspend fun sendAvatar(jpegBase64: String) = envelope(mapOf("k" to "avatar", "b" to jpegBase64))

    private suspend fun system(text: String, id: String = newId()) {
        dao.insert(Message(id, Chats.PEER, false, "system", text, System.currentTimeMillis(), Status.READ))
    }

    // ---------------- receiving ----------------
    private suspend fun ingest(s: DataSnapshot): Unit = ingestLock.withLock {
        val key = s.key ?: return@withLock
        fun str(n: String) = s.child(n).value?.toString() ?: ""
        fun num(n: String) = (s.child(n).value as? Number)?.toLong() ?: 0L
        val changes = hashMapOf<String, Any?>("users/$me/inbox/$key" to null)
        when (str("k")) {
            "msg" -> {
                val type = str("ty"); val id = str("id")
                val media = type in MEDIA
                val m = Message(id, Chats.PEER, false, type, str("b"), num("t"), Status.DELIVERED, str("r"),
                    thumb = str("th"), name = str("nm"), size = num("sz"), album = str("al"), progress = if (media) 0 else 100)
                if (dao.insert(m) != -1L) {
                    if (media) Transfer.start(app, id)
                    notifyUser(Chats.PEER, pref("peerNick", peerName), m)
                }
                changes["users/$peerName/acks/$id"] = true   // ack only after the DB commit above
            }
            "tg" -> {
                val m = Message(key, Chats.TG, false, "text", str("b"), num("t"), Status.DELIVERED)
                if (dao.insert(m) != -1L) notifyUser(Chats.TG, "Telegram", m)
            }
            "react" -> dao.get(str("ref"))?.let { dao.update(it.copy(peerReact = str("b"))) }
            "del" -> dao.get(str("ref"))?.let { if (it.path.isNotEmpty()) File(it.path).delete(); dao.delete(it.id) }
            "nick" -> { setPref("myNick", str("b")); system("$peerName changed your nickname to \"${str("b")}\"", key) }
            "avatar" -> {
                val f = File(app.filesDir, "media/peer_${key}.jpg").apply { parentFile!!.mkdirs() }
                f.writeBytes(android.util.Base64.decode(str("b"), android.util.Base64.DEFAULT))
                setPref("peerAvatar", f.path)
            }
        }
        ref.updateChildren(changes)
    }

    private fun notifyUser(chat: String, title: String, m: Message) {
        if (foreground && openChat == chat) return
        if (pref("mute_$chat") == "1") return
        Notify.show(app, chat, title, if (m.type == "text") m.body else m.type.replaceFirstChar { it.uppercase() })
    }

    // ---------------- presence, read ----------------
    fun setMute(chat: String, mute: Boolean) = setPref("mute_$chat", if (mute) "1" else "")

    fun touch() {
        if (me.isEmpty() || !foreground) return
        pair.child("presence/$me").setValue(mapOf("on" to true, "at" to ServerValue.TIMESTAMP, "ty" to 0))
    }

    private var lastTyped = 0L
    fun typing() {
        val now = System.currentTimeMillis()
        if (now - lastTyped < 2500) return
        lastTyped = now
        pair.child("presence/$me/ty").setValue(ServerValue.TIMESTAMP)
    }

    fun onForeground(on: Boolean) {
        foreground = on
        if (!started) return
        if (on) { touch(); scope.launch { flush(); resumeTransfers() } }
        else pair.child("presence/$me").setValue(mapOf("on" to false, "at" to ServerValue.TIMESTAMP, "ty" to 0))
    }

    suspend fun markRead(chat: String, id: String) {
        val key = "read_$chat"
        if (id <= pref(key)) return
        setPref(key, id)
        if (chat == Chats.PEER) theirs.child("read").setValue(id)
    }

    private fun refreshPresence() {
        val now = System.currentTimeMillis() + offset
        presence.value = Presence(peerOn && now - peerAt < 60_000, peerAt, now - peerTyping < 4000)
    }

    private suspend fun resumeTransfers() = dao.unfinished().forEach { Transfer.resume(app, it) }

    // ---------------- listeners ----------------
    @Synchronized fun start() {
        if (started || me.isEmpty()) return
        started = true
        val incoming = Channel<DataSnapshot>(Channel.UNLIMITED)
        scope.launch { for (s in incoming) runCatching { ingest(s) }.onFailure { android.util.Log.e("Chat", "ingest", it) } }
        mine.child("inbox").orderByKey().addChildEventListener(added { incoming.trySend(it) })
        mine.child("acks").addChildEventListener(added { s -> scope.launch { dao.upgrade(s.key!!, Status.DELIVERED); s.ref.removeValue() } })
        mine.child("read").addValueEventListener(value { s ->
            val id = s.value?.toString() ?: return@value
            setPref("peerRead", id); scope.launch { dao.readUpTo(id) }
        })
        root.child(".info/serverTimeOffset").addValueEventListener(value { offset = (it.value as? Number)?.toLong() ?: 0 })
        root.child(".info/connected").addValueEventListener(value { s ->
            if (s.value != true) return@value
            pair.child("presence/$me").onDisconnect().setValue(mapOf("on" to false, "at" to ServerValue.TIMESTAMP, "ty" to 0))
            touch()
            pref("read_${Chats.PEER}").takeIf { it.isNotEmpty() }?.let { theirs.child("read").setValue(it) }
            scope.launch { flush() }
        })
        pair.child("presence/$peerName").addValueEventListener(value { s ->
            peerOn = s.child("on").value == true
            peerAt = (s.child("at").value as? Number)?.toLong() ?: 0
            peerTyping = (s.child("ty").value as? Number)?.toLong() ?: 0
            refreshPresence()
        })
        scope.launch { var n = 0; while (true) { delay(2000); refreshPresence(); if (++n % 10 == 0) touch() } }
        scope.launch { resumeTransfers() }
        if (me == "Amrit" && BuildConfig.TG_TOKEN.isNotEmpty()) scope.launch { pollTelegram() }
        scope.launch(Dispatchers.Main) { app.calls.listen() }
    }

    /** Used by push and background work when the app was closed. */
    suspend fun sync() {
        if (me.isEmpty()) return
        start()
        mine.child("inbox").get().await().children.forEach { ingest(it) }
        flush()
        while (dao.outbox().isNotEmpty()) delay(500)
    }

    private fun added(f: (DataSnapshot) -> Unit) = object : ChildEventListener {
        override fun onChildAdded(s: DataSnapshot, p: String?) = f(s)
        override fun onChildChanged(s: DataSnapshot, p: String?) {}
        override fun onChildRemoved(s: DataSnapshot) {}
        override fun onChildMoved(s: DataSnapshot, p: String?) {}
        override fun onCancelled(e: DatabaseError) { android.util.Log.e("Chat", e.message) }
    }
    private fun value(f: (DataSnapshot) -> Unit) = object : ValueEventListener {
        override fun onDataChange(s: DataSnapshot) = f(s)
        override fun onCancelled(e: DatabaseError) { android.util.Log.e("Chat", e.message) }
    }

    companion object { val MEDIA = setOf("image", "video", "file", "audio") }
}
