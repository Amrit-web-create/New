package com.amritradhe.chat.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.amritradhe.chat.App
import com.amritradhe.chat.MainActivity
import com.amritradhe.chat.R
import kotlinx.coroutines.withTimeoutOrNull

object Notify {
    private fun open(c: Context, chat: String) = PendingIntent.getActivity(c, chat.hashCode(),
        Intent(c, MainActivity::class.java).putExtra("chat", chat), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun channel(c: Context, id: String, name: String, level: Int): NotificationManager {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(id, name, level))
        return nm
    }

    fun show(c: Context, chat: String, title: String, text: String) {
        channel(c, "msg", "Messages", NotificationManager.IMPORTANCE_HIGH).notify(chat.hashCode(),
            NotificationCompat.Builder(c, "msg").setSmallIcon(R.drawable.notify).setContentTitle(title).setContentText(text)
                .setContentIntent(open(c, chat)).setAutoCancel(true).build())
    }

    fun call(c: Context, title: String) {
        channel(c, "call", "Calls", NotificationManager.IMPORTANCE_HIGH).notify(7,
            NotificationCompat.Builder(c, "call").setSmallIcon(R.drawable.notify).setContentTitle(title).setContentText("Tap to answer")
                .setCategory(NotificationCompat.CATEGORY_CALL).setContentIntent(open(c, "peer"))
                .setFullScreenIntent(open(c, "peer"), true).setOngoing(true).setTimeoutAfter(40_000).build())
    }

    fun endCall(c: Context) = c.getSystemService(NotificationManager::class.java).cancel(7)

    fun ongoing(c: Context, text: String): Notification {
        channel(c, "bg", "Connection", NotificationManager.IMPORTANCE_MIN)
        return NotificationCompat.Builder(c, "bg").setSmallIcon(R.drawable.notify).setContentTitle("Chat").setContentText(text)
            .setContentIntent(open(c, "peer")).setOngoing(true).build()
    }
}

/** Keeps the process alive so messages and calls arrive without any push server. */
class ChatService : Service() {
    private var liveUntil = 0L
    private var inCall = false
    private var video = false
    private val listener = object : LocationListener {
        override fun onLocationChanged(l: Location) {
            val engine = (application as App).engine
            if (System.currentTimeMillis() > liveUntil) stopLive()
            else engine.pair.child("live/${engine.me}").setValue("${l.latitude},${l.longitude},$liveUntil")
        }
        @Deprecated("needed on old Android") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "live" -> liveUntil = intent.getLongExtra("until", 0)
            "stopLive" -> liveUntil = 0
            "call" -> { inCall = true; video = intent.getBooleanExtra("video", false) }
            "endCall" -> inCall = false
        }
        foreground()
        (application as App).engine.start()
        if (intent?.action == "live") startLive()
        if (intent?.action == "stopLive") stopLive()
        return START_STICKY
    }

    private fun foreground() {
        var type = 0
        if (Build.VERSION.SDK_INT >= 34) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
        if (liveUntil > 0) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        if (inCall && Build.VERSION.SDK_INT >= 30) {
            type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            if (video) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        }
        val text = if (inCall) "Call chal rahi hai" else if (liveUntil > 0) "Live location share ho rahi hai" else "Connected"
        try { ServiceCompat.startForeground(this, 1, Notify.ongoing(this, text), type) }
        catch (e: Exception) { android.util.Log.e("Chat", "foreground", e) }
    }

    @SuppressLint("MissingPermission")
    private fun startLive() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val lm = getSystemService(LocationManager::class.java)
        lm.removeUpdates(listener)
        for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER))
            runCatching { lm.requestLocationUpdates(p, 10_000L, 5f, listener, Looper.getMainLooper()) }
    }

    private fun stopLive() {
        liveUntil = 0
        getSystemService(LocationManager::class.java).removeUpdates(listener)
        val engine = (application as App).engine
        engine.pair.child("live/${engine.me}").removeValue()
        foreground()
    }

    companion object {
        fun run(c: Context, action: String = "keep", extras: Intent.() -> Unit = {}) {
            runCatching { ContextCompat.startForegroundService(c, Intent(c, ChatService::class.java).setAction(action).apply(extras)) }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if ((context.applicationContext as App).engine.me.isNotEmpty()) ChatService.run(context)
    }
}

class SyncWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        val ok = withTimeoutOrNull(60_000) { runCatching { (applicationContext as App).engine.sync() }.isSuccess }
        return if (ok == true) Result.success() else Result.retry()
    }

    companion object {
        fun enqueue(c: Context) = WorkManager.getInstance(c).enqueueUniqueWork(
            "sync", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        )
    }
}
