package com.amrit.uichat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Recording
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.camera.view.video.AudioConfig
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import java.io.File

// Original quality: chhota tabhi karta hai jab image maxSide se badi ho
fun loadHQ(path: String, max: Int = 4096): ImageBitmap? = runCatching {
    if (android.os.Build.VERSION.SDK_INT >= 28) ImageDecoder.decodeBitmap(ImageDecoder.createSource(File(path))) { d, info, _ ->
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val big = maxOf(info.size.width, info.size.height)
        if (big > max) d.setTargetSize(info.size.width * max / big, info.size.height * max / big)
    }.asImageBitmap() else {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, o)
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / s > max) s *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = s }).asImageBitmap()
    }
}.getOrNull()

fun granted(ctx: Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

@Composable fun FullPhoto(st: Store, P: Pal, n: String, close: () -> Unit) {
    val ctx = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u: Uri? ->
        if (u != null) {
            val f = File(ctx.filesDir, "ava${System.nanoTime()}")
            ctx.contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
            st.ava[n] = f.path; st.save()
        }
    }
    val path = st.ava[n].takeUnless { it.isNullOrEmpty() } ?: if (n == "Amrit") st.ava["me"] else null
    val img = remember(path) { if (path.isNullOrEmpty()) null else loadHQ(path) }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (img != null) Image(img, null, Modifier.fillMaxWidth().align(Alignment.Center), contentScale = ContentScale.FillWidth, filterQuality = FilterQuality.High)
            else Box(Modifier.align(Alignment.Center)) { Ava(st, P, n, 300.dp, RectangleShape) }
            Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(close) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
                Text(st.nick[n] ?: n, Modifier.weight(1f).padding(start = 8.dp), color = Color.White, fontSize = 20.sp)
                IconButton({ pick.launch("image/*") }) { Icon(Icons.Default.Edit, null, tint = Color.White) }
            }
        }
    }
}

class Voice {
    private var r: MediaRecorder? = null
    private var file: File? = null
    private var t0 = 0L
    fun start(ctx: Context): Boolean = runCatching {
        val f = File(ctx.filesDir, "voice${System.nanoTime()}.m4a")
        @Suppress("DEPRECATION") val m = MediaRecorder()
        r = m
        m.setAudioSource(MediaRecorder.AudioSource.MIC)
        m.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        m.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        m.setOutputFile(f.path); m.prepare(); m.start()
        file = f; t0 = System.currentTimeMillis()
    }.onFailure { r?.release(); r = null }.isSuccess
    fun stop(): String? {
        val m = r ?: return null
        r = null
        val ms = System.currentTimeMillis() - t0
        val ok = runCatching { m.stop() }.isSuccess
        m.release()
        if (!ok || ms < 700) { file?.delete(); return null }
        return "${file!!.path}|${(ms + 500) / 1000}"
    }
}

@Composable fun VoiceRow(data: String, col: Color) {
    val path = data.substringBefore('|')
    val sec = data.substringAfter('|').toIntOrNull() ?: 0
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(path) { onDispose { player?.release(); player = null } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton({
            if (player != null) { player?.release(); player = null }
            else runCatching {
                player = MediaPlayer().apply { setDataSource(path); prepare(); setOnCompletionListener { it.release(); player = null }; start() }
            }
        }) { Icon(if (player != null) Icons.Default.Stop else Icons.Default.PlayArrow, null, tint = col, modifier = Modifier.size(32.dp)) }
        listOf(8, 14, 22, 12, 18, 26, 16, 10, 20, 24, 14, 8).forEach { Box(Modifier.padding(horizontal = 1.5.dp).size(3.dp, it.dp).clip(CircleShape).background(col.copy(.7f))) }
        Text("  %d:%02d".format(sec / 60, sec % 60), color = col, fontSize = 13.sp)
    }
}

@Composable fun VideoBox(path: String) {
    var play by remember { mutableStateOf(false) }
    Box(Modifier.size(240.dp, 160.dp).clip(RoundedCornerShape(16.dp)).background(Color.Black).clickable { play = true }, Alignment.Center) {
        Icon(Icons.Default.PlayCircle, null, tint = Color.White, modifier = Modifier.size(58.dp))
    }
    if (play) Dialog({ play = false }, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black), Alignment.Center) {
            AndroidView({ c -> VideoView(c).apply { setVideoPath(path); setMediaController(MediaController(c)); setOnPreparedListener { start() } } })
        }
    }
}

// Tap = photo, dabaye rakho = video
@Composable fun CameraScreen(close: () -> Unit, photo: (String) -> Unit, video: (String) -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var ok by remember { mutableStateOf(granted(ctx, Manifest.permission.CAMERA)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        ok = granted(ctx, Manifest.permission.CAMERA); if (!ok) close()
    }
    LaunchedEffect(Unit) { if (!ok || !granted(ctx, Manifest.permission.RECORD_AUDIO)) ask.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) }
    BackHandler { close() }
    Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures { } }) {
        if (!ok) return@Box
        val cc = remember { LifecycleCameraController(ctx).apply { setEnabledUseCases(CameraController.IMAGE_CAPTURE or CameraController.VIDEO_CAPTURE) } }
        var rec by remember { mutableStateOf<Recording?>(null) }
        DisposableEffect(Unit) { cc.bindToLifecycle(owner); onDispose { rec?.stop(); cc.unbind() } }
        val exec = ContextCompat.getMainExecutor(ctx)
        AndroidView({ c -> PreviewView(c).apply { controller = cc } }, Modifier.fillMaxSize())
        IconButton(close, Modifier.padding(16.dp).statusBarsPadding()) { Icon(Icons.Default.Close, null, tint = Color.White) }
        Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (rec != null) "Recording..." else "Tap: photo  |  Hold: video", color = Color.White)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.size(82.dp).clip(CircleShape).background(if (rec != null) Color.Red else Color.White).pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        val f = File(ctx.filesDir, "cam${System.nanoTime()}.jpg")
                        if (cc.isImageCaptureEnabled) cc.takePicture(ImageCapture.OutputFileOptions.Builder(f).build(), exec, object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(r: ImageCapture.OutputFileResults) { photo(f.path) }
                            override fun onError(e: ImageCaptureException) {}
                        })
                    },
                    onLongPress = {
                        val f = File(ctx.filesDir, "vid${System.nanoTime()}.mp4")
                        if (granted(ctx, Manifest.permission.RECORD_AUDIO)) runCatching {
                            rec = cc.startRecording(FileOutputOptions.Builder(f).build(), AudioConfig.create(true), exec) { e ->
                                if (e is VideoRecordEvent.Finalize && !e.hasError()) video(f.path)
                            }
                        }
                    },
                    onPress = { tryAwaitRelease(); rec?.stop(); rec = null })
            })
        }
    }
}
