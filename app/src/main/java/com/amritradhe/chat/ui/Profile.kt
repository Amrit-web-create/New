package com.amritradhe.chat.ui

import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.amritradhe.chat.App
import com.amritradhe.chat.data.Backup
import com.amritradhe.chat.data.Chats
import kotlinx.coroutines.Dispatchers
import com.amritradhe.chat.data.Media
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun Profile(app: App, version: Int, back: () -> Unit) {
    val engine = app.engine
    val c = LocalContext.current
    val scope = engine.scope
    val all by remember { app.db.dao().observe(Chats.PEER, 100_000) }.collectAsState(emptyList())
    var tab by remember { mutableIntStateOf(0) }
    var rename by remember { mutableStateOf(false) }
    var full by remember { mutableStateOf(false) }
    val nick = remember(version) { engine.pref("peerNick", engine.peerName) }
    val photo = remember(version) { engine.pref("peerAvatar") }

    val myPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val bytes = Media.jpeg(Media.decode(app, uri, 640), 80)
            engine.sendAvatar(Base64.encodeToString(bytes, Base64.NO_WRAP))
        }
    }
    val wallpaper = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val f = File(app.filesDir, "media/wall-${System.currentTimeMillis()}.jpg").apply { parentFile!!.mkdirs() }
            f.writeBytes(Media.jpeg(Media.decode(app, uri, 2000), 85))
            engine.setPref("wall", f.path)
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { runCatching { Backup.restore(app, uri) } }
    }
    val images = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    val media = all.filter { it.type == "image" || it.type == "video" }
    val files = all.filter { it.type == "file" }
    val links = all.mapNotNull { urlRegex.find(it.body)?.value }

    LazyVerticalGrid(GridCells.Fixed(3), Modifier.fillMaxSize()) {
        item(span = { GridItemSpan(3) }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth()) { IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "back") } }
                Avatar(nick, photo, 140.dp) { if (photo.isNotEmpty()) full = true }
                Text(engine.peerName, Modifier.padding(8.dp), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${engine.peerName}'s nickname (set by you)", color = Color.Gray)
                        Text(nick, fontSize = 19.sp)
                        Text("Your nickname (set by ${engine.peerName})", Modifier.padding(top = 10.dp), color = Color.Gray)
                        Text(engine.pref("myNick", "—"), fontSize = 19.sp)
                    }
                    IconButton({ rename = true }) { Icon(Icons.Default.Edit, "edit nickname") }
                }
                TextButton({ myPhoto.launch(images) }) { Text("Change my photo") }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Palettes.forEachIndexed { i, p ->
                        Box(Modifier.padding(8.dp).size(if (engine.pref("color", "0") == "$i") 36.dp else 26.dp)
                            .background(p.first, CircleShape).clickable { engine.setPref("color", "$i") })
                    }
                }
                Row {
                    TextButton({ engine.setPref("dark", "0") }) { Text("Light") }
                    TextButton({ engine.setPref("dark", "1") }) { Text("Dark") }
                    TextButton({ engine.setPref("dark", "") }) { Text("System") }
                }
                Row {
                    TextButton({ wallpaper.launch(images) }) { Text("Chat wallpaper") }
                    TextButton({ engine.setPref("wall", "") }) { Text("Remove") }
                }
                Row {
                    TextButton({ scope.launch(Dispatchers.Main) { runCatching { Backup.share(app, c) } } }) { Text("Backup to MEGA") }
                    TextButton({ restore.launch(arrayOf("application/zip", "application/octet-stream")) }) { Text("Restore") }
                }
                TabRow(tab) {
                    listOf("Media (${media.size})", "Files (${files.size})", "Links (${links.size})").forEachIndexed { i, t ->
                        Tab(tab == i, { tab = i }, text = { Text(t) })
                    }
                }
            }
        }
        when (tab) {
            0 -> items(media) { m -> Picture(m, Modifier.padding(1.dp).aspectRatio(1f).clickable { if (m.path.isNotEmpty()) openFile(c, m.path) }) }
            1 -> items(files, span = { GridItemSpan(3) }) { m -> Text("📄 " + m.name, Modifier.fillMaxWidth().clickable { openFile(c, m.path) }.padding(16.dp)) }
            else -> items(links, span = { GridItemSpan(3) }) { l -> Text(l, Modifier.fillMaxWidth().clickable { openUrl(c, l) }.padding(16.dp), color = MaterialTheme.colorScheme.primary) }
        }
    }

    if (rename) {
        var name by remember { mutableStateOf(nick) }
        AlertDialog({ rename = false }, title = { Text("Nickname") }, text = { TextField(name, { name = it.take(40) }, singleLine = true) },
            confirmButton = { TextButton({ rename = false; if (name.isNotBlank()) scope.launch { engine.setNickname(name.trim()) } }) { Text("Save") } })
    }
    if (full) Dialog({ full = false }) { AsyncImage(File(photo), null, Modifier.fillMaxWidth().clickable { full = false }, contentScale = ContentScale.Fit) }
}
