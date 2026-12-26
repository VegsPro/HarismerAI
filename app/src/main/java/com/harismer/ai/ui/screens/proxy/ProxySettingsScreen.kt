package com.harismer.ai.ui.screens.proxy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.harismer.ai.R
import com.harismer.ai.network.ConnectionStatus
import com.harismer.ai.network.ProxyMode
import com.harismer.ai.ui.theme.AccentElectric

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProxySettingsScreen(onBack: () -> Unit, vm: ProxySettingsViewModel = hiltViewModel()) {
    val cfg by vm.config.collectAsState()
    val diag by vm.diagnostics.collectAsState()
    val testing by vm.testing.collectAsState()

    var host by remember(cfg.host) { mutableStateOf(cfg.host) }
    var port by remember(cfg.port) { mutableStateOf(cfg.port.toString()) }
    var user by remember(cfg.username) { mutableStateOf(cfg.username) }
    var pass by remember(cfg.password) { mutableStateOf(cfg.password) }
    var relay by remember(cfg.relayUrl) { mutableStateOf(cfg.relayUrl) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.proxy_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Status card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    StatusRow(stringResource(R.string.proxy_status), statusText(diag.status))
                    StatusRow(stringResource(R.string.proxy_current_route), diag.currentRoute)
                    StatusRow(stringResource(R.string.diag_latency), if (diag.latencyMs >= 0) stringResource(R.string.ms_unit, diag.latencyMs.toInt()) else "—")
                    StatusRow(stringResource(R.string.diag_internet), yesNo(diag.internet))
                    StatusRow(stringResource(R.string.diag_backend), yesNo(diag.backend))
                    StatusRow(stringResource(R.string.diag_openrouter), yesNo(diag.openRouter))
                    if (diag.lastError.isNotBlank()) {
                        Text(diag.lastError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.proxy_current_mode), fontWeight = FontWeight.SemiBold, color = AccentElectric)
            Spacer(Modifier.height(8.dp))
            ProxyMode.entries.forEach { mode ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(modeLabel(mode))
                    RadioButton(selected = cfg.mode == mode, onClick = { vm.setMode(mode) })
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(host, { host = it }, label = { Text(stringResource(R.string.proxy_host)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(port, { port = it.filter { c -> c.isDigit() } }, label = { Text(stringResource(R.string.proxy_port)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(user, { user = it }, label = { Text(stringResource(R.string.proxy_username)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(pass, { pass = it }, label = { Text(stringResource(R.string.proxy_password)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(relay, { relay = it }, label = { Text(stringResource(R.string.proxy_relay_url)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    vm.save(
                        host = host,
                        port = port.toIntOrNull() ?: 8080,
                        user = user,
                        pass = pass,
                        relay = relay
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentElectric)
            ) { Text(stringResource(R.string.save)) }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { vm.test() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !testing
            ) {
                Text(if (testing) stringResource(R.string.status_connecting) else stringResource(R.string.proxy_test))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun modeLabel(mode: ProxyMode) = when (mode) {
    ProxyMode.AUTO -> stringResource(R.string.proxy_mode_auto)
    ProxyMode.DIRECT -> stringResource(R.string.proxy_mode_direct)
    ProxyMode.HTTP -> stringResource(R.string.proxy_mode_http)
    ProxyMode.SOCKS5 -> stringResource(R.string.proxy_mode_socks5)
    ProxyMode.RELAY -> stringResource(R.string.proxy_mode_relay)
}

@Composable
private fun statusText(s: ConnectionStatus) = when (s) {
    ConnectionStatus.CONNECTED -> stringResource(R.string.status_connected)
    ConnectionStatus.CONNECTING -> stringResource(R.string.status_connecting)
    ConnectionStatus.PROXY_UNAVAILABLE -> stringResource(R.string.status_proxy_unavailable)
    ConnectionStatus.BACKEND_UNAVAILABLE -> stringResource(R.string.status_backend_unavailable)
    ConnectionStatus.AUTH_FAILED -> stringResource(R.string.status_auth_failed)
    ConnectionStatus.TIMEOUT -> stringResource(R.string.status_timeout)
    ConnectionStatus.NO_ROUTES -> stringResource(R.string.status_no_routes)
    ConnectionStatus.FAILED -> stringResource(R.string.status_failed)
    ConnectionStatus.UNKNOWN -> "—"
}

@Composable
private fun yesNo(v: Boolean) = if (v) "✓" else "✗"
