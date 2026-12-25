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

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.style.TextAlign

@Composable fun SCard(card: Color, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(card).padding(vertical = 14.dp), content = content)

@Composable fun STitle(t: String, blue: Color) = Text(t, color = blue, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(20.dp, 4.dp, 20.dp, 10.dp))

@Composable fun ARow(ic: ImageVector, t: String, blue: Color, go: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable { Snd.pop(); go() }.padding(20.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(ic, null, tint = blue); Spacer(Modifier.width(22.dp)); Text(t, color = blue, fontSize = 18.sp) }

@Composable fun SettingsScreen(st: Store, toggle: (Offset) -> Unit, inline: Boolean = false, close: () -> Unit) {
    val d = st.dark; val bg = if (d) c(0x0F0F10) else c(0xF1F2F5); val card = if (d) c(0x1C1C1E) else Color.White
    val blue = if (d) c(0x5EB5F7) else c(0x3390EC); val ink = if (d) Color.White else Color.Black
    val ct = curCT(st); val Pc = cpal(ct, d); val ctx = LocalContext.current
    var browse by remember { mutableStateOf(false) }; var rowPos by remember { mutableStateOf(Offset.Zero) }
    val list = if (d) DARK_T else LIGHT_T; val customs = if (d) st.customD else st.customL
    val all = list + customs.map { CT("Custom", 0, if (d) c(0x2B5278) else c(0xD2E8FF), c(0x3390EC), it) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u: Uri? ->
        if (u != null) { val f = File(ctx.filesDir, "wp${System.nanoTime()}"); ctx.contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }; customs.add(f.path); st.setSel("f:${f.path}") }
    }
    fun keyOf(i: Int) = if (i < list.size) "r:$i" else "f:${customs[i - list.size]}"
    Box(if (inline) Modifier.fillMaxWidth() else Modifier.fillMaxSize().background(bg)) {
        Column((if (inline) Modifier.fillMaxWidth() else Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())).padding(14.dp, 0.dp, 14.dp, if (inline) 0.dp else 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!inline) Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).clip(CircleShape).background(card).clickable { close() }, Alignment.Center) { Icon(Icons.Default.ArrowBack, null, tint = ink) }
                Text("Chat Settings", Modifier.weight(1f), color = ink, fontSize = 20.sp, textAlign = TextAlign.Center)
                Box(Modifier.size(46.dp).clip(CircleShape).background(card), Alignment.Center) { Icon(Icons.Default.MoreVert, null, tint = ink) }
            }
            SCard(card) {
                STitle("Message text size", blue)
                Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Slider(Cfg.ts, { Cfg.ts = it }, Modifier.weight(1f), valueRange = 12f..24f, onValueChangeFinished = { st.save() }, colors = SliderDefaults.colors(thumbColor = blue, activeTrackColor = blue))
                    Text("${Cfg.ts.toInt()}", color = blue, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 10.dp)) }
                Box(Modifier.fillMaxWidth().height(170.dp)) {
                    CtImg(ct, if (d) .6f else .9f, Modifier.fillMaxSize())
                    Text("Do you know what time it is?", color = Pc.ink, fontSize = Cfg.ts.sp, modifier = Modifier.align(Alignment.TopStart).padding(16.dp).clip(RoundedCornerShape(Cfg.co.dp)).background(Pc.them).padding(14.dp, 10.dp))
                    Text("It's morning in Tokyo", color = Pc.meInk, fontSize = Cfg.ts.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).clip(RoundedCornerShape(Cfg.co.dp)).background(Pc.me).padding(14.dp, 10.dp))
                }
                ARow(Icons.Default.Wallpaper, "Change Chat Wallpaper", blue) { browse = true }
                ARow(Icons.Default.AddPhotoAlternate, "Add Wallpaper From Device", blue) { pick.launch("image/*") }
            }
            SCard(card) {
                STitle("Color theme", blue)
                val pr = ctx.getSharedPreferences("x", 0)
                Row(Modifier.fillMaxWidth().clickable { Cfg.clean = !Cfg.clean; Cfg.bub = 0; pr.edit().putBoolean("clean", Cfg.clean).putInt("bub", 0).apply() }.padding(20.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Clean theme", Modifier.weight(1f), color = ink, fontSize = 17.sp); Switch(Cfg.clean, null) }
                Text("Bubble colour", color = ink.copy(.6f), modifier = Modifier.padding(20.dp, 4.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(14.dp, 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(0L, 0xFF3E88F7, 0xFFE1FFC7, 0xFFFFF3C4, 0xFF8E5CF7, 0xFFE94F8A, 0xFFF2702F, 0xFF12A594, 0xFFE5484D, 0xFF5B6CFF, 0xFF7A5C46, 0xFF111111, 0xFFFFFFFF).forEach { v ->
                        Box(Modifier.size(40.dp).clip(CircleShape).background(if (v == 0L) ink.copy(.08f) else Color(v)).border(if (Cfg.bub == v.toInt()) 3.dp else 1.dp, if (Cfg.bub == v.toInt()) blue else ink.copy(.2f), CircleShape).clickable { Cfg.bub = v.toInt(); pr.edit().putInt("bub", Cfg.bub).apply() }, Alignment.Center) { if (v == 0L) Text("A", color = ink) } } }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    all.forEachIndexed { i, t ->
                        val on = st.sel() == keyOf(i)
                        Box(Modifier.size(120.dp, 168.dp).clip(RoundedCornerShape(16.dp)).border(if (on) 3.dp else 0.dp, blue, RoundedCornerShape(16.dp)).clickable { Snd.pop(); st.setSel(keyOf(i)) }) {
                            CtImg(t, .9f, Modifier.fillMaxSize(), 4)
                            Box(Modifier.align(Alignment.TopEnd).padding(12.dp).size(70.dp, 26.dp).clip(CircleShape).background(t.me))
                            Box(Modifier.align(Alignment.CenterStart).padding(12.dp).size(70.dp, 26.dp).clip(CircleShape).background(cpal(t, d).them))
                            Text(t.name, color = Color.White, fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp).background(Color.Black.copy(.4f), CircleShape).padding(8.dp, 2.dp))
                        }
                    }
                    Box(Modifier.size(120.dp, 168.dp).clip(RoundedCornerShape(16.dp)).background(ink.copy(.06f)).clickable { pick.launch("image/*") }, Alignment.Center) { Icon(Icons.Default.Add, null, tint = blue, modifier = Modifier.size(34.dp)) }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().onGloballyPositioned { rowPos = it.positionInRoot() }.pointerInput(Unit) { detectTapGestures { Snd.pop(); toggle(rowPos + it) } }.padding(20.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (d) Icons.Default.LightMode else Icons.Default.DarkMode, null, tint = blue); Spacer(Modifier.width(22.dp)); Text(if (d) "Switch to Day Mode" else "Switch to Night Mode", color = blue, fontSize = 18.sp) }
                ARow(Icons.Default.Brush, "Browse Themes", blue) { browse = true }
            }
            SCard(card) {
                STitle("Message corners", blue)
                Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Slider(Cfg.co, { Cfg.co = it }, Modifier.weight(1f), valueRange = 0f..28f, onValueChangeFinished = { st.save() }, colors = SliderDefaults.colors(thumbColor = blue, activeTrackColor = blue))
                    Text("${Cfg.co.toInt()}", color = blue, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 10.dp)) }
            }
            SCard(card) {
                STitle("Chat list view", blue)
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) { listOf(false to "Two lines", true to "Three lines").forEach { (v, t) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(14.dp)).background(ink.copy(.05f)).border(if (Cfg.l3 == v) 2.dp else 0.dp, blue, RoundedCornerShape(14.dp)).clickable { Cfg.l3 = v; st.save() }.padding(14.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { repeat(2) { Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(28.dp).clip(CircleShape).background(ink.copy(.2f))); Spacer(Modifier.width(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { repeat(if (v) 3 else 2) { Box(Modifier.width(110.dp).height(5.dp).clip(CircleShape).background(ink.copy(.2f))) } } } } }
                        }
                        Text(t, color = ink, modifier = Modifier.padding(top = 8.dp))
                    } } }
            }
        }
        if (browse) Dialog({ browse = false }, DialogProperties(usePlatformDefaultWidth = false)) {
            val start = all.indices.firstOrNull { st.sel() == keyOf(it) } ?: 0
            val pst = rememberPagerState(start) { all.size }
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                HorizontalPager(pst) { i -> val t = all[i]; val q = cpal(t, d)
                    Box(Modifier.fillMaxSize()) { CtImg(t, 1f, Modifier.fillMaxSize(), 2)
                        Text("Do you know what time it is?", color = q.ink, fontSize = Cfg.ts.sp, modifier = Modifier.align(Alignment.Center).offset(y = (-40).dp).clip(RoundedCornerShape(Cfg.co.dp)).background(q.them).padding(14.dp, 10.dp))
                        Text("It's morning in Tokyo", color = q.meInk, fontSize = Cfg.ts.sp, modifier = Modifier.align(Alignment.Center).offset(y = 30.dp).clip(RoundedCornerShape(Cfg.co.dp)).background(q.me).padding(14.dp, 10.dp)) } }
                Box(Modifier.padding(14.dp).statusBarsPadding().size(44.dp).clip(CircleShape).background(Color.Black.copy(.4f)).clickable { browse = false }, Alignment.Center) { Icon(Icons.Default.Close, null, tint = Color.White) }
                Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${all[pst.currentPage].name} · ${pst.currentPage + 1}/${all.size}", color = Color.White, modifier = Modifier.background(Color.Black.copy(.45f), CircleShape).padding(14.dp, 6.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Apply", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.clip(CircleShape).background(blue).clickable { Snd.send(); st.setSel(keyOf(pst.currentPage)); browse = false }.padding(48.dp, 14.dp))
                }
            }
        }
    }
}
