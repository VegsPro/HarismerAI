package com.harismer.ai.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.harismer.ai.ui.theme.AccentElectric
import com.harismer.ai.ui.theme.ThemeMode
import com.harismer.ai.ui.theme.ThemeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    themeVm: ThemeViewModel = hiltViewModel(),
    settingsVm: SettingsViewModel = hiltViewModel()
) {
    val themeMode by themeVm.themeMode.collectAsState()
    val temperature by settingsVm.temperature.collectAsState()
    val maxTokens by settingsVm.maxTokens.collectAsState()
    val topP by settingsVm.topP.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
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
                .padding(20.dp)
        ) {
            Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = AccentElectric)
            Spacer(Modifier.height(8.dp))
            listOf(ThemeMode.SYSTEM to "System", ThemeMode.DARK to "Dark", ThemeMode.LIGHT to "Light").forEach { (mode, label) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label)
                    RadioButton(selected = themeMode == mode, onClick = { themeVm.setThemeMode(mode) })
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            Text("AI Generation", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = AccentElectric)
            Spacer(Modifier.height(8.dp))
            Text("Temperature: ${"%.2f".format(temperature)}")
            Slider(value = temperature, onValueChange = { settingsVm.setTemperature(it) }, valueRange = 0f..2f)
            Text("Max tokens: $maxTokens")
            Slider(value = maxTokens.toFloat(), onValueChange = { settingsVm.setMaxTokens(it.toInt()) }, valueRange = 64f..4096f, steps = 15)
            Text("Top P: ${"%.2f".format(topP)}")
            Slider(value = topP, onValueChange = { settingsVm.setTopP(it) }, valueRange = 0f..1f)
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            Text("About", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = AccentElectric)
            Spacer(Modifier.height(8.dp))
            Text("HarismerAI v1.0.0")
            Text("Backend: OpenRouter via Cloudflare Worker proxy")
            Text("Model is controlled by OPENROUTER_MODEL secret on the server.")
            Text("Package: com.harismer.ai")
            Spacer(Modifier.height(24.dp))
            Text("Privacy: All chats and characters are stored locally on your device. The proxy only forwards messages to OpenRouter and does not store conversations.")
        }
    }
}
