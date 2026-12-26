package com.harismer.ai.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class ChatMessageDto(val role: String, val content: String)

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
        val direct = proxyManager.useDirectOpenRouter()
        val baseUrl = proxyManager.effectiveBaseUrl()
        val model = if (direct) proxyManager.openRouterModel() else null
        val apiKey = if (direct) proxyManager.openRouterKey() else null

        val bodyObj = buildJsonObject {
            if (model != null) put("model", model)
            put("temperature", temperature)
            put("max_tokens", maxTokens)
            put("top_p", topP)
            put("stream", true)
            putJsonArray("messages") {
                messages.forEach { m ->
                    add(buildJsonObject {
                        put("role", m.role)
                        put("content", m.content)
                    })
                }
            }
        }
        val requestBody = bodyObj.toString().toRequestBody("application/json".toMediaType())

        val reqBuilder = Request.Builder()
            .url("$baseUrl/v1/chat/completions")
            .post(requestBody)
            .header("Accept", "text/event-stream")
        if (!apiKey.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $apiKey")
            reqBuilder.header("HTTP-Referer", "https://harismer.ai")
            reqBuilder.header("X-Title", "HarismerAI")
        }

        client.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                val err = response.body?.string() ?: "HTTP ${response.code}"
                throw ApiException(response.code, err)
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
                        val delta = chunk.choices?.firstOrNull()?.delta
                        val piece = delta?.content
                            ?: delta?.reasoning
                            ?: ""
                        if (piece.isNotEmpty()) {
                            buffer.append(piece)
                            emit(buffer.toString())
                        }
                    } catch (_: Exception) {}
                }
            }
            // If stream ended with empty content, try to emit what we have
            if (buffer.isEmpty()) {
                // nothing
            }
        }
    }.flowOn(Dispatchers.IO)
}

@Serializable data class StreamChunk(val choices: List<StreamChoice>? = null)
@Serializable data class StreamChoice(val delta: StreamDelta? = null)
@Serializable data class StreamDelta(
    val content: String? = null,
    val reasoning: String? = null
)
class ApiException(val code: Int, override val message: String) : Exception(message)
