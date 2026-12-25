package com.amrit.uichat

import android.Manifest
import android.content.ContentUris
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AttachSheet(P: Pal, close: () -> Unit, images: (List<Uri>, String) -> Unit, camera: () -> Unit, file: () -> Unit, location: (Double, Double) -> Unit) {
    val ctx = LocalContext.current
    var cap by remember { mutableStateOf("") }; var emo by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(0) }
    var pics by remember { mutableStateOf(listOf<Uri>()) }
    val sel = remember { mutableStateListOf<Uri>() }
    var here by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    fun load() {
        runCatching {
            val base = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val out = mutableListOf<Uri>()
            ctx.contentResolver.query(base, arrayOf(MediaStore.Images.Media._ID), null, null, MediaStore.Images.Media.DATE_ADDED + " DESC")?.use {
                while (it.moveToNext() && out.size < 120) out.add(ContentUris.withAppendedId(base, it.getLong(0)))
            }
            pics = out
        }
    }
    val askPics = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { load() }
    val askLoc = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) getLoc(ctx) { a, b -> here = a to b } }
    LaunchedEffect(Unit) { askPics.launch(if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE) }
    LaunchedEffect(tab) { if (tab == 2) askLoc.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = P.a) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(.92f)) {
            when (tab) {
                0 -> LazyVerticalGrid(GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(bottom = 100.dp)) {
                    item { Box(Modifier.aspectRatio(1f).background(Color.Black).clickable { camera() }, Alignment.Center) { Icon(Icons.Default.PhotoCamera, null, tint = Color.White) } }
                    items(pics) { u ->
                        val img by produceState<ImageBitmap?>(null, u) {
                            value = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 8 })?.asImageBitmap() } }.getOrNull() }
                        }
                        Box(Modifier.aspectRatio(1f).background(P.ink.copy(.08f)).clickable { if (!sel.remove(u)) sel.add(u) }) {
                            img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                            Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).clip(CircleShape).background(if (u in sel) P.acc else Color.Transparent).border(2.dp, Color.White, CircleShape), Alignment.Center) {
                                if (u in sel) Text("${sel.indexOf(u) + 1}", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                }
                1 -> Column { SheetRow(Icons.Default.Storage, "Internal Storage", "Browse your file system", P, file) }
                else -> {
                    here?.let { OsmMap(it.first, it.second, 17.0, true, Modifier.fillMaxSize()) }
                    Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp).background(P.a)) {
                        SheetRow(Icons.Default.LocationOn, "Send selected location", if (here == null) "Loading..." else "Current location", P) { here?.let { location(it.first, it.second) } }
                    }
                }
            }
            Column(Modifier.align(Alignment.BottomCenter).imePadding().padding(10.dp), horizontalAlignment = Alignment.End) {
                if (sel.isNotEmpty()) {
                    if (emo) Row(Modifier.padding(bottom = 6.dp).clip(CircleShape).background(P.a).horizontalScroll(rememberScrollState()).padding(6.dp)) {
                        listOf("😂", "😘", "❤️", "😍", "😊", "👍", "🔥", "🎉", "🥰", "😎", "🙏", "✨").forEach { e -> Text(e, fontSize = 30.sp, modifier = Modifier.clickable { cap += e }.padding(5.dp)) } }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                        Row(Modifier.weight(1f).shadow(4.dp, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp)).background(P.a).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton({ emo = !emo }) { Icon(Icons.Default.EmojiEmotions, null, tint = P.ink.copy(.7f), modifier = Modifier.size(28.dp)) }
                            BasicTextField(cap, { cap = it }, Modifier.weight(1f).padding(vertical = 12.dp), textStyle = TextStyle(color = P.ink, fontSize = 20.sp), maxLines = 4, cursorBrush = SolidColor(P.acc),
                                decorationBox = { f -> if (cap.isEmpty()) Text("Add a caption...", color = P.ink.copy(.45f), fontSize = 20.sp); f() })
                        }
                        Spacer(Modifier.width(8.dp))
                        BadgedBox({ Badge { Text("${sel.size}") } }) { Box(Modifier.size(56.dp).clip(CircleShape).background(P.acc).clickable { images(sel.toList(), cap) }, Alignment.Center) { Icon(Icons.Default.Send, null, tint = Color.White, modifier = Modifier.size(28.dp)) } }
                    }
                }
                if (sel.isEmpty()) Row(Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(P.a.copy(.95f)).padding(4.dp)) {
                    listOf(Icons.Default.Image to "Gallery", Icons.Default.InsertDriveFile to "File", Icons.Default.LocationOn to "Location").forEachIndexed { i, t ->
                        val col = if (tab == i) P.acc else P.ink.copy(.7f)
                        Column(Modifier.clip(CircleShape).background(if (tab == i) P.acc.copy(.12f) else Color.Transparent).clickable { tab = i }.padding(28.dp, 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(t.first, null, tint = col); Text(t.second, color = col, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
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
