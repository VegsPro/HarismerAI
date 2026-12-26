package com.harismer.ai.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harismer.ai.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {
    val temperature = settingsRepository.temperature
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0.8f)
    val maxTokens = settingsRepository.maxTokens
        .stateIn(viewModelScope, SharingStarted.Eagerly, 1024)
    val topP = settingsRepository.topP
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0.95f)

    fun setTemperature(v: Float) = viewModelScope.launch { settingsRepository.setTemperature(v) }
    fun setMaxTokens(v: Int) = viewModelScope.launch { settingsRepository.setMaxTokens(v) }
    fun setTopP(v: Float) = viewModelScope.launch { settingsRepository.setTopP(v) }
}
