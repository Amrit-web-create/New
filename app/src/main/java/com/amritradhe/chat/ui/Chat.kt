@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.amritradhe.chat.ui

import android.Manifest
import android.location.LocationManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import coil.compose.AsyncImage
import com.amritradhe.chat.App
import com.amritradhe.chat.data.*
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun ChatScreen(app: App, chat: String, version: Int, back: () -> Unit, profile: () -> Unit) {
    val engine = app.engine
    val look = LocalLook.current
    val c = LocalContext.current
    val scope = engine.scope   // work must survive leaving the screen
    val ui = rememberCoroutineScope()
    var limit by remember { mutableIntStateOf(100) }
    val all by remember(chat, limit) { app.db.dao().observe(chat, limit) }.collectAsState(emptyList())
    var search by remember { mutableStateOf<String?>(null) }
    // photos sent together share an album id and draw as one grid
    val rows = remember(all, search) {
        val out = mutableListOf<MutableList<Message>>()
        all.filter { search.isNullOrEmpty() || it.body.contains(search!!, true) || it.name.contains(search!!, true) }.forEach { m ->
            val prev = out.lastOrNull()?.first()
            if (prev != null && m.album.isNotEmpty() && prev.album == m.album && m.type == "image") out.last().add(m) else out.add(mutableListOf(m))
        }
        out
    }
    val presence by engine.presence.collectAsState()
    val list = rememberLazyListState()
    var text by remember(chat) { mutableStateOf(engine.pref("draft_$chat")) }
    var reply by remember { mutableStateOf<Message?>(null) }
    var menu by remember { mutableStateOf<Message?>(null) }
    var attach by remember { mutableStateOf(false) }
    var gift by remember { mutableStateOf(false) }
    var doodle by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<Message?>(null) }

    DisposableEffect(chat) { engine.openChat = chat; onDispose { engine.openChat = ""; engine.setPref("draft_$chat", text) } }

    // blue tick: only what is really on screen, only while the app is in front
    val state by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val firstVisible by remember { derivedStateOf { list.firstVisibleItemIndex } }
    LaunchedEffect(state, firstVisible, rows) {
        if (state.isAtLeast(Lifecycle.State.RESUMED))
            rows.drop(firstVisible).flatten().firstOrNull { !it.mine && it.type != "system" }?.let { engine.markRead(chat, it.id) }
    }
    LaunchedEffect(all.firstOrNull()?.id) { if (firstVisible < 3 || all.firstOrNull()?.mine == true) list.scrollToItem(0) }

    fun submit(type: String, body: String) {
        val to = reply?.id ?: ""
        scope.launch { engine.send(chat, type, body, to) }
        reply = null
    }
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        val album = if (uris.size > 1) engine.newId() else ""
        scope.launch { uris.forEach { runCatching { Media.send(app, chat, it, album) } } }
    }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        scope.launch { uris.forEach { runCatching { Media.send(app, chat, it) } } }
    }
    val location = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) try {
            val lm = c.getSystemService(LocationManager::class.java)
            val provider = if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER) && granted[Manifest.permission.ACCESS_FINE_LOCATION] == true)
                LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER
            fun use(l: android.location.Location?) { if (l != null) submit("location", "${l.latitude},${l.longitude}") }
            if (Build.VERSION.SDK_INT >= 30) lm.getCurrentLocation(provider, null, c.mainExecutor) { use(it) }
            else use(lm.getLastKnownLocation(provider))
        } catch (e: SecurityException) { android.util.Log.e("Chat", "location", e) }
    }

    val liveAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) {
            val until = System.currentTimeMillis() + 15 * 60_000
            ChatService.run(app, "live") { putExtra("until", until) }
            submit("live", until.toString())
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "back") }
            Avatar(title(app, chat), if (chat == Chats.PEER) engine.pref("peerAvatar") else "", 40.dp)
            Column(Modifier.weight(1f).padding(start = 10.dp).clickable(enabled = chat == Chats.PEER) { profile() }) {
                Text(title(app, chat), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                if (chat == Chats.PEER) Text(when {
                    presence.typing && presence.online -> "typing…"
                    presence.online -> "online"
                    presence.lastSeen > 0 -> "last seen ${day(presence.lastSeen)} at ${clock(presence.lastSeen)}"
                    else -> ""
                }, fontSize = 13.sp, color = if (presence.online) look.accent else Color.Gray)
            }
            if (chat == Chats.PEER) CallButtons(app)
            IconButton({ search = if (search == null) "" else null }) { Icon(Icons.Default.Search, "search") }
            val muted = remember(version) { engine.pref("mute_$chat") == "1" }
            IconButton({ engine.setMute(chat, !muted) }) { Icon(if (muted) Icons.Default.NotificationsOff else Icons.Default.Notifications, "mute") }
        }
        search?.let { q -> TextField(q, { search = it; limit = 100_000 }, Modifier.fillMaxWidth(), placeholder = { Text("Search messages") }, singleLine = true) }

        Box(Modifier.weight(1f).fillMaxWidth().background(look.wall)) {
            val wall = remember(version) { engine.pref("wall") }
            if (wall.isNotEmpty()) AsyncImage(File(wall), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            LazyColumn(Modifier.fillMaxSize(), list, reverseLayout = true, contentPadding = PaddingValues(8.dp)) {
                itemsIndexed(rows, key = { _, r -> r.first().id }) { i, group ->
                    val m = group.first()
                    Column(Modifier.fillMaxWidth().animateItem()) {
                        val older = rows.getOrNull(i + 1)?.first()
                        if (older == null || day(older.time) != day(m.time)) Chip(day(m.time))
                        if (m.type == "system") Chip(m.body) else Column(Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalAlignment = if (m.mine) Alignment.End else Alignment.Start) {
                            val bare = m.type == "text" && emojiCount(m.body) in 1..3 && m.replyTo.isEmpty()
                            Column(Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(14.dp))
                                .background(if (bare) Color.Transparent else if (m.status == Status.FAILED) Color(0xFFFFD6D6) else if (m.mine) look.mine else look.other)
                                .combinedClickable(onClick = {}, onLongClick = { menu = m }).padding(8.dp)) {
                                if (m.replyTo.isNotEmpty()) Text(preview(all.firstOrNull { it.id == m.replyTo }).ifEmpty { "Message" },
                                    Modifier.background(look.accent.copy(alpha = .15f), RoundedCornerShape(6.dp)).padding(6.dp), maxLines = 2, fontSize = 13.sp)
                                val open: (Message) -> Unit = { viewer = it }
                                val fetch: (Message) -> Unit = { if (!it.mine) Transfer.start(app, it.id) }
                                if (group.size > 1) {
                                    group.reversed().take(4).chunked(2).forEachIndexed { r, pair ->
                                        Row { pair.forEachIndexed { col, p ->
                                            Box(Modifier.padding(1.dp).size(128.dp).combinedClickable(onClick = { if (p.progress < 100) fetch(p) else open(p) }, onLongClick = { menu = p }), Alignment.Center) {
                                                Picture(p, Modifier.fillMaxSize())
                                                if (r == 1 && col == 1 && group.size > 4) Text("+${group.size - 4}", color = Color.White, fontSize = 28.sp)
                                            }
                                        } }
                                    }
                                } else if (m.type == "audio") Voice(m.path, m.progress) { fetch(m) }
                                else if (m.type == "live") LiveCard(app, m)
                                else Content(m, { open(m) }, { menu = m }, { fetch(m) })
                                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                                    Text(clock(m.time), fontSize = 11.sp, color = Color.Gray)
                                    if (m.mine && chat != Chats.SAVED && chat != Chats.SELF) { Spacer(Modifier.width(3.dp)); Ticks(group.minOf { it.status }) }
                                }
                            }
                            val reacts = m.myReact + m.peerReact
                            if (reacts.isNotEmpty()) Text(reacts, Modifier.background(look.other, RoundedCornerShape(12.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                            val failed = group.filter { it.status == Status.FAILED }
                            if (failed.isNotEmpty()) TextButton({ scope.launch { failed.forEach { engine.retry(it) } } }) { Text("Failed • Retry", color = Color.Red) }
                        }
                    }
                }
                if (all.size >= limit) item { TextButton({ limit += 100 }, Modifier.fillMaxWidth()) { Text("Load older") } }
            }
            if (firstVisible > 3) SmallFloatingActionButton({ ui.launch { list.animateScrollToItem(0) } }, Modifier.align(Alignment.BottomEnd).padding(10.dp)) {
                Icon(Icons.Default.KeyboardArrowDown, "latest")
            }
        }

        reply?.let { r -> Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Reply: " + preview(r), Modifier.weight(1f), maxLines = 1)
            IconButton({ reply = null }) { Icon(Icons.Default.Close, "cancel") }
        } }
        Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.Bottom) {
            TextField(text, { text = it.take(4000); if (chat == Chats.PEER) engine.typing() }, Modifier.weight(1f).clip(RoundedCornerShape(26.dp)),
                placeholder = { Text("Message") }, maxLines = 5,
                trailingIcon = { if (chat != Chats.TG) IconButton({ attach = true }) { Icon(Icons.Default.Add, "attach") } },
                colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
            Spacer(Modifier.width(6.dp))
            if (text.isBlank() && chat != Chats.TG) VoiceButton(app, look.accent) { f -> scope.launch { Media.sendVoice(app, chat, f) } }
            else FloatingActionButton({ if (text.isNotBlank()) { submit("text", text.trim()); text = "" } }, containerColor = look.accent) {
                Icon(Icons.AutoMirrored.Filled.Send, "send", tint = Color.White)
            }
        }
    }

    if (attach) ModalBottomSheet({ attach = false }) {
        listOf<Pair<String, () -> Unit>>(
            "🖼️  Photo & video" to { photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
            "📄  File / APK" to { files.launch(arrayOf("*/*")) },
            "📍  Location" to { location.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) },
            "📡  Live location (15 min)" to { if (chat == Chats.PEER) liveAsk.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) },
            "🎁  Gift message" to { gift = true },
            "✏️  Doodle" to { doodle = true }
        ).forEach { (label, action) -> SheetRow(label) { attach = false; action() } }
    }

    menu?.let { m -> ModalBottomSheet({ menu = null }) {
        val clipboard = LocalClipboardManager.current
        fun act(f: suspend () -> Unit) { menu = null; scope.launch { f() } }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
            listOf("❤️", "😂", "😮", "😢", "🙏", "👍").forEach { e -> Text(e, Modifier.clickable { act { engine.react(m, e) } }.padding(8.dp), fontSize = 28.sp) }
        }
        SheetRow("Reply") { reply = m; menu = null }
        if (m.body.isNotEmpty()) SheetRow("Copy") { clipboard.setText(AnnotatedString(m.body)); menu = null }
        if (m.type == "text" && chat != Chats.SAVED) SheetRow("Save to Saved") { act { engine.send(Chats.SAVED, "text", m.body) } }
        if (m.path.isNotEmpty() && m.progress == 100) SheetRow("Download") { act { Media.saveToDownloads(c, m.path, m.name) } }
        SheetRow("Delete for me") { act { engine.delete(m, false) } }
        if (m.mine && chat == Chats.PEER) SheetRow("Delete for everyone") { act { engine.delete(m, true) } }
    } }

    if (gift) {
        var g by remember { mutableStateOf("") }
        AlertDialog({ gift = false }, confirmButton = { TextButton({ if (g.isNotBlank()) submit("gift", g); gift = false }) { Text("Send") } },
            title = { Text("Gift message") }, text = { TextField(g, { g = it.take(500) }) })
    }
    if (doodle) DoodlePad({ doodle = false }) { submit("doodle", it); doodle = false }

    viewer?.let { start -> Dialog({ viewer = null }, DialogProperties(usePlatformDefaultWidth = false)) {
        val images = remember { all.filter { it.type == "image" && it.path.isNotEmpty() }.reversed() }
        val pager = rememberPagerState(images.indexOfFirst { it.id == start.id }.coerceAtLeast(0)) { images.size }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(pager) { AsyncImage(File(images[it].path), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            IconButton({ viewer = null }) { Icon(Icons.Default.Close, "close", tint = Color.White) }
            IconButton({ images.getOrNull(pager.currentPage)?.let { scope.launch { Media.saveToDownloads(c, it.path, it.name) } } },
                Modifier.align(Alignment.TopEnd)) { Icon(Icons.Default.Download, "download", tint = Color.White) }
        }
    } }
}

@Composable
private fun Chip(text: String) = Box(Modifier.fillMaxWidth().padding(6.dp), Alignment.Center) {
    Text(text, Modifier.background(LocalLook.current.other, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 4.dp), fontSize = 12.sp)
}

@Composable
private fun SheetRow(label: String, onClick: () -> Unit) =
    Text(label, Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp), fontSize = 16.sp)

@Composable
private fun DoodlePad(close: () -> Unit, send: (String) -> Unit) {
    val colors = listOf(Color(0xFF9C27B0), Color.Red, Color(0xFF2196F3), Color(0xFF4CAF50), Color.Black)
    var color by remember { mutableStateOf(colors[0]) }
    val strokes = remember { mutableStateListOf<String>() }
    var current by remember { mutableStateOf("") }
    Dialog(close) {
        Surface(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(260.dp).background(Color(0xFFEFF7FA)).pointerInput(Unit) {
                    fun point(x: Float, y: Float) = "%.3f,%.3f".format(java.util.Locale.US, (x / size.width).coerceIn(0f, 1f), (y / size.height).coerceIn(0f, 1f))
                    detectDragGestures(
                        onDragStart = { current = "${color.toArgb()}:" + point(it.x, it.y) },
                        onDrag = { change, _ -> if (current.length < 8000) current += " " + point(change.position.x, change.position.y) },
                        onDragEnd = { strokes.add(current); current = "" })
                }) { DoodleView((strokes + current).joinToString("|"), Modifier.fillMaxSize()) }
                Row { colors.forEach { col -> Box(Modifier.padding(6.dp).size(if (col == color) 32.dp else 24.dp).background(col, RoundedCornerShape(50)).clickable { color = col }) } }
                Row {
                    TextButton({ if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }) { Text("Undo") }
                    TextButton(close) { Text("Cancel") }
                    TextButton({ val d = strokes.joinToString("|"); if (d.isNotEmpty() && d.length < 60_000) send(d) }) { Text("Send") }
                }
            }
        }
    }
}
