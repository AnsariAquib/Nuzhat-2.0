package com.Nuzhat.assistant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.Nuzhat.assistant.data.ApiKeyStore
import com.Nuzhat.assistant.data.AssistantBrand
import com.Nuzhat.assistant.data.LanguagePreference
import com.Nuzhat.assistant.data.NovaAppState
import com.Nuzhat.assistant.data.Personality
import com.Nuzhat.assistant.data.ThemeMode
import com.Nuzhat.assistant.forge.ForgeController
import com.Nuzhat.assistant.forge.ForgeIntent
import com.Nuzhat.assistant.ui.orb.NovaOrb
import com.Nuzhat.assistant.ui.theme.NovaThemeTokens
import com.Nuzhat.assistant.voice.ChatPromptBuilder
import com.Nuzhat.assistant.voice.ChatReplyResult
import com.Nuzhat.assistant.voice.ChatTurn
import com.Nuzhat.assistant.voice.GeminiTextClient
import com.Nuzhat.assistant.voice.VoiceForegroundService
import com.Nuzhat.assistant.voice.VoiceSessionManager
import com.Nuzhat.assistant.ui.orb.NovaOrbState
import kotlinx.coroutines.launch

@Composable
fun NovaApp(appState: NovaAppState) {
    val nav = rememberNavController()
    val c = NovaThemeTokens.colors
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBottom = route in setOf(NavRoutes.HOME, NavRoutes.CHAT, NavRoutes.HISTORY, NavRoutes.SETTINGS)

    Scaffold(
        containerColor = c.background,
        bottomBar = {
            if (showBottom) {
                BottomBar(nav = nav, current = route, name = appState.assistantName)
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(c.backgroundGradientTop, c.background)))
                .padding(padding)
        ) {
            NavHost(navController = nav, startDestination = NavRoutes.HOME) {
                composable(NavRoutes.HOME) { HomeScreen(appState, nav) }
                composable(NavRoutes.CHAT) { ChatScreen(appState, nav) }
                composable(NavRoutes.VOICE) { VoiceScreen(appState, nav) }
                composable(NavRoutes.HISTORY) { HistoryScreen(appState, nav) }
                composable(NavRoutes.SETTINGS) { SettingsScreen(appState, nav) }
                composable(NavRoutes.PERSONALITY) { PersonalityScreen(appState, nav) }
                composable(NavRoutes.ABOUT) { AboutScreen(appState, nav) }
            }
        }
    }
}

@Composable
private fun BottomBar(nav: NavHostController, current: String?, name: String) {
    val c = NovaThemeTokens.colors
    Surface(color = c.surfaceGlass, tonalElevation = 0.dp, shadowElevation = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavItem("Home", Icons.Filled.Home, current == NavRoutes.HOME) { nav.navigate(NavRoutes.HOME) { launchSingleTop = true; popUpTo(NavRoutes.HOME) { inclusive = false } } }
            NavItem("Chat", Icons.Filled.ChatBubble, current == NavRoutes.CHAT) { nav.navigate(NavRoutes.CHAT) { launchSingleTop = true } }
            // Centre talk orb
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { nav.navigate(NavRoutes.VOICE) { launchSingleTop = true } }) {
                Box(
                    modifier = Modifier.size(58.dp).clip(CircleShape).background(Brush.radialGradient(listOf(c.accent, c.accentSecondary))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = "Talk to $name", tint = c.onAccent, modifier = Modifier.size(28.dp))
                }
                Text("Talk", color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            NavItem("History", Icons.Filled.History, current == NavRoutes.HISTORY) { nav.navigate(NavRoutes.HISTORY) { launchSingleTop = true } }
            NavItem("Settings", Icons.Filled.Settings, current == NavRoutes.SETTINGS) { nav.navigate(NavRoutes.SETTINGS) { launchSingleTop = true } }
        }
    }
}

@Composable
private fun NavItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    val c = NovaThemeTokens.colors
    val tint = if (selected) c.accent else c.textSecondary
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick).padding(6.dp)) {
        Icon(icon, contentDescription = label, tint = tint)
        Text(label, color = tint, fontSize = 11.sp)
    }
}

@Composable
fun HomeScreen(appState: NovaAppState, nav: NavHostController) {
    val c = NovaThemeTokens.colors
    val ctx = LocalContext.current
    val state by VoiceSessionManager.state.collectAsState()
    val amp by VoiceSessionManager.amplitude.collectAsState()
    val greeting = remember { greetingForHour() }
    val name = appState.assistantName.ifBlank { AssistantBrand.NAME }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(20.dp))
        Text("$greeting,", color = c.textSecondary, fontSize = 16.sp)
        Text(name, color = c.textPrimary, fontSize = 34.sp, fontWeight = FontWeight.SemiBold)
        Text(AssistantBrand.TAGLINE, color = c.textTertiary, fontSize = 13.sp)
        Spacer(Modifier.height(28.dp))

        NovaOrb(state = state, size = 240.dp, amplitude = amp, name = name)
        Spacer(Modifier.height(10.dp))
        Text("Tap me to talk", color = c.textSecondary, fontSize = 15.sp, fontStyle = FontStyle.Italic)

        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            PillButton("Talk", primary = true) { nav.navigate(NavRoutes.VOICE) }
            PillButton("Type", primary = false) { nav.navigate(NavRoutes.CHAT) }
        }

        Spacer(Modifier.height(28.dp))
        Text("Try saying", color = c.textSecondary, fontSize = 13.sp, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        SuggestionCard("\"$name, YouTube kholo\"") { nav.navigate(NavRoutes.VOICE) }
        SuggestionCard("\"$name, Mummy ko call karo\"") { nav.navigate(NavRoutes.VOICE) }
        SuggestionCard("\"$name, ek cafe ki website banao\"") {
            nav.navigate(NavRoutes.CHAT)
        }

        Spacer(Modifier.height(18.dp))
        val hasKey = ApiKeyStore.hasKey(ctx)
        if (!hasKey) {
            InfoBanner("Add your Gemini API key in Settings to start talking.")
        }
    }
}

@Composable
fun PillButton(text: String, primary: Boolean, onClick: () -> Unit) {
    val c = NovaThemeTokens.colors
    val bg = if (primary) Brush.horizontalGradient(listOf(c.accent, c.accentSecondary)) else Brush.horizontalGradient(listOf(c.surfaceRaised, c.surfaceRaised))
    val fg = if (primary) c.onAccent else c.textPrimary
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(28.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 28.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = fg, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun SuggestionCard(text: String, onClick: () -> Unit) {
    val c = NovaThemeTokens.colors
    Surface(
        color = c.surfaceGlass,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable(onClick = onClick)
    ) {
        Text(text, color = c.textPrimary, fontSize = 14.sp, modifier = Modifier.padding(14.dp))
    }
}

@Composable
private fun InfoBanner(text: String) {
    val c = NovaThemeTokens.colors
    Surface(color = c.surfaceRaised, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Text(text, color = c.warning, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
    }
}

private fun greetingForHour(): String {
    val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when {
        h < 12 -> "Good morning"
        h < 17 -> "Good afternoon"
        h < 21 -> "Good evening"
        else -> "Good night"
    }
}
