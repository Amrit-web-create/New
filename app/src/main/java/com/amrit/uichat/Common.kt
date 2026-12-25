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

val names = listOf("Radhe", "Amrit", "Saved", "Telegram")
val themeNames = listOf("Mono", "WhatsApp", "Telegram", "Anime", "Glass")

data class Pal(val a: Color, val b: Color, val me: Color, val meInk: Color, val them: Color, val ink: Color, val acc: Color)
data class Msg(val id: Long, val mine: Boolean, val text: String, val ts: Long, val reply: Long = 0, val edited: Boolean = false,
               val unsent: Boolean = false, val kind: String = "t", val fwd: Boolean = false)

fun c(h: Long) = Color(0xFF000000 or h)
fun pal(t: Int, d: Boolean): Pal = when (t) {
    1 -> if (d) Pal(c(0x0b141a), c(0x111b21), c(0x005c4b), c(0xE9EDEF), c(0x202c33), c(0xE9EDEF), c(0x25D366)) else Pal(c(0xEFEAE2), c(0xE6DFD3), c(0xD9FDD3), c(0x111111), c(0xFFFFFF), c(0x111111), c(0x128C7E))
    2 -> if (d) Pal(c(0x0e1621), c(0x17212b), c(0x0e7490), c(0xFFFFFF), c(0x182533), c(0xFFFFFF), c(0x22D3EE)) else Pal(c(0xFFFFFF), c(0xE7EBF0), c(0x3390EC), c(0xFFFFFF), c(0xF1F3F5), c(0x000000), c(0x3390EC))
    3 -> if (d) Pal(c(0x1a1410), c(0x3a1a4a), c(0xFF6FB1), c(0xFFFFFF), c(0x2a1d1a), c(0xFFFFFF), c(0xFF4FA3)) else Pal(c(0xFFE3F1), c(0xE6D4FF), c(0xFF6FB1), c(0xFFFFFF), c(0xFFFFFF), c(0x3a1a4a), c(0xD63384))
    4 -> if (d) Pal(c(0x0a1020), c(0x16284a), c(0x0D9488), c(0xFFFFFF), c(0x0C2230), c(0xFFFFFF), c(0x2DD4BF)) else Pal(c(0xDCE8FF), c(0xF4F8FF), c(0x3D6DFF), c(0xFFFFFF), c(0xFFFFFF), c(0x0a1020), c(0x3D6DFF))
    else -> if (d) Pal(c(0x000000), c(0x0d0d0d), c(0xFFFFFF), c(0x000000), c(0x1a1a1a), c(0xFFFFFF), c(0xFFFFFF)) else Pal(c(0xFFFFFF), c(0xF2F2F2), c(0x000000), c(0xFFFFFF), c(0xE8E8E8), c(0x000000), c(0x000000))
}

object Snd {
    private val tg by lazy { ToneGenerator(AudioManager.STREAM_SYSTEM, 55) }
    fun send() { tg.startTone(ToneGenerator.TONE_PROP_ACK, 90) }
    fun recv() { tg.startTone(ToneGenerator.TONE_PROP_PROMPT, 120) }
    fun pop() { tg.startTone(ToneGenerator.TONE_PROP_BEEP, 40) }
}

class Store(val ctx: Context) {
    val p = ctx.getSharedPreferences("ui", 0)
    val chats = mutableStateMapOf<String, List<Msg>>()
    val nick = mutableStateMapOf<String, String>()
    val ava = mutableStateMapOf<String, String>()
    val seen = mutableStateMapOf<String, Long>()
    val posts = mutableStateListOf<String>()
    var theme by mutableStateOf(p.getInt("t", 0))
    var dark by mutableStateOf(p.getBoolean("d", true))
    var selD by mutableStateOf(p.getString("selD", "r:0")!!); var selL by mutableStateOf(p.getString("selL", "r:0")!!)
    val customD = mutableStateListOf<String>(); val customL = mutableStateListOf<String>()
    fun sel() = if (dark) selD else selL
    fun setSel(k: String) { if (dark) selD = k else selL = k; save() }
    var meName by mutableStateOf(p.getString("mn", "Amrit Raj")!!)
    var meBio by mutableStateOf(p.getString("mb", "Arete | Beyond")!!)
    var meUser by mutableStateOf(p.getString("mu", "@amritbhradwaj")!!)
    init {
        val j = JSONObject(p.getString("c", "{}")!!)
        names.forEach { n ->
            val a = j.optJSONArray(n)
            chats[n] = if (a == null) seed(n) else (0 until a.length()).map { a.getJSONObject(it).let { o ->
                Msg(o.getLong("i"), o.getBoolean("m"), o.getString("t"), o.getLong("s"), o.optLong("r"), o.optBoolean("e"), o.optBoolean("u"), o.optString("k", "t"), o.optBoolean("f")) } }
            nick[n] = p.getString("n$n", n)!!; ava[n] = p.getString("a$n", "")!!
        }
    }
    fun seed(n: String): List<Msg> {
        val now = System.currentTimeMillis()
        fun m(i: Int, mine: Boolean, t: String) = Msg(now + i, mine, t, now - (10 - i) * 600000L)
        return when (n) {
            "Radhe" -> listOf(m(1, false, "Hlo"), m(2, true, "Hii"), m(3, false, "Jao khao peeyo"), m(4, true, "Bye"))
            "Amrit" -> listOf(m(1, true, "Message yourself"))
            "Saved" -> listOf(m(1, true, "https://amritbhradwaj.pages.dev"))
            else -> listOf(m(1, false, "Hlo"), m(2, true, "hii"))
        }
    }
    init { ava["me"] = p.getString("ame", "")!!; p.getString("posts", "")!!.split("|").filter { it.isNotEmpty() }.forEach { posts.add(it) }
        p.getString("cd", "")!!.split("|").filter { it.isNotEmpty() }.forEach { customD.add(it) }; p.getString("cl", "")!!.split("|").filter { it.isNotEmpty() }.forEach { customL.add(it) }
        Cfg.ts = p.getFloat("ts", 16f); Cfg.co = p.getFloat("co", 20f); Cfg.l3 = p.getBoolean("l3", false) }
    fun put(n: String, l: List<Msg>) { chats[n] = l; save() }
    fun save() {
        val j = JSONObject()
        chats.forEach { (k, v) -> j.put(k, JSONArray().also { a -> v.forEach { m ->
            a.put(JSONObject().put("i", m.id).put("m", m.mine).put("t", m.text).put("s", m.ts).put("r", m.reply).put("e", m.edited).put("u", m.unsent).put("k", m.kind).put("f", m.fwd)) } }) }
        val e = p.edit().putString("c", j.toString()).putInt("t", theme).putBoolean("d", dark)
        names.forEach { e.putString("n$it", nick[it]); e.putString("a$it", ava[it]) }; e.putString("ame", ava["me"]); e.putString("posts", posts.joinToString("|")); e.putString("cd", customD.joinToString("|")); e.putString("cl", customL.joinToString("|")); e.putString("selD", selD); e.putString("selL", selL); e.putFloat("ts", Cfg.ts); e.putFloat("co", Cfg.co); e.putBoolean("l3", Cfg.l3); e.putString("mn", meName); e.putString("mb", meBio); e.putString("mu", meUser)
        e.apply()
    }
}

fun Modifier.glass(P: Pal, r: Dp = 24.dp) = this.clip(RoundedCornerShape(r)).background(P.a.copy(.9f))
    .background(Brush.verticalGradient(listOf(P.ink.copy(.06f), P.ink.copy(.02f)))).border(1.dp, P.ink.copy(.08f), RoundedCornerShape(r))

fun Modifier.pop(i: Int = 0) = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(i * 70L); a.animateTo(1f, spring(.6f, 300f)) }
    graphicsLayer { alpha = a.value.coerceIn(0f, 1f); scaleX = .85f + .15f * a.value; scaleY = scaleX; translationY = (1 - a.value) * 60f }
}

@Composable fun Wave(t: String, col: Color, sz: Int) {
    Row { t.forEachIndexed { i, ch ->
        val a = remember { Animatable(0f) }
        LaunchedEffect(t) { a.snapTo(0f); delay(i * 60L); a.animateTo(1f, spring(.45f, 200f)) }
        Text(ch.toString(), color = col, fontSize = sz.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.graphicsLayer { alpha = a.value.coerceIn(0f, 1f); translationY = (1 - a.value) * 36f })
    } }
}

@Composable fun Ava(st: Store, P: Pal, n: String, sz: Dp, sh: Shape = CircleShape, w: Dp = sz) {
    val path = st.ava[n].takeUnless { it.isNullOrEmpty() } ?: if (n == "Amrit") st.ava["me"] else null
    val ss = if (sz.value >= 200) 2 else 4
    val bmp = remember(path) { if (path.isNullOrEmpty()) null else runCatching { BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = ss })?.asImageBitmap() }.getOrNull() }
    val bg = when (n) { "Telegram" -> c(0x229ED9); "Amrit" -> c(0xE5A00D); "Saved" -> c(0x111111); "Radhe" -> c(0x8E44AD); else -> P.acc }
    Box(Modifier.size(w, sz).clip(sh).background(bg), Alignment.Center) {
        if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else if (n == "Saved") Icon(Icons.Default.BookmarkBorder, null, tint = Color.White, modifier = Modifier.size(sz / 2))
        else Text((if (n == "me") st.meName else n).take(1), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (sz.value / 2.2f).sp)
    }
}

fun hm(t: Long) = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(t))

@Composable fun NavIc(ic: ImageVector, P: Pal, on: Boolean, f: () -> Unit) {
    val src = remember { MutableInteractionSource() }; val pr by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pr) .8f else 1f, spring(.4f, 500f), label = "s")
    Box(Modifier.size(54.dp).scale(s).clip(CircleShape).background(if (on) P.ink.copy(.16f) else Color.Transparent).clickable(src, null) { f() }, Alignment.Center) {
        Crossfade(ic, label = "i") { Icon(it, null, tint = P.ink, modifier = Modifier.size(26.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ThemeSheet(st: Store, P: Pal, close: () -> Unit) {
    ModalBottomSheet(close, containerColor = P.a.copy(.93f), contentColor = P.ink) {
        Column(Modifier.padding(20.dp, 0.dp, 20.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Themes", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            themeNames.forEachIndexed { i, nm ->
                val q = pal(i, st.dark)
                Row(Modifier.fillMaxWidth().glass(P, 18.dp).clickable { Snd.pop(); st.theme = i; st.save() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(q.a, q.me, q.them, q.acc).forEach { Box(Modifier.padding(end = 4.dp).size(22.dp).clip(CircleShape).background(it).border(1.dp, P.ink.copy(.3f), CircleShape)) }
                    Spacer(Modifier.width(10.dp)); Text(nm, Modifier.weight(1f), fontSize = 17.sp)
                    if (st.theme == i) Icon(Icons.Default.Check, null)
                }
            }
        }
    }
}


fun wall(t: Int, d: Boolean) = when (t) {
    0 -> if (d) R.drawable.w_game else R.drawable.w_cream
    1 -> if (d) R.drawable.w_wa_dark else R.drawable.w_cream
    2 -> if (d) R.drawable.w_neon else R.drawable.w_people
    3 -> if (d) R.drawable.w_orange else R.drawable.w_people
    else -> if (d) R.drawable.w_aqua else R.drawable.w_cream
}

@Composable fun Backdrop(id: Int, alpha: Float, m: Modifier = Modifier) =
    Image(painterResource(id), null, m, contentScale = ContentScale.Crop, alpha = alpha)

fun getLoc(ctx: Context, cb: (Double, Double) -> Unit) {
    val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val ps = lm.getProviders(true)
    val last = ps.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
    if (last != null) { cb(last.latitude, last.longitude); return }
    val p = ps.firstOrNull { it != LocationManager.PASSIVE_PROVIDER } ?: return
    lm.requestSingleUpdate(p, object : LocationListener {
        override fun onLocationChanged(l: Location) { cb(l.latitude, l.longitude) }
        override fun onProviderEnabled(s: String) {}
        override fun onProviderDisabled(s: String) {}
        @Deprecated("x") override fun onStatusChanged(s: String?, i: Int, b: Bundle?) {}
    }, null)
}

fun openUrl(ctx: Context, u: String) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }

@Composable fun OsmMap(lat: Double, lon: Double, zoom: Double, interactive: Boolean, m: Modifier) {
    val ctx = LocalContext.current
    AndroidView(factory = {
        Configuration.getInstance().apply { userAgentValue = ctx.packageName; osmdroidBasePath = File(ctx.cacheDir, "osm"); osmdroidTileCache = File(ctx.cacheDir, "osm/t") }
        MapView(it).apply {
            setTileSource(TileSourceFactory.MAPNIK); setMultiTouchControls(interactive)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(zoom); val g = GeoPoint(lat, lon); controller.setCenter(g)
            overlays.add(Marker(this).apply { position = g; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM); icon = ContextCompat.getDrawable(ctx, R.drawable.pin) })
            if (!interactive) setOnTouchListener { _, _ -> true }
        }
    }, modifier = m)
}
fun tri(a: ImageVector, b: String, c: () -> Unit) = Triple(a, b, c)

object Cfg { var ts by mutableStateOf(16f); var co by mutableStateOf(20f); var l3 by mutableStateOf(false); var bub by mutableStateOf(0); var clean by mutableStateOf(false) }
val BLUE = Color(0xFF3E88F7)

class CT(val name: String, val res: Int, val me: Color, val acc: Color, val path: String? = null)
val DARK_T = listOf(
    CT("Monochrome", R.drawable.w_game, c(0xE8E8E8), c(0xE8E8E8)), CT("WhatsApp", R.drawable.w_wa_dark, c(0x005C4B), c(0x25D366)),
    CT("Neon", R.drawable.w_neon, c(0x0E7490), c(0x22D3EE)), CT("Aqua", R.drawable.w_aqua, c(0x0D9488), c(0x2DD4BF)),
    CT("Pumpkin", R.drawable.w_orange, c(0xC2410C), c(0xFF8A3D)), CT("Stray", R.drawable.w_kids, c(0x6D28D9), c(0xA78BFA)),
    CT("Emoji", R.drawable.w_t1, c(0x2B5278), c(0x5EB5F7)), CT("Arcade", R.drawable.w_t2, c(0x7C3AED), c(0xC4B5FD)),
    CT("Cats", R.drawable.w_t3, c(0x374151), c(0x9CA3AF)), CT("History", R.drawable.w_t4, c(0x4B5563), c(0xD1D5DB)),
    CT("Chat", R.drawable.w_t7, c(0x1F6F54), c(0x34D399)), CT("Beach", R.drawable.w_t8, c(0x0B6E99), c(0x38BDF8)))
val LIGHT_T = listOf(
    CT("Cream", R.drawable.w_cream, c(0xD9FDD3), c(0x128C7E)), CT("People", R.drawable.w_people, c(0xC6E3FF), c(0x3390EC)),
    CT("Space", R.drawable.w_t5, c(0xB8F0D6), c(0x0F766E)), CT("Quest", R.drawable.w_t6, c(0xD7EBD0), c(0x4D7C0F)),
    CT("Orange", R.drawable.w_t9, c(0xFFDDA6), c(0xE07B00)))
fun curCT(st: Store): CT {
    val k = st.sel(); val l = if (st.dark) DARK_T else LIGHT_T
    return if (k.startsWith("f:")) CT("Custom", 0, if (st.dark) c(0x2B5278) else c(0xD2E8FF), c(0x3390EC), k.substring(2)) else l[(k.substring(2).toIntOrNull() ?: 0).coerceIn(0, l.size - 1)]
}
fun cpal(t: CT, d: Boolean): Pal { val me = if (Cfg.bub != 0) Color(Cfg.bub) else if (Cfg.clean) BLUE else t.me; val mi = if (me.luminance() > .5f) Color.Black else Color.White
    return if (d) Pal(c(0x15181C), c(0x0E1013), me, mi, c(0x232A31), Color.White, BLUE) else Pal(Color.White, if (Cfg.clean) Color.White else c(0xF1F3F5), me, mi, if (Cfg.clean) c(0xF0F2F5) else Color.White, Color.Black, BLUE) }
@Composable fun CtImg(ct: CT, alpha: Float, m: Modifier, ss: Int = 2) {
    if (ct.path != null) { val b = remember(ct.path) { runCatching { BitmapFactory.decodeFile(ct.path, BitmapFactory.Options().apply { inSampleSize = ss })?.asImageBitmap() }.getOrNull() }
        if (b != null) Image(b, null, m, contentScale = ContentScale.Crop, alpha = alpha) }
    else Image(painterResource(ct.res), null, m, contentScale = ContentScale.Crop, alpha = alpha)
}
