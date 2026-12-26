package com.harismer.ai.ui.screens.chats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harismer.ai.data.local.entity.ChatEntity
import com.harismer.ai.data.repository.CharacterRepository
import com.harismer.ai.data.repository.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChatsViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    characterRepository: CharacterRepository
) : ViewModel() {
    val chats = chatRepository.getActiveChats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val characters = characterRepository.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun delete(chatId: String) {
        viewModelScope.launch { chatRepository.deleteChat(chatId) }
    }

    fun togglePin(chat: ChatEntity) {
        viewModelScope.launch { chatRepository.setPinned(chat.id, !chat.isPinned) }
    }
}
