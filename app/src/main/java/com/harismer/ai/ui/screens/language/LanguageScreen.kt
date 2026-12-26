package com.harismer.ai.ui.screens.language

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.harismer.ai.R
import com.harismer.ai.ui.theme.AccentElectric
import com.harismer.ai.ui.theme.DarkBackground
import com.harismer.ai.util.LocaleHelper

@Composable
fun LanguageScreen(onSelected: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            stringResource(R.string.lang_welcome_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = androidx.compose.ui.graphics.Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.lang_welcome_desc),
            style = MaterialTheme.typography.bodyLarge,
            color = androidx.compose.ui.graphics.Color(0xFF94A3B8),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(32.dp))
        LangCard("🇷🇺", stringResource(R.string.lang_russian), stringResource(R.string.lang_russian_sub)) {
            LocaleHelper.save(context, "ru")
            onSelected()
        }
        Spacer(Modifier.height(16.dp))
        LangCard("🇬🇧", stringResource(R.string.lang_english), stringResource(R.string.lang_english_sub)) {
            LocaleHelper.save(context, "en")
            onSelected()
        }
    }
}

@Composable
private fun LangCard(emoji: String, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, AccentElectric.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .background(androidx.compose.ui.graphics.Color(0xFF121A2B))
            .clickable(onClick = onClick)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color.White)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = androidx.compose.ui.graphics.Color(0xFF94A3B8))
        }
    }
}
