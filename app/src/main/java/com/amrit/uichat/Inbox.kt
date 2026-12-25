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
    Box(Modifier.fillMaxSize().background(Color.Black.copy(.45f)).clickable { close() }, Alignment.Center) {
        Column(Modifier.width(280.dp).pop().clip(RoundedCornerShape(22.dp)).background(P.a).clickable(enabled = false) {}) {
            Box {
                Box(Modifier.clickable { chat() }) { Ava(st, P, n, 280.dp, RectangleShape) }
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
    var prev by remember { mutableStateOf<String?>(null) }
    val order = names.sortedByDescending { st.chats[it]!!.lastOrNull()?.ts ?: 0 }
    Box(Modifier.fillMaxSize().background(P.a)) {
        Backdrop(if (st.dark) R.drawable.w_wa_dark else R.drawable.w_cream, if (st.dark) .55f else 1f, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().blur(if (prev != null) 14.dp else 0.dp)) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(0.dp, 120.dp, 0.dp, 140.dp)) {
                items(order, key = { it }) { n ->
                    val last = st.chats[n]!!.lastOrNull()
                    Row(Modifier.animateItemPlacement().pop(order.indexOf(n)).fillMaxWidth().background(P.a.copy(.55f)).clickable { go(n) }.padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.clickable { Snd.pop(); prev = n }) { Ava(st, P, n, 56.dp) }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(st.nick[n] ?: n, color = P.ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (last?.mine == true && !last.unsent) { Icon(Icons.Default.DoneAll, null, tint = P.acc.copy(.8f), modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)) }
                                Text(if (last == null) "No messages" else if (last.unsent) "message unsent" else when (last.kind) { "i" -> "Photo"; "f" -> "File"; "l" -> "Location"; "c" -> "Call"; else -> last.text },
                                    color = P.ink.copy(.6f), fontSize = 14.sp, maxLines = 1)
                            }
                        }
                        if (last != null) Text(hm(last.ts), color = P.ink.copy(.5f), fontSize = 12.sp)
                    }
                }
            }
            Box(Modifier.align(Alignment.TopCenter).padding(14.dp).statusBarsPadding().fillMaxWidth().glass(P, 28.dp).padding(20.dp, 14.dp)) { Wave("Inbox", P.ink, 30) }
        }
        if (prev != null) PhotoPreview(st, P, prev!!, { val n = prev!!; prev = null; go(n) }) { prev = null }
    }
}

@Composable fun NavBar(tab: Int, P: Pal, st: Store, set: (Int) -> Unit) {
    Row(Modifier.navigationBarsPadding().padding(bottom = 18.dp).glass(P, 40.dp).padding(8.dp).animateContentSize(spring(.7f)), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Chats", "Profile").forEachIndexed { i, t ->
            val on = tab == i
            Row(Modifier.clip(CircleShape).background(if (on) P.ink.copy(.18f) else Color.Transparent).clickable { Snd.pop(); set(i) }.padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (i == 0) Icon(Icons.Default.Chat, null, tint = P.ink, modifier = Modifier.size(26.dp)) else Ava(st, P, "me", 28.dp)
                AnimatedVisibility(on) { Text(t, color = P.ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp)) }
            }
        }
    }
}
