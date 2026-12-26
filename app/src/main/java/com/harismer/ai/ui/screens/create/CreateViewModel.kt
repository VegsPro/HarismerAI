package com.harismer.ai.ui.screens.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harismer.ai.data.local.entity.CharacterEntity
import com.harismer.ai.data.repository.CharacterRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CreateViewModel @Inject constructor(
    private val characterRepository: CharacterRepository
) : ViewModel() {
    fun create(
        id: String,
        name: String,
        shortDesc: String,
        longDesc: String,
        personality: String,
        scenario: String,
        greeting: String,
        instructions: String,
        categories: String,
        visibility: String
    ) {
        viewModelScope.launch {
            characterRepository.save(
                CharacterEntity(
                    id = id,
                    name = name,
                    shortDescription = shortDesc,
                    longDescription = longDesc,
                    personality = personality,
                    scenario = scenario,
                    greeting = greeting,
                    instructions = instructions,
                    categories = categories,
                    isUserCreated = true,
                    visibility = visibility,
                    avatarColor = listOf(0xFF0EA5E9, 0xFF8B5CF6, 0xFFEC4899, 0xFF22D3EE, 0xFFF59E0B).random()
                )
            )
        }
    }
}
