package com.amrit.uichat

import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

fun Modifier.popGlass(P: Pal): Modifier {
    val dark = P.ink.luminance() > .5f
    val sh = RoundedCornerShape(28.dp)
    return shadow(30.dp, sh, ambientColor = Color.Black, spotColor = Color.Black).clip(sh)
        .background(if (dark) Color(0xFF15181C).copy(.9f) else Color.White.copy(.9f))
        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(if (dark) .25f else 1f), Color.Black.copy(.18f))), sh)
}

@Composable fun GlassPopup(P: Pal, open: Boolean, at: Alignment, pos: Modifier, close: () -> Unit, items: @Composable ColumnScope.() -> Unit) {
    val origin = TransformOrigin(if (at == Alignment.BottomStart) 0f else 1f, if (at == Alignment.BottomStart) 1f else 0f)
    if (open) Box(Modifier.fillMaxSize().background(Color.Black.copy(.22f)).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { close() })
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(open, Modifier.align(at).then(pos), enter = scaleIn(spring(.65f, 400f), .85f, origin) + fadeIn(), exit = scaleOut(targetScale = .9f, transformOrigin = origin) + fadeOut()) {
            Column(Modifier.fillMaxWidth().popGlass(P).padding(8.dp), content = items)
        }
    }
}

@Composable fun PopItem(ic: ImageVector, label: String, P: Pal, shade: Boolean = false, go: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable { Snd.pop(); go() }.padding(8.dp, if (shade) 6.dp else 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(if (shade) 38.dp else 24.dp).clip(CircleShape).background(if (shade) Color.Black.copy(.06f) else Color.Transparent), Alignment.Center) { Icon(ic, null, tint = P.ink, modifier = Modifier.size(21.dp)) }
        Spacer(Modifier.width(14.dp))
        Text(label, color = P.ink, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
    }
}
