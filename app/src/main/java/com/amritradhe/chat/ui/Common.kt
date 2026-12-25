package com.amritradhe.chat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.amritradhe.chat.data.Engine
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** name, main colour, my bubble light, my bubble dark */
val Palettes = listOf(
    Triple(Color(0xFF00A884), Color(0xFFD9FDD3), Color(0xFF005C4B)),
    Triple(Color(0xFF2481CC), Color(0xFFDCEEFF), Color(0xFF1E4F7A)),
    Triple(Color(0xFF7C4DFF), Color(0xFFEBE2FF), Color(0xFF45348A)),
    Triple(Color(0xFFE0457B), Color(0xFFFFE0EC), Color(0xFF7D2A4A)),
    Triple(Color(0xFFE07A1F), Color(0xFFFFE9CF), Color(0xFF7A4A17))
)

data class Look(val accent: Color, val mine: Color, val other: Color, val wall: Color)
val LocalLook = staticCompositionLocalOf { Look(Palettes[0].first, Palettes[0].second, Color.White, Color(0xFFF2EEE6)) }

@Composable
fun ChatTheme(engine: Engine, version: Int, content: @Composable () -> Unit) {
    val dark = when (remember(version) { engine.pref("dark") }) { "1" -> true; "0" -> false; else -> isSystemInDarkTheme() }
    val p = Palettes[remember(version) { engine.pref("color", "0").toInt() }]
    val look = Look(p.first, if (dark) p.third else p.second, if (dark) Color(0xFF202C33) else Color.White,
        if (dark) Color(0xFF0B141A) else Color(0xFFF2EEE6))
    val scheme = if (dark) darkColorScheme(primary = p.first, surface = Color(0xFF111B21), background = Color(0xFF111B21))
        else lightColorScheme(primary = p.first, surface = Color.White, background = Color.White)
    CompositionLocalProvider(LocalLook provides look) { MaterialTheme(colorScheme = scheme, content = content) }
}

fun clock(t: Long): String = SimpleDateFormat("H:mm", Locale.getDefault()).format(Date(t))
fun day(t: Long): String {
    val f = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
    return when (val d = f.format(Date(t))) {
        f.format(Date()) -> "Today"
        f.format(Date(System.currentTimeMillis() - 86_400_000)) -> "Yesterday"
        else -> d
    }
}

@Composable
fun Avatar(name: String, path: String, size: Dp, onClick: (() -> Unit)? = null) {
    val m = Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    Box(m, contentAlignment = Alignment.Center) {
        if (path.isEmpty()) Text(name.take(1).uppercase(), color = Color.White, fontSize = (size.value * 0.4f).sp, fontWeight = FontWeight.Bold)
        // top alignment keeps faces inside the circle; tap shows the whole photo
        else AsyncImage(File(path), name, Modifier.fillMaxSize(), alignment = Alignment.TopCenter, contentScale = ContentScale.Crop)
    }
}

@Composable
fun Welcome(engine: Engine, done: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Text("Who are you?", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(40.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(40.dp)) {
            listOf("Amrit", "Radhe").forEach { who ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Avatar(who, "", 104.dp) {
                        engine.login(who); done()
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(who, fontSize = 18.sp)
                }
            }
        }
    }
}
