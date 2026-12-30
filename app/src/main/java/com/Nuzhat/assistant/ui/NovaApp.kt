package com.Nuzhat.assistant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.BatteryManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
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
import com.Nuzhat.assistant.voice.NuzhatToolCatalog
import com.Nuzhat.assistant.voice.VoiceForegroundService
import com.Nuzhat.assistant.voice.VoiceSessionManager
import com.Nuzhat.assistant.ui.orb.NovaOrbState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
            NavItem("Home", Icons.Filled.Home, current == NavRoutes.HOME) {
                nav.navigate(NavRoutes.HOME) { launchSingleTop = true; popUpTo(NavRoutes.HOME) { inclusive = false } }
            }
            NavItem("History", Icons.Filled.History, current == NavRoutes.HISTORY) {
                nav.navigate(NavRoutes.HISTORY) { launchSingleTop = true }
            }

            // Centre talk mic: glowing, softly pulsing.
            val pulse by rememberInfiniteTransition(label = "micPulse").animateFloat(
                initialValue = 0.94f,
                targetValue = 1.06f,
                animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
                label = "micPulseValue"
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { nav.navigate(NavRoutes.VOICE) { launchSingleTop = true } }
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .graphicsLayer { scaleX = pulse; scaleY = pulse }
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(c.accent, c.accentSecondary)))
                        .border(2.dp, Brush.linearGradient(listOf(c.lagoon, c.lotus)), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = "Talk to $name", tint = c.onAccent, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text("Talk", color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }

            NavItem("Chat", Icons.Filled.ChatBubble, current == NavRoutes.CHAT) {
                nav.navigate(NavRoutes.CHAT) { launchSingleTop = true }
            }
            // Profile in the reference design opens the existing profile/settings screen.
            NavItem("Profile", Icons.Filled.Person, current == NavRoutes.SETTINGS) {
                nav.navigate(NavRoutes.SETTINGS) { launchSingleTop = true }
            }
        }
    }
}

@Composable
private fun NavItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    val c = NovaThemeTokens.colors
    val tint = if (selected) c.onAccent else c.textSecondary
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick).padding(6.dp)) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (selected) Brush.horizontalGradient(listOf(c.accent, c.accentSecondary))
                    else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)),
                    RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 14.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint)
        }
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            color = if (selected) c.accent else c.textSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
fun HomeScreen(appState: NovaAppState, nav: NavHostController) {
    val c = NovaThemeTokens.colors
    val ctx = LocalContext.current
    val state by VoiceSessionManager.state.collectAsState()
    val amp by VoiceSessionManager.amplitude.collectAsState()
    val name = appState.assistantName.ifBlank { AssistantBrand.NAME }
    val userName = appState.userName.ifBlank { "friend" }
    var showTools by remember { mutableStateOf(false) }

    fun go(route: String) = nav.navigate(route) { launchSingleTop = true }
    val notAvailable = {
        Toast.makeText(ctx, "Not available yet in Nuzhat 2.0", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // ---- Header: logo, name, tagline, settings ----
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(c.surfaceRaised, c.surface)))
                    .border(2.dp, Brush.linearGradient(listOf(c.lagoon, c.accentSecondary)), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.SmartToy, contentDescription = null, tint = c.lagoon, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(name, color = c.textPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(AssistantBrand.TAGLINE, color = c.accent, fontSize = 12.sp)
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(c.surfaceGlass)
                    .border(1.dp, c.surfaceBorder, CircleShape)
                    .clickable { go(NavRoutes.SETTINGS) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = c.textPrimary)
            }
        }

        Spacer(Modifier.height(14.dp))

        // ---- Hero: greeting bubble, powered badge, glowing avatar ----
        val scope = rememberCoroutineScope()
        val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                scope.launch {
                    val saved = withContext(Dispatchers.IO) { saveAvatar(ctx, uri) }
                    if (saved != null) appState.applyAvatarPath(saved)
                }
            }
        }
        var avatarBmp by remember { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(appState.avatarPath) {
            val path = appState.avatarPath
            avatarBmp = if (path.isBlank()) null else withContext(Dispatchers.IO) { decodeAvatar(path) }
        }

        Box(modifier = Modifier.fillMaxWidth().height(320.dp)) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 34.dp)
                    .width(240.dp)
                    .height(56.dp)
                    .background(Brush.radialGradient(listOf(c.accent.copy(alpha = 0.55f), Color.Transparent)), CircleShape)
            )
            val heroAvatar = avatarBmp
            if (heroAvatar != null) {
                Image(
                    bitmap = heroAvatar,
                    contentDescription = "Assistant avatar",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 40.dp)
                        .height(264.dp)
                        .clickable { go(NavRoutes.VOICE) }
                )
                // Live status orb stays visible as a small badge over the platform.
                NovaOrb(
                    state = state,
                    size = 60.dp,
                    amplitude = amp,
                    name = name,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                )
            } else {
                NovaOrb(
                    state = state,
                    size = 210.dp,
                    amplitude = amp,
                    name = name,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 44.dp)
                        .clickable { go(NavRoutes.VOICE) }
                )
            }

            // Change avatar (gallery picker).
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 2.dp, bottom = 4.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(c.surfaceGlass)
                    .border(1.dp, c.surfaceBorder, CircleShape)
                    .clickable { avatarPicker.launch("image/*") },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.PhotoCamera, contentDescription = "Change avatar", tint = c.textPrimary, modifier = Modifier.size(18.dp))
            }

            val bubbleShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 6.dp)
                    .clip(bubbleShape)
                    .border(1.5.dp, Brush.linearGradient(listOf(c.lagoon, c.accentSecondary)), bubbleShape)
            ) {
                Surface(color = c.surfaceGlass, shape = bubbleShape, tonalElevation = 0.dp) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text("Hello $userName 👋", color = c.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text("Kya karna hai aaj?", color = c.lagoon, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            val badgeShape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp)
                    .clip(badgeShape)
                    .border(1.dp, c.surfaceBorder, badgeShape)
            ) {
                Surface(color = c.surfaceGlass, shape = badgeShape, tonalElevation = 0.dp) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("Powered by", color = c.textSecondary, fontSize = 10.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = c.accentSecondary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("AI", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // ---- Main feature cards ----
        Spacer(Modifier.height(14.dp))
        val features = listOf(
            FeatureItem("Chat with AI", Icons.Filled.ChatBubble, available = true,
                colors = listOf(Color(0xFF9B5CFF), Color(0xFFC084FC))) { go(NavRoutes.CHAT) },
            FeatureItem("Create Image", Icons.Filled.Image, available = false,
                colors = listOf(Color(0xFF22D3EE), Color(0xFF38BDF8)), onClick = notAvailable),
            FeatureItem("Voice Assistant", Icons.Filled.Mic, available = true,
                colors = listOf(Color(0xFF4D8BFF), Color(0xFF60A5FA))) { go(NavRoutes.VOICE) },
            FeatureItem("Translate", Icons.Filled.Translate, available = false,
                colors = listOf(Color(0xFF8B5CF6), Color(0xFFA78BFA)), onClick = notAvailable),
            FeatureItem("Get Tips", Icons.Filled.Lightbulb, available = false,
                colors = listOf(Color(0xFFFBBF24), Color(0xFFF59E0B)), onClick = notAvailable),
            FeatureItem("More Tools", Icons.Filled.Apps, available = true,
                colors = listOf(Color(0xFFEC4899), Color(0xFFF472B6))) { showTools = true },
        )
        features.chunked(3).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { item -> FeatureCard(item, Modifier.weight(1f)) }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }

        // ---- Info cards: weather / date / battery ----
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WeatherCard(Modifier.weight(1f), onClick = notAvailable)
            DateCard(Modifier.weight(1f))
            BatteryCard(Modifier.weight(1f))
        }

        // ---- Ask anything ----
        Spacer(Modifier.height(14.dp))
        val askInteraction = remember { MutableInteractionSource() }
        val askPressed by askInteraction.collectIsPressedAsState()
        val askScale by animateFloatAsState(if (askPressed) 0.98f else 1f, tween(140), label = "askScale")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { scaleX = askScale; scaleY = askScale }
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.horizontalGradient(listOf(c.surfaceGlass, c.surfaceRaised)))
                .border(
                    1.5.dp,
                    Brush.linearGradient(listOf(c.lagoon.copy(alpha = 0.7f), c.accentSecondary.copy(alpha = 0.7f))),
                    RoundedCornerShape(28.dp)
                )
                .clickable(interactionSource = askInteraction, indication = null) { go(NavRoutes.CHAT) }
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = c.lagoon, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("Ask anything...", color = c.textTertiary, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(c.accent, c.accentSecondary))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Ask", tint = c.onAccent, modifier = Modifier.size(18.dp))
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        if (!ApiKeyStore.hasKey(ctx)) {
            InfoBanner("Add your Gemini API key in Settings to start talking.")
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showTools) {
        MoreToolsDialog(
            onDismiss = { showTools = false },
            onOpenVoice = { showTools = false; go(NavRoutes.VOICE) },
            onOpenChat = { showTools = false; go(NavRoutes.CHAT) },
        )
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

private data class FeatureItem(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val available: Boolean,
    val colors: List<Color>,
    val onClick: () -> Unit,
)

@Composable
private fun FeatureCard(item: FeatureItem, modifier: Modifier = Modifier) {
    val c = NovaThemeTokens.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, tween(140), label = "cardScale")
    val col1 = item.colors.getOrElse(0) { c.lagoon }
    val col2 = item.colors.getOrElse(1) { c.accentSecondary }
    val edgeAlpha = if (item.available) 0.85f else 0.30f
    val shape = RoundedCornerShape(20.dp)
    val borderBrush = Brush.linearGradient(
        listOf(col1.copy(alpha = edgeAlpha), col2.copy(alpha = edgeAlpha))
    )
    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        c.surfaceGlass,
                        if (item.available) c.surface.copy(alpha = 0.55f) else c.surface.copy(alpha = 0.30f),
                    )
                )
            )
            .border(1.5.dp, borderBrush, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = item.onClick)
            .padding(horizontal = 6.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            col1.copy(alpha = if (item.available) 0.30f else 0.10f),
                            col2.copy(alpha = if (item.available) 0.30f else 0.10f),
                        )
                    )
                )
                .border(1.dp, borderBrush, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                item.icon,
                contentDescription = item.label,
                tint = if (item.available) col1 else c.textSecondary,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            item.label,
            color = if (item.available) c.textPrimary else c.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp
        )
        if (!item.available) {
            Spacer(Modifier.height(3.dp))
            Text("Soon", color = c.textTertiary, fontSize = 10.sp)
        }
    }
}

@Composable
private fun InfoShell(
    modifier: Modifier = Modifier,
    accent: List<Color>? = null,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = NovaThemeTokens.colors
    val a1 = accent?.getOrNull(0) ?: c.lagoon
    val a2 = accent?.getOrNull(1) ?: c.accentSecondary
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, tween(140), label = "infoScale")
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(c.surfaceGlass, c.surface.copy(alpha = 0.55f))))
            .border(1.5.dp, Brush.linearGradient(listOf(a1.copy(alpha = 0.55f), a2.copy(alpha = 0.55f))), shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(12.dp),
        content = content
    )
}

@Composable
private fun WeatherCard(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = NovaThemeTokens.colors
    InfoShell(modifier = modifier, accent = listOf(Color(0xFF38BDF8), Color(0xFF0EA5E9)), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Cloud, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text("Weather", color = c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        Text("Soon", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Not available yet", color = c.textTertiary, fontSize = 10.sp)
    }
}

@Composable
private fun DateCard(modifier: Modifier = Modifier) {
    val c = NovaThemeTokens.colors
    val today = remember { Date() }
    val dayNum = remember(today) { SimpleDateFormat("dd MMM", Locale.getDefault()).format(today) }
    val dayName = remember(today) { SimpleDateFormat("EEE, yyyy", Locale.getDefault()).format(today) }
    InfoShell(modifier = modifier, accent = listOf(Color(0xFFA78BFA), Color(0xFF7C3AED)), onClick = { }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = Color(0xFFA78BFA), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text("Date", color = c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        Text(dayNum, color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(dayName, color = c.textTertiary, fontSize = 10.sp)
    }
}

@Composable
private fun BatteryCard(modifier: Modifier = Modifier) {
    val c = NovaThemeTokens.colors
    val ctx = LocalContext.current
    val bm = remember(ctx) { ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager }
    var pct by remember { mutableStateOf(-1) }
    var charging by remember { mutableStateOf(false) }
    LaunchedEffect(bm) {
        while (true) {
            val raw = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            pct = if (raw in 0..100) raw else -1
            charging = bm.isCharging
            kotlinx.coroutines.delay(15_000L)
        }
    }
    InfoShell(modifier = modifier, accent = listOf(Color(0xFF3FE0A0), Color(0xFF22C55E)), onClick = { }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = c.success, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text("Battery", color = c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (pct in 0..100) "$pct%" else "--", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Box(contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(34.dp)) {
                    val stroke = 4.dp.toPx()
                    drawArc(
                        color = Color.White.copy(alpha = 0.12f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    if (pct in 0..100) {
                        drawArc(
                            brush = Brush.sweepGradient(listOf(c.lagoon, c.accentSecondary)),
                            startAngle = -90f,
                            sweepAngle = 360f * pct / 100f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }
        Text(
            if (charging) "Charging ⚡" else if (pct in 0..100) "On battery" else "Unknown",
            color = if (charging) c.success else c.textTertiary,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun MoreToolsDialog(onDismiss: () -> Unit, onOpenVoice: () -> Unit, onOpenChat: () -> Unit) {
    val c = NovaThemeTokens.colors
    val tools = remember {
        try {
            val arr = NuzhatToolCatalog.declarations()
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                o.optString("name") to o.optString("description")
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        titleContentColor = c.textPrimary,
        title = { Text("More Tools", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).heightIn(max = 320.dp)) {
                Text("Existing tools — voice mode me bolo ya Chat me type karo:", color = c.textSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                tools.forEach { (toolName, desc) ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = c.accentSecondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(toolName, color = c.lagoon, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(desc, color = c.textSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onOpenVoice) { Text("Voice se use karo", color = c.accent) } },
        dismissButton = { TextButton(onClick = onOpenChat) { Text("Chat kholo", color = c.textSecondary) } }
    )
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

/** Decode the chosen avatar at a sane size (max ~1024px) to keep memory low. */
private fun decodeAvatar(path: String): ImageBitmap? {
    return try {
        val f = File(path)
        if (!f.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, bounds)
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxDim / (sample * 2) >= 1024) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

/** Copy the picked image into app storage so access survives reboots. */
private fun saveAvatar(ctx: Context, uri: Uri): String? {
    return try {
        val input = ctx.contentResolver.openInputStream(uri) ?: return null
        val out = File(ctx.filesDir, "avatar.img")
        input.use { ins -> out.outputStream().use { dst -> ins.copyTo(dst) } }
        out.absolutePath
    } catch (_: Exception) {
        null
    }
}

// (Unused by the redesigned home; kept intentionally out of the hot path.)
