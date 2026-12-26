package com.harismer.ai.ui.screens.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harismer.ai.data.local.entity.CharacterEntity
import com.harismer.ai.data.repository.CharacterRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val characterRepository: CharacterRepository
) : ViewModel() {
    private val all = characterRepository.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _filtered = MutableStateFlow<List<CharacterEntity>>(emptyList())
    val filtered: StateFlow<List<CharacterEntity>> = _filtered

    private val _selected = MutableStateFlow<CharacterEntity?>(null)
    val selected: StateFlow<CharacterEntity?> = _selected

    init {
        viewModelScope.launch {
            all.collect { _filtered.value = it }
        }
    }

    fun filter(query: String, category: String) {
        viewModelScope.launch {
            all.collect { list ->
                var result = list
                if (category != "All") {
                    result = result.filter { it.categories.contains(category, ignoreCase = true) }
                }
                if (query.isNotBlank()) {
                    result = result.filter {
                        it.name.contains(query, true) ||
                            it.shortDescription.contains(query, true) ||
                            it.longDescription.contains(query, true)
                    }
                }
                _filtered.value = result
            }
        }
    }

    fun loadCharacter(id: String) {
        viewModelScope.launch {
            _selected.value = characterRepository.getById(id)
        }
    }

    fun toggleFavorite(char: CharacterEntity) {
        viewModelScope.launch {
            characterRepository.setFavorite(char.id, !char.isFavorite)
            _selected.value = characterRepository.getById(char.id)
        }
    }
}
