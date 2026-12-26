package com.harismer.ai.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.harismer.ai.data.local.entity.CharacterEntity
import com.harismer.ai.data.local.entity.ChatEntity
import com.harismer.ai.ui.theme.AccentElectric
import androidx.compose.ui.res.stringResource
import com.harismer.ai.R

@Composable
fun HomeScreen(
    onCharacterClick: (String) -> Unit,
    onSeeAll: () -> Unit,
    vm: HomeViewModel = hiltViewModel()
) {
    val characters by vm.characters.collectAsState()
    val recentChats by vm.recentChats.collectAsState()
    val categories = listOf("Anime", "Fantasy", "Romance", "Adventure", "Gaming", "Roleplay", "Assistant", "History", "Science", "Original Characters")

    LaunchedEffect(Unit) { vm.seedIfNeeded() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            // Top bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "HarismerAI",
                        style = MaterialTheme.typography.titleLarge,
                        color = AccentElectric,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        stringResource(R.string.home_greeting),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = {}) {
                    Icon(Icons.Default.Search, contentDescription = stringResource(R.string.search), tint = MaterialTheme.colorScheme.onSurface)
                }
                IconButton(onClick = {}) {
                    Icon(Icons.Default.Notifications, contentDescription = stringResource(R.string.notifications), tint = MaterialTheme.colorScheme.onSurface)
                }
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(AccentElectric.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("H", color = AccentElectric, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Recommended
        item {
            SectionHeader(stringResource(R.string.home_recommended), onSeeAll)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(characters.take(6)) { char ->
                    CharacterCard(char, onClick = { onCharacterClick(char.id) })
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        // Continue chatting
        if (recentChats.isNotEmpty()) {
            item {
                SectionHeader(stringResource(R.string.home_continue))
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentChats.take(5).forEach { chat ->
                        val char = characters.find { it.id == chat.characterId }
                        ContinueChatRow(chat, char, onClick = { onCharacterClick(chat.characterId) })
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }

        // Discover categories
        item {
            SectionHeader(stringResource(R.string.home_discover), onSeeAll)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { cat ->
                    AssistChip(
                        onClick = onSeeAll,
                        label = { Text(cat) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Popular grid-like
        items(characters.chunked(2)) { row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                row.forEach { char ->
                    Box(Modifier.weight(1f)) {
                        CharacterCard(char, onClick = { onCharacterClick(char.id) }, compact = true)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, onSeeAll: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        if (onSeeAll != null) {
            TextButton(onClick = onSeeAll) {
                Text(stringResource(R.string.home_see_all), color = AccentElectric)
            }
        }
    }
}

@Composable
fun CharacterCard(
    character: CharacterEntity,
    onClick: () -> Unit,
    compact: Boolean = false
) {
    val width = if (compact) Modifier.fillMaxWidth() else Modifier.width(160.dp)
    Card(
        modifier = width
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Box(
                Modifier
                    .size(if (compact) 48.dp else 56.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(character.avatarColor), Color(character.avatarColor).copy(alpha = 0.6f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    character.name.take(1),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                character.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                character.shortDescription,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(
                character.categories.split(",").firstOrNull() ?: "",
                style = MaterialTheme.typography.labelMedium,
                color = AccentElectric
            )
        }
    }
}

@Composable
private fun ContinueChatRow(chat: ChatEntity, character: CharacterEntity?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color(character?.avatarColor ?: 0xFF0EA5E9)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                (character?.name ?: "?").take(1),
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(character?.name ?: chat.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(
                chat.lastMessage.ifBlank { stringResource(R.string.home_start_chatting) },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
