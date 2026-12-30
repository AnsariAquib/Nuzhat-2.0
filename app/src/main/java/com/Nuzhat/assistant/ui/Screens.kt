package com.Nuzhat.assistant.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import com.Nuzhat.assistant.data.ApiKeyStore
import com.Nuzhat.assistant.data.AssistantBrand
import com.Nuzhat.assistant.data.LanguagePreference
import com.Nuzhat.assistant.data.NovaAppState
import com.Nuzhat.assistant.data.NovaPreferences
import com.Nuzhat.assistant.data.Personality
import com.Nuzhat.assistant.data.ThemeMode
import com.Nuzhat.assistant.forge.ForgeController
import com.Nuzhat.assistant.forge.ForgeIntent
import com.Nuzhat.assistant.ui.orb.NovaOrb
import com.Nuzhat.assistant.ui.orb.NovaOrbState
import com.Nuzhat.assistant.ui.theme.NovaThemeTokens
import com.Nuzhat.assistant.voice.ChatPromptBuilder
import com.Nuzhat.assistant.voice.ChatReplyResult
import com.Nuzhat.assistant.voice.ChatTurn
import com.Nuzhat.assistant.voice.GeminiTextClient
import com.Nuzhat.assistant.voice.VoiceForegroundService
import com.Nuzhat.assistant.voice.VoiceSessionManager
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(appState: NovaAppState, nav: NavHostController) {
    val c = NovaThemeTokens.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val messages = remember { mutableStateListOf<Pair<Boolean, String>>() } // isUser, text
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val name = appState.assistantName.ifBlank { AssistantBrand.NAME }

    fun add(isUser: Boolean, text: String) { messages.add(isUser to text) }

    fun send() {
        val text = input.trim()
        if (text.isEmpty() || busy) return
        input = ""
        add(true, text)

        // Website forge intent.
        val forge = ForgeIntent.extract(text)
        if (forge != null) {
            val r = ForgeController.start(ctx, forge)
            add(false, r.message)
            return
        }

        val key = ApiKeyStore.getKey(ctx).orEmpty()
        if (key.isBlank()) {
            add(false, "Add your Gemini API key in Settings first.")
            return
        }
        busy = true
        scope.launch {
            val history = messages.map { (isUser, t) -> ChatTurn(isUser, t) }
            val prompt = ChatPromptBuilder.build(appState.personality, appState.language, name)
            val reply = GeminiTextClient.reply(key, prompt, history)
            busy = false
            when (reply) {
                is ChatReplyResult.Success -> add(false, reply.text)
                is ChatReplyResult.Error -> add(false, reply.message)
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(title = name, subtitle = if (busy) "Typing..." else "Here to help", onBack = { nav.popBackStack() }) {
            NovaOrb(state = if (busy) NovaOrbState.THINKING else NovaOrbState.IDLE, size = 40.dp, name = name)
        }

        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
            if (messages.isEmpty()) {
                item {
                    Text("Say hello to $name 👋", color = c.textSecondary, modifier = Modifier.padding(20.dp))
                }
            }
            items(messages) { (isUser, text) ->
                val bg = if (isUser) c.userBubble else c.assistantBubble
                val align = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = align) {
                    Surface(color = bg, shape = RoundedCornerShape(18.dp), tonalElevation = 0.dp) {
                        Text(text, color = c.textPrimary, fontSize = 15.sp, modifier = Modifier.padding(12.dp))
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Message $name...", color = c.textTertiary) },
                singleLine = false,
                maxLines = 4,
                shape = RoundedCornerShape(24.dp)
            )
            Spacer(Modifier.width(8.dp))
            Surface(color = c.accent, shape = RoundedCornerShape(24.dp)) {
                IconButton(onClick = { send() }, enabled = !busy) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = c.onAccent)
                }
            }
        }
    }
}

@Composable
fun VoiceScreen(appState: NovaAppState, nav: NavHostController) {
    val c = NovaThemeTokens.colors
    val ctx = LocalContext.current
    val state by VoiceSessionManager.state.collectAsState()
    val amp by VoiceSessionManager.amplitude.collectAsState()
    val status by VoiceSessionManager.statusText.collectAsState()
    val muted by VoiceSessionManager.muted.collectAsState()
    val name = appState.assistantName.ifBlank { AssistantBrand.NAME }

    var micGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micGranted = granted
        if (granted) VoiceForegroundService.start(ctx)
    }

    val hasKey = ApiKeyStore.hasKey(ctx)

    LaunchedEffect(Unit) {
        // Ask for notification permission on 13+ (best effort).
        // Mic permission is requested by button if missing.
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TopBar(title = "Voice", subtitle = name, onBack = { nav.popBackStack() })

        Spacer(Modifier.height(20.dp))
        NovaOrb(state = state, size = 260.dp, amplitude = amp, name = name)
        Spacer(Modifier.height(18.dp))
        Text(
            status,
            color = c.textPrimary,
            fontSize = 20.sp,
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.Medium
        )

        Spacer(Modifier.height(10.dp))
        if (!hasKey) {
            Text("Add your Gemini API key in Settings to start.", color = c.warning, fontSize = 14.sp)
        } else if (!micGranted) {
            Text("Microphone permission is needed.", color = c.warning, fontSize = 14.sp)
        }

        Spacer(Modifier.weight(1f))

        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundAction(icon = if (muted) Icons.Filled.MicOff else Icons.Filled.Mic, label = if (muted) "Unmute" else "Mute", tint = c.textPrimary, bg = c.surfaceRaised) {
                VoiceSessionManager.toggleMute()
            }
            RoundAction(icon = Icons.Filled.Stop, label = "Stop", tint = c.onAccent, bg = c.error) {
                VoiceForegroundService.stop(ctx)
            }
            RoundAction(icon = Icons.AutoMirrored.Filled.ArrowBack, label = "Close", tint = c.textPrimary, bg = c.surfaceRaised) {
                nav.popBackStack()
            }
        }

        Spacer(Modifier.height(16.dp))

        if (hasKey && !VoiceSessionManager.isActive.collectAsState().value) {
            PillButton("Start talking", primary = true) {
                if (!micGranted) {
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                } else {
                    if (Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        // still start; notif may be silent
                    }
                    VoiceForegroundService.start(ctx)
                }
            }
        } else if (!hasKey) {
            PillButton("Open Settings", primary = true) { nav.navigate(NavRoutes.SETTINGS) }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun RoundAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    bg: Color,
    onClick: () -> Unit
) {
    val c = NovaThemeTokens.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(color = bg, shape = RoundedCornerShape(28.dp), modifier = Modifier.size(64.dp), onClick = onClick) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label, tint = tint) }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = c.textSecondary, fontSize = 12.sp)
    }
}

@Composable
fun SettingsScreen(appState: NovaAppState, nav: NavHostController) {
    val c = NovaThemeTokens.colors
    val ctx = LocalContext.current
    var apiKey by remember { mutableStateOf(ApiKeyStore.getKey(ctx).orEmpty()) }
    var showKey by remember { mutableStateOf(false) }
    var userName by remember { mutableStateOf(appState.userName) }
    var assistantName by remember { mutableStateOf(appState.assistantName) }
    val name = appState.assistantName.ifBlank { AssistantBrand.NAME }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TopBar(title = "Settings", subtitle = "Make $name yours", onBack = { nav.popBackStack() })
        Spacer(Modifier.height(12.dp))

        SectionTitle("Gemini API key")
        OutlinedTextField(
            value = apiKey, onValueChange = { apiKey = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Paste your Gemini API key") },
            singleLine = true, shape = RoundedCornerShape(14.dp),
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showKey = !showKey }) {
                    Icon(
                        imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (showKey) "Hide key" else "Show key",
                        tint = c.textSecondary
                    )
                }
            }
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Save key", primary = true) { ApiKeyStore.saveKey(ctx, apiKey); showKey = false }
            PillButton("Clear", primary = false) { ApiKeyStore.clear(ctx); apiKey = ""; showKey = false }
        }

        Spacer(Modifier.height(20.dp))
        SectionTitle("Your name")
        OutlinedTextField(value = userName, onValueChange = { userName = it }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("What should $name call you?") }, singleLine = true, shape = RoundedCornerShape(14.dp))
        Spacer(Modifier.height(8.dp))
        PillButton("Save name", primary = false) { appState.applyUserName(userName) }

        Spacer(Modifier.height(20.dp))
        SectionTitle("Assistant name")
        OutlinedTextField(value = assistantName, onValueChange = { assistantName = it }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Assistant name") }, singleLine = true, shape = RoundedCornerShape(14.dp))
        Spacer(Modifier.height(8.dp))
        PillButton("Save assistant name", primary = false) { appState.applyAssistantName(assistantName) }

        Spacer(Modifier.height(20.dp))
        SectionTitle("Personality")
        SettingRow("Current", appState.personality.displayName) { nav.navigate(NavRoutes.PERSONALITY) }

        Spacer(Modifier.height(20.dp))
        SectionTitle("Language")
        LanguagePreference.entries.forEach { lp ->
            val selected = appState.language == lp
            SettingRow(lp.displayName, if (selected) "Selected" else lp.description) { appState.applyLanguage(lp) }
        }

        Spacer(Modifier.height(20.dp))
        SectionTitle("Theme")
        ThemeMode.entries.forEach { mode ->
            val selected = appState.themeMode == mode
            SettingRow(mode.name.lowercase().replaceFirstChar { it.uppercase() }, if (selected) "Selected" else "") { appState.applyThemeMode(mode) }
        }

        Spacer(Modifier.height(20.dp))
        SectionTitle("About")
        SettingRow("About $name", AssistantBrand.TAGLINE) { nav.navigate(NavRoutes.ABOUT) }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    val c = NovaThemeTokens.colors
    Text(text, color = c.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 6.dp))
}

@Composable
private fun SettingRow(title: String, value: String, onClick: () -> Unit) {
    val c = NovaThemeTokens.colors
    Surface(color = c.surfaceGlass, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable(onClick = onClick)) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = c.textPrimary, fontSize = 15.sp)
                if (value.isNotBlank()) Text(value, color = c.textSecondary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun PersonalityScreen(appState: NovaAppState, nav: NavHostController) {
    val c = NovaThemeTokens.colors
    val name = appState.assistantName.ifBlank { AssistantBrand.NAME }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TopBar(title = "Personality", subtitle = "$name's vibe", onBack = { nav.popBackStack() })
        Spacer(Modifier.height(8.dp))
        Text("Changes take effect immediately.", color = c.textSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        Personality.entries.forEach { p ->
            val selected = appState.personality == p
            Surface(
                color = if (selected) c.surfaceRaised else c.surfaceGlass,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { appState.applyPersonality(p) }
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(p.icon, contentDescription = p.displayName, tint = if (selected) c.accent else c.textSecondary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.displayName, color = c.textPrimary, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                        Text(p.description, color = c.textSecondary, fontSize = 12.sp)
                    }
                    if (selected) Text("✓", color = c.accent, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun HistoryScreen(appState: NovaAppState, nav: NavHostController) {
    val c = NovaThemeTokens.colors
    val name = appState.assistantName.ifBlank { AssistantBrand.NAME }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        TopBar(title = "History", subtitle = "Recent conversations", onBack = { nav.popBackStack() })
        Spacer(Modifier.height(12.dp))
        val items = appState.conversations.takeLast(50).reversed()
        if (items.isEmpty()) {
            Spacer(Modifier.height(40.dp))
            Text("No conversations yet.\nSay hi to $name.", color = c.textSecondary)
        } else {
            LazyColumn {
                items(items) { turn ->
                    val who = if (turn.isUser) "You" else name
                    Surface(color = c.surfaceGlass, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(who, color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(turn.text, color = c.textPrimary, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(appState: NovaAppState, nav: NavHostController) {
    val c = NovaThemeTokens.colors
    val name = appState.assistantName.ifBlank { AssistantBrand.NAME }
    Column(modifier = Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        TopBar(title = "About", subtitle = name, onBack = { nav.popBackStack() })
        Spacer(Modifier.height(30.dp))
        NovaOrb(state = NovaOrbState.IDLE, size = 140.dp, name = name)
        Spacer(Modifier.height(20.dp))
        Text(AssistantBrand.FULL_NAME, color = c.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
        Text(AssistantBrand.TAGLINE, color = c.textSecondary, fontSize = 14.sp)
        Spacer(Modifier.height(16.dp))
        Text("A voice-first AI companion for Android.\nBuilt with Gemini Live.", color = c.textSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(18.dp))
        Text("Wake word: \"${AssistantBrand.WAKE_WORD}\"", color = c.accent, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        Text("Version 2.0", color = c.textTertiary, fontSize = 12.sp)
    }
}

@Composable
fun TopBar(
    title: String,
    subtitle: String = "",
    onBack: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val c = NovaThemeTokens.colors
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.textPrimary)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle.isNotBlank()) Text(subtitle, color = c.textSecondary, fontSize = 12.sp)
        }
        if (trailing != null) trailing()
    }
}
