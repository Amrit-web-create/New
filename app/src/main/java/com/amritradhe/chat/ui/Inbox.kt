package com.amritradhe.chat.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amritradhe.chat.App
import com.amritradhe.chat.data.Chats
import com.amritradhe.chat.data.Message

fun preview(m: Message?): String = when (m?.type) {
    null -> ""; "text", "system" -> m.body; "image" -> "📷 Photo"; "video" -> "🎬 Video"; "file" -> "📄 ${m.name}"
    "location" -> "📍 Location"; "gift" -> "🎁 Gift"; "doodle" -> "✏️ Doodle"; "audio" -> "🎤 Voice"; "live" -> "📡 Live location"; "call" -> "📞 ${m.body}"; else -> m.type
}

fun title(app: App, chat: String) = when (chat) {
    Chats.PEER -> app.engine.pref("peerNick", app.engine.peerName)
    Chats.TG -> "Telegram"; Chats.SELF -> "${app.engine.me} (You)"; else -> "Saved"
}

@Composable
fun Inbox(app: App, version: Int, open: (String) -> Unit) {
    val last by remember { app.db.dao().lastPerChat() }.collectAsState(emptyList())
    var query by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        Text("Inbox", Modifier.padding(16.dp), fontSize = 28.sp, fontWeight = FontWeight.Bold)
        TextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 12.dp), placeholder = { Text("Search chats") }, singleLine = true)
        listOf(Chats.PEER, Chats.TG, Chats.SELF, Chats.SAVED).filter { title(app, it).contains(query, true) }.forEach { chat ->
            val m = last.firstOrNull { it.chat == chat }
            val unread by produceState(0, m?.id, version) { value = app.db.dao().unread(chat, app.engine.pref("read_$chat")) }
            Row(Modifier.fillMaxWidth().clickable { open(chat) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(title(app, chat), if (chat == Chats.PEER) app.engine.pref("peerAvatar") else "", 52.dp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(title(app, chat), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Text(preview(m), maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.outline)
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (m != null) Text(clock(m.time), fontSize = 12.sp)
                    if (unread > 0) Badge(containerColor = MaterialTheme.colorScheme.primary) { Text("$unread") }
                }
            }
            HorizontalDivider()
        }
    }
}
