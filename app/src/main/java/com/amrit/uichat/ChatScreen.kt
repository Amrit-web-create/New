@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.amrit.uichat

import android.content.Context
import androidx.compose.material.icons.outlined.SentimentSatisfiedAlt
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.magnifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.verticalScroll

val RED = Color(0xFFFF4D4D)

@Composable fun Foot(m: Msg, fg: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text((if (m.edited) "edited " else "") + hm(m.ts), color = fg.copy(.55f), fontSize = 10.sp, maxLines = 1)
        if (m.mine) { Spacer(Modifier.width(3.dp)); Icon(Icons.Default.DoneAll, null, tint = fg.copy(.6f), modifier = Modifier.size(13.dp)) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun Bubble(m: Msg, P: Pal, all: List<Msg>, onTap: () -> Unit, onLong: () -> Unit, who: String = "Reply", tail: Boolean = true, onDouble: () -> Unit = {}, onQuote: (Long) -> Unit = {}, onOpen: (List<String>, Int) -> Unit = { _, _ -> }) {
    if (m.kind == "c") {
        Box(Modifier.fillMaxWidth().combinedClickable(onClick = onTap, onLongClick = onLong), Alignment.Center) {
            Row(Modifier.clip(CircleShape).background(RED.copy(.16f)).border(1.dp, RED.copy(.5f), CircleShape).padding(14.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (m.text.startsWith("Video")) Icons.Default.Videocam else Icons.Default.Call, null, tint = RED, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp)); Text(m.text, color = RED, fontSize = 14.sp, fontWeight = FontWeight.Medium); Spacer(Modifier.width(8.dp)); Text(hm(m.ts), color = RED.copy(.7f), fontSize = 11.sp)
            }
        }
        return
    }
    val s = remember { Animatable(if (System.currentTimeMillis() - m.ts < 1500) .7f else 1f) }; LaunchedEffect(Unit) { s.animateTo(1f, spring(.55f, 350f)) }
    val u by animateFloatAsState(if (m.unsent) 1f else 0f, tween(700), label = "u")
    val fg = if (m.mine) P.meInk else P.ink
    val emo = emojiOnly(m); val bare = (m.kind == "i" || m.kind == "g" || m.kind == "l" || emo) && !m.unsent
    Box(Modifier.fillMaxWidth().graphicsLayer { scaleX = s.value; scaleY = s.value; alpha = s.value.coerceIn(0f, 1f); transformOrigin = TransformOrigin(if (m.mine) 1f else 0f, 1f) },
        contentAlignment = if (m.mine) Alignment.CenterEnd else Alignment.CenterStart) {
        val tc = if (m.mine) P.me else if (P.ink.luminance() > .5f) P.them else Color.White
        Column(Modifier.widthIn(max = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp * .84f).dp).drawBehind { if (tail && !bare) { val e = if (m.mine) size.width else 0f; val k = if (m.mine) 1f else -1f; val h = size.height; val u = 7.dp.toPx()
            drawPath(Path().apply { moveTo(e - k * u, h - u * 2); quadraticBezierTo(e, h - u / 2, e + k * u, h); lineTo(e - k * u, h); close() }, tc) } }.shadow(if (bare) 0.dp else if (m.mine) 3.dp else 6.dp, RoundedCornerShape(Cfg.co.dp), ambientColor = Color.Black.copy(.6f), spotColor = Color.Black.copy(.6f)).clip(RoundedCornerShape(Cfg.co.dp, Cfg.co.dp, if (m.mine) 2.dp else Cfg.co.dp, if (m.mine) Cfg.co.dp else 2.dp))
            .background(if (bare) SolidColor(Color.Transparent) else Brush.verticalGradient(listOf(lerp(tc, Color.White, if (m.mine) .16f else .02f), tc))).combinedClickable(onClick = onTap, onLongClick = onLong, onDoubleClick = onDouble).padding(if (bare) PaddingValues(0.dp) else PaddingValues(14.dp, 9.dp))) {
            if (u > .5f) Text("This message was unsent", color = fg.copy(.6f), fontSize = 13.sp, fontStyle = FontStyle.Italic, modifier = Modifier.graphicsLayer { alpha = (u - .5f) * 2 })
            else Column((if (u > 0f) Modifier.blur((u * 16).dp) else Modifier).graphicsLayer { alpha = 1 - u * 2 }) {
                if (m.fwd) Text("Forwarded", color = fg.copy(.6f), fontSize = 11.sp, fontStyle = FontStyle.Italic)
                all.find { it.id == m.reply && m.reply != 0L }?.let { r ->
                    Row(Modifier.padding(bottom = 4.dp).height(IntrinsicSize.Min).clickable { onQuote(r.id) }) {
                        Box(Modifier.width(3.dp).fillMaxHeight().background(P.acc)); Spacer(Modifier.width(6.dp))
                        Column(Modifier.background(P.acc.copy(.12f)).padding(8.dp, 3.dp)) { Text(if (r.mine) "You" else who, color = fg, fontWeight = FontWeight.Bold, fontSize = 13.sp); Text(if (r.unsent) "unsent" else if (r.kind == "t") r.text else "Attachment", color = fg.copy(.8f), fontSize = 14.sp, maxLines = 1) }
                    }
                }
                when (m.kind) {
                    "t" -> if (emo) Box { Text(m.text, fontSize = emoSize(m.text), modifier = Modifier.padding(bottom = 22.dp)); Box(Modifier.align(Alignment.BottomEnd).background(Color.Black.copy(.45f), CircleShape).padding(7.dp, 2.dp)) { Foot(m, Color.White) } } else Column { Row(verticalAlignment = Alignment.Bottom) { Text(linked(m.text), color = fg, fontSize = Cfg.ts.sp, modifier = Modifier.weight(1f, fill = false)); Spacer(Modifier.width(10.dp)); Foot(m, fg) }; LINK.find(m.text)?.let { LinkCard(it.value, fg) } }
                    else -> {
                        when (m.kind) {
                            "i" -> { val b = bmp(m.text, 2)
                                if (b != null) Box { Image(b, null, Modifier.width(320.dp).aspectRatio((b.width.toFloat() / b.height).coerceIn(.75f, 1.6f)).clip(RoundedCornerShape(Cfg.co.dp)).combinedClickable(onClick = { onOpen(listOf(m.text), 0) }, onLongClick = onLong), contentScale = ContentScale.Crop); Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).background(Color.Black.copy(.45f), CircleShape).padding(7.dp, 2.dp)) { Foot(m, Color.White) } } }
                            "g" -> { val ps = m.text.split("|")
                                Box { Album(ps, onLong) { onOpen(ps, it) }; Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).background(Color.Black.copy(.45f), CircleShape).padding(7.dp, 2.dp)) { Foot(m, Color.White) } } }
                            "v" -> VoiceRow(m.text, fg)
                            "m" -> VideoBox(m.text)
                            "f" -> Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.AttachFile, null, tint = fg); Spacer(Modifier.width(6.dp)); Text(m.text, color = fg, fontSize = 15.sp) }
                            "l" -> { val ll = m.text.split(",").map { it.toDouble() }
                                Box(Modifier.size(340.dp, 200.dp).clip(RoundedCornerShape(16.dp))) {
                                    OsmMap(ll[0], ll[1], 16.0, false, Modifier.fillMaxSize())
                                    Box(Modifier.fillMaxSize().combinedClickable(onClick = onTap, onLongClick = onLong))
                                    Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).background(Color.Black.copy(.45f), CircleShape).padding(7.dp, 2.dp)) { Foot(m, Color.White) }
                                } }
                        }
                        if (m.kind != "i" && m.kind != "l" && m.kind != "g") Row(Modifier.align(Alignment.End)) { Foot(m, fg) }
                    }
                }
            }
        }
    }
}

@Composable fun MenuItem(ic: ImageVector, t: String, P: Pal, tint: Color = P.ink, go: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { Snd.pop(); go() }.padding(18.dp, 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(ic, null, tint = tint, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(14.dp)); Text(t, color = tint, fontSize = 16.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable fun ChatScreen(st: Store, P: Pal, n: String, back: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val ls = rememberLazyListState(); val clip = LocalClipboardManager.current; val hap = LocalHapticFeedback.current
    val msgs = st.chats[n]!!
    val pr = remember { ctx.getSharedPreferences("x", 0) }; var input by remember { mutableStateOf(pr.getString("d_$n", "") ?: "") }; var replyTo by remember { mutableStateOf<Msg?>(null) }; var editing by remember { mutableStateOf<Msg?>(null) }
    var menu by remember { mutableStateOf<Msg?>(null) }; var fwd by remember { mutableStateOf<List<Msg>?>(null) }
    var prof by remember { mutableStateOf(false) }; var photo by remember { mutableStateOf(false) }; var attach by remember { mutableStateOf(false) }
    var tfv by remember { mutableStateOf(TextFieldValue()) }; var lay by remember { mutableStateOf<TextLayoutResult?>(null) }; var glideCur by remember { mutableStateOf(false) }
    var typing by remember { mutableStateOf(false) }; var pk by remember { mutableStateOf("i") }; var mapMsg by remember { mutableStateOf<Msg?>(null) }
    var camOn by remember { mutableStateOf(false) }; var recording by remember { mutableStateOf(false) }; var hint by remember { mutableStateOf(false) }; var emoji by remember { mutableStateOf(false) }
    LaunchedEffect(hint) { if (hint) { delay(2200); hint = false } }
    val sel = remember { mutableStateListOf<Long>() }; val selMode = sel.isNotEmpty()
    val pos = remember { mutableMapOf<Long, Float>() }; var menuY by remember { mutableStateOf(0f) }; var atab by remember { mutableStateOf(0) }
    var viewer by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    val fr = remember { FocusRequester() }; var web by remember { mutableStateOf<String?>(null) }; val kb = LocalSoftwareKeyboardController.current; val ime = WindowInsets.isImeVisible
    var toKb by remember { mutableStateOf(false) }; LaunchedEffect(ime) { if (ime && emoji) toKb = true }
    var hearts by remember { mutableStateOf(pr.getStringSet("h", emptySet())!!.toSet()) }
    var pinned by remember { mutableStateOf(pr.getLong("p_$n", 0L)) }; var search by remember { mutableStateOf<String?>(null) }; var more by remember { mutableStateOf(false) }
    val shown = search?.let { q -> msgs.filter { it.text.contains(q, true) && it.kind == "t" && !it.unsent } } ?: msgs
    LaunchedEffect(input) { if (editing == null) pr.edit().putString("d_$n", input).apply() }
    fun jump(id: Long) { val i = shown.indexOfFirst { it.id == id }; if (i >= 0) scope.launch { ls.animateScrollToItem(shown.lastIndex - i) } }
    fun react(id: Long, e: String) { val k = "$id:$e"; val had = k in hearts; hearts = hearts.filterNot { it.startsWith("$id:") }.toSet().let { if (had) it else it + k }; pr.edit().putStringSet("h", hearts).apply() }
    fun add(k: String, t: String, fw: Boolean = false, to: String = n, mine: Boolean = true, rp: Long = 0) {
        st.put(to, st.chats[to]!! + Msg(System.nanoTime(), mine, t, System.currentTimeMillis(), rp, kind = k, fwd = fw))
    }
    fun upd(m: Msg, f: (Msg) -> Msg) = st.put(n, st.chats[n]!!.map { if (it.id == m.id) f(it) else it })
    fun shareLoc() = getLoc(ctx) { la, lo -> add("l", "$la,$lo"); Snd.send() }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) shareLoc() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u: Uri? ->
        if (u != null) {
            if (pk == "f") { add("f", u.lastPathSegment?.substringAfterLast('/') ?: "file"); Snd.send() }
            else { val f = File(ctx.filesDir, "img${System.nanoTime()}"); ctx.contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                if (pk == "a") { st.ava[n] = f.path; st.save() } else { add("i", f.path); Snd.send() } }
        }
    }
    fun addImgs(us: List<Uri>) {
        val ps = us.map { u -> val f = File(ctx.filesDir, "img${System.nanoTime()}"); ctx.contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }; f.path }
        if (ps.size == 1) add("i", ps[0]) else if (ps.size > 1) add("g", ps.joinToString("|")); attach = false; if (ps.isNotEmpty()) Snd.send()
    }
    val voice = remember { Voice() }
    DisposableEffect(Unit) { onDispose { voice.stop() } }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun locGo() { if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) shareLoc() else perm.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
    fun send() {
        val e = editing
        if (e != null) upd(e) { it.copy(text = input.trim(), edited = true) } else add("t", input.trim(), rp = replyTo?.id ?: 0)
        Snd.send(); input = ""; editing = null; replyTo = null
        if (n != "Saved" && e == null) scope.launch { delay(500); typing = true; delay(1300); typing = false
            add("t", listOf("Haan", "Thik hai", "Jao khao peeyo", "Kya kar rahe ho", "Ok", "Hlo").random(), mine = false); Snd.recv() }
    }
    LaunchedEffect(msgs.size, typing) { if (msgs.isNotEmpty()) ls.animateScrollToItem(0) }
    BackHandler(menu != null || selMode || prof || photo || search != null) { search = null; menu = null; sel.clear(); prof = false; photo = false }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(P.a, P.b)))) {
        if (!Cfg.clean) CtImg(curCT(st), if (st.dark) .55f else .9f, Modifier.fillMaxSize())
        val den = LocalDensity.current; val imeH = WindowInsets.ime.getBottom(den); val navH = WindowInsets.navigationBars.getBottom(den)
        var kbH by remember { mutableStateOf(pr.getInt("kb", 0)) }; var topPx by remember { mutableStateOf(0) }; var botPx by remember { mutableStateOf(0) }
        LaunchedEffect(imeH) { if (imeH > kbH) { kbH = imeH; pr.edit().putInt("kb", imeH).apply() }; if (toKb && imeH >= kbH * 9 / 10) { emoji = false; toKb = false } }
        val space = maxOf(imeH, navH, if (!emoji) 0 else if (kbH > 0) kbH else with(den) { 300.dp.roundToPx() })
        Box(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), state = ls, reverseLayout = true, contentPadding = PaddingValues(top = with(den) { topPx.toDp() } + 6.dp, bottom = with(den) { botPx.toDp() } + 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.Top)) {
                if (typing) item { Row(Modifier.padding(start = 12.dp).clip(RoundedCornerShape(20.dp)).background(P.them).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    val t = rememberInfiniteTransition(label = "t")
                    repeat(3) { i -> val y by t.animateFloat(0f, -8f, infiniteRepeatable(tween(400, i * 120), RepeatMode.Reverse), label = "y")
                        Box(Modifier.offset(y = y.dp).size(8.dp).clip(CircleShape).background(P.ink.copy(.6f))) } } }
                items(shown.asReversed(), key = { it.id }) { m -> Column(Modifier.animateItemPlacement()) {
                    val on = m.id in sel
                    fun toggle() { if (on) sel.remove(m.id) else sel.add(m.id) }
                    val day = SimpleDateFormat("MMMM d", Locale.getDefault()); val label = day.format(Date(m.ts))
                    val before = shown.getOrNull(shown.indexOf(m) - 1)
                    if (before == null || day.format(Date(before.ts)) != label) Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), Alignment.Center) {
                        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.background(Color.Black.copy(.25f), CircleShape).padding(12.dp, 4.dp)) }
                    Row(Modifier.fillMaxWidth().background(if (on) P.acc.copy(.22f) else Color.Transparent), verticalAlignment = Alignment.CenterVertically) {
                        AnimatedVisibility(selMode, enter = expandHorizontally() + fadeIn(), exit = shrinkHorizontally() + fadeOut()) {
                            Box(Modifier.padding(start = 10.dp).size(24.dp).clip(CircleShape).border(2.dp, P.ink.copy(.6f), CircleShape).background(if (on) P.acc else Color.Transparent), Alignment.Center) {
                                if (on) Icon(Icons.Default.Check, null, tint = P.a, modifier = Modifier.size(16.dp)) }
                        }
                        var dx by remember { mutableStateOf(0f) }; val sx by animateFloatAsState(dx, spring(.6f, 600f), label = "sx")
                        Box(Modifier.weight(1f).graphicsLayer { translationX = sx }.pointerInput(m.id) { detectHorizontalDragGestures(onDragEnd = { if (dx < -90f) { replyTo = m; editing = null; hap.performHapticFeedback(HapticFeedbackType.LongPress) }; dx = 0f }, onDragCancel = { dx = 0f }) { _, a -> dx = (dx + a).coerceIn(-140f, 0f) } }.padding(horizontal = 12.dp).onGloballyPositioned { pos[m.id] = it.positionInRoot().y + it.size.height }) {
                            Bubble(m, P, msgs, { if (selMode) toggle() else if (m.kind == "t" && !m.unsent && LINK.containsMatchIn(m.text)) web = LINK.find(m.text)!!.value else if (m.kind == "l" && !m.unsent) mapMsg = m else { Snd.pop(); menuY = pos[m.id] ?: 600f; menu = m } }, { hap.performHapticFeedback(HapticFeedbackType.LongPress); if (!on) sel.add(m.id) }, who = st.nick[n] ?: n, tail = shown.getOrNull(shown.indexOf(m) + 1)?.mine != m.mine, onDouble = { react(m.id, "❤️"); hap.performHapticFeedback(HapticFeedbackType.LongPress) }, onQuote = { jump(it) }) { l, i -> if (selMode) toggle() else viewer = l to i }
                            hearts.firstOrNull { it.startsWith("${m.id}:") }?.let { h -> Text(h.substringAfter(':'), fontSize = 18.sp, modifier = Modifier.align(if (m.mine) Alignment.BottomEnd else Alignment.BottomStart).offset(y = 6.dp).pop().shadow(2.dp, CircleShape).background(P.a, CircleShape).padding(6.dp, 1.dp)) }
                            if (sx < -10f) Icon(Icons.Default.Reply, null, tint = P.ink, modifier = Modifier.align(Alignment.CenterEnd).offset(x = 36.dp).alpha((-sx / 90f).coerceIn(0f, 1f)))
                        }
                    }
                }
                }
            }
            Column(Modifier.align(Alignment.TopCenter).onSizeChanged { topPx = it.height }.statusBarsPadding()) {
            AnimatedContent(selMode, label = "top") { sm ->
                if (sm) Row(Modifier.padding(12.dp, 8.dp).fillMaxWidth().glass(P, 28.dp).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ sel.clear() }) { Icon(Icons.Default.Close, null, tint = P.ink) }
                    Text("${sel.size} Selected", Modifier.weight(1f), color = P.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    IconButton({ clip.setText(AnnotatedString(msgs.filter { it.id in sel && it.kind == "t" }.joinToString("\n") { it.text })); sel.clear() }) { Icon(Icons.Default.ContentCopy, null, tint = P.ink) }
                    IconButton({ fwd = msgs.filter { it.id in sel }; sel.clear() }) { Icon(Icons.Default.Forward, null, tint = P.ink) }
                    IconButton({ val ids = sel.toList(); st.put(n, msgs.filter { it.id !in ids }); sel.clear() }) { Icon(Icons.Default.Delete, null, tint = RED) }
                } else Row(Modifier.padding(10.dp, 8.dp).fillMaxWidth().pointerInput(Unit) { detectVerticalDragGestures { _, dy -> if (dy < -20) prof = true } }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(46.dp).frost(st.dark, P, CircleShape).clickable { back() }, Alignment.Center) { Icon(Icons.Default.ArrowBack, null, tint = P.ink) }
                    Row(Modifier.weight(1f).height(52.dp).frost(st.dark, P, CircleShape).clickable { prof = true }.padding(start = 5.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.clickable { Snd.pop(); photo = true }) { Ava(st, P, n, 40.dp) }
                        Column(Modifier.padding(start = 8.dp)) { Text(st.nick[n] ?: n, color = P.ink, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 23.sp, maxLines = 1); Text(if (typing) "typing..." else "online", color = P.acc, fontSize = 13.sp, lineHeight = 15.sp) }
                    }
                    Row(Modifier.height(52.dp).frost(st.dark, P, CircleShape).padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton({ add("c", "Video call · Not answered"); Snd.send() }, Modifier.size(36.dp)) { Icon(modifier = Modifier.size(22.dp), imageVector = Icons.Default.Videocam, contentDescription = null, tint = P.ink) }
                        IconButton({ add("c", "Audio call · Not answered"); Snd.send() }, Modifier.size(36.dp)) { Icon(modifier = Modifier.size(22.dp), imageVector = Icons.Default.Call, contentDescription = null, tint = P.ink) }
                        Box { IconButton({ more = true }, Modifier.size(36.dp)) { Icon(modifier = Modifier.size(22.dp), imageVector = Icons.Default.MoreVert, contentDescription = null, tint = P.ink) }
                        }
                    }
                }
            }
            search?.let { q -> Row(Modifier.padding(horizontal = 12.dp).fillMaxWidth().frost(st.dark, P, CircleShape).padding(16.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(q, { search = it }, Modifier.weight(1f), textStyle = TextStyle(color = P.ink, fontSize = 16.sp), singleLine = true, decorationBox = { f -> if (q.isEmpty()) Text("Search messages", color = P.ink.copy(.45f)); f() })
                Text("${shown.size}", color = P.acc); Spacer(Modifier.width(10.dp)); Icon(Icons.Default.Close, null, tint = P.ink, modifier = Modifier.clickable { search = null }) } }
            msgs.find { it.id == pinned && !it.unsent }?.let { pm -> Row(Modifier.padding(12.dp, 4.dp).fillMaxWidth().frost(st.dark, P, RoundedCornerShape(18.dp)).clickable { jump(pm.id) }.padding(14.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(3.dp, 32.dp).background(P.acc)); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) { Text("Pinned message", color = P.acc, fontSize = 13.sp, fontWeight = FontWeight.SemiBold); Text(if (pm.kind == "t") pm.text else "Attachment", color = P.ink, fontSize = 13.sp, maxLines = 1) }
                Icon(Icons.Default.Close, null, tint = P.ink.copy(.6f), modifier = Modifier.clickable { pinned = 0L; pr.edit().remove("p_$n").apply() }) } }
            }
            Column(Modifier.align(Alignment.BottomCenter).onSizeChanged { botPx = it.height }) {
            if (attach) AttachSheet(P, { attach = false }, { u, cap -> addImgs(u); if (cap.isNotBlank()) add("t", cap) }, { attach = false; camOn = true }, { attach = false; add("f", it); Snd.send() }) { la, lo -> attach = false; add("l", "$la,$lo"); Snd.send() }
            if (ls.canScrollBackward) Box(Modifier.align(Alignment.End).padding(end = 14.dp).size(42.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(P.a).clickable { scope.launch { ls.animateScrollToItem(0) } }, Alignment.Center) { Icon(Icons.Default.KeyboardArrowDown, null, tint = P.ink) }
            if (selMode) Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (sel.size == 1) Row(Modifier.weight(1f).glass(P, 30.dp).clickable { replyTo = msgs.find { it.id == sel[0] }; sel.clear() }.padding(16.dp), horizontalArrangement = Arrangement.Center) { Text("Reply  ", color = P.ink); Icon(Icons.Default.Reply, null, tint = P.ink) }
                Row(Modifier.weight(1f).glass(P, 30.dp).clickable { fwd = msgs.filter { it.id in sel }; sel.clear() }.padding(16.dp), horizontalArrangement = Arrangement.Center) { Icon(Icons.Default.Forward, null, tint = P.ink); Text("  Forward", color = P.ink) }
            } else {
                Column(Modifier.padding(8.dp, 6.dp).fillMaxWidth().frost(st.dark, P, RoundedCornerShape(26.dp)).animateContentSize()) {
                (editing ?: replyTo)?.let { b -> Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (editing != null) Icons.Default.Edit else Icons.Default.Reply, null, tint = P.acc); Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) { Text(if (editing != null) "Edit message" else "Reply to " + if (b.mine) "yourself" else st.nick[n] ?: n, color = P.acc, fontWeight = FontWeight.Bold, fontSize = 14.sp); Text(if (b.kind == "t") b.text else "Attachment", color = P.ink.copy(.7f), maxLines = 1) }
                    Icon(Icons.Default.Close, null, tint = P.ink, modifier = Modifier.clickable { editing = null; replyTo = null; input = "" }) } }
                AnimatedVisibility(hint, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut(), modifier = Modifier.align(Alignment.End)) {
                    Text("Voice ke liye mic dabaye rakho, chhodte hi send", color = P.ink, fontSize = 13.sp,
                        modifier = Modifier.padding(end = 14.dp).glass(P, 14.dp).padding(12.dp, 8.dp)) }
                Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.weight(1f).animateContentSize(spring(.8f, 500f)), verticalAlignment = Alignment.Bottom) {
                        val es by animateFloatAsState(if (emoji) 1.25f else 1f, spring(.4f), label = "es")
                        IconButton({ attach = false; Snd.pop(); if (emoji) { toKb = true; fr.requestFocus(); kb?.show() } else { emoji = true; kb?.hide() } }, Modifier.size(54.dp)) { Icon(if (emoji) Icons.Default.Keyboard else Icons.Outlined.SentimentSatisfiedAlt, null, tint = if (emoji) P.acc else P.ink.copy(.7f), modifier = Modifier.size(33.dp).scale(es)) }
                        fun cur() = lay?.takeIf { glideCur }?.let { it.getCursorRect(tfv.selection.start.coerceAtMost(it.layoutInput.text.length)).center }
                        if (tfv.text != input) tfv = TextFieldValue(input, TextRange(input.length))
                        BasicTextField(tfv, { tfv = it; input = it.text }, Modifier.weight(1f).focusRequester(fr).padding(vertical = 10.dp)
                            .magnifier(sourceCenter = { cur() ?: Offset.Unspecified }, magnifierCenter = { cur()?.let { Offset(it.x, it.y - 70.dp.toPx()) } ?: Offset.Unspecified }, zoom = 1.6f)
                            .pointerInput(Unit) { detectHorizontalDragGestures(onDragStart = { glideCur = true; fr.requestFocus() }, onDragEnd = { glideCur = false }, onDragCancel = { glideCur = false }) { ch, _ -> ch.consume(); lay?.let { tfv = tfv.copy(selection = TextRange(it.getOffsetForPosition(ch.position))) } } }, onTextLayout = { lay = it }, textStyle = TextStyle(color = P.ink, fontSize = 20.sp), maxLines = 6, cursorBrush = SolidColor(P.acc),
                            decorationBox = { f -> if (input.isEmpty()) Text("Message", color = P.ink.copy(.4f), fontSize = 20.sp); f() })
                        val rot by animateFloatAsState(if (attach) -45f else 0f, spring(), label = "r")
                        val wig by rememberInfiniteTransition(label = "w").animateFloat(-12f, 12f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "wv")
                        AnimatedVisibility(input.isEmpty(), enter = scaleIn() + expandHorizontally(), exit = scaleOut() + shrinkHorizontally()) { Row {
                            IconButton({ attach = !attach; emoji = false; kb?.hide() }, Modifier.size(46.dp)) { Icon(Icons.Default.AttachFile, null, tint = P.ink.copy(.75f), modifier = Modifier.size(29.dp).rotate(if (attach) rot else wig)) }
                            IconButton({ attach = false; emoji = false; kb?.hide(); camOn = true }, Modifier.size(46.dp)) { Icon(Icons.Default.PhotoCamera, null, tint = P.ink.copy(.75f), modifier = Modifier.size(28.dp)) }
                        } }
                    }
                    Box(Modifier.size(52.dp).scale(if (recording) 1.3f else 1f).clip(CircleShape).background(if (recording) RED else P.acc).pointerInput(n) {
                        detectTapGestures(onPress = {
                            if (input.isNotBlank()) { if (tryAwaitRelease()) send() }
                            else if (!granted(ctx, Manifest.permission.RECORD_AUDIO)) mic.launch(Manifest.permission.RECORD_AUDIO)
                            else if (voice.start(ctx)) {
                                recording = true; hap.performHapticFeedback(HapticFeedbackType.LongPress)
                                val released = tryAwaitRelease()
                                recording = false
                                val v = voice.stop()
                                if (released && v != null) { add("v", v); Snd.send() } else hint = true
                            }
                        })
                    }, Alignment.Center) {
                        Icon(if (input.isNotBlank()) Icons.Default.Send else Icons.Default.Mic, null, tint = P.a, modifier = Modifier.size(27.dp))
                    }
                }
            }
            }
            Box(Modifier.fillMaxWidth().height(with(den) { space.toDp() })) { if (emoji && !selMode) {
                val em = listOf("😂","😘","❤","😍","😊","😁","👍","😭","☺","😔","😄","💋","😒","😳","😜","🙈","😉","😃","😢","😝","😡","😱","😏","😞","😅","😚","🙉","😀","😌","😆","😋","👌","😤","😐","👎","💀","🤖","😮","😪","🎃","🥹","🙁","🧑‍🍳","📒","😴","🥰","😎","🤔","🙏","💪","🔥","👏","🎉","✨","🌹","🌙","⭐","🍕","☕","🎂","🎁","📞","🤣","😇","🥳","😬").plus(listOf(0x1F600..0x1F64F, 0x1F400..0x1F43F, 0x1F345..0x1F37F, 0x1F440..0x1F450, 0x1F493..0x1F49F).flatMap { r -> r.map { String(Character.toChars(it)) } }).distinct().chunked(8)
                Column(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp, 24.dp, 0.dp, 0.dp)).background(P.a.copy(.97f)).padding(top = 12.dp).navigationBarsPadding()) {
                    Row(Modifier.padding(horizontal = 14.dp).fillMaxWidth().clip(CircleShape).background(P.ink.copy(.07f)).padding(14.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Search, null, tint = P.ink.copy(.5f)); Spacer(Modifier.width(10.dp)); Text("Search", color = P.ink.copy(.45f)) }
                    LazyColumn(Modifier.weight(1f).padding(top = 6.dp)) { items(em) { r -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        r.forEach { e -> Text(e, fontSize = 30.sp, modifier = Modifier.clip(CircleShape).clickable { input += e; Snd.pop() }.padding(6.dp)) } } } }
                    Row(Modifier.fillMaxWidth().padding(8.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.weight(1f))
                        Row(Modifier.clip(CircleShape).background(P.ink.copy(.07f)).padding(4.dp)) { listOf("Emoji", "GIFs", "Stickers").forEachIndexed { i, t ->
                            Text(t, color = P.ink.copy(if (i == 0) 1f else .5f), fontWeight = FontWeight.Medium, modifier = Modifier.clip(CircleShape).background(if (i == 0) P.a else Color.Transparent).padding(14.dp, 8.dp)) } }
                        Box(Modifier.weight(1f), Alignment.CenterEnd) { Icon(Icons.Default.Backspace, null, tint = P.ink, modifier = Modifier.size(42.dp).clip(CircleShape).clickable { if (input.isNotEmpty()) input = input.substring(0, input.offsetByCodePoints(input.length, -1)) }.padding(9.dp)) }
                    }
                }
            } }
            }
        }
        AnimatedVisibility(menu != null, enter = fadeIn(), exit = fadeOut()) {
            BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black.copy(.3f)).clickable { menu = null }) {
                val m = menu ?: return@BoxWithConstraints
                val hPx = with(LocalDensity.current) { maxHeight.toPx() }; val mH = with(LocalDensity.current) { 450.dp.toPx() }
                val y = (menuY + 8f).coerceAtMost(hPx - mH - 40f).coerceAtLeast(100f)
                Column(Modifier.align(if (m.mine) Alignment.TopEnd else Alignment.TopStart).offset { IntOffset(0, y.toInt()) }.padding(horizontal = 14.dp).width(290.dp).pop()
                    .frost(st.dark, P, RoundedCornerShape(22.dp)).clickable(enabled = false) {}) {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(8.dp)) { listOf("❤️", "👍", "👎", "🔥", "🥰", "👏", "😂", "😮", "😢", "🎉", "🙏").forEach { e ->
                        Text(e, fontSize = 30.sp, modifier = Modifier.pop().clip(CircleShape).clickable { react(m.id, e); menu = null }.padding(5.dp)) } }
                    MenuItem(Icons.Default.Reply, "Reply", P) { replyTo = m; editing = null; menu = null }
                    if (m.kind == "t") MenuItem(Icons.Default.ContentCopy, "Copy", P) { clip.setText(AnnotatedString(m.text)); menu = null }
                    MenuItem(Icons.Default.Forward, "Forward", P) { fwd = listOf(m); menu = null }
                    MenuItem(Icons.Default.PushPin, "Pin", P) { pinned = m.id; pr.edit().putLong("p_$n", m.id).apply(); menu = null }
                    if (m.mine && m.kind == "t" && !m.unsent) MenuItem(Icons.Default.Edit, "Edit", P) { editing = m; replyTo = null; input = m.text; menu = null }
                    if (m.mine && !m.unsent) MenuItem(Icons.Default.Undo, "Unsend", P) { upd(m) { it.copy(unsent = true) }; menu = null }
                    MenuItem(Icons.Default.Delete, "Delete", P, RED) { st.put(n, msgs.filter { it.id != m.id }); menu = null }
                }
            }
        }
        if (more) Box(Modifier.fillMaxSize().clickable { more = false }) {
            Column(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 66.dp, end = 12.dp).width(230.dp).pop().frost(st.dark, P, RoundedCornerShape(22.dp))) {
                MenuItem(Icons.Default.Search, "Search", P) { more = false; search = "" }
                MenuItem(Icons.Default.Person, "View profile", P) { more = false; prof = true }
                MenuItem(Icons.Default.Delete, "Delete chat", P, RED) { more = false; st.put(n, emptyList()) }
            } }
        web?.let { InAppBrowser(if (it.startsWith("www")) "https://$it" else it, P) { web = null } }
        if (photo) PhotoPreview(st, P, n, { photo = false; prof = true }) { photo = false }
        fwd?.let { f -> AlertDialog({ fwd = null }, containerColor = P.a.copy(.95f), title = { Text("Forward to", color = P.ink) },
            text = { Column { names.forEach { t -> TextButton({ f.forEach { add(it.kind, it.text, true, t) }; Snd.send(); fwd = null }) { Text(st.nick[t] ?: t, color = P.acc, fontSize = 17.sp) } } } }, confirmButton = {}) }
        mapMsg?.let { m -> val ll = m.text.split(",").map { it.toDouble() }
            Dialog({ mapMsg = null }, DialogProperties(usePlatformDefaultWidth = false)) {
                Box(Modifier.fillMaxSize().padding(14.dp).clip(RoundedCornerShape(28.dp)).background(P.a)) {
                    OsmMap(ll[0], ll[1], 17.0, true, Modifier.fillMaxSize())
                    Row(Modifier.align(Alignment.TopCenter).padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(46.dp).clip(CircleShape).background(P.a).clickable { mapMsg = null }, Alignment.Center) { Icon(Icons.Default.ArrowBack, null, tint = P.ink) }
                        Spacer(Modifier.weight(1f))
                        Text("Open in Maps", Modifier.clip(CircleShape).background(P.a).clickable { openUrl(ctx, "https://www.google.com/maps/search/?api=1&query=${ll[0]},${ll[1]}") }.padding(18.dp, 12.dp), color = P.acc, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f)); Spacer(Modifier.size(46.dp))
                    }
                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(P.a).padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Ava(st, P, if (m.mine) "me" else n, 48.dp); Spacer(Modifier.width(12.dp))
                            Column { Text(if (m.mine) st.meName else st.nick[n] ?: n, color = P.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp); Text("Shared location · ${hm(m.ts)}", color = P.ink.copy(.6f), fontSize = 13.sp) } }
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth().clip(CircleShape).background(P.acc).clickable { openUrl(ctx, "https://www.google.com/maps/dir/?api=1&destination=${ll[0]},${ll[1]}") }.padding(14.dp), horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Default.Directions, null, tint = P.a); Text("  Directions", color = P.a, fontWeight = FontWeight.Bold) }
                    }
                }
            } }
        viewer?.let { (ps, i0) -> Dialog({ viewer = null }, DialogProperties(usePlatformDefaultWidth = false)) {
            val pst = rememberPagerState(i0) { ps.size }
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                HorizontalPager(pst) { i -> val b = remember(ps[i]) { loadHQ(ps[i]) }
                    if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                Row(Modifier.statusBarsPadding().padding(14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(.15f)).clickable { viewer = null }, Alignment.Center) { Icon(Icons.Default.Close, null, tint = Color.White) }
                    Spacer(Modifier.weight(1f)); Text("${pst.currentPage + 1} / ${ps.size}", color = Color.White, fontSize = 16.sp); Spacer(Modifier.weight(1f)); Spacer(Modifier.size(44.dp))
                }
            } } }
        AnimatedVisibility(prof, enter = slideInVertically(spring(.8f, 300f)) { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            ContactProfile(st, P, n, msgs, { pk = "a"; picker.launch("image/*") }, { v -> add("c", if (v) "Video call · Not answered" else "Audio call · Not answered"); Snd.send() }) { prof = false }
        }
        if (camOn) CameraScreen({ camOn = false }, { camOn = false; add("i", it); Snd.send() }) { camOn = false; add("m", it); Snd.send() }
    }
}

fun emojiOnly(m: Msg) = m.kind == "t" && m.text.isNotBlank() && m.text.trim().length <= 40 &&
    m.text.trim().codePoints().allMatch { it >= 0x1F000 || it in 0x2600..0x27BF || it == 0x200D || it == 0xFE0F || it in 0x2B00..0x2BFF }

fun emoSize(t: String): TextUnit {
    val b = java.text.BreakIterator.getCharacterInstance(); b.setText(t.trim()); var n = 0
    while (b.next() != java.text.BreakIterator.DONE) n++
    return when (n) { 1 -> 96.sp; 2 -> 64.sp; 3 -> 50.sp; else -> 38.sp }
}

fun Modifier.frost(dark: Boolean, P: Pal, sh: Shape) = this.shadow(6.dp, sh, ambientColor = Color.Black.copy(.35f), spotColor = Color.Black.copy(.35f)).clip(sh)
    .background(if (dark) P.a.copy(.8f) else Color.White.copy(.8f))
    .background(Brush.verticalGradient(listOf(Color.White.copy(if (dark) .1f else .55f), Color.White.copy(if (dark) .02f else .1f))))
    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(if (dark) .3f else 1f), Color.White.copy(if (dark) .06f else .4f))), sh)

val LINK = Regex("(https?://|www\\.)\\S+")
fun linked(t: String) = androidx.compose.ui.text.buildAnnotatedString { append(t); LINK.findAll(t).forEach { addStyle(androidx.compose.ui.text.SpanStyle(color = Color(0xFF2481CC), textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline), it.range.first, it.range.last + 1) } }
fun openLink(ctx: Context, u: String) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(if (u.startsWith("www")) "https://$u" else u)).putExtras(Bundle().apply { putBinder("android.support.customtabs.extra.SESSION", null) })) } }

@Composable fun SheetRow(ic: ImageVector, t: String, s: String, P: Pal, go: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { Snd.pop(); go() }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(P.acc), Alignment.Center) { Icon(ic, null, tint = P.a) }
        Spacer(Modifier.width(14.dp)); Column { Text(t, color = P.ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Text(s, color = P.ink.copy(.55f), fontSize = 13.sp) }
    }
}

@Composable fun Thumb(path: String) {
    val b = bmp(path, 4)
    if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun Album(ps: List<String>, onLong: () -> Unit, open: (Int) -> Unit) {
    val rows = if (ps.size == 3) listOf(listOf(0), listOf(1, 2)) else (0 until minOf(ps.size, 4)).toList().chunked(2)
    Column(Modifier.width(300.dp).clip(RoundedCornerShape(Cfg.co.dp)), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEach { r -> Row(Modifier.fillMaxWidth().height(if (r.size == 1) 200.dp else 149.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            r.forEach { i -> Box(Modifier.weight(1f).fillMaxHeight().combinedClickable(onClick = { open(i) }, onLongClick = onLong)) {
                Thumb(ps[i]); if (i == 3 && ps.size > 4) Box(Modifier.fillMaxSize().background(Color.Black.copy(.5f)), Alignment.Center) { Text("+${ps.size - 4}", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold) } } } } }
    }
}
