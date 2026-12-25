package com.amritradhe.chat.ui

import android.Manifest
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.amritradhe.chat.App
import com.amritradhe.chat.data.ChatService
import com.amritradhe.chat.data.Message
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.delay
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import java.io.File

private fun callPermissions(video: Boolean) =
    if (video) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA) else arrayOf(Manifest.permission.RECORD_AUDIO)

@Composable
fun CallButtons(app: App) {
    var video by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.all { it }) app.calls.start(video)
    }
    IconButton({ video = false; ask.launch(callPermissions(false)) }) { Icon(Icons.Default.Call, "voice call") }
    IconButton({ video = true; ask.launch(callPermissions(true)) }) { Icon(Icons.Default.Videocam, "video call") }
}

@Composable
private fun Video(app: App, track: VideoTrack, modifier: Modifier, onTop: Boolean) {
    key(track) {
        AndroidView(factory = { c ->
            SurfaceViewRenderer(c).apply {
                init(app.calls.egl.eglBaseContext, null)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setZOrderMediaOverlay(onTop)
                runCatching { track.addSink(this) }
            }
        }, modifier = modifier, onRelease = { view -> runCatching { track.removeSink(view) }; view.release() })
    }
}

@Composable
fun CallScreen(app: App) {
    val call = app.calls.state.collectAsState().value ?: return
    val local by app.calls.local.collectAsState()
    val remote by app.calls.remote.collectAsState()
    var muted by remember { mutableStateOf(false) }
    var speaker by remember { mutableStateOf(call.video) }
    var camOff by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    BackHandler {}
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.all { it }) app.calls.accept() else app.calls.hangUp()
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF0B141A)).clickable(enabled = false) {}) {
        remote?.let { Video(app, it, Modifier.fillMaxSize(), false) }
        local?.let { Video(app, it, Modifier.align(Alignment.TopEnd).padding(16.dp).size(110.dp, 150.dp), true) }
        Column(Modifier.align(Alignment.TopStart).padding(24.dp)) {
            Text(app.engine.pref("peerNick", app.engine.peerName), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            val sec = if (call.since > 0) maxOf(0L, (now - call.since) / 1000) else 0L
            Text(if (call.since > 0) "${call.status} • %d:%02d".format(sec / 60, sec % 60) else call.status, color = Color.LightGray)
        }
        Row(Modifier.align(Alignment.BottomCenter).padding(32.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (call.incoming && !call.accepted) {
                FloatingActionButton({ app.calls.hangUp() }, containerColor = Color.Red) { Icon(Icons.Default.CallEnd, "decline", tint = Color.White) }
                Spacer(Modifier.width(48.dp))
                FloatingActionButton({ ask.launch(callPermissions(call.video)) }, containerColor = Color(0xFF00A884)) { Icon(Icons.Default.Call, "accept", tint = Color.White) }
            } else {
                Round(if (muted) Icons.Default.MicOff else Icons.Default.Mic) { muted = !muted; app.calls.mute(muted) }
                Round(if (speaker) Icons.Default.VolumeUp else Icons.Default.VolumeDown) { speaker = !speaker; app.calls.speaker(speaker) }
                if (call.video) {
                    Round(if (camOff) Icons.Default.VideocamOff else Icons.Default.Videocam) { camOff = !camOff; app.calls.camera(camOff) }
                    Round(Icons.Default.Cameraswitch) { app.calls.flip() }
                }
                FloatingActionButton({ app.calls.hangUp() }, containerColor = Color.Red) { Icon(Icons.Default.CallEnd, "cut", tint = Color.White) }
            }
        }
    }
}

@Composable
private fun Round(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) =
    FloatingActionButton(onClick, containerColor = Color(0xFF202C33)) { Icon(icon, null, tint = Color.White) }

/** mic button, then a recording bar with cancel and send */
@Composable
fun VoiceButton(app: App, accent: Color, send: (File) -> Unit) {
    val c = LocalContext.current
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var file by remember { mutableStateOf<File?>(null) }
    fun begin() {
        val f = File(app.filesDir, "media/voice-${System.currentTimeMillis()}.m4a").apply { parentFile!!.mkdirs() }
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(c) else MediaRecorder()
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(32000)
            r.setAudioSamplingRate(44100)
            r.setOutputFile(f.path)
            r.prepare(); r.start()
            file = f; recorder = r
        } catch (e: Exception) { r.release() }
    }
    fun end(keep: Boolean) {
        val r = recorder ?: return
        recorder = null
        val ok = runCatching { r.stop() }.isSuccess
        r.release()
        val f = file ?: return
        if (keep && ok) send(f) else f.delete()
    }
    DisposableEffect(Unit) { onDispose { end(false) } }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) begin() }
    if (recorder == null) FloatingActionButton({ ask.launch(Manifest.permission.RECORD_AUDIO) }, containerColor = accent) {
        Icon(Icons.Default.Mic, "record", tint = Color.White)
    } else Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton({ end(false) }) { Icon(Icons.Default.Delete, "cancel", tint = Color.Red) }
        FloatingActionButton({ end(true) }, containerColor = Color.Red) { Icon(Icons.Default.Check, "send voice", tint = Color.White) }
    }
}

@Composable
fun Voice(path: String, progress: Int, onFetch: () -> Unit) {
    var player by remember(path) { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(path) { onDispose { player?.release(); player = null } }
    Row(Modifier.width(200.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton({
            val p = player
            if (progress < 100) onFetch()
            else if (p != null) { p.release(); player = null }
            else {
                val n = MediaPlayer()
                runCatching {
                    n.setDataSource(path); n.prepare(); n.start()
                    n.setOnCompletionListener { it.release(); player = null }
                    player = n
                }.onFailure { n.release() }
            }
        }) { Icon(if (player != null) Icons.Default.Stop else Icons.Default.PlayArrow, "play") }
        Text(if (progress < 100) "Voice • $progress%" else "Voice message")
    }
}

@Composable
fun LiveCard(app: App, m: Message) {
    val c = LocalContext.current
    val who = if (m.mine) app.engine.me else app.engine.peerName
    var value by remember { mutableStateOf("") }
    DisposableEffect(who) {
        val ref = app.engine.pair.child("live/$who")
        val l = ref.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) { value = s.value?.toString() ?: "" }
            override fun onCancelled(e: DatabaseError) {}
        })
        onDispose { ref.removeEventListener(l) }
    }
    val parts = value.split(",")
    val live = parts.size == 3 && parts[2] == m.body && System.currentTimeMillis() < (m.body.toLongOrNull() ?: 0L)
    Column(Modifier.width(260.dp)) {
        Text(if (live) "📡 Live location" else "📍 Live location ended", fontWeight = FontWeight.SemiBold)
        if (live) {
            Text("${parts[0].take(9)}, ${parts[1].take(9)}", fontSize = 12.sp)
            TextButton({ openUrl(c, "https://maps.google.com/?q=${parts[0]},${parts[1]}") }) { Text("Open in Google Maps") }
            if (m.mine) TextButton({ ChatService.run(app, "stopLive") }) { Text("Stop sharing") }
        }
    }
}
