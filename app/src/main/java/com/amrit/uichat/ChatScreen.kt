@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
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
@Composable fun Bubble(m: Msg, P: Pal, all: List<Msg>, onTap: () -> Unit, onLong: () -> Unit, onOpen: (List<String>, Int) -> Unit = { _, _ -> }) {
    if (m.kind == "c") {
        Box(Modifier.fillMaxWidth().pop().combinedClickable(onClick = onTap, onLongClick = onLong), Alignment.Center) {
            Row(Modifier.clip(CircleShape).background(RED.copy(.16f)).border(1.dp, RED.copy(.5f), CircleShape).padding(14.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (m.text.startsWith("Video")) Icons.Default.Videocam else Icons.Default.Call, null, tint = RED, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp)); Text(m.text, color = RED, fontSize = 14.sp, fontWeight = FontWeight.Medium); Spacer(Modifier.width(8.dp)); Text(hm(m.ts), color = RED.copy(.7f), fontSize = 11.sp)
            }
        }
        return
    }
    val s = remember { Animatable(.7f) }; LaunchedEffect(Unit) { s.animateTo(1f, spring(.55f, 350f)) }
    val u by animateFloatAsState(if (m.unsent) 1f else 0f, tween(700), label = "u")
    val fg = if (m.mine) P.meInk else P.ink
    val emo = emojiOnly(m); val bare = (m.kind == "i" || m.kind == "g" || m.kind == "l" || emo) && !m.unsent
    Box(Modifier.fillMaxWidth().graphicsLayer { scaleX = s.value; scaleY = s.value; alpha = s.value.coerceIn(0f, 1f); transformOrigin = TransformOrigin(if (m.mine) 1f else 0f, 1f) },
        contentAlignment = if (m.mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(Modifier.widthIn(max = 290.dp).clip(RoundedCornerShape(Cfg.co.dp, Cfg.co.dp, if (m.mine) 6.dp else Cfg.co.dp, if (m.mine) Cfg.co.dp else 6.dp))
            .background(if (bare) Color.Transparent else if (m.mine) P.me else P.them.copy(.9f)).combinedClickable(onClick = onTap, onLongClick = onLong).padding(if (bare) PaddingValues(0.dp) else PaddingValues(14.dp, 9.dp))) {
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
                    "t" -> if (emo) Box { Text(m.text, fontSize = 58.sp, modifier = Modifier.padding(bottom = 22.dp)); Box(Modifier.align(Alignment.BottomEnd).background(Color.Black.copy(.45f), CircleShape).padding(7.dp, 2.dp)) { Foot(m, Color.White) } } else Row(verticalAlignment = Alignment.Bottom) { Text(m.text, color = fg, fontSize = Cfg.ts.sp, modifier = Modifier.weight(1f, fill = false)); Spacer(Modifier.width(10.dp)); Foot(m, fg) }
                    else -> {
                        when (m.kind) {
                            "i" -> { val b = remember(m.text) { runCatching { BitmapFactory.decodeFile(m.text, BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap() }.getOrNull() }
                                if (b != null) Box { Image(b, null, Modifier.size(220.dp).clip(RoundedCornerShape(Cfg.co.dp)).combinedClickable(onClick = { onOpen(listOf(m.text), 0) }, onLongClick = onLong), contentScale = ContentScale.Crop); Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).background(Color.Black.copy(.45f), CircleShape).padding(7.dp, 2.dp)) { Foot(m, Color.White) } } }
                            "g" -> { val ps = m.text.split("|")
                                Box { Album(ps, onLong) { onOpen(ps, it) }; Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).background(Color.Black.copy(.45f), CircleShape).padding(7.dp, 2.dp)) { Foot(m, Color.White) } } }
                            "f" -> Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.AttachFile, null, tint = fg); Spacer(Modifier.width(6.dp)); Text(m.text, color = fg, fontSize = 15.sp) }
                            "l" -> { val ll = m.text.split(",").map { it.toDouble() }
                                Box(Modifier.size(230.dp, 140.dp).clip(RoundedCornerShape(16.dp))) {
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
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val ls = rememberLazyListState(); val clip = LocalClipboardManager.current
    val msgs = st.chats[n]!!
    var input by remember { mutableStateOf("") }; var replyTo by remember { mutableStateOf<Msg?>(null) }; var editing by remember { mutableStateOf<Msg?>(null) }
    var menu by remember { mutableStateOf<Msg?>(null) }; var fwd by remember { mutableStateOf<List<Msg>?>(null) }
    var prof by remember { mutableStateOf(false) }; var photo by remember { mutableStateOf(false) }; var attach by remember { mutableStateOf(false) }
    var typing by remember { mutableStateOf(false) }; var pk by remember { mutableStateOf("i") }; var mapMsg by remember { mutableStateOf<Msg?>(null) }
    var vmode by remember { mutableStateOf(false) }; var hint by remember { mutableStateOf(false) }; var emoji by remember { mutableStateOf(false) }
    LaunchedEffect(hint) { if (hint) { delay(2200); hint = false } }
    val sel = remember { mutableStateListOf<Long>() }; val selMode = sel.isNotEmpty()
    val pos = remember { mutableMapOf<Long, Float>() }; var menuY by remember { mutableStateOf(0f) }; var atab by remember { mutableStateOf(0) }
    var viewer by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    val kb = LocalSoftwareKeyboardController.current; val ime = WindowInsets.isImeVisible
    LaunchedEffect(ime) { if (ime) emoji = false }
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
    val multi = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { us: List<Uri> ->
        val ps = us.map { u -> val f = File(ctx.filesDir, "img${System.nanoTime()}"); ctx.contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }; f.path }
        if (ps.size == 1) add("i", ps[0]) else if (ps.size > 1) add("g", ps.joinToString("|")); if (ps.isNotEmpty()) Snd.send()
    }
    val cam = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { b: android.graphics.Bitmap? ->
        if (b != null) { val f = File(ctx.filesDir, "cam${System.nanoTime()}"); f.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }; add("i", f.path); Snd.send() }
    }
    fun locGo() { if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) shareLoc() else perm.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
    fun send() {
        val e = editing
        if (e != null) upd(e) { it.copy(text = input.trim(), edited = true) } else add("t", input.trim(), rp = replyTo?.id ?: 0)
        Snd.send(); input = ""; editing = null; replyTo = null
        if (n != "Saved" && e == null) scope.launch { delay(500); typing = true; delay(1300); typing = false
            add("t", listOf("Haan", "Thik hai", "Jao khao peeyo", "Kya kar rahe ho", "Ok", "Hlo").random(), mine = false); Snd.recv() }
    }
    LaunchedEffect(msgs.size, typing) { if (msgs.isNotEmpty()) ls.animateScrollToItem(msgs.size) }
    BackHandler(menu != null || selMode || prof || photo) { menu = null; sel.clear(); prof = false; photo = false }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(P.a, P.b)))) {
        CtImg(curCT(st), if (st.dark) .55f else .9f, Modifier.fillMaxSize())
        Box(Modifier.fillMaxWidth().height(150.dp).background(Brush.verticalGradient(listOf(P.a.copy(.6f), Color.Transparent))))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            AnimatedContent(selMode, label = "top") { sm ->
                if (sm) Row(Modifier.padding(12.dp, 8.dp).fillMaxWidth().glass(P, 28.dp).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ sel.clear() }) { Icon(Icons.Default.Close, null, tint = P.ink) }
                    Text("${sel.size} Selected", Modifier.weight(1f), color = P.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    IconButton({ clip.setText(AnnotatedString(msgs.filter { it.id in sel && it.kind == "t" }.joinToString("\n") { it.text })); sel.clear() }) { Icon(Icons.Default.ContentCopy, null, tint = P.ink) }
                    IconButton({ fwd = msgs.filter { it.id in sel }; sel.clear() }) { Icon(Icons.Default.Forward, null, tint = P.ink) }
                    IconButton({ val ids = sel.toList(); st.put(n, msgs.filter { it.id !in ids }); sel.clear() }) { Icon(Icons.Default.Delete, null, tint = RED) }
                } else Row(Modifier.padding(10.dp, 8.dp).fillMaxWidth().pointerInput(Unit) { detectVerticalDragGestures { _, dy -> if (dy < -20) prof = true } }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(46.dp).clip(CircleShape).background(P.a.copy(.93f)).clickable { back() }, Alignment.Center) { Icon(Icons.Default.ArrowBack, null, tint = P.ink) }
                    Row(Modifier.weight(1f).clip(CircleShape).background(P.a.copy(.93f)).clickable { prof = true }.padding(5.dp, 5.dp, 12.dp, 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.clickable { Snd.pop(); photo = true }) { Ava(st, P, n, 38.dp) }
                        Column(Modifier.padding(start = 8.dp)) { Text(st.nick[n] ?: n, color = P.ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1); Text(if (typing) "typing..." else "online", color = P.acc, fontSize = 11.sp) }
                    }
                    Row(Modifier.clip(CircleShape).background(P.a.copy(.93f))) {
                        IconButton({ add("c", "Video call · Not answered"); Snd.send() }, Modifier.size(40.dp)) { Icon(Icons.Default.Videocam, null, tint = P.ink) }
                        IconButton({ add("c", "Audio call · Not answered"); Snd.send() }, Modifier.size(40.dp)) { Icon(Icons.Default.Call, null, tint = P.ink) }
                        IconButton({ prof = true }, Modifier.size(40.dp)) { Icon(Icons.Default.MoreVert, null, tint = P.ink) }
                    }
                }
            }
            LazyColumn(Modifier.weight(1f), state = ls, contentPadding = PaddingValues(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(msgs, key = { it.id }) { m ->
                    val on = m.id in sel
                    fun toggle() { if (on) sel.remove(m.id) else sel.add(m.id) }
                    Row(Modifier.fillMaxWidth().background(if (on) P.acc.copy(.22f) else Color.Transparent), verticalAlignment = Alignment.CenterVertically) {
                        AnimatedVisibility(selMode, enter = expandHorizontally() + fadeIn(), exit = shrinkHorizontally() + fadeOut()) {
                            Box(Modifier.padding(start = 10.dp).size(24.dp).clip(CircleShape).border(2.dp, P.ink.copy(.6f), CircleShape).background(if (on) P.acc else Color.Transparent), Alignment.Center) {
                                if (on) Icon(Icons.Default.Check, null, tint = P.a, modifier = Modifier.size(16.dp)) }
                        }
                        Box(Modifier.weight(1f).padding(horizontal = 12.dp).onGloballyPositioned { pos[m.id] = it.positionInRoot().y + it.size.height }) {
                            Bubble(m, P, msgs, { if (selMode) toggle() else if (m.kind == "l" && !m.unsent) mapMsg = m else { Snd.pop(); menuY = pos[m.id] ?: 600f; menu = m } }, { Snd.pop(); if (!on) sel.add(m.id) }) { l, i -> if (selMode) toggle() else viewer = l to i }
                        }
                    }
                }
                if (typing) item { Row(Modifier.padding(start = 12.dp).clip(RoundedCornerShape(20.dp)).background(P.them).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    val t = rememberInfiniteTransition(label = "t")
                    repeat(3) { i -> val y by t.animateFloat(0f, -8f, infiniteRepeatable(tween(400, i * 120), RepeatMode.Reverse), label = "y")
                        Box(Modifier.offset(y = y.dp).size(8.dp).clip(CircleShape).background(P.ink.copy(.6f))) } } }
            }
            AnimatedVisibility(attach && !selMode, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                Column(Modifier.padding(horizontal = 12.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(P.a.copy(.97f)).border(1.dp, P.ink.copy(.08f), RoundedCornerShape(28.dp)).padding(10.dp)) {
                    AnimatedContent(atab, label = "at") { t ->
                        Column {
                            when (t) {
                                0 -> SheetRow(Icons.Default.Image, "Gallery", "Send a photo from your gallery", P) { attach = false; pk = "i"; multi.launch("image/*") }
                                1 -> SheetRow(Icons.Default.AttachFile, "Files", "Browse your file system", P) { attach = false; pk = "f"; picker.launch("*/*") }
                                2 -> SheetRow(Icons.Default.PhotoCamera, "Camera", "Take a photo and send it", P) { attach = false; cam.launch(null) }
                                else -> { SheetRow(Icons.Default.LocationOn, "Send my location", "Share where you are right now", P) { attach = false; locGo() }
                                    SheetRow(Icons.Default.MyLocation, "Share live location", "Receiver can open the full map", P) { attach = false; locGo() } }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(CircleShape).background(P.ink.copy(.06f)).padding(4.dp)) {
                        listOf(Icons.Default.Image to "Gallery", Icons.Default.AttachFile to "File", Icons.Default.PhotoCamera to "Camera", Icons.Default.LocationOn to "Location").forEachIndexed { i, t ->
                            Column(Modifier.weight(1f).clip(CircleShape).background(if (atab == i) P.a else Color.Transparent).clickable { Snd.pop(); atab = i }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(t.first, null, tint = if (atab == i) P.acc else P.ink.copy(.6f)); Text(t.second, fontSize = 11.sp, color = if (atab == i) P.acc else P.ink.copy(.6f)) }
                        }
                    }
                }
            }
            if (selMode) Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (sel.size == 1) Row(Modifier.weight(1f).glass(P, 30.dp).clickable { replyTo = msgs.find { it.id == sel[0] }; sel.clear() }.padding(16.dp), horizontalArrangement = Arrangement.Center) { Text("Reply  ", color = P.ink); Icon(Icons.Default.Reply, null, tint = P.ink) }
                Row(Modifier.weight(1f).glass(P, 30.dp).clickable { fwd = msgs.filter { it.id in sel }; sel.clear() }.padding(16.dp), horizontalArrangement = Arrangement.Center) { Icon(Icons.Default.Forward, null, tint = P.ink); Text("  Forward", color = P.ink) }
            } else {
                (editing ?: replyTo)?.let { b -> Row(Modifier.padding(12.dp, 6.dp).fillMaxWidth().glass(P, 16.dp).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (editing != null) Icons.Default.Edit else Icons.Default.Reply, null, tint = P.acc); Spacer(Modifier.width(8.dp))
                    Text(if (b.kind == "t") b.text else "Attachment", Modifier.weight(1f), color = P.ink.copy(.7f), maxLines = 1)
                    Icon(Icons.Default.Close, null, tint = P.ink, modifier = Modifier.clickable { editing = null; replyTo = null; input = "" }) } }
                AnimatedVisibility(hint, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut(), modifier = Modifier.align(Alignment.End)) {
                    Text(if (vmode) "Hold to record video. Tap to switch to audio." else "Hold to record audio. Tap to switch to video.", color = P.ink, fontSize = 13.sp,
                        modifier = Modifier.padding(end = 14.dp).glass(P, 14.dp).padding(12.dp, 8.dp)) }
                Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.weight(1f).glass(P, 28.dp).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        val es by animateFloatAsState(if (emoji) 1.25f else 1f, spring(.4f), label = "es")
                        IconButton({ emoji = !emoji; attach = false; Snd.pop(); if (emoji) kb?.hide() else kb?.show() }) { Icon(if (emoji) Icons.Default.Keyboard else Icons.Default.EmojiEmotions, null, tint = if (emoji) P.acc else P.ink.copy(.7f), modifier = Modifier.scale(es)) }
                        BasicTextField(input, { input = it }, Modifier.weight(1f).padding(vertical = 10.dp), textStyle = TextStyle(color = P.ink, fontSize = 16.sp), cursorBrush = SolidColor(P.acc),
                            decorationBox = { f -> if (input.isEmpty()) Text("Message", color = P.ink.copy(.4f)); f() })
                        val rot by animateFloatAsState(if (attach) -45f else 0f, spring(), label = "r")
                        IconButton({ attach = !attach; emoji = false; kb?.hide() }) { Icon(Icons.Default.AttachFile, null, tint = P.ink.copy(.7f), modifier = Modifier.rotate(rot)) }
                    }
                    Box(Modifier.size(52.dp).clip(CircleShape).background(P.acc).combinedClickable(onClick = { if (input.isNotBlank()) send() else { vmode = !vmode; hint = true; Snd.pop() } },
                        onLongClick = { if (input.isBlank()) { add("f", if (vmode) "Video message · 0:05" else "Voice message · 0:05"); Snd.send() } }), Alignment.Center) {
                        val rr by animateFloatAsState(if (input.isNotBlank()) -35f else 0f, spring(.3f, 200f), label = "rr")
                        AnimatedContent(if (input.isNotBlank()) 0 else if (vmode) 2 else 1, transitionSpec = { (scaleIn(spring(.5f)) + fadeIn()) togetherWith (scaleOut() + fadeOut()) }, label = "act") { k ->
                            Icon(when (k) { 0 -> Icons.Default.Send; 2 -> Icons.Default.Videocam; else -> Icons.Default.Mic }, null, tint = P.a, modifier = Modifier.rotate(rr)) }
                    }
                }
            }
            AnimatedVisibility(emoji && !selMode, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                val em = listOf("😂","😘","❤","😍","😊","😁","👍","😭","☺","😔","😄","💋","😒","😳","😜","🙈","😉","😃","😢","😝","😡","😱","😏","😞","😅","😚","🙉","😀","😌","😆","😋","👌","😤","😐","👎","💀","🤖","😮","😪","🎃","🥹","🙁","🧑‍🍳","📒","😴","🥰","😎","🤔","🙏","💪","🔥","👏","🎉","✨","🌹","🌙","⭐","🍕","☕","🎂","🎁","📞","🤣","😇","🥳","😬").chunked(8)
                Column(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(24.dp, 24.dp, 0.dp, 0.dp)).background(P.a.copy(.97f)).padding(top = 12.dp)) {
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
            }
        }
        AnimatedVisibility(menu != null, enter = fadeIn(), exit = fadeOut()) {
            BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black.copy(.3f)).clickable { menu = null }) {
                val m = menu ?: return@BoxWithConstraints
                val hPx = with(LocalDensity.current) { maxHeight.toPx() }; val mH = with(LocalDensity.current) { 300.dp.toPx() }
                val y = (menuY + 8f).coerceAtMost(hPx - mH - 40f).coerceAtLeast(100f)
                Column(Modifier.align(if (m.mine) Alignment.TopEnd else Alignment.TopStart).offset { IntOffset(0, y.toInt()) }.padding(horizontal = 14.dp).width(220.dp).pop()
                    .clip(RoundedCornerShape(18.dp)).background(P.a.copy(.97f)).border(1.dp, P.ink.copy(.08f), RoundedCornerShape(18.dp)).clickable(enabled = false) {}) {
                    MenuItem(Icons.Default.Reply, "Reply", P) { replyTo = m; editing = null; menu = null }
                    if (m.kind == "t") MenuItem(Icons.Default.ContentCopy, "Copy", P) { clip.setText(AnnotatedString(m.text)); menu = null }
                    MenuItem(Icons.Default.Forward, "Forward", P) { fwd = listOf(m); menu = null }
                    if (m.mine && m.kind == "t" && !m.unsent) MenuItem(Icons.Default.Edit, "Edit", P) { editing = m; replyTo = null; input = m.text; menu = null }
                    if (m.mine && !m.unsent) MenuItem(Icons.Default.Undo, "Unsend", P) { upd(m) { it.copy(unsent = true) }; menu = null }
                    MenuItem(Icons.Default.Delete, "Delete", P, RED) { st.put(n, msgs.filter { it.id != m.id }); menu = null }
                }
            }
        }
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
                HorizontalPager(pst) { i -> val b = remember(ps[i]) { runCatching { BitmapFactory.decodeFile(ps[i], BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap() }.getOrNull() }
                    if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                Row(Modifier.statusBarsPadding().padding(14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(.15f)).clickable { viewer = null }, Alignment.Center) { Icon(Icons.Default.Close, null, tint = Color.White) }
                    Spacer(Modifier.weight(1f)); Text("${pst.currentPage + 1} / ${ps.size}", color = Color.White, fontSize = 16.sp); Spacer(Modifier.weight(1f)); Spacer(Modifier.size(44.dp))
                }
            } } }
        AnimatedVisibility(prof, enter = slideInVertically(spring(.8f, 300f)) { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            ContactProfile(st, P, n, msgs, { pk = "a"; picker.launch("image/*") }, { v -> add("c", if (v) "Video call · Not answered" else "Audio call · Not answered"); Snd.send() }) { prof = false }
        }
    }
}

fun emojiOnly(m: Msg) = m.kind == "t" && m.text.isNotBlank() && m.text.trim().length <= 16 &&
    m.text.trim().codePoints().allMatch { it >= 0x1F000 || it in 0x2600..0x27BF || it == 0x200D || it == 0xFE0F || it in 0x2B00..0x2BFF }

@Composable fun SheetRow(ic: ImageVector, t: String, s: String, P: Pal, go: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { Snd.pop(); go() }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(P.acc), Alignment.Center) { Icon(ic, null, tint = P.a) }
        Spacer(Modifier.width(14.dp)); Column { Text(t, color = P.ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Text(s, color = P.ink.copy(.55f), fontSize = 13.sp) }
    }
}

@Composable fun Thumb(path: String) {
    val b = remember(path) { runCatching { BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap() }.getOrNull() }
    if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun Album(ps: List<String>, onLong: () -> Unit, open: (Int) -> Unit) {
    val rows = if (ps.size == 3) listOf(listOf(0), listOf(1, 2)) else (0 until minOf(ps.size, 4)).toList().chunked(2)
    Column(Modifier.width(240.dp).clip(RoundedCornerShape(Cfg.co.dp)), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEach { r -> Row(Modifier.fillMaxWidth().height(if (r.size == 1) 160.dp else 119.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            r.forEach { i -> Box(Modifier.weight(1f).fillMaxHeight().combinedClickable(onClick = { open(i) }, onLongClick = onLong)) {
                Thumb(ps[i]); if (i == 3 && ps.size > 4) Box(Modifier.fillMaxSize().background(Color.Black.copy(.5f)), Alignment.Center) { Text("+${ps.size - 4}", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold) } } } } }
    }
}
