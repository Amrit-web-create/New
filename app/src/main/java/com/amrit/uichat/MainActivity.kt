package com.amrit.uichat

import android.content.Context
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

val names = listOf("Radhe", "Amrit", "Saved", "Telegram")
val themeNames = listOf("Mono", "WhatsApp", "Telegram", "Anime", "Glass")

data class Pal(val a: Color, val b: Color, val me: Color, val meInk: Color, val them: Color, val ink: Color, val acc: Color)
data class Msg(val id: Long, val mine: Boolean, val text: String, val ts: Long, val reply: Long = 0, val edited: Boolean = false,
               val unsent: Boolean = false, val kind: String = "t", val fwd: Boolean = false)

fun c(h: Long) = Color(0xFF000000 or h)
fun pal(t: Int, d: Boolean): Pal = when (t) {
    1 -> if (d) Pal(c(0x0b141a), c(0x111b21), c(0x005c4b), c(0xE9EDEF), c(0x202c33), c(0xE9EDEF), c(0x25D366)) else Pal(c(0xEFEAE2), c(0xE6DFD3), c(0xD9FDD3), c(0x111111), c(0xFFFFFF), c(0x111111), c(0x128C7E))
    2 -> if (d) Pal(c(0x0e1621), c(0x17212b), c(0x2b5278), c(0xFFFFFF), c(0x182533), c(0xFFFFFF), c(0x5EB5F7)) else Pal(c(0xFFFFFF), c(0xE7EBF0), c(0x3390EC), c(0xFFFFFF), c(0xF1F3F5), c(0x000000), c(0x3390EC))
    3 -> if (d) Pal(c(0x1b1030), c(0x3a1a4a), c(0xFF6FB1), c(0xFFFFFF), c(0x2d1b45), c(0xFFFFFF), c(0xFF8FD0)) else Pal(c(0xFFE3F1), c(0xE6D4FF), c(0xFF6FB1), c(0xFFFFFF), c(0xFFFFFF), c(0x3a1a4a), c(0xD63384))
    4 -> if (d) Pal(c(0x0a1020), c(0x16284a), c(0x4F7DFF), c(0xFFFFFF), c(0x1F2A44), c(0xFFFFFF), c(0x7FB0FF)) else Pal(c(0xDCE8FF), c(0xF4F8FF), c(0x3D6DFF), c(0xFFFFFF), c(0xFFFFFF), c(0x0a1020), c(0x3D6DFF))
    else -> if (d) Pal(c(0x000000), c(0x0d0d0d), c(0xFFFFFF), c(0x000000), c(0x1a1a1a), c(0xFFFFFF), c(0xFFFFFF)) else Pal(c(0xFFFFFF), c(0xF2F2F2), c(0x000000), c(0xFFFFFF), c(0xE8E8E8), c(0x000000), c(0x000000))
}

object Snd {
    private val tg by lazy { ToneGenerator(AudioManager.STREAM_SYSTEM, 55) }
    fun send() { tg.startTone(ToneGenerator.TONE_PROP_ACK, 90) }
    fun recv() { tg.startTone(ToneGenerator.TONE_PROP_PROMPT, 120) }
    fun pop() { tg.startTone(ToneGenerator.TONE_PROP_BEEP, 40) }
}

class Store(val ctx: Context) {
    val p = ctx.getSharedPreferences("ui", 0)
    val chats = mutableStateMapOf<String, List<Msg>>()
    val nick = mutableStateMapOf<String, String>()
    val ava = mutableStateMapOf<String, String>()
    var theme by mutableStateOf(p.getInt("t", 0))
    var dark by mutableStateOf(p.getBoolean("d", true))
    init {
        val j = JSONObject(p.getString("c", "{}")!!)
        names.forEach { n ->
            val a = j.optJSONArray(n)
            chats[n] = if (a == null) seed(n) else (0 until a.length()).map { a.getJSONObject(it).let { o ->
                Msg(o.getLong("i"), o.getBoolean("m"), o.getString("t"), o.getLong("s"), o.optLong("r"), o.optBoolean("e"), o.optBoolean("u"), o.optString("k", "t"), o.optBoolean("f")) } }
            nick[n] = p.getString("n$n", n)!!; ava[n] = p.getString("a$n", "")!!
        }
    }
    fun seed(n: String): List<Msg> {
        val now = System.currentTimeMillis()
        fun m(i: Int, mine: Boolean, t: String) = Msg(now + i, mine, t, now - (10 - i) * 600000L)
        return when (n) {
            "Radhe" -> listOf(m(1, false, "Hlo"), m(2, true, "Hii"), m(3, false, "Jao khao peeyo"), m(4, true, "Bye"))
            "Amrit" -> listOf(m(1, true, "Message yourself"))
            "Saved" -> listOf(m(1, true, "https://amritbhradwaj.pages.dev"))
            else -> listOf(m(1, false, "Hlo"), m(2, true, "hii"))
        }
    }
    fun put(n: String, l: List<Msg>) { chats[n] = l; save() }
    fun save() {
        val j = JSONObject()
        chats.forEach { (k, v) -> j.put(k, JSONArray().also { a -> v.forEach { m ->
            a.put(JSONObject().put("i", m.id).put("m", m.mine).put("t", m.text).put("s", m.ts).put("r", m.reply).put("e", m.edited).put("u", m.unsent).put("k", m.kind).put("f", m.fwd)) } }) }
        val e = p.edit().putString("c", j.toString()).putInt("t", theme).putBoolean("d", dark)
        names.forEach { e.putString("n$it", nick[it]); e.putString("a$it", ava[it]) }
        e.apply()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); enableEdgeToEdge(); setContent { App() } }
}

fun Modifier.glass(P: Pal, r: Dp = 24.dp) = this.clip(RoundedCornerShape(r)).background(P.a.copy(.72f))
    .background(Brush.verticalGradient(listOf(P.ink.copy(.14f), P.ink.copy(.05f)))).border(1.dp, P.ink.copy(.16f), RoundedCornerShape(r))

fun Modifier.pop(i: Int = 0) = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(i * 70L); a.animateTo(1f, spring(.6f, 300f)) }
    graphicsLayer { alpha = a.value.coerceIn(0f, 1f); scaleX = .85f + .15f * a.value; scaleY = scaleX; translationY = (1 - a.value) * 60f }
}

@Composable fun Wave(t: String, col: Color, sz: Int) {
    Row { t.forEachIndexed { i, ch ->
        val a = remember { Animatable(0f) }
        LaunchedEffect(t) { a.snapTo(0f); delay(i * 60L); a.animateTo(1f, spring(.45f, 200f)) }
        Text(ch.toString(), color = col, fontSize = sz.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.graphicsLayer { alpha = a.value.coerceIn(0f, 1f); translationY = (1 - a.value) * 36f })
    } }
}

@Composable fun Doodle(col: Color, m: Modifier) {
    Canvas(m) {
        val s = 110.dp.toPx(); val st = Stroke(2.2f, cap = StrokeCap.Round); var k = 0; var y = 0f
        while (y < size.height) {
            var x = if ((y / s).toInt() % 2 == 0) 0f else s / 2
            while (x < size.width) {
                val o = Offset(x + s / 2, y + s / 2); k++
                when (k % 5) {
                    0 -> drawCircle(col, 13f, o, style = st)
                    1 -> drawPath(Path().apply { for (i in 0 until 10) { val r = if (i % 2 == 0) 16f else 7f; val a = Math.PI * i / 5 - Math.PI / 2
                        val px = o.x + (r * Math.cos(a)).toFloat(); val py = o.y + (r * Math.sin(a)).toFloat(); if (i == 0) moveTo(px, py) else lineTo(px, py) }; close() }, col, style = st)
                    2 -> drawPath(Path().apply { moveTo(o.x, o.y + 14); cubicTo(o.x - 26, o.y - 6, o.x - 8, o.y - 24, o.x, o.y - 8); cubicTo(o.x + 8, o.y - 24, o.x + 26, o.y - 6, o.x, o.y + 14) }, col, style = st)
                    3 -> drawPath(Path().apply { moveTo(o.x - 33, o.y); for (i in 0 until 3) { relativeQuadraticBezierTo(5.5f, -14f, 11f, 0f); relativeQuadraticBezierTo(5.5f, 14f, 11f, 0f) } }, col, style = st)
                    else -> drawRect(col, Offset(o.x - 9, o.y - 9), Size(18f, 18f), style = st)
                }
                x += s
            }
            y += s
        }
    }
}

@Composable fun Ava(st: Store, P: Pal, n: String, sz: Dp) {
    val path = st.ava[n]
    val bmp = remember(path) { if (path.isNullOrEmpty()) null else runCatching { BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap() }.getOrNull() }
    Box(Modifier.size(sz).clip(CircleShape).background(Brush.linearGradient(listOf(P.acc, P.ink.copy(.5f)))), Alignment.Center) {
        if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(n.take(1), color = P.a, fontWeight = FontWeight.Bold, fontSize = (sz.value / 2.2f).sp)
    }
}

fun hm(t: Long) = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(t))

@Composable fun App() {
    val ctx = LocalContext.current; val st = remember { Store(ctx) }; val P = pal(st.theme, st.dark)
    var open by remember { mutableStateOf<String?>(null) }; var themes by remember { mutableStateOf(false) }
    BackHandler(open != null) { open = null }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(P.a, P.b)))) {
        Doodle(P.ink.copy(.07f), Modifier.fillMaxSize())
        AnimatedContent(open, transitionSpec = {
            if (targetState != null) (slideInHorizontally { it } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
            else (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it } + fadeOut())
        }, label = "nav") { o -> if (o == null) Inbox(st, P, { Snd.pop(); open = it }) { themes = true } else ChatScreen(st, P, o) { open = null } }
        if (themes) ThemeSheet(st, P) { themes = false }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun Inbox(st: Store, P: Pal, go: (String) -> Unit, themes: () -> Unit) {
    val order = names.sortedByDescending { st.chats[it]!!.lastOrNull()?.ts ?: 0 }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp, 130.dp, 14.dp, 140.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(order, key = { it }) { n ->
                val last = st.chats[n]!!.lastOrNull()
                Row(Modifier.animateItemPlacement().pop(order.indexOf(n)).fillMaxWidth().glass(P).clickable { go(n) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ava(st, P, n, 52.dp); Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(st.nick[n] ?: n, color = P.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(if (last == null) "No messages" else if (last.unsent) "message unsent" else when (last.kind) { "i" -> "Photo"; "f" -> "File"; "l" -> "Live location"; else -> last.text },
                            color = P.ink.copy(.55f), fontSize = 14.sp, maxLines = 1)
                    }
                    if (last != null) Text(hm(last.ts), color = P.ink.copy(.45f), fontSize = 12.sp)
                }
            }
        }
        Box(Modifier.align(Alignment.TopCenter).padding(14.dp).statusBarsPadding().fillMaxWidth().glass(P, 28.dp).padding(18.dp, 14.dp)) { Wave("Inbox", P.ink, 30) }
        Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 18.dp).glass(P, 40.dp).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NavIc(Icons.Default.Chat, P, true) {}
            NavIc(Icons.Default.Palette, P, false) { Snd.pop(); themes() }
            NavIc(if (st.dark) Icons.Default.DarkMode else Icons.Default.LightMode, P, false) { Snd.pop(); st.dark = !st.dark; st.save() }
        }
    }
}

@Composable fun NavIc(ic: ImageVector, P: Pal, on: Boolean, f: () -> Unit) {
    val src = remember { MutableInteractionSource() }; val pr by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pr) .8f else 1f, spring(.4f, 500f), label = "s")
    Box(Modifier.size(54.dp).scale(s).clip(CircleShape).background(if (on) P.ink.copy(.16f) else Color.Transparent).clickable(src, null) { f() }, Alignment.Center) {
        Crossfade(ic, label = "i") { Icon(it, null, tint = P.ink, modifier = Modifier.size(26.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ThemeSheet(st: Store, P: Pal, close: () -> Unit) {
    ModalBottomSheet(close, containerColor = P.a.copy(.93f), contentColor = P.ink) {
        Column(Modifier.padding(20.dp, 0.dp, 20.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Themes", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            themeNames.forEachIndexed { i, nm ->
                val q = pal(i, st.dark)
                Row(Modifier.fillMaxWidth().glass(P, 18.dp).clickable { Snd.pop(); st.theme = i; st.save() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(q.a, q.me, q.them, q.acc).forEach { Box(Modifier.padding(end = 4.dp).size(22.dp).clip(CircleShape).background(it).border(1.dp, P.ink.copy(.3f), CircleShape)) }
                    Spacer(Modifier.width(10.dp)); Text(nm, Modifier.weight(1f), fontSize = 17.sp)
                    if (st.theme == i) Icon(Icons.Default.Check, null)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun Bubble(m: Msg, P: Pal, all: List<Msg>, onLong: () -> Unit) {
    val s = remember { Animatable(.7f) }; LaunchedEffect(Unit) { s.animateTo(1f, spring(.55f, 350f)) }
    val u by animateFloatAsState(if (m.unsent) 1f else 0f, tween(700), label = "u")
    val fg = if (m.mine) P.meInk else P.ink
    Box(Modifier.fillMaxWidth().graphicsLayer { scaleX = s.value; scaleY = s.value; alpha = s.value.coerceIn(0f, 1f); transformOrigin = TransformOrigin(if (m.mine) 1f else 0f, 1f) },
        contentAlignment = if (m.mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(Modifier.widthIn(max = 290.dp).clip(RoundedCornerShape(20.dp, 20.dp, if (m.mine) 4.dp else 20.dp, if (m.mine) 20.dp else 4.dp))
            .background(if (m.mine) P.me else P.them.copy(.88f)).combinedClickable(onClick = {}, onLongClick = onLong).padding(12.dp, 8.dp)) {
            if (u > .5f) Text("This message was unsent", color = fg.copy(.6f), fontSize = 13.sp, fontStyle = FontStyle.Italic, modifier = Modifier.graphicsLayer { alpha = (u - .5f) * 2 })
            else Column(Modifier.blur((u * 16).dp).graphicsLayer { alpha = 1 - u * 2 }) {
                if (m.fwd) Text("Forwarded", color = fg.copy(.6f), fontSize = 11.sp, fontStyle = FontStyle.Italic)
                all.find { it.id == m.reply && m.reply != 0L }?.let { r ->
                    Row(Modifier.padding(bottom = 4.dp).height(IntrinsicSize.Min)) {
                        Box(Modifier.width(3.dp).fillMaxHeight().background(P.acc)); Spacer(Modifier.width(6.dp))
                        Text(if (r.unsent) "unsent" else if (r.kind == "t") r.text else "Attachment", color = fg.copy(.7f), fontSize = 12.sp, maxLines = 1)
                    }
                }
                when (m.kind) {
                    "i" -> { val b = remember(m.text) { runCatching { BitmapFactory.decodeFile(m.text, BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap() }.getOrNull() }
                        if (b != null) Image(b, null, Modifier.size(220.dp).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop) }
                    "f" -> Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.AttachFile, null, tint = fg); Spacer(Modifier.width(6.dp)); Text(m.text, color = fg, fontSize = 15.sp) }
                    "l" -> { val t = rememberInfiniteTransition(label = "l"); val k by t.animateFloat(.6f, 1.6f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "k")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp), Alignment.Center) { Box(Modifier.size(30.dp).scale(k).clip(CircleShape).background(P.acc.copy(.3f))); Box(Modifier.size(12.dp).clip(CircleShape).background(P.acc)) }
                            Spacer(Modifier.width(8.dp)); Column { Text("Live location", color = fg, fontWeight = FontWeight.Bold); Text("Sharing for 15 min", color = fg.copy(.6f), fontSize = 12.sp) } } }
                    else -> Text(m.text, color = fg, fontSize = 16.sp)
                }
                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    Text((if (m.edited) "edited  " else "") + hm(m.ts), color = fg.copy(.55f), fontSize = 10.sp)
                    if (m.mine) { Spacer(Modifier.width(3.dp)); Icon(Icons.Default.DoneAll, null, tint = fg.copy(.6f), modifier = Modifier.size(13.dp)) }
                }
            }
        }
    }
}

@Composable fun MenuItem(ic: ImageVector, t: String, P: Pal, go: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { Snd.pop(); go() }.padding(18.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(ic, null, tint = P.ink, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(14.dp)); Text(t, color = P.ink, fontSize = 16.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ChatScreen(st: Store, P: Pal, n: String, back: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val ls = rememberLazyListState()
    val msgs = st.chats[n]!!
    var input by remember { mutableStateOf("") }; var replyTo by remember { mutableStateOf<Msg?>(null) }; var editing by remember { mutableStateOf<Msg?>(null) }
    var sel by remember { mutableStateOf<Msg?>(null) }; var fwd by remember { mutableStateOf<Msg?>(null) }
    var prof by remember { mutableStateOf(false) }; var attach by remember { mutableStateOf(false) }; var typing by remember { mutableStateOf(false) }; var pk by remember { mutableStateOf("i") }
    fun add(k: String, t: String, fw: Boolean = false, to: String = n, mine: Boolean = true, rp: Long = 0) {
        st.put(to, st.chats[to]!! + Msg(System.nanoTime(), mine, t, System.currentTimeMillis(), rp, kind = k, fwd = fw))
    }
    fun upd(m: Msg, f: (Msg) -> Msg) = st.put(n, st.chats[n]!!.map { if (it.id == m.id) f(it) else it })
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u: Uri? ->
        if (u != null) {
            if (pk == "f") { add("f", u.lastPathSegment?.substringAfterLast('/') ?: "file"); Snd.send() }
            else { val f = File(ctx.filesDir, "img${System.nanoTime()}"); ctx.contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                if (pk == "a") { st.ava[n] = f.path; st.save() } else { add("i", f.path); Snd.send() } }
        }
    }
    LaunchedEffect(msgs.size, typing) { if (msgs.isNotEmpty()) ls.animateScrollToItem(msgs.size) }
    BackHandler(sel != null || prof) { sel = null; prof = false }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().blur(if (sel != null) 14.dp else 0.dp).statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.padding(12.dp, 8.dp).fillMaxWidth().glass(P, 28.dp).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(back) { Icon(Icons.Default.ArrowBack, null, tint = P.ink) }
                Row(Modifier.weight(1f).clickable { prof = true }, verticalAlignment = Alignment.CenterVertically) {
                    Ava(st, P, n, 42.dp); Spacer(Modifier.width(10.dp))
                    Column { Wave(st.nick[n] ?: n, P.ink, 18); Text(if (typing) "typing..." else "online", color = P.acc, fontSize = 12.sp) }
                }
                IconButton({ Snd.pop() }) { Icon(Icons.Default.Videocam, null, tint = P.ink) }
                IconButton({ Snd.pop() }) { Icon(Icons.Default.Call, null, tint = P.ink) }
                IconButton({ prof = true }) { Icon(Icons.Default.MoreVert, null, tint = P.ink) }
            }
            LazyColumn(Modifier.weight(1f), state = ls, contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(msgs, key = { it.id }) { m -> Bubble(m, P, msgs) { Snd.pop(); sel = m } }
                if (typing) item { Row(Modifier.clip(RoundedCornerShape(18.dp)).background(P.them).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    val t = rememberInfiniteTransition(label = "t")
                    repeat(3) { i -> val y by t.animateFloat(0f, -8f, infiniteRepeatable(tween(400, i * 120), RepeatMode.Reverse), label = "y")
                        Box(Modifier.offset(y = y.dp).size(8.dp).clip(CircleShape).background(P.ink.copy(.6f))) } } }
            }
            AnimatedVisibility(attach, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                Row(Modifier.padding(horizontal = 12.dp).fillMaxWidth().glass(P, 24.dp).padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    NavIc(Icons.Default.Image, P, false) { attach = false; pk = "i"; picker.launch("image/*") }
                    NavIc(Icons.Default.AttachFile, P, false) { attach = false; pk = "f"; picker.launch("*/*") }
                    NavIc(Icons.Default.LocationOn, P, false) { attach = false; add("l", "live"); Snd.send() }
                }
            }
            (editing ?: replyTo)?.let { b -> Row(Modifier.padding(12.dp, 6.dp).fillMaxWidth().glass(P, 16.dp).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (editing != null) Icons.Default.Edit else Icons.Default.Reply, null, tint = P.acc); Spacer(Modifier.width(8.dp))
                Text(if (b.kind == "t") b.text else "Attachment", Modifier.weight(1f), color = P.ink.copy(.7f), maxLines = 1)
                Icon(Icons.Default.Close, null, tint = P.ink, modifier = Modifier.clickable { editing = null; replyTo = null; input = "" }) } }
            Row(Modifier.padding(12.dp).fillMaxWidth().glass(P, 30.dp).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val rot by animateFloatAsState(if (attach) 45f else 0f, spring(), label = "r")
                IconButton({ attach = !attach }) { Icon(Icons.Default.Add, null, tint = P.ink, modifier = Modifier.rotate(rot)) }
                BasicTextField(input, { input = it }, Modifier.weight(1f).padding(horizontal = 6.dp), textStyle = TextStyle(color = P.ink, fontSize = 16.sp), cursorBrush = SolidColor(P.acc),
                    decorationBox = { f -> if (input.isEmpty()) Text("Message", color = P.ink.copy(.4f)); f() })
                AnimatedVisibility(input.isNotBlank(), enter = scaleIn(spring(.5f)) + fadeIn(), exit = scaleOut() + fadeOut()) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(P.acc).clickable {
                        val e = editing
                        if (e != null) upd(e) { it.copy(text = input.trim(), edited = true) } else add("t", input.trim(), rp = replyTo?.id ?: 0)
                        Snd.send(); input = ""; editing = null; replyTo = null
                        if (n != "Saved" && e == null) scope.launch { delay(500); typing = true; delay(1300); typing = false
                            add("t", listOf("Haan", "Thik hai", "Jao khao peeyo", "Kya kar rahe ho", "Ok", "Hlo").random(), mine = false); Snd.recv() }
                    }, Alignment.Center) { Icon(Icons.Default.Send, null, tint = P.a) }
                }
            }
        }
        AnimatedVisibility(sel != null, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(.4f)).clickable { sel = null }, Alignment.Center) {
                val m = sel ?: return@Box
                Column(Modifier.width(250.dp).pop().glass(P, 26.dp).clickable(enabled = false) {}) {
                    MenuItem(Icons.Default.Reply, "Reply", P) { replyTo = m; editing = null; sel = null }
                    if (m.mine && m.kind == "t" && !m.unsent) MenuItem(Icons.Default.Edit, "Edit", P) { editing = m; replyTo = null; input = m.text; sel = null }
                    MenuItem(Icons.Default.Forward, "Forward", P) { fwd = m; sel = null }
                    MenuItem(Icons.Default.ContentCopy, "Copy", P) { sel = null }
                    if (m.mine && !m.unsent) MenuItem(Icons.Default.Delete, "Unsend", P) { upd(m) { it.copy(unsent = true) }; sel = null }
                }
            }
        }
        fwd?.let { f -> AlertDialog({ fwd = null }, containerColor = P.a.copy(.95f), title = { Text("Forward to", color = P.ink) },
            text = { Column { names.forEach { t -> TextButton({ add(f.kind, f.text, true, t); Snd.send(); fwd = null }) { Text(st.nick[t] ?: t, color = P.acc, fontSize = 17.sp) } } } }, confirmButton = {}) }
        if (prof) ModalBottomSheet({ prof = false }, containerColor = P.a.copy(.94f), contentColor = P.ink) {
            var tab by remember { mutableStateOf(0) }
            Column(Modifier.padding(20.dp, 0.dp, 20.dp, 40.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.clickable { pk = "a"; picker.launch("image/*") }) { Ava(st, P, n, 96.dp) }
                Text("Tap photo to change", fontSize = 11.sp, color = P.ink.copy(.5f)); Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().glass(P, 16.dp).padding(14.dp)) {
                    BasicTextField(st.nick[n] ?: n, { st.nick[n] = it; st.save() }, Modifier.fillMaxWidth(), textStyle = TextStyle(color = P.ink, fontSize = 18.sp), cursorBrush = SolidColor(P.acc))
                }
                Row(Modifier.padding(top = 12.dp)) { listOf("Media", "Links", "Files").forEachIndexed { i, s -> TextButton({ tab = i }) { Text(s, color = if (tab == i) P.acc else P.ink.copy(.5f), fontSize = 16.sp) } } }
                val live = msgs.filter { !it.unsent }
                when (tab) {
                    0 -> LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(live.filter { it.kind == "i" }) { m ->
                        val b = remember(m.text) { runCatching { BitmapFactory.decodeFile(m.text, BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap() }.getOrNull() }
                        if (b != null) Image(b, null, Modifier.size(90.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop) } }
                    1 -> Column { live.filter { it.kind == "t" }.flatMap { Regex("https?://\\S+").findAll(it.text).map { r -> r.value }.toList() }.forEach { Text(it, color = P.acc, modifier = Modifier.padding(4.dp)) } }
                    else -> Column { live.filter { it.kind == "f" || it.kind == "l" }.forEach { Text(if (it.kind == "l") "Live location" else it.text, modifier = Modifier.padding(4.dp)) } }
                }
            }
        }
    }
}
