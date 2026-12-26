package com.harismer.ai.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.harismer.ai.ui.theme.AccentElectric
import com.harismer.ai.ui.theme.DarkBackground

@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    vm: OnboardingViewModel = hiltViewModel()
) {
    var page by remember { mutableIntStateOf(0) }
    val pages = listOf(
        Triple("Welcome to HarismerAI", "Chat with unique AI characters — fantasy heroes, cyberpunk hackers, warm companions and more.", "✨"),
        Triple("Create your own", "Design original characters with personality, scenario and memory. They live on your device.", "🎨"),
        Triple("Private & powerful", "Conversations stay local. AI runs through a secure proxy so your OpenRouter key never leaves the server.", "🔒")
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(24.dp)
    ) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(pages[page].third, style = MaterialTheme.typography.displayLarge)
            Spacer(Modifier.height(24.dp))
            Text(
                pages[page].first,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            Text(
                pages[page].second,
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFF94A3B8),
                textAlign = TextAlign.Center
            )
        }
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (page > 0) {
                TextButton(onClick = { page-- }) { Text("Back", color = Color.White) }
            } else {
                Spacer(Modifier.width(64.dp))
            }
            Row {
                pages.indices.forEach { i ->
                    Box(
                        Modifier
                            .padding(4.dp)
                            .size(if (i == page) 10.dp else 8.dp)
                            .background(
                                if (i == page) AccentElectric else Color.White.copy(alpha = 0.3f),
                                RoundedCornerShape(50)
                            )
                    )
                }
            }
            Button(
                onClick = {
                    if (page < pages.lastIndex) page++
                    else {
                        vm.finish()
                        onFinish()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AccentElectric),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(if (page < pages.lastIndex) "Next" else "Get started", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
    }
}
