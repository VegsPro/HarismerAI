package com.harismer.ai.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class ChatMessageDto(val role: String, val content: String)

@Serializable
data class ChatRequestDto(
    val messages: List<ChatMessageDto>,
    val temperature: Float = 0.8f,
    val max_tokens: Int = 1024,
    val top_p: Float = 0.95f,
    val stream: Boolean = true
)

@Singleton
class OpenRouterProxy @Inject constructor(
    private val baseClient: OkHttpClient,
    private val proxyManager: ProxyManager
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun streamChat(
        messages: List<ChatMessageDto>,
        temperature: Float = 0.8f,
        maxTokens: Int = 1024,
        topP: Float = 0.95f
    ): Flow<String> = flow {
        val client = proxyManager.buildClient(baseClient)
        val baseUrl = proxyManager.effectiveBaseUrl()
        val body = ChatRequestDto(messages, temperature, maxTokens, topP, true)
        val requestBody = json.encodeToString(ChatRequestDto.serializer(), body)
            .toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url("$baseUrl/v1/chat/completions")
            .post(requestBody)
            .header("Accept", "text/event-stream")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw ApiException(response.code, response.body?.string() ?: "HTTP ${response.code}")
            }
            val source = response.body?.source() ?: throw ApiException(500, "Empty body")
            val buffer = StringBuilder()
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (line.startsWith("data: ")) {
                    val data = line.removePrefix("data: ").trim()
                    if (data == "[DONE]") break
                    try {
                        val chunk = json.decodeFromString(StreamChunk.serializer(), data)
                        val delta = chunk.choices?.firstOrNull()?.delta?.content
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            emit(buffer.toString())
                        }
                    } catch (_: Exception) {}
                }
            }
        }
    }.flowOn(Dispatchers.IO)
}

@Serializable data class StreamChunk(val choices: List<StreamChoice>? = null)
@Serializable data class StreamChoice(val delta: StreamDelta? = null)
@Serializable data class StreamDelta(val content: String? = null)
class ApiException(val code: Int, override val message: String) : Exception(message)
