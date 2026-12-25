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
import androidx.compose.foundation.verticalScroll

@Composable fun PhotoPreview(st: Store, P: Pal, n: String, chat: () -> Unit, close: () -> Unit) {
    var full by remember { mutableStateOf(false) }
    if (full) { FullPhoto(st, P, n) { full = false }; return }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(.45f)).clickable { close() }, Alignment.TopCenter) {
        Column(Modifier.padding(top = 150.dp).width(280.dp).pop().clip(RoundedCornerShape(22.dp)).background(P.a).clickable(enabled = false) {}) {
            Box {
                Box(Modifier.clickable { full = true }) { Ava(st, P, n, 280.dp, RectangleShape) }
                Text(st.nick[n] ?: n, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(.55f), Color.Transparent))).padding(14.dp))
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf(Icons.Default.Chat, Icons.Default.Call, Icons.Default.Videocam, Icons.Default.Info).forEach {
                    Icon(it, null, tint = P.acc, modifier = Modifier.size(26.dp).clickable { Snd.pop(); chat() })
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun Inbox(st: Store, P: Pal, go: (String) -> Unit) {
    var prev by remember { mutableStateOf<String?>(null) }; var q by remember { mutableStateOf("") }
    val order = names.filter { (st.nick[it] ?: it).contains(q, true) }.sortedByDescending { st.chats[it]!!.lastOrNull()?.ts ?: 0 }
    Box(Modifier.fillMaxSize().background(P.a)) {
        Doodles(P.ink.copy(.09f))
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 130.dp)) {
            item {
                Column(Modifier.background(P.a).statusBarsPadding().padding(22.dp, 22.dp, 22.dp, 14.dp)) {
                    Text("Inbox", color = P.ink, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth().clip(CircleShape).background(P.ink.copy(.07f)).padding(18.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Search, null, tint = P.ink.copy(.5f)); Spacer(Modifier.width(12.dp))
                        BasicTextField(q, { q = it }, Modifier.weight(1f), textStyle = TextStyle(color = P.ink, fontSize = 18.sp), cursorBrush = SolidColor(P.acc),
                            decorationBox = { f -> if (q.isEmpty()) Text("Search chats", color = P.ink.copy(.45f), fontSize = 18.sp); f() })
                    }
                }
            }
            items(order, key = { it }) { n ->
                val last = st.chats[n]!!.lastOrNull(); val un = st.chats[n]!!.count { !it.mine && it.ts > (st.seen[n] ?: 0L) }
                val draft = LocalContext.current.getSharedPreferences("x", 0).getString("d_$n", "") ?: ""
                Column(Modifier.animateItemPlacement().background(P.a)) {
                    Row(Modifier.fillMaxWidth().clickable { go(n) }.padding(18.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.clickable { Snd.pop(); prev = n }) { Ava(st, P, n, 62.dp) }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text((st.nick[n] ?: n) + if (n == "Amrit") " (You)" else "", color = P.ink, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, maxLines = 1)
                            Text(if (draft.isNotBlank()) "Draft: $draft" else if (last == null) "No messages" else if (last.unsent) "message unsent" else when (last.kind) { "i" -> "Photo"; "g" -> "Photos"; "v" -> "Voice message"; "m" -> "Video"; "f" -> "File"; "l" -> "Location"; "c" -> "Call"; else -> last.text },
                                color = if (draft.isNotBlank()) Color(0xFFE5533D) else P.ink.copy(.55f), fontSize = 17.sp, maxLines = if (Cfg.l3) 2 else 1)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            if (last != null) Text(hm(last.ts), color = P.ink.copy(.5f), fontSize = 14.sp)
                            if (un > 0) Box(Modifier.padding(top = 6.dp).size(26.dp).clip(CircleShape).background(P.ink), Alignment.Center) { Text("$un", color = P.a, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    Box(Modifier.padding(start = 96.dp).fillMaxWidth().height(1.dp).background(P.ink.copy(.1f)))
                }
            }
        }
        if (prev != null) PhotoPreview(st, P, prev!!, { val n = prev!!; prev = null; go(n) }) { prev = null }
    }
}

@Composable fun NavBar(tab: Int, P: Pal, st: Store, set: (Int) -> Unit) {
    val x by animateDpAsState(120.dp * tab, spring(.72f, 380f), label = "nav")
    Box(Modifier.navigationBarsPadding().padding(bottom = 16.dp).frost(st.dark, P, CircleShape).padding(6.dp)) {
        Box(Modifier.offset(x = x).size(120.dp, 58.dp).clip(CircleShape).background(P.acc.copy(.16f)))
        Row { listOf("Chats", "Profile").forEachIndexed { i, t ->
            val col = if (tab == i) P.acc else P.ink.copy(.7f)
            val z by animateFloatAsState(if (tab == i) 1.12f else 1f, spring(.45f, 500f), label = "z")
            Column(Modifier.size(120.dp, 58.dp).clip(CircleShape).clickable { Snd.pop(); set(i) }, Arrangement.Center, Alignment.CenterHorizontally) {
                Box(Modifier.scale(z)) { if (i == 0) Icon(Icons.Default.Chat, null, tint = col, modifier = Modifier.size(28.dp)) else Ava(st, P, "me", 28.dp) }
                Text(t, color = col, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        } }
    }
}
