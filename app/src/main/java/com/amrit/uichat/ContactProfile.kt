@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.amrit.uichat

import android.graphics.BitmapFactory
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable fun ContactProfile(st: Store, P: Pal, n: String, msgs: List<Msg>, setPhoto: () -> Unit, call: (Boolean) -> Unit, close: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    val tf = TextStyle(color = P.ink, fontSize = 17.sp)
    Box(Modifier.fillMaxSize().background(P.a).pointerInput(Unit) { detectVerticalDragGestures { _, dy -> if (dy > 24) close() } }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
            Box(Modifier.fillMaxWidth().height(420.dp)) {
                Ava(st, P, n, 420.dp, RectangleShape, 700.dp)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.7f)), 520f)))
                Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) { Wave(st.nick[n] ?: n, Color.White, 30); Text("online", color = Color.White.copy(.75f)) }
            }
            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(tri(Icons.Default.Chat, "Message") { close() }, tri(Icons.Default.Call, "Audio") { call(false); close() },
                    tri(Icons.Default.Videocam, "Video") { call(true); close() }, tri(Icons.Default.PhotoCamera, "Photo") { setPhoto() }).forEachIndexed { i, t ->
                    Column(Modifier.weight(1f).pop(i).glass(P, 20.dp).clickable { Snd.pop(); t.third() }.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(t.first, null, tint = P.ink); Text(t.second, color = P.ink, fontSize = 12.sp)
                    }
                }
            }
            Column(Modifier.padding(horizontal = 14.dp).fillMaxWidth().pop(4).glass(P, 22.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column { BasicTextField(st.nick[n] ?: n, { st.nick[n] = it; st.save() }, textStyle = tf, cursorBrush = SolidColor(P.acc)); Text("Nickname", color = P.ink.copy(.5f), fontSize = 13.sp) }
                Column { Text("@" + n.lowercase(), color = P.ink, fontSize = 17.sp); Text("Username", color = P.ink.copy(.5f), fontSize = 13.sp) }
            }
            Row(Modifier.padding(top = 14.dp).align(Alignment.CenterHorizontally)) { listOf("Media", "Links", "Files").forEachIndexed { i, s -> TextButton({ tab = i }) { Text(s, color = if (tab == i) P.acc else P.ink.copy(.5f), fontSize = 16.sp) } } }
            val live = msgs.filter { !it.unsent }
            Column(Modifier.padding(horizontal = 16.dp)) {
                when (tab) {
                    0 -> LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(live.filter { it.kind == "i" }) { m ->
                        val b = remember(m.text) { runCatching { BitmapFactory.decodeFile(m.text, BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap() }.getOrNull() }
                        if (b != null) Image(b, null, Modifier.size(110.dp).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop) } }
                    1 -> Column { live.filter { it.kind == "t" }.flatMap { Regex("https?://\\S+").findAll(it.text).map { r -> r.value }.toList() }.forEach { Text(it, color = P.acc, modifier = Modifier.padding(4.dp)) } }
                    else -> Column { live.filter { it.kind == "f" || it.kind == "l" }.forEach { Text(if (it.kind == "l") "Location" else it.text, color = P.ink, modifier = Modifier.padding(4.dp)) } }
                }
            }
        }
        Box(Modifier.padding(14.dp).statusBarsPadding().size(46.dp).clip(CircleShape).background(Color.Black.copy(.35f)).clickable { close() }, Alignment.Center) {
            Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White) }
    }
}
