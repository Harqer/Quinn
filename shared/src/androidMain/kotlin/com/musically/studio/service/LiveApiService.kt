package com.musically.studio.service

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

import javax.inject.Inject
import com.musically.studio.network.GeminiLiveManager
import com.musically.studio.ui.sharedOkHttpClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
class LiveApiService @Inject constructor(
    private val liveManager: GeminiLiveManager,
    private val supabaseClient: SupabaseClient
) {
    fun connect() {
        liveManager.connect()
    }

    fun disconnect() {
        liveManager.disconnect()
    }

    suspend fun sendTextMessage(text: String) {
        liveManager.sendTextMessage(text)
    }

    suspend fun sendAudioFrame(audio: ByteArray) {
        liveManager.sendAudio(audio)
    }

    suspend fun executeTool(name: String, args: Map<String, Any>): org.json.JSONObject {
        return try {
            val kebabName = name.replace("_", "-")
            val argsJsonStr = org.json.JSONObject(args).toString()
            val response = supabaseClient.functions.invoke(kebabName) {
                setBody(argsJsonStr)
            }
            val responseBody = response.bodyAsText()
            org.json.JSONObject(responseBody)
        } catch (e: Exception) {
            org.json.JSONObject().apply {
                put("error", e.message)
            }
        }
    }
}
