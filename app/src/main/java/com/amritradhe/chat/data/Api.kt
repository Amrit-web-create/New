package com.amritradhe.chat.data

import com.amritradhe.chat.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class HttpError(val code: Int) : Exception("HTTP $code")

object Api {
    val http = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(90, TimeUnit.SECONDS).writeTimeout(90, TimeUnit.SECONDS).build()

    suspend fun telegram(method: String, body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("https://api.telegram.org/bot${BuildConfig.TG_TOKEN}/$method")
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        http.newCall(req).execute().use {
            if (!it.isSuccessful) throw HttpError(it.code)
            JSONObject(it.body!!.string())
        }
    }

    /** Supabase Storage bucket "relay": holds a chunk only until the other phone has saved it. */
    private fun relay(path: String, prefix: String = "") = Request.Builder()
        .url("${BuildConfig.SB_URL}/storage/v1/object/${prefix}relay/${BuildConfig.ROOM}/$path")
        .header("apikey", BuildConfig.SB_KEY).header("Authorization", "Bearer ${BuildConfig.SB_KEY}")

    suspend fun upload(path: String, bytes: ByteArray): Unit = withContext(Dispatchers.IO) {
        val req = relay(path).header("x-upsert", "true")
            .post(bytes.toRequestBody("application/octet-stream".toMediaType())).build()
        http.newCall(req).execute().use { if (!it.isSuccessful) throw HttpError(it.code) }
    }

    suspend fun download(path: String): ByteArray = withContext(Dispatchers.IO) {
        http.newCall(relay(path, "authenticated/").build()).execute().use {
            if (!it.isSuccessful) throw HttpError(it.code)
            it.body!!.bytes()
        }
    }

    suspend fun remove(path: String): Unit = withContext(Dispatchers.IO) {
        http.newCall(relay(path).delete().build()).execute().use { if (!it.isSuccessful) throw HttpError(it.code) }
    }

    suspend fun get(url: String): ByteArray = withContext(Dispatchers.IO) {
        http.newCall(Request.Builder().url(url).build()).execute().use {
            if (!it.isSuccessful) throw HttpError(it.code)
            it.body!!.bytes()
        }
    }
}
