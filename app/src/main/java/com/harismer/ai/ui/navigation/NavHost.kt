package com.harismer.ai.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.harismer.ai.ui.screens.chat.ChatScreen
import com.harismer.ai.ui.screens.chats.ChatsScreen
import com.harismer.ai.ui.screens.create.CreateScreen
import com.harismer.ai.ui.screens.discover.DiscoverScreen
import com.harismer.ai.ui.screens.home.HomeScreen
import com.harismer.ai.ui.screens.onboarding.OnboardingScreen
import com.harismer.ai.ui.screens.language.LanguageScreen
import com.harismer.ai.ui.screens.proxy.ProxySettingsScreen
import com.harismer.ai.util.LocaleHelper
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.harismer.ai.R
import com.harismer.ai.ui.screens.profile.ProfileScreen
import com.harismer.ai.ui.screens.settings.SettingsScreen
import com.harismer.ai.ui.theme.AccentElectric
import com.harismer.ai.data.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

sealed class Screen(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    data object Home : Screen("home", "Home", Icons.Outlined.Home, Icons.Filled.Home)
    data object Discover : Screen("discover", "Discover", Icons.Outlined.Explore, Icons.Filled.Explore)
    data object Create : Screen("create", "Create", Icons.Outlined.AddCircle, Icons.Filled.AddCircle)
    data object Chats : Screen("chats", "Chats", Icons.Outlined.Chat, Icons.Filled.Chat)
    data object Profile : Screen("profile", "Profile", Icons.Outlined.Person, Icons.Filled.Person)
}

val bottomScreens = listOf(Screen.Home, Screen.Discover, Screen.Create, Screen.Chats, Screen.Profile)

@Composable
fun HarismerNavHost() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val settingsRepo = hiltViewModel<OnboardingVm>().settingsRepository
    var onboardingDone by remember { mutableStateOf<Boolean?>(null) }
    val langChosen = remember { LocaleHelper.hasChosen(context) }
    LaunchedEffect(Unit) {
        onboardingDone = settingsRepo.onboardingDone.first()
    }
    if (onboardingDone == null) return

    val start = when {
        !langChosen -> "language"
        onboardingDone != true -> "onboarding"
        else -> Screen.Home.route
    }

    NavHost(navController = navController, startDestination = start) {
        composable("language") {
            LanguageScreen(onSelected = {
                navController.navigate("onboarding") {
                    popUpTo("language") { inclusive = true }
                }
            })
        }
        composable("onboarding") {
            OnboardingScreen(onFinish = {
                navController.navigate(Screen.Home.route) {
                    popUpTo("onboarding") { inclusive = true }
                }
            })
        }
        composable("proxy") {
            ProxySettingsScreen(onBack = { navController.popBackStack() })
        }
        composable(Screen.Home.route) {
            MainScaffold(navController, Screen.Home) {
                HomeScreen(
                    onCharacterClick = { id -> navController.navigate("chat/$id") },
                    onSeeAll = { navController.navigate(Screen.Discover.route) }
                )
            }
        }
        composable(Screen.Discover.route) {
            MainScaffold(navController, Screen.Discover) {
                DiscoverScreen(
                    onCharacterClick = { id -> navController.navigate("character/$id") },
                    onStartChat = { id -> navController.navigate("chat/$id") }
                )
            }
        }
        composable(Screen.Create.route) {
            MainScaffold(navController, Screen.Create) {
                CreateScreen(
                    onCreated = { id -> navController.navigate("chat/$id") }
                )
            }
        }
        composable(Screen.Chats.route) {
            MainScaffold(navController, Screen.Chats) {
                ChatsScreen(
                    onChatClick = { chatId, charId -> navController.navigate("chat/$charId?chatId=$chatId") }
                )
            }
        }
        composable(Screen.Profile.route) {
            MainScaffold(navController, Screen.Profile) {
                ProfileScreen(
                    onSettings = { navController.navigate("settings") },
                    onCharacterClick = { id -> navController.navigate("character/$id") }
                )
            }
        }
        composable(
            "chat/{characterId}?chatId={chatId}",
            arguments = listOf(
                navArgument("characterId") { type = NavType.StringType },
                navArgument("chatId") { type = NavType.StringType; nullable = true; defaultValue = null }
            )
        ) { backStack ->
            val charId = backStack.arguments?.getString("characterId") ?: return@composable
            val chatId = backStack.arguments?.getString("chatId")
            ChatScreen(
                characterId = charId,
                existingChatId = chatId,
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            "character/{id}",
            arguments = listOf(navArgument("id") { type = NavType.StringType })
        ) { backStack ->
            val id = backStack.arguments?.getString("id") ?: return@composable
            com.harismer.ai.ui.screens.discover.CharacterDetailScreen(
                characterId = id,
                onBack = { navController.popBackStack() },
                onStartChat = { navController.navigate("chat/$id") }
            )
        }
        composable("settings") {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onProxy = { navController.navigate("proxy") }
            )
        }
    }
}

@Composable
private fun MainScaffold(
    navController: androidx.navigation.NavHostController,
    current: Screen,
    content: @Composable () -> Unit
) {
    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                val labels = mapOf(
                    Screen.Home.route to stringResource(R.string.nav_home),
                    Screen.Discover.route to stringResource(R.string.nav_discover),
                    Screen.Create.route to stringResource(R.string.nav_create),
                    Screen.Chats.route to stringResource(R.string.nav_chats),
                    Screen.Profile.route to stringResource(R.string.nav_profile)
                )
                val iconRes = mapOf(
                    Screen.Home.route to R.drawable.ic_home,
                    Screen.Discover.route to R.drawable.ic_discover,
                    Screen.Create.route to R.drawable.ic_create,
                    Screen.Chats.route to R.drawable.ic_chats,
                    Screen.Profile.route to R.drawable.ic_profile
                )
                bottomScreens.forEach { screen ->
                    val selected = current.route == screen.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (!selected) {
                                navController.navigate(screen.route) {
                                    popUpTo(Screen.Home.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = {
                            Icon(
                                painter = painterResource(iconRes[screen.route]!!),
                                contentDescription = labels[screen.route]
                            )
                        },
                        label = { Text(labels[screen.route] ?: screen.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AccentElectric,
                            selectedTextColor = AccentElectric,
                            indicatorColor = AccentElectric.copy(alpha = 0.15f)
                        )
                    )
                }
            }
        }
    ) { padding ->
        androidx.compose.foundation.layout.Box(Modifier.padding(padding)) {
            content()
        }
    }
}

@dagger.hilt.android.lifecycle.HiltViewModel
class OnboardingVm @javax.inject.Inject constructor(
    val settingsRepository: SettingsRepository
) : androidx.lifecycle.ViewModel()
