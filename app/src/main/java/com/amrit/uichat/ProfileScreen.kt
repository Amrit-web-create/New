@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.amrit.uichat

import android.content.Context
import androidx.compose.ui.input.nestedscroll.*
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll

@Composable fun ProfileScreen(st: Store, P: Pal, toggle: (Offset) -> Unit) {
    val ctx = LocalContext.current; var edit by remember { mutableStateOf(false) }
    var big by remember { mutableStateOf(false) }; var sets by remember { mutableStateOf(false) }; var showPost by remember { mutableStateOf(false) }; var pkind by remember { mutableStateOf("i") }
    fun copy(u: Uri, tag: String): String { val f = File(ctx.filesDir, "$tag${System.nanoTime()}"); ctx.contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }; return f.path }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u: Uri? -> if (u != null) { st.ava["me"] = copy(u, "me"); st.save() } }
    val postPick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u: Uri? -> if (u != null) { st.posts.add("$pkind:${copy(u, "post")}"); st.save() } }
    val pull = remember { object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset { if (available.y < -8f) big = false; return Offset.Zero }
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset { if (available.y > 8f) big = true; return Offset.Zero }
    } }
    val card = if (st.dark) Color(0xFF1C1C1E) else Color.White
    Box(Modifier.fillMaxSize().background(if (st.dark) Color(0xFF0F0F10) else Color(0xFFF1F2F5))) {
        Column(Modifier.fillMaxSize().nestedScroll(pull).verticalScroll(rememberScrollState()).padding(bottom = 180.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val sp = spring<Dp>(.85f, 300f)
                val full by animateDpAsState(if (big) 440.dp else 320.dp, sp, label = "f")
                val h by animateDpAsState(if (big) 440.dp else 110.dp, sp, label = "h")
                val w by animateDpAsState(if (big) maxWidth else 110.dp, sp, label = "w")
                val top by animateDpAsState(if (big) 0.dp else 56.dp, sp, label = "t")
                val r by animateDpAsState(if (big) 0.dp else 55.dp, sp, label = "r")
                val ink = if (big) Color.White else P.ink
                Box(Modifier.fillMaxWidth().height(full)) {
                    Box(Modifier.align(Alignment.TopCenter).padding(top = top.coerceAtLeast(0.dp)).clickable { big = !big }) { Ava(st, P, "me", h, RoundedCornerShape(r.coerceAtLeast(0.dp)), w) }
                    if (big) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(200.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.65f)))))
                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp), horizontalAlignment = if (big) Alignment.Start else Alignment.CenterHorizontally) {
                        if (edit) BasicTextField(st.meName, { st.meName = it; st.save() }, textStyle = TextStyle(color = ink, fontSize = 24.sp, fontWeight = FontWeight.Bold), cursorBrush = SolidColor(P.acc))
                        else Text(st.meName, color = ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("online", color = ink.copy(.65f), fontSize = 13.sp)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(tri(Icons.Default.PhotoCamera, "Set Photo") { pick.launch("image/*") }, tri(Icons.Default.Edit, if (edit) "Done" else "Edit Info") { edit = !edit; st.save() }, tri(Icons.Default.Settings, "Settings") { sets = !sets; big = false }).forEach { t ->
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (big) Color.Black.copy(.35f) else card).clickable { Snd.pop(); t.third() }.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(t.first, null, tint = ink); Text(t.second, color = ink, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(sets) { SettingsScreen(st, toggle, true) {} }
            Column(Modifier.padding(12.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(card).animateContentSize()) {
                Column(Modifier.padding(18.dp, 12.dp)) { BasicTextField(st.meBio, { st.meBio = it; st.save() }, textStyle = TextStyle(color = P.ink, fontSize = 16.sp), enabled = edit, cursorBrush = SolidColor(P.acc)); Text("Bio", color = P.ink.copy(.5f), fontSize = 13.sp) }
                Box(Modifier.padding(start = 18.dp).fillMaxWidth().height(1.dp).background(P.ink.copy(.08f)))
                Column(Modifier.padding(18.dp, 12.dp)) { BasicTextField(st.meUser, { st.meUser = it; st.save() }, textStyle = TextStyle(color = P.ink, fontSize = 16.sp), enabled = edit, cursorBrush = SolidColor(P.acc)); Text("Username", color = P.ink.copy(.5f), fontSize = 13.sp) }
            }
            Text("Posts", color = P.acc, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.CenterHorizontally).background(P.acc.copy(.12f), CircleShape).padding(18.dp, 6.dp))
            Spacer(Modifier.height(10.dp))
            st.posts.toList().chunked(3).forEach { row -> Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                row.forEach { post -> Box(Modifier.weight(1f).aspectRatio(.75f).background(P.ink.copy(.08f)), Alignment.Center) {
                    if (post.startsWith("i:")) Thumb(post.substringAfter(":")) else Icon(Icons.Default.PlayArrow, null, tint = P.ink, modifier = Modifier.size(36.dp)) } }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            } }
        }
        Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(P.acc).clickable { Snd.pop(); showPost = true }.padding(22.dp, 12.dp)) {
            Icon(Icons.Default.AddAPhoto, null, tint = Color.White); Text("  Add a post", color = Color.White, fontWeight = FontWeight.SemiBold) }
        if (showPost) AlertDialog({ showPost = false }, confirmButton = {}, containerColor = card, title = { Text("Create post", color = P.ink) }, text = { Column {
            TextButton({ pkind = "i"; showPost = false; postPick.launch("image/*") }) { Text("Photo", color = P.acc, fontSize = 17.sp) }
            TextButton({ pkind = "v"; showPost = false; postPick.launch("video/*") }) { Text("Video", color = P.acc, fontSize = 17.sp) } } })
    }
}
