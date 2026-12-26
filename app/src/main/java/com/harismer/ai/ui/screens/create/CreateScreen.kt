package com.harismer.ai.ui.screens.create

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.harismer.ai.ui.theme.AccentElectric
import java.util.UUID

@Composable
fun CreateScreen(
    onCreated: (String) -> Unit,
    vm: CreateViewModel = hiltViewModel()
) {
    var name by remember { mutableStateOf("") }
    var shortDesc by remember { mutableStateOf("") }
    var longDesc by remember { mutableStateOf("") }
    var personality by remember { mutableStateOf("") }
    var scenario by remember { mutableStateOf("") }
    var greeting by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var categories by remember { mutableStateOf("Original Characters") }
    var visibility by remember { mutableStateOf("private") }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text("Create Character", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = shortDesc, onValueChange = { shortDesc = it }, label = { Text("Short description") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = longDesc, onValueChange = { longDesc = it }, label = { Text("Long description") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = personality, onValueChange = { personality = it }, label = { Text("Personality") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = scenario, onValueChange = { scenario = it }, label = { Text("Scenario") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = greeting, onValueChange = { greeting = it }, label = { Text("Greeting message") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("Character instructions (system prompt)") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = categories, onValueChange = { categories = it }, label = { Text("Categories (comma-separated)") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Text("Visibility", style = MaterialTheme.typography.titleMedium)
        Row {
            listOf("private", "unlisted", "public").forEach { v ->
                FilterChip(
                    selected = visibility == v,
                    onClick = { visibility = v },
                    label = { Text(v.replaceFirstChar { it.uppercase() }) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                if (name.isBlank()) return@Button
                val id = "user_${UUID.randomUUID()}"
                vm.create(
                    id = id,
                    name = name.trim(),
                    shortDesc = shortDesc.ifBlank { "Custom character" },
                    longDesc = longDesc,
                    personality = personality,
                    scenario = scenario,
                    greeting = greeting.ifBlank { "Hello! Nice to meet you." },
                    instructions = instructions.ifBlank { "You are $name. Stay in character." },
                    categories = categories,
                    visibility = visibility
                )
                onCreated(id)
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentElectric),
            enabled = name.isNotBlank()
        ) {
            Text("Create & Chat", color = Color.Black, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(32.dp))
    }
}
