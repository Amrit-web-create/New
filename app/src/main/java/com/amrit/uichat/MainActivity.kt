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

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); enableEdgeToEdge(); setContent { App() } }
}

@Composable fun App() {
    val ctx = LocalContext.current; val st = remember { Store(ctx) }
    val Pi = pal(0, st.dark); val Pc = cpal(curCT(st), st.dark)
    var open by remember { mutableStateOf<String?>(null) }; var tab by remember { mutableStateOf(0) }; var themes by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope(); val prog = remember { Animatable(0f) }; var rev by remember { mutableStateOf<Offset?>(null) }
    fun toggleDark(cn: Offset) { if (rev != null) return; scope.launch { rev = cn; prog.snapTo(0f); prog.animateTo(1f, tween(600, easing = FastOutSlowInEasing)); st.dark = !st.dark; st.save(); delay(90); rev = null } }
    BackHandler(themes) { themes = false }
    BackHandler(open != null) { open?.let { st.seen[it] = System.currentTimeMillis() }; open = null }
    Box(Modifier.fillMaxSize().background(Pi.a)) {
        AnimatedContent(open, transitionSpec = {
            if (targetState != null) (slideInHorizontally { it } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
            else (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it } + fadeOut())
        }, label = "nav") { o ->
            if (o != null) ChatScreen(st, Pc, o) { st.seen[o] = System.currentTimeMillis(); open = null }
            else Box(Modifier.fillMaxSize()) {
                Crossfade(tab, label = "tab") { t -> if (t == 0) Inbox(st, Pi) { Snd.pop(); open = it } else ProfileScreen(st, Pi) { toggleDark(it) } }
                Box(Modifier.align(Alignment.BottomCenter)) { NavBar(tab, Pi, st) { tab = it } }
            }
        }
        AnimatedVisibility(themes, enter = slideInHorizontally { it } + fadeIn(), exit = slideOutHorizontally { it } + fadeOut()) { SettingsScreen(st, { toggleDark(it) }) { themes = false } }
        rev?.let { cn -> Canvas(Modifier.fillMaxSize()) { drawCircle(if (st.dark) c(0xF1F2F5) else c(0x0F0F10), prog.value * size.maxDimension * 1.6f, cn) } }
    }
}
