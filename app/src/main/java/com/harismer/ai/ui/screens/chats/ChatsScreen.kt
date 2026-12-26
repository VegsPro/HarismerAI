package com.harismer.ai.ui.screens.chats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.harismer.ai.data.local.entity.ChatEntity
import com.harismer.ai.ui.theme.AccentElectric
import com.harismer.ai.ui.components.CharacterAvatar
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ChatsScreen(
    onChatClick: (chatId: String, characterId: String) -> Unit,
    vm: ChatsViewModel = hiltViewModel()
) {
    val chats by vm.chats.collectAsState()
    val characters by vm.characters.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Text(
            "Chats",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(20.dp)
        )
        if (chats.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No conversations yet.\nStart chatting with a character!", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(chats, key = { it.id }) { chat ->
                    val char = characters.find { it.id == chat.characterId }
                    ChatRow(
                        chat = chat,
                        characterName = char?.name ?: chat.title,
                        avatarColor = char?.avatarColor ?: 0xFF0EA5E9,
                        avatarUrl = char?.avatarUrl,
                        onClick = { onChatClick(chat.id, chat.characterId) },
                        onDelete = { vm.delete(chat.id) },
                        onPin = { vm.togglePin(chat) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatRow(
    chat: ChatEntity,
    characterName: String,
    avatarColor: Long,
    avatarUrl: String? = null,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onPin: () -> Unit
) {
    val time = remember(chat.lastActivity) {
        SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(chat.lastActivity))
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CharacterAvatar(
            name = characterName,
            avatarUrl = avatarUrl,
            avatarColor = avatarColor,
            size = 48.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (chat.isPinned) {
                    Icon(Icons.Default.PushPin, null, Modifier.size(14.dp), tint = AccentElectric)
                    Spacer(Modifier.width(4.dp))
                }
                Text(characterName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
            Text(
                chat.lastMessage.ifBlank { "No messages yet" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error)
        }
    }
}
