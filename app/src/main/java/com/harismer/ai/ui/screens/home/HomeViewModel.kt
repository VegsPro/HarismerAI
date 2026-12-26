package com.harismer.ai.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harismer.ai.data.local.entity.CharacterEntity
import com.harismer.ai.data.local.entity.ChatEntity
import com.harismer.ai.data.repository.CharacterRepository
import com.harismer.ai.data.repository.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val characterRepository: CharacterRepository,
    private val chatRepository: ChatRepository
) : ViewModel() {
    val characters = characterRepository.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentChats = chatRepository.getActiveChats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun seedIfNeeded() {
        viewModelScope.launch { characterRepository.ensureSeeded() }
    }
}
