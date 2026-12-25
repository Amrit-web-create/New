package com.amritradhe.chat

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.room.Room
import com.amritradhe.chat.data.Db
import com.amritradhe.chat.data.Engine
import com.amritradhe.chat.data.SyncWorker
import com.amritradhe.chat.data.Calls
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class App : Application() {
    val db by lazy { Room.databaseBuilder(this, Db::class.java, "chat.db").build() }
    val engine by lazy { Engine(this) }

    val calls by lazy { Calls(this) }

    override fun onCreate() {
        super.onCreate()
        // no google-services.json: the database only needs its URL
        FirebaseApp.initializeApp(this, FirebaseOptions.Builder().setApplicationId("1:1:android:1").setApiKey("none")
            .setProjectId("chat-commerce-hub").setDatabaseUrl(BuildConfig.DB_URL).build())
        engine.start()
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) { engine.start(); engine.onForeground(true) }
            override fun onStop(owner: LifecycleOwner) {
                engine.onForeground(false)
                if (engine.me.isNotEmpty()) SyncWorker.enqueue(this@App)   // finish pending sends
            }
        })
    }
}
