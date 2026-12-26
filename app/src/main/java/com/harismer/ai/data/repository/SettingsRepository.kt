package com.harismer.ai.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.harismer.ai.ui.theme.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("settings")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val onboardingKey = booleanPreferencesKey("onboarding_done")
    private val temperatureKey = floatPreferencesKey("temperature")
    private val maxTokensKey = intPreferencesKey("max_tokens")
    private val topPKey = floatPreferencesKey("top_p")

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        when (prefs[themeKey]) {
            "LIGHT" -> ThemeMode.LIGHT
            "DARK" -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }

    val onboardingDone: Flow<Boolean> = context.dataStore.data.map { it[onboardingKey] ?: false }

    val temperature: Flow<Float> = context.dataStore.data.map { it[temperatureKey] ?: 0.8f }
    val maxTokens: Flow<Int> = context.dataStore.data.map { it[maxTokensKey] ?: 1024 }
    val topP: Flow<Float> = context.dataStore.data.map { it[topPKey] ?: 0.95f }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.dataStore.edit { it[onboardingKey] = done }
    }

    suspend fun setTemperature(v: Float) {
        context.dataStore.edit { it[temperatureKey] = v.coerceIn(0f, 2f) }
    }

    suspend fun setMaxTokens(v: Int) {
        context.dataStore.edit { it[maxTokensKey] = v.coerceIn(64, 4096) }
    }

    suspend fun setTopP(v: Float) {
        context.dataStore.edit { it[topPKey] = v.coerceIn(0f, 1f) }
    }
}
