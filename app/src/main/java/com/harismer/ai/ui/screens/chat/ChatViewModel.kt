package com.harismer.ai.ui.screens.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harismer.ai.data.local.entity.CharacterEntity
import com.harismer.ai.data.local.entity.MessageEntity
import com.harismer.ai.data.repository.CharacterRepository
import com.harismer.ai.data.repository.ChatRepository
import com.harismer.ai.data.repository.SettingsRepository
import com.harismer.ai.network.ApiException
import com.harismer.ai.network.ChatMessageDto
import com.harismer.ai.network.OpenRouterProxy
import com.harismer.ai.network.ProxyManager
import com.harismer.ai.network.ProxyMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val characterRepository: CharacterRepository,
    private val chatRepository: ChatRepository,
    private val proxy: OpenRouterProxy,
    private val settingsRepository: SettingsRepository,
    private val proxyManager: ProxyManager
) : ViewModel() {

    private val _character = MutableStateFlow<CharacterEntity?>(null)
    val character: StateFlow<CharacterEntity?> = _character

    private val _messages = MutableStateFlow<List<MessageEntity>>(emptyList())
    val messages: StateFlow<List<MessageEntity>> = _messages

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private var chatId: String? = null
    private var streamJob: Job? = null
    private var messagesJob: Job? = null

    fun init(characterId: String, existingChatId: String?) {
        viewModelScope.launch {
            val char = characterRepository.getById(characterId) ?: return@launch
            _character.value = char
            val chat = if (existingChatId != null) {
                chatRepository.getOrCreateChat(characterId, char.name) // will reuse if exists
            } else {
                chatRepository.getOrCreateChat(characterId, char.name)
            }
            chatId = chat.id
            characterRepository.incrementChatCount(characterId)
            messagesJob?.cancel()
            messagesJob = chatRepository.getMessages(chat.id)
                .onEach { _messages.value = it }
                .launchIn(viewModelScope)
        }
    }

    fun send(text: String) {
        val char = _character.value ?: return
        val cid = chatId ?: return
        if (_isGenerating.value) return

        viewModelScope.launch {
            _error.value = null
            val userMsg = MessageEntity(
                id = UUID.randomUUID().toString(),
                chatId = cid,
                role = "user",
                content = text
            )
            chatRepository.addMessage(userMsg)
            chatRepository.updateChatLastMessage(cid, text)

            val assistantId = UUID.randomUUID().toString()
            val assistantMsg = MessageEntity(
                id = assistantId,
                chatId = cid,
                role = "assistant",
                content = "",
                isStreaming = true
            )
            chatRepository.addMessage(assistantMsg)
            _isGenerating.value = true

            try {
                // Ensure OpenRouter key is present for direct mode
                val pcfg = proxyManager.config.first()
                if (pcfg.openRouterApiKey.isBlank() && pcfg.mode != ProxyMode.DIRECT && pcfg.mode != ProxyMode.RELAY) {
                    _error.value = "OpenRouter API key is empty. Profile → Settings → Proxy → paste key → Save → OpenRouter Direct"
                    chatRepository.updateMessageContent(assistantId, "⚠️ Set OpenRouter API key in Proxy settings", false)
                    _isGenerating.value = false
                    return@launch
                }
                // Prefer direct OpenRouter when key is set
                if (pcfg.openRouterApiKey.isNotBlank() && pcfg.mode == ProxyMode.AUTO) {
                    proxyManager.saveConfig(pcfg.copy(mode = ProxyMode.OPENROUTER_DIRECT))
                }
                val recent = chatRepository.getRecentMessages(cid, 16)
                val memories = chatRepository.getTopMemories(char.id, 6)
                val summary = chatRepository.getSummary(cid)?.summary

                val systemPrompt = buildString {
                    appendLine(char.instructions)
                    appendLine()
                    appendLine("Character name: ${char.name}")
                    appendLine("Personality: ${char.personality}")
                    if (char.scenario.isNotBlank()) appendLine("Scenario: ${char.scenario}")
                    if (memories.isNotEmpty()) {
                        appendLine()
                        appendLine("Important memories about the user / relationship:")
                        memories.forEach { appendLine("- ${it.content}") }
                    }
                    if (!summary.isNullOrBlank()) {
                        appendLine()
                        appendLine("Previous conversation summary: $summary")
                    }
                }

                val apiMessages = mutableListOf(
                    ChatMessageDto("system", systemPrompt)
                )
                recent.filter { it.id != assistantId }.forEach {
                    apiMessages.add(ChatMessageDto(it.role, it.content))
                }

                val temp = settingsRepository.temperature.first()
                val maxTok = settingsRepository.maxTokens.first()
                val topP = settingsRepository.topP.first()

                streamJob = launch {
                    try {
                        proxy.streamChat(apiMessages, temp, maxTok, topP).collect { fullText ->
                            chatRepository.updateMessageContent(assistantId, fullText, true)
                        }
                        // finalize
                        val finalContent = _messages.value.find { it.id == assistantId }?.content ?: ""
                        chatRepository.updateMessageContent(assistantId, finalContent, false)
                        chatRepository.updateChatLastMessage(cid, finalContent.take(120))
                    } catch (e: ApiException) {
                        val msg = when (e.code) {
                            401, 403 -> "Authentication error. Check backend configuration."
                            429 -> "Rate limit exceeded. Please wait a moment."
                            500, 502, 503 -> "Server temporarily unavailable."
                            else -> "Error: ${e.message.take(120)}"
                        }
                        _error.value = msg
                        chatRepository.updateMessageContent(assistantId, "⚠️ $msg", false)
                    } catch (e: Exception) {
                        if (e.message?.contains("canceled", true) != true && e.message?.contains("Job was cancelled", true) != true) {
                            val detail = (e.message ?: e.javaClass.simpleName).take(180)
                            _error.value = detail
                            chatRepository.updateMessageContent(assistantId, "⚠️ $detail", false)
                        }
                    } finally {
                        _isGenerating.value = false
                    }
                }
            } catch (e: Exception) {
                _error.value = e.message
                _isGenerating.value = false
            }
        }
    }

    fun stop() {
        streamJob?.cancel()
        _isGenerating.value = false
    }

    fun regenerate() {
        val lastUser = _messages.value.lastOrNull { it.role == "user" } ?: return
        viewModelScope.launch {
            // remove last assistant if present
            val last = _messages.value.lastOrNull()
            if (last?.role == "assistant") {
                // simple: just resend
            }
            send(lastUser.content)
        }
    }

    fun clearChat() {
        val cid = chatId ?: return
        viewModelScope.launch {
            chatRepository.clearMessages(cid)
        }
    }
}
