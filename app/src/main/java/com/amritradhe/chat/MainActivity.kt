package com.amritradhe.chat

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.amritradhe.chat.data.ChatService
import com.amritradhe.chat.ui.*

class MainActivity : ComponentActivity() {
    private var screen by mutableStateOf("inbox")

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        screen = state?.getString("screen") ?: intent.getStringExtra("chat")?.let { "chat:$it" } ?: "inbox"
        val engine = (application as App).engine
        setShowWhenLocked(true)
        if (engine.me.isNotEmpty()) ChatService.run(this)
        setContent {
            val version by engine.version.collectAsState()
            ChatTheme(engine, version) {
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.systemBarsPadding().imePadding()) {
                        var loggedIn by remember { mutableStateOf(engine.me.isNotEmpty()) }
                        BackHandler(screen != "inbox") { screen = if (screen == "profile") "chat:peer" else "inbox" }
                        when {
                            !loggedIn -> Welcome(engine) { loggedIn = true; ChatService.run(this@MainActivity) }
                            screen == "inbox" -> Inbox(application as App, version) { screen = "chat:$it" }
                            screen == "profile" -> Profile(application as App, version) { screen = "chat:peer" }
                            else -> ChatScreen(application as App, screen.removePrefix("chat:"), version,
                                back = { screen = "inbox" }, profile = { screen = "profile" })
                        }
                        CallScreen(application as App)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra("chat")?.let { screen = "chat:$it" }
    }

    override fun onSaveInstanceState(out: Bundle) { super.onSaveInstanceState(out); out.putString("screen", screen) }
}
