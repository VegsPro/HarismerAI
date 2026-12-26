package com.harismer.ai.ui.screens.proxy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harismer.ai.network.Diagnostics
import com.harismer.ai.network.ProxyConfig
import com.harismer.ai.network.ProxyManager
import com.harismer.ai.network.ProxyMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProxySettingsViewModel @Inject constructor(
    private val proxyManager: ProxyManager
) : ViewModel() {
    val config = proxyManager.config.stateIn(viewModelScope, SharingStarted.Eagerly, ProxyConfig())
    val diagnostics: StateFlow<Diagnostics> = proxyManager.diagnostics
    private val _testing = MutableStateFlow(false)
    val testing: StateFlow<Boolean> = _testing

    fun setMode(mode: ProxyMode) {
        viewModelScope.launch {
            val cur = config.value
            proxyManager.saveConfig(cur.copy(mode = mode))
        }
    }

    fun save(host: String, port: Int, user: String, pass: String, relay: String) {
        viewModelScope.launch {
            val cur = config.value
            proxyManager.saveConfig(
                cur.copy(host = host.trim(), port = port, username = user, password = pass, relayUrl = relay.trim())
            )
        }
    }

    fun test() {
        viewModelScope.launch {
            _testing.value = true
            try { proxyManager.runDiagnostics() } finally { _testing.value = false }
        }
    }
}
