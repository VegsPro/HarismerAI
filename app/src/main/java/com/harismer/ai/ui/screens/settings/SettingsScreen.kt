package com.harismer.ai.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.harismer.ai.R
import com.harismer.ai.ui.theme.AccentElectric
import com.harismer.ai.ui.theme.ThemeMode
import com.harismer.ai.ui.theme.ThemeViewModel
import com.harismer.ai.util.LocaleHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onProxy: () -> Unit = {},
    themeVm: ThemeViewModel = hiltViewModel(),
    settingsVm: SettingsViewModel = hiltViewModel()
) {
    val themeMode by themeVm.themeMode.collectAsState()
    val temperature by settingsVm.temperature.collectAsState()
    val maxTokens by settingsVm.maxTokens.collectAsState()
    val topP by settingsVm.topP.collectAsState()
    val context = LocalContext.current
    var lang by remember { mutableStateOf(LocaleHelper.currentTag(context)) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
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
                .padding(20.dp)
        ) {
            Text(stringResource(R.string.appearance), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = AccentElectric)
            Spacer(Modifier.height(8.dp))
            listOf(
                ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                ThemeMode.DARK to stringResource(R.string.theme_dark),
                ThemeMode.LIGHT to stringResource(R.string.theme_light)
            ).forEach { (mode, label) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label)
                    RadioButton(selected = themeMode == mode, onClick = { themeVm.setThemeMode(mode) })
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = AccentElectric)
            Spacer(Modifier.height(8.dp))
            listOf("system" to stringResource(R.string.lang_system), "ru" to stringResource(R.string.lang_russian), "en" to stringResource(R.string.lang_english)).forEach { (tag, label) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label)
                    RadioButton(selected = lang == tag, onClick = {
                        lang = tag
                        LocaleHelper.save(context, tag)
                    })
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            Text(stringResource(R.string.ai_generation), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = AccentElectric)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.temperature, temperature))
            Slider(value = temperature, onValueChange = { settingsVm.setTemperature(it) }, valueRange = 0f..2f)
            Text(stringResource(R.string.max_tokens, maxTokens))
            Slider(value = maxTokens.toFloat(), onValueChange = { settingsVm.setMaxTokens(it.toInt()) }, valueRange = 64f..4096f, steps = 15)
            Text(stringResource(R.string.top_p, topP))
            Slider(value = topP, onValueChange = { settingsVm.setTopP(it) }, valueRange = 0f..1f)
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            Button(
                onClick = onProxy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentElectric)
            ) {
                Text(stringResource(R.string.proxy_settings))
            }
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            Text(stringResource(R.string.about), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = AccentElectric)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.about_version, "1.1.0"))
            Text(stringResource(R.string.about_backend))
            Text(stringResource(R.string.about_model))
            Text(stringResource(R.string.about_privacy))
        }
    }
}
