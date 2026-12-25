package com.amrit.uichat

import android.Manifest
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import android.content.ContentUris
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val BMP = android.util.LruCache<String, ImageBitmap>(80)
@Composable fun bmp(path: String, ss: Int): ImageBitmap? = produceState(BMP.get("$path$ss"), path) {
    if (value == null) value = withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = ss })?.asImageBitmap() }.getOrNull()?.also { BMP.put("$path$ss", it) } }
}.value

private val PREVIEW = java.util.concurrent.ConcurrentHashMap<String, Pair<String, ImageBitmap?>>()
@Composable fun LinkCard(link: String, fg: Color) {
    val url = if (link.startsWith("www")) "https://$link" else link
    val data by produceState(PREVIEW[url], url) {
        if (value == null) value = withContext(Dispatchers.IO) { runCatching {
            val html = java.net.URL(url).openConnection().apply { connectTimeout = 6000; readTimeout = 6000 }.getInputStream().bufferedReader().use { r -> val b = CharArray(300000); var n = 0; while (n < b.size) { val k = r.read(b, n, b.size - n); if (k < 0) break; n += k }; String(b, 0, n) }
            fun og(p: String) = Regex("og:$p\"[^>]*content=\"([^\"]+)").find(html)?.groupValues?.get(1)?.replace("&amp;", "&")
            val title = og("title") ?: Regex("<title[^>]*>([^<]+)").find(html)?.groupValues?.get(1) ?: url
            val img = og("image")?.let { i -> runCatching { java.net.URL(i).openStream().use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull() }
            (title to img).also { PREVIEW[url] = it }
        }.getOrNull() }
    }
    data?.let { (title, img) ->
        Column(Modifier.padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).background(fg.copy(.08f)).padding(10.dp)) {
            Text(Uri.parse(url).host ?: "", color = fg, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            Text(title, color = fg, fontSize = 14.sp, maxLines = 2)
            img?.let { Image(it, null, Modifier.padding(top = 6.dp).fillMaxWidth().aspectRatio((it.width.toFloat() / it.height).coerceIn(1f, 2f)).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop) }
        }
    }
}

@Composable fun AttachSheet(P: Pal, close: () -> Unit, images: (List<Uri>, String) -> Unit, camera: () -> Unit, file: (String) -> Unit, location: (Double, Double) -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(0) }; var cap by remember { mutableStateOf("") }; var albums by remember { mutableStateOf(false) }; var dots by remember { mutableStateOf(false) }
    var pics by remember { mutableStateOf(listOf<Pair<Uri, String>>()) }; var album by remember { mutableStateOf("All media") }
    val sel = remember { mutableStateListOf<Uri>() }
    var here by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    val root = android.os.Environment.getExternalStorageDirectory(); var dir by remember { mutableStateOf<java.io.File?>(null) }
    fun load() { runCatching {
        val base = MediaStore.Images.Media.EXTERNAL_CONTENT_URI; val out = mutableListOf<Pair<Uri, String>>()
        ctx.contentResolver.query(base, arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.BUCKET_DISPLAY_NAME), null, null, MediaStore.Images.Media.DATE_ADDED + " DESC")?.use {
            while (it.moveToNext()) out.add(ContentUris.withAppendedId(base, it.getLong(0)) to (it.getString(1) ?: "Other")) }
        pics = out
    } }
    val askPics = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { load() }
    val openIn = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { if (it.isNotEmpty()) images(it, "") }
    val askLoc = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) getLoc(ctx) { a, b -> here = a to b } }
    LaunchedEffect(Unit) { askPics.launch(if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE) }
    LaunchedEffect(tab) { if (tab == 2) askLoc.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
    var h by remember { mutableStateOf(0f) }; var off by remember { mutableStateOf(10000f) }
    fun mid() = h * .42f
    fun glide(to: Float) { scope.launch { animate(off, to, animationSpec = spring(.86f, 420f)) { v, _ -> off = v }; if (to >= h) close() } }
    fun settle(v: Float) = glide(when { v < -900f -> 0f; v > 900f -> if (off < mid()) mid() else h; off < mid() / 2 -> 0f; off < (mid() + h) / 2 -> mid(); else -> h })
    fun move(d: Float): Float { val old = off; off = (off + d).coerceIn(0f, h); return off - old }
    LaunchedEffect(h > 0f) { if (h > 0f) { off = h; glide(mid()) } }
    val full = h > 0f && off < mid() * .3f
    val nest = remember { object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource) = if (available.y < 0 && off > 0f) Offset(0f, move(available.y)) else Offset.Zero
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = if (available.y > 0 && source == NestedScrollSource.Drag) Offset(0f, move(available.y)) else Offset.Zero
        override suspend fun onPreFling(available: Velocity): Velocity = if (off > 1f && kotlin.math.abs(off - h * .42f) > 1f) { settle(available.y); available } else Velocity.Zero
    } }
    Dialog({ if (full) glide(mid()) else close() }, DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            h = constraints.maxHeight.toFloat()
            val wide = maxWidth >= 600.dp; val w = if (wide) maxWidth * .73f else maxWidth
            Box(Modifier.fillMaxSize().background(Color.Black.copy(if (h > 0f) .35f * (1f - off / h).coerceIn(0f, 1f) else 0f)).clickable { close() })
            val r = if (full) 0.dp else 26.dp
            Column(Modifier.align(Alignment.TopCenter).width(w).fillMaxHeight().offset { IntOffset(0, off.toInt()) }.clip(RoundedCornerShape(topStart = r, topEnd = r)).background(P.a).clickable(enabled = false) {}.nestedScroll(nest)) {
                Box(Modifier.fillMaxWidth().draggable(rememberDraggableState { move(it) }, Orientation.Vertical, onDragStopped = { settle(it) })) {
                    if (!full) Box(Modifier.align(Alignment.Center).padding(12.dp).size(46.dp, 5.dp).clip(CircleShape).background(P.ink.copy(.2f)))
                    else Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton({ if (dir != null) dir = dir?.parentFile?.takeIf { dir != root } else glide(mid()) }) { Icon(Icons.Default.ArrowBack, null, tint = P.ink) }
                        Box(Modifier.weight(1f), Alignment.Center) {
                            Text(if (tab == 0) "$album ▾" else if (tab == 1) "Select File" else "Location", color = P.ink, fontSize = 19.sp, modifier = Modifier.clickable { if (tab == 0) albums = true }.padding(8.dp))
                            DropdownMenu(albums, { albums = false }) {
                                (listOf("All media") + pics.map { it.second }.distinct()).forEach { n ->
                                    DropdownMenuItem({ Text(n + "   " + if (n == "All media") pics.size else pics.count { it.second == n }) }, { album = n; albums = false },
                                        leadingIcon = { Thumbnail(if (n == "All media") pics.firstOrNull()?.first else pics.firstOrNull { it.second == n }?.first, Modifier.size(36.dp).clip(RoundedCornerShape(6.dp))) }) } }
                        }
                        Box { IconButton({ dots = true }) { Icon(Icons.Default.MoreVert, null, tint = P.ink) }
                            DropdownMenu(dots, { dots = false }) { DropdownMenuItem({ Text("Open in...") }, { dots = false; openIn.launch("image/*") }) } }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    val bottom = PaddingValues(bottom = with(LocalDensity.current) { off.toDp() } + 100.dp)
                    when (tab) {
                        0 -> {
                            val shown = remember(pics, album) { pics.filter { album == "All media" || it.second == album }.map { it.first } }
                            LazyVerticalGrid(GridCells.Fixed(if (wide) 4 else 3), Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp), contentPadding = bottom) {
                                item { Box(Modifier.aspectRatio(1f).background(Color.Black).clickable { camera() }, Alignment.Center) { Icon(Icons.Default.PhotoCamera, null, tint = Color.White) } }
                                items(shown, key = { it.toString() }) { u ->
                                    Box(Modifier.aspectRatio(1f).clickable { if (!sel.remove(u)) sel.add(u) }) {
                                        Thumbnail(u, Modifier.fillMaxSize())
                                        Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(26.dp).clip(CircleShape).background(if (u in sel) P.acc else Color.Transparent).border(2.dp, Color.White, CircleShape), Alignment.Center) { if (u in sel) Text("${sel.indexOf(u) + 1}", color = Color.White, fontSize = 13.sp) }
                                    }
                                }
                            }
                        }
                        1 -> {
                            val allowed = Build.VERSION.SDK_INT < 30 || android.os.Environment.isExternalStorageManager()
                            val list = remember(dir, allowed) { dir?.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
                                ?: root.walkTopDown().maxDepth(2).onEnter { it.name != "Android" && !it.isHidden }.filter { it.isFile && !it.isHidden }.sortedByDescending { it.lastModified() }.take(60).toList() }
                            androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize(), contentPadding = bottom) {
                                if (!allowed) item { SheetRow(Icons.Default.Lock, "Allow file access", "Show all files from this device", P) { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + ctx.packageName))); close() } }
                                if (dir == null) item { Column { SheetRow(Icons.Default.Storage, "Internal Storage", "Browse your file system", P) { dir = root; glide(0f) }
                                    SheetRow(Icons.Default.Image, "Gallery", "To send images", P) { tab = 0 }
                                    Text("Recent files", color = P.acc, modifier = Modifier.padding(14.dp)) } }
                                items(list.size) { i -> val f = list[i]
                                    SheetRow(if (f.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile, f.name, if (f.isDirectory) "Folder" else "${f.length() / 1024} KB", P) { if (f.isDirectory) dir = f else file(f.name) } }
                            }
                        }
                        else -> Box(Modifier.fillMaxSize().padding(bottom = with(LocalDensity.current) { off.toDp() })) {
                            here?.let { OsmMap(it.first, it.second, 17.0, true, Modifier.fillMaxSize()) }
                            Column(Modifier.align(Alignment.BottomCenter).padding(12.dp, 0.dp, 12.dp, 90.dp).clip(RoundedCornerShape(20.dp)).background(P.a)) {
                                SheetRow(Icons.Default.LocationOn, "Send selected location", if (here == null) "Loading..." else "Current location", P) { here?.let { location(it.first, it.second) } }
                            }
                        }
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomCenter).width(w).imePadding().padding(12.dp)) {
                if (sel.isNotEmpty()) Row(Modifier.fillMaxWidth().shadow(4.dp, CircleShape).clip(CircleShape).background(P.a).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(cap, { cap = it }, Modifier.weight(1f).padding(14.dp, 8.dp), textStyle = TextStyle(color = P.ink, fontSize = 22.sp), maxLines = 4, cursorBrush = SolidColor(P.acc),
                        decorationBox = { f -> if (cap.isEmpty()) Text("Add a caption...", color = P.ink.copy(.45f), fontSize = 22.sp); f() })
                    BadgedBox({ Badge { Text("${sel.size}") } }) { Box(Modifier.size(50.dp).clip(CircleShape).background(P.acc).clickable { images(sel.toList(), cap) }, Alignment.Center) { Icon(Icons.Default.Send, null, tint = Color.White) } }
                } else if (!full) BoxWithConstraints(Modifier.shadow(8.dp, CircleShape).clip(CircleShape).background(P.a.copy(.96f)).padding(4.dp)) {
                    val cell = maxWidth / 3; val x by animateDpAsState(cell * tab, spring(.75f, 400f), label = "x")
                    Box(Modifier.offset(x = x).size(cell, 56.dp).clip(CircleShape).background(P.acc.copy(.14f)))
                    Row { listOf(Icons.Default.Image to "Gallery", Icons.Default.InsertDriveFile to "File", Icons.Default.LocationOn to "Location").forEachIndexed { i, t ->
                        val col = if (tab == i) P.acc else P.ink.copy(.75f)
                        Column(Modifier.size(cell, 56.dp).clip(CircleShape).clickable { tab = i; dir = null }, Arrangement.Center, Alignment.CenterHorizontally) { Icon(t.first, null, tint = col); Text(t.second, color = col, fontSize = 12.sp) }
                    } }
                }
            }
        }
    }
}

@Composable fun Thumbnail(u: Uri?, m: Modifier) {
    val ctx = LocalContext.current
    val img by produceState(u?.let { BMP.get(it.toString()) }, u) {
        if (u != null) value = BMP.get(u.toString()) ?: withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 6 })?.asImageBitmap() } }.getOrNull()?.also { BMP.put(u.toString(), it) } }
    }
    Box(m.background(Color.Gray.copy(.15f))) { img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
}

// Apne haath se banaye doodles: dil, gola, tara, chand
@Composable fun Doodles(col: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val u = 9.dp.toPx(); val gap = 58.dp.toPx(); val line = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round)
        var row = 0; var y = gap / 3
        while (y < size.height) {
            var x = if (row % 2 == 0) gap / 4 else gap * .75f; var k = row
            while (x < size.width) {
                translate(x, y) {
                    val p = Path()
                    when (k++ % 4) {
                        0 -> { p.moveTo(0f, u); p.cubicTo(-2 * u, -u / 3, -u, -u * 1.5f, 0f, -u / 2); p.cubicTo(u, -u * 1.5f, 2 * u, -u / 3, 0f, u) }
                        1 -> { drawCircle(col, u, Offset.Zero, style = line); drawArc(col, 20f, 140f, false, Offset(-u / 2, -u / 2), androidx.compose.ui.geometry.Size(u, u), style = line) }
                        2 -> { p.moveTo(0f, -u); p.quadraticBezierTo(0f, 0f, u, 0f); p.quadraticBezierTo(0f, 0f, 0f, u); p.quadraticBezierTo(0f, 0f, -u, 0f); p.quadraticBezierTo(0f, 0f, 0f, -u) }
                        else -> { p.moveTo(u / 2, -u); p.cubicTo(-u * 1.5f, -u, -u * 1.5f, u, u / 2, u); p.cubicTo(-u / 2, u / 3, -u / 2, -u / 3, u / 2, -u) }
                    }
                    drawPath(p, col, style = line)
                }
                x += gap
            }
            y += gap * .8f; row++
        }
    }
}

@Composable fun InAppBrowser(url: String, P: Pal, close: () -> Unit) {
    val ctx = LocalContext.current
    var title by remember { mutableStateOf(url) }; var load by remember { mutableStateOf(0) }
    var view by remember { mutableStateOf<android.webkit.WebView?>(null) }
    androidx.compose.ui.window.Dialog({ if (view?.canGoBack() == true) view?.goBack() else close() }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().padding(top = 24.dp).clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)).background(P.a)) {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(close) { Icon(Icons.Default.Close, null, tint = P.ink) }
                Text(title, Modifier.weight(1f), color = P.ink, maxLines = 1, fontSize = 17.sp)
                IconButton({ openLink(ctx, view?.url ?: url) }) { Icon(Icons.Default.OpenInBrowser, null, tint = P.ink) }
            }
            if (load < 100) LinearProgressIndicator(progress = { load / 100f }, modifier = Modifier.fillMaxWidth(), color = P.acc)
            androidx.compose.ui.viewinterop.AndroidView(factory = { c ->
                android.webkit.WebView(c).apply {
                    settings.javaScriptEnabled = true; settings.domStorageEnabled = true
                    webViewClient = android.webkit.WebViewClient()
                    webChromeClient = object : android.webkit.WebChromeClient() {
                        override fun onProgressChanged(v: android.webkit.WebView?, p: Int) { load = p }
                        override fun onReceivedTitle(v: android.webkit.WebView?, t: String?) { title = t ?: url }
                    }
                    loadUrl(url); view = this
                }
            }, modifier = Modifier.weight(1f).fillMaxWidth())
        }
    }
}
