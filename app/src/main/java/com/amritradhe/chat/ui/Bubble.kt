@file:OptIn(ExperimentalFoundationApi::class)

package com.amritradhe.chat.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.amritradhe.chat.data.Api
import com.amritradhe.chat.data.Message
import com.amritradhe.chat.data.Status
import java.io.File

val urlRegex = Regex("""https?://\S+""")

fun openUrl(c: Context, url: String) { runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
fun openFile(c: Context, path: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(c, "com.amritradhe.chat.files", File(path))
        val type = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(File(path).extension.lowercase()) ?: "*/*"
        c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}

/** 0 = not emoji-only, else number of emoji (rough count, good enough for sizing) */
fun emojiCount(s: String): Int {
    if (s.isEmpty() || s.length > 24 || s.any { it.isLetterOrDigit() || it.code < 0x2000 }) return 0
    val it = java.text.BreakIterator.getCharacterInstance().apply { setText(s) }
    var n = 0
    while (it.next() != java.text.BreakIterator.DONE) n++
    return n
}

@Composable
fun Ticks(status: Int) {
    val icon = when (status) { Status.FAILED -> Icons.Default.ErrorOutline; Status.PENDING -> Icons.Default.Schedule
        Status.SENT -> Icons.Default.Done; else -> Icons.Default.DoneAll }
    val tint = when (status) { Status.READ -> Color(0xFF34B7F1); Status.FAILED -> Color.Red; else -> Color.Gray }
    Icon(icon, "status", Modifier.size(15.dp), tint)
}

/** Blurred 32px preview until the real file is here. */
@Composable
fun Picture(m: Message, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(Color.DarkGray), Alignment.Center) {
        val ready = m.path.isNotEmpty() && m.type == "image"
        val thumb = remember(m.thumb) { if (m.thumb.isEmpty()) null else java.nio.ByteBuffer.wrap(Base64.decode(m.thumb, Base64.DEFAULT)) }
        AsyncImage(if (ready) File(m.path) else thumb, null, Modifier.fillMaxSize().then(if (ready) Modifier else Modifier.blur(8.dp)), contentScale = ContentScale.Crop)
        if (m.progress < 100 && m.status != Status.FAILED) CircularProgressIndicator(progress = { m.progress / 100f }, color = Color.White, trackColor = Color.Gray)
        else if (m.type == "video") Icon(Icons.Default.PlayArrow, "play", Modifier.size(56.dp), Color.White)
    }
}

@Composable
private fun LinkCard(url: String) {
    val c = LocalContext.current
    val info by produceState(Pair(Uri.parse(url).host ?: url, ""), url) {
        runCatching {
            val html = String(Api.get(url)).take(200_000)
            fun og(n: String) = Regex("""property=["']og:$n["'][^>]*content=["']([^"']*)""").find(html)?.groupValues?.get(1)
            value = Pair(og("title") ?: value.first, og("image")?.replace("&amp;", "&") ?: "")
        }
    }
    Column(Modifier.width(260.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = .08f)).clickable { openUrl(c, url) }) {
        if (info.second.isNotEmpty()) AsyncImage(info.second, null, Modifier.fillMaxWidth().height(140.dp), contentScale = ContentScale.Crop)
        Text(info.first, Modifier.padding(8.dp), maxLines = 2, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun DoodleView(data: String, modifier: Modifier) {
    Canvas(modifier) {
        data.split("|").forEach { stroke ->
            val color = Color(stroke.substringBefore(":").toIntOrNull() ?: return@forEach)
            val pts = stroke.substringAfter(":").split(" ").mapNotNull { p ->
                val x = p.substringBefore(",").toFloatOrNull(); val y = p.substringAfter(",").toFloatOrNull()
                if (x == null || y == null) null else Offset(x * size.width, y * size.height)
            }
            pts.zipWithNext().forEach { (a, b) -> drawLine(color.copy(alpha = .25f), a, b, 22f, StrokeCap.Round) }
            pts.zipWithNext().forEach { (a, b) -> drawLine(color, a, b, 8f, StrokeCap.Round) }
        }
    }
}

@Composable
fun Content(m: Message, onImage: () -> Unit, onLong: () -> Unit, onRetryDownload: () -> Unit) {
    val c = LocalContext.current
    fun tap(action: () -> Unit) = Modifier.combinedClickable(onClick = { if (m.progress < 100) onRetryDownload() else action() }, onLongClick = onLong)
    when (m.type) {
        "image" -> Picture(m, Modifier.size(260.dp).then(tap(onImage)))
        "video" -> Picture(m, Modifier.size(260.dp).then(tap { openFile(c, m.path) }))
        "file" -> Row(tap { openFile(c, m.path) }.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Description, null)
            Column(Modifier.padding(start = 8.dp)) {
                Text(m.name, maxLines = 2)
                Text("%.1f MB".format(m.size / 1048576f) + if (m.progress < 100) " • ${m.progress}%" else "", fontSize = 12.sp)
            }
        }
        "location" -> Column(Modifier.width(260.dp).combinedClickable(onClick = { openUrl(c, "https://maps.google.com/?q=${m.body}") }, onLongClick = onLong)) {
            Box(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFCDE6C8)), Alignment.Center) {
                Icon(Icons.Default.LocationOn, null, Modifier.size(48.dp), Color(0xFFD93025))
            }
            Text("Open in Google Maps", Modifier.padding(6.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
        "gift" -> {
            var open by remember(m.id) { mutableStateOf(false) }
            AnimatedContent(open, transitionSpec = { scaleIn() togetherWith scaleOut() }, label = "gift") { shown ->
                Box(Modifier.combinedClickable(onClick = { open = !open }, onLongClick = onLong).padding(6.dp)) {
                    if (shown) Text(m.body, fontSize = 18.sp) else Text("  🎀  Tap to open  🎁  ", Modifier.background(Color(0xFFFF4F87), RoundedCornerShape(30.dp)).padding(10.dp), color = Color.White)
                }
            }
        }
        "call" -> Text((if (m.body.startsWith("Missed")) "📵 " else "📞 ") + m.body, fontWeight = FontWeight.SemiBold)
        "doodle" -> DoodleView(m.body, Modifier.size(240.dp).combinedClickable(onClick = {}, onLongClick = onLong))
        else -> {
            val n = emojiCount(m.body)
            Column {
                urlRegex.find(m.body)?.let { LinkCard(it.value) }
                Text(m.body, fontSize = when (n) { 1 -> 56.sp; 2, 3 -> 36.sp; else -> 16.sp }, lineHeight = when (n) { 1 -> 66.sp; 2, 3 -> 44.sp; else -> 22.sp })
            }
        }
    }
}
