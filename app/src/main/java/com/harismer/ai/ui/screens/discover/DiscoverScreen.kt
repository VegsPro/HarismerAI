package com.harismer.ai.ui.screens.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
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
import com.harismer.ai.data.local.entity.CharacterEntity
import com.harismer.ai.ui.screens.home.CharacterCard
import com.harismer.ai.ui.theme.AccentElectric

@Composable
fun DiscoverScreen(
    onCharacterClick: (String) -> Unit,
    onStartChat: (String) -> Unit,
    vm: DiscoverViewModel = hiltViewModel()
) {
    val characters by vm.filtered.collectAsState()
    var query by remember { mutableStateOf("") }
    val categories = listOf("All", "Anime", "Fantasy", "Romance", "Adventure", "Gaming", "Roleplay", "Assistant", "History", "Science")
    var selectedCat by remember { mutableStateOf("All") }

    LaunchedEffect(query, selectedCat) {
        vm.filter(query, selectedCat)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Text(
            "Discover",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(20.dp)
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            placeholder = { Text("Search characters…") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp)
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCat == cat,
                    onClick = { selectedCat = cat },
                    label = { Text(cat) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentElectric.copy(alpha = 0.2f),
                        selectedLabelColor = AccentElectric
                    )
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(characters) { char ->
                CharacterListItem(char, onClick = { onCharacterClick(char.id) })
            }
        }
    }
}

@Composable
fun CharacterListItem(character: CharacterEntity, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Color(character.avatarColor)),
            contentAlignment = Alignment.Center
        ) {
            Text(character.name.take(1), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(character.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(
                character.shortDescription,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${character.categories.split(",").first()} · ${character.chatCount} chats",
                style = MaterialTheme.typography.labelMedium,
                color = AccentElectric
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterDetailScreen(
    characterId: String,
    onBack: () -> Unit,
    onStartChat: () -> Unit,
    vm: DiscoverViewModel = hiltViewModel()
) {
    val character by vm.selected.collectAsState()
    LaunchedEffect(characterId) { vm.loadCharacter(characterId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(character?.name ?: "") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                },
                actions = {
                    IconButton(onClick = { character?.let { vm.toggleFavorite(it) } }) {
                        Icon(
                            if (character?.isFavorite == true) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            null,
                            tint = if (character?.isFavorite == true) Color.Red else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = {}) {
                        Icon(Icons.Default.Share, null)
                    }
                }
            )
        }
    ) { padding ->
        character?.let { char ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(20.dp)
            ) {
                Box(
                    Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(Color(char.avatarColor))
                        .align(Alignment.CenterHorizontally),
                    contentAlignment = Alignment.Center
                ) {
                    Text(char.name.take(1), color = Color.White, style = MaterialTheme.typography.displayLarge)
                }
                Spacer(Modifier.height(16.dp))
                Text(char.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally))
                Text(char.categories, style = MaterialTheme.typography.bodyMedium, color = AccentElectric, modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(16.dp))
                Text(char.longDescription, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(12.dp))
                Text("Personality", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(char.personality, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Text("Greeting", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(char.greeting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onStartChat,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentElectric)
                ) {
                    Text("Start Chat", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
