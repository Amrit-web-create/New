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
    var big by remember { mutableStateOf(false) }; var sets by remember { mutableStateOf(false) }
    val pull = remember { object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset { if (available.y < -8f) big = false; return Offset.Zero }
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset { if (available.y > 8f) big = true; return Offset.Zero }
    } }
    val ctx = LocalContext.current; var edit by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u: Uri? ->
        if (u != null) { val f = File(ctx.filesDir, "me${System.nanoTime()}"); ctx.contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }; st.ava["me"] = f.path; st.save() }
    }
    val tf = TextStyle(color = P.ink, fontSize = 17.sp)
    var showPost by remember { mutableStateOf(false) }; var pkind by remember { mutableStateOf("i") }
    val postPick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u: Uri? ->
        if (u != null) { val f = File(ctx.filesDir, "post${System.nanoTime()}"); ctx.contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }; st.posts.add("$pkind:${f.path}"); st.save() }
    }
    Box(Modifier.fillMaxSize().background(P.a)) {
        Column(Modifier.fillMaxSize().nestedScroll(pull).verticalScroll(rememberScrollState()).padding(bottom = 140.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val sp = spring<Dp>(.8f, 300f)
                val h by animateDpAsState(if (big) 400.dp else 120.dp, sp, label = "h")
                val w by animateDpAsState(if (big) maxWidth else 120.dp, sp, label = "w")
                val top by animateDpAsState(if (big) 0.dp else 56.dp, sp, label = "t")
                val r by animateDpAsState(if (big) 0.dp else 60.dp, sp, label = "r")
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(top.coerceAtLeast(0.dp)))
                    Box(Modifier.clickable { big = !big }) { Ava(st, P, "me", h, RoundedCornerShape(r.coerceAtLeast(0.dp)), w) }
                    Spacer(Modifier.height(10.dp))
                    if (edit) BasicTextField(st.meName, { st.meName = it; st.save() }, textStyle = TextStyle(color = P.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold), cursorBrush = SolidColor(P.acc))
                    else Text(st.meName, color = P.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text("online", color = P.ink.copy(.55f))
                }
            }
            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(tri(Icons.Default.PhotoCamera, "Set Photo") { Snd.pop(); pick.launch("image/*") }, tri(Icons.Default.Edit, if (edit) "Done" else "Edit Info") { edit = !edit; st.save() }, tri(Icons.Default.AddAPhoto, "Add Post") { Snd.pop(); showPost = true }, tri(Icons.Default.Settings, "Settings") { Snd.pop(); sets = !sets; big = false }).forEachIndexed { i, t ->
                    Column(Modifier.weight(1f).pop(i + 1).glass(P, 20.dp).clickable { t.third() }.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(t.first, null, tint = P.ink); Text(t.second, color = P.ink, fontSize = 13.sp)
                    }
                }
            }
            Column(Modifier.padding(horizontal = 14.dp).fillMaxWidth().pop(4).glass(P, 22.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column { BasicTextField(st.meBio, { st.meBio = it; st.save() }, textStyle = tf, enabled = edit, cursorBrush = SolidColor(P.acc)); Text("Bio", color = P.ink.copy(.5f), fontSize = 13.sp) }
                Column { BasicTextField(st.meUser, { st.meUser = it; st.save() }, textStyle = tf, enabled = edit, cursorBrush = SolidColor(P.acc)); Text("Username", color = P.ink.copy(.5f), fontSize = 13.sp) }
                Text("Posts", color = P.ink.copy(.5f), fontSize = 13.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { st.posts.forEach { pst ->
                    val kind = pst.substringBefore(":"); val path = pst.substringAfter(":")
                    val b = remember(path) { if (kind != "i") null else runCatching { BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap() }.getOrNull() }
                    Box(Modifier.size(110.dp).clip(RoundedCornerShape(14.dp)).background(P.ink.copy(.08f)), Alignment.Center) {
                        if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Icon(Icons.Default.PlayArrow, null, tint = P.ink, modifier = Modifier.size(36.dp)) } } }
            }
            AnimatedVisibility(sets) { Box(Modifier.padding(top = 12.dp)) { SettingsScreen(st, toggle, {}, true) } }
        }
        if (showPost) AlertDialog({ showPost = false }, confirmButton = {}, containerColor = P.a, title = { Text("Create post", color = P.ink) }, text = { Column {
            TextButton({ pkind = "i"; showPost = false; postPick.launch("image/*") }) { Text("Photo", color = P.acc, fontSize = 17.sp) }
            TextButton({ pkind = "v"; showPost = false; postPick.launch("video/*") }) { Text("Video", color = P.acc, fontSize = 17.sp) } } })
    }
}
