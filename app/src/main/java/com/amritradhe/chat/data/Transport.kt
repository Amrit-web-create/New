package com.amritradhe.chat.data

import com.google.firebase.database.DatabaseReference

/** The engine only knows this. A P2P DataChannel transport can be added without touching the engine. */
interface Transport {
    fun send(id: String, data: Map<String, Any>, done: (error: Exception?) -> Unit)
}

class FirebaseTransport(private val peerInbox: DatabaseReference) : Transport {
    override fun send(id: String, data: Map<String, Any>, done: (Exception?) -> Unit) {
        peerInbox.child(id).setValue(data).addOnCompleteListener { done(it.exception) }
    }
}
