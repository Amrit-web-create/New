package com.amritradhe.chat.data

import android.content.Context
import android.media.AudioManager
import com.amritradhe.chat.App
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.webrtc.*

data class CallState(val id: String, val video: Boolean, val incoming: Boolean, val accepted: Boolean, val status: String, val since: Long = 0)

/** Peer to peer audio/video (STUN only). The database carries just the offer and answer. All calls run on the main thread. */
class Calls(private val app: App) {
    val state = MutableStateFlow<CallState?>(null)
    val local = MutableStateFlow<VideoTrack?>(null)
    val remote = MutableStateFlow<VideoTrack?>(null)
    val egl: EglBase by lazy { EglBase.create() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val node get() = app.engine.pair.child("call")
    private var factory: PeerConnectionFactory? = null
    private var pc: PeerConnection? = null
    private var audio: AudioTrack? = null
    private var audioSource: AudioSource? = null
    private var videoSource: VideoSource? = null
    private var capturer: CameraVideoCapturer? = null
    private var helper: SurfaceTextureHelper? = null
    private var offer = ""
    private var answered = false
    private var listening = false
    private var ringing: Job? = null

    fun listen() {
        if (listening) return
        listening = true
        node.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) = changed(s)
            override fun onCancelled(e: DatabaseError) {}
        })
    }

    private fun changed(s: DataSnapshot) {
        val id = s.child("id").value?.toString()
        val cur = state.value
        if (cur != null) {
            if (id != cur.id) { finish(); return }
            val answer = s.child("answer").value?.toString()
            if (!cur.incoming && !answered && answer != null) {
                answered = true
                ringing?.cancel()
                state.value = cur.copy(accepted = true, status = "Connecting…")
                pc?.setRemoteDescription(Sdp(), SessionDescription(SessionDescription.Type.ANSWER, answer))
            }
        } else if (id != null && s.child("from").value == app.engine.peerName && s.child("answer").value == null) {
            val at = (s.child("at").value as? Number)?.toLong() ?: 0
            if (kotlin.math.abs(System.currentTimeMillis() - at) > 90_000) return
            offer = s.child("offer").value?.toString() ?: return
            val video = s.child("video").value == true
            state.value = CallState(id, video, true, false, "Incoming call")
            Notify.call(app, app.engine.pref("peerNick", app.engine.peerName) + if (video) " • video call" else " • voice call")
        }
    }

    /** caller side */
    fun start(video: Boolean) {
        if (state.value != null) return
        val id = app.engine.newId()
        state.value = CallState(id, video, false, false, "Ringing…")
        answered = false
        scope.launch {
            try {
                val conn = open(video)
                val sdp = create { conn.createOffer(it, MediaConstraints()) }
                conn.setLocalDescription(Sdp(), sdp)
                gather(conn)
                if (state.value?.id != id) return@launch
                node.setValue(mapOf("id" to id, "from" to app.engine.me, "video" to video, "at" to System.currentTimeMillis(),
                    "offer" to conn.localDescription.description))
                ringing = scope.launch { delay(45_000); hangUp() }
            } catch (e: Exception) {
                android.util.Log.e("Chat", "call", e); hangUp()
            }
        }
    }

    fun accept() {
        val cur = state.value ?: return
        if (cur.accepted) return
        Notify.endCall(app)
        state.value = cur.copy(accepted = true, status = "Connecting…")
        scope.launch {
            try {
                val conn = open(cur.video)
                conn.setRemoteDescription(Sdp(), SessionDescription(SessionDescription.Type.OFFER, offer))
                val sdp = create { conn.createAnswer(it, MediaConstraints()) }
                conn.setLocalDescription(Sdp(), sdp)
                gather(conn)
                if (state.value?.id == cur.id) node.child("answer").setValue(conn.localDescription.description)
            } catch (e: Exception) {
                android.util.Log.e("Chat", "call", e); hangUp()
            }
        }
    }

    fun hangUp() {
        if (state.value == null) return
        node.removeValue()
        finish()
    }

    private fun finish() {
        val cur = state.value ?: return
        state.value = null
        ringing?.cancel()
        Notify.endCall(app)
        // only the caller writes the card, so both phones show exactly one
        if (!cur.incoming) {
            val kind = if (cur.video) "video call" else "voice call"
            val text = if (cur.since > 0) {
                val sec = (System.currentTimeMillis() - cur.since) / 1000
                "${kind.replaceFirstChar { it.uppercase() }} • %d:%02d".format(sec / 60, sec % 60)
            } else "Missed $kind"
            app.engine.scope.launch { app.engine.send(Chats.PEER, "call", text) }
        }
        runCatching { capturer?.stopCapture() }
        capturer?.dispose(); capturer = null
        local.value = null; remote.value = null
        pc?.dispose(); pc = null
        audio = null
        videoSource?.dispose(); videoSource = null
        audioSource?.dispose(); audioSource = null
        helper?.dispose(); helper = null
        app.getSystemService(AudioManager::class.java).mode = AudioManager.MODE_NORMAL
        ChatService.run(app, "endCall")
    }

    fun mute(off: Boolean) { audio?.setEnabled(!off) }
    fun camera(off: Boolean) { local.value?.setEnabled(!off) }
    fun flip() { capturer?.switchCamera(null) }

    @Suppress("DEPRECATION")
    fun speaker(on: Boolean) { app.getSystemService(AudioManager::class.java).isSpeakerphoneOn = on }

    private fun open(video: Boolean): PeerConnection {
        ChatService.run(app, "call") { putExtra("video", video) }
        val f = factory ?: run {
            PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(app).createInitializationOptions())
            PeerConnectionFactory.builder()
                .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true))
                .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
                .createPeerConnectionFactory().also { factory = it }
        }
        app.getSystemService(AudioManager::class.java).mode = AudioManager.MODE_IN_COMMUNICATION
        speaker(video)
        val config = PeerConnection.RTCConfiguration(listOf(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer()))
        val conn = f.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onSignalingChange(s: PeerConnection.SignalingState?) {}
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(s: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidate(c: IceCandidate?) {}
            override fun onIceCandidatesRemoved(c: Array<out IceCandidate>?) {}
            override fun onAddStream(s: MediaStream?) {}
            override fun onRemoveStream(s: MediaStream?) {}
            override fun onDataChannel(d: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(r: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = r?.track()
                if (track is VideoTrack) scope.launch { remote.value = track }
            }
            override fun onIceConnectionChange(s: PeerConnection.IceConnectionState?) {
                scope.launch {
                    val cur = state.value ?: return@launch
                    when (s) {
                        PeerConnection.IceConnectionState.CONNECTED, PeerConnection.IceConnectionState.COMPLETED ->
                            state.value = cur.copy(status = "Connected", since = if (cur.since > 0) cur.since else System.currentTimeMillis())
                        PeerConnection.IceConnectionState.DISCONNECTED -> state.value = cur.copy(status = "Network weak…")
                        PeerConnection.IceConnectionState.FAILED -> state.value = cur.copy(status = "Connect nahi hua. Wi-Fi ya doosra network try karo")
                        else -> {}
                    }
                }
            }
        })!!
        pc = conn
        val mic = f.createAudioSource(MediaConstraints())
        audioSource = mic
        audio = f.createAudioTrack("a", mic).also { conn.addTrack(it, listOf("s")) }
        if (video) {
            val cameras = Camera2Enumerator(app)
            val name = cameras.deviceNames.firstOrNull { cameras.isFrontFacing(it) } ?: cameras.deviceNames.firstOrNull()
            if (name != null) {
                val cam = cameras.createCapturer(name, null)
                val source = f.createVideoSource(false)
                val h = SurfaceTextureHelper.create("capture", egl.eglBaseContext)
                cam.initialize(h, app as Context, source.capturerObserver)
                cam.startCapture(640, 480, 24)
                capturer = cam; videoSource = source; helper = h
                local.value = f.createVideoTrack("v", source).also { conn.addTrack(it, listOf("s")) }
            }
        }
        return conn
    }

    private suspend fun create(run: (SdpObserver) -> Unit): SessionDescription {
        val out = CompletableDeferred<SessionDescription>()
        run(object : Sdp() {
            override fun onCreateSuccess(d: SessionDescription) { out.complete(d) }
            override fun onCreateFailure(error: String?) { out.completeExceptionally(IllegalStateException(error)) }
        })
        return out.await()
    }

    /** wait for network candidates so they travel inside the offer/answer */
    private suspend fun gather(conn: PeerConnection) {
        var n = 0
        while (conn.iceGatheringState() != PeerConnection.IceGatheringState.COMPLETE && n++ < 30) delay(100)
    }

    private open class Sdp : SdpObserver {
        override fun onCreateSuccess(d: SessionDescription) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) { android.util.Log.e("Chat", "sdp $error") }
    }
}
