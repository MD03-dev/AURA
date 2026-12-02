package com.aura.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import com.aura.app.data.AgentProfile
import com.aura.app.data.MotionLevel
import com.aura.app.ui.AgentColors
import com.aura.app.ui.Accent
import com.aura.app.ui.Bg
import com.aura.app.ui.LocalMotion
import com.aura.app.ui.Muted
import com.aura.app.ui.Panel
import com.aura.app.ui.Panel2
import com.aura.app.ui.StudioScreen
import com.aura.app.ui.StudioState
import com.aura.app.ui.WorkroomScreen
import com.aura.app.ui.WorkroomState
import com.aura.app.ui.tabTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.app.ai.AiGateway
import com.aura.app.data.AuraRepository
import com.aura.app.data.ChatMessage
import com.aura.app.data.ProviderCatalog
import com.aura.app.data.ProviderProfile
import com.aura.app.security.SecureVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val vault = SecureVault(this)
        val repository = AuraRepository(this, vault)
        setContent { AuraApp(repository, vault) }
    }
}

private enum class Tab(val title: String, val icon: ImageVector) {
    CHAT("Chat", Icons.Outlined.ChatBubbleOutline),
    WORKROOM("Workroom", Icons.Outlined.Hub),
    STUDIO("Studio", Icons.Outlined.Movie),
    CODE("Code", Icons.Outlined.Code),
    SETTINGS("Settings", Icons.Outlined.Settings)
}

@Composable
private fun NavIcon(icon: ImageVector, selected: Boolean, description: String) {
    val level = LocalMotion.current
    val scale by animateFloatAsState(
        targetValue = if (selected && level != MotionLevel.OFF) 1.2f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "navIcon"
    )
    Icon(icon, contentDescription = description, modifier = Modifier.scale(scale))
}

@Composable
private fun AuraApp(repository: AuraRepository, vault: SecureVault) {
    var tab by remember { mutableStateOf(Tab.CHAT) }
    var profile by remember { mutableStateOf(repository.loadProfile(repository.loadSelectedProvider())) }
    val messages = remember { mutableStateListOf<ChatMessage>().apply { addAll(repository.loadMessages()) } }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var requestGeneration by remember { mutableStateOf(0L) }
    var motion by remember { mutableStateOf(repository.loadMotion()) }
    val agents = remember { mutableStateListOf<AgentProfile>().apply { addAll(repository.loadAgents()) } }
    val workroom = remember { WorkroomState() }
    val studio = remember { StudioState() }
    val scope = rememberCoroutineScope()
    val gateway = remember { AiGateway() }

    CompositionLocalProvider(LocalMotion provides motion) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = Accent,
                secondary = Color(0xFF65D6C4),
                background = Bg,
                surface = Panel,
                surfaceVariant = Panel2,
                onBackground = Color(0xFFF3F4FA),
                onSurface = Color(0xFFF3F4FA),
                onSurfaceVariant = Muted
            )
        ) {
            Scaffold(
                containerColor = Bg,
                bottomBar = {
                    NavigationBar(containerColor = Color(0xFF0E1220), contentColor = Color.White) {
                        Tab.entries.forEach { item ->
                            NavigationBarItem(
                                selected = tab == item,
                                onClick = { tab = item; status = null },
                                icon = { NavIcon(item.icon, tab == item, item.title) },
                                label = { Text(item.title, fontSize = 10.sp) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Accent,
                                    selectedTextColor = Accent,
                                    indicatorColor = Color(0xFF24213D),
                                    unselectedIconColor = Muted,
                                    unselectedTextColor = Muted
                                )
                            )
                        }
                    }
                }
            ) { padding ->
                AnimatedContent(
                    targetState = tab,
                    modifier = Modifier.fillMaxSize().padding(padding),
                    transitionSpec = { tabTransition(initialState.ordinal, targetState.ordinal, motion) },
                    label = "tabs"
                ) { current ->
                    when (current) {
                        Tab.WORKROOM -> WorkroomScreen(workroom, agents, profile, repository, vault, gateway, scope)
                        Tab.STUDIO -> StudioScreen(studio, profile, vault, gateway, scope)
                        Tab.CODE -> CodeLabScreen(profile, vault, gateway)
                        Tab.SETTINGS -> SettingsScreen(
                            repository = repository,
                            vault = vault,
                            currentProfile = profile,
                            onProfileChanged = { profile = it; repository.saveSelectedProvider(it.id) },
                            motion = motion,
                            onMotionChange = { motion = it; repository.saveMotion(it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenHeader(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
        Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun ChatScreen(
    messages: List<ChatMessage>,
    busy: Boolean,
    profile: ProviderProfile,
    status: String?,
    onStop: () -> Unit,
    onSend: (String) -> Unit,
    onClear: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("ZUSE AI", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                Text("AI workspace · ${profile.title}", color = Muted, fontSize = 11.sp)
            }
            TextButton(onClick = onClear) { Text("Clear", color = Muted) }
        }
        if (messages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(28.dp)) {
                    Box(Modifier.size(72.dp).background(Brush.linearGradient(listOf(Accent, Color(0xFF54CDBD))), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("ZUSE AI sẵn sàng", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Kết nối API trong Settings rồi bắt đầu trò chuyện.", color = Muted, fontSize = 13.sp)
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(messages, key = { it.id }) { message -> MessageBubble(message) }
                if (busy) item { Text("ZUSE AI đang suy nghĩ…", color = Accent, fontSize = 12.sp, modifier = Modifier.padding(start = 10.dp)) }
            }
        }
        if (!status.isNullOrBlank()) Text(status, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).background(Panel, RoundedCornerShape(24.dp)).padding(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            TextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Nhắn tin cho ZUSE AI…", color = Muted) },
                maxLines = 5,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                )
            )
            if (busy) {
                IconButton(onClick = onStop) { Icon(Icons.Outlined.Stop, contentDescription = "Stop", tint = Color(0xFFFF8A8A)) }
            } else {
                IconButton(onClick = { val text = draft.trim(); if (text.isNotEmpty()) { draft = ""; onSend(text) } }) {
                    Icon(Icons.Outlined.Send, contentDescription = "Send", tint = Accent)
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val user = message.role == "user"
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (user) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 330.dp)
                .background(if (user) Color(0xFF29264A) else Panel, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp)
        ) {
            Text(if (user) "Bạn" else "ZUSE AI", color = if (user) Color(0xFFC9C2FF) else Color(0xFF77D9CA), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text(message.text, color = Color(0xFFF2F3F8), fontSize = 14.sp, lineHeight = 21.sp)
        }
    }
}

@Composable
private fun CodeLabScreen(profile: ProviderProfile, vault: SecureVault, gateway: AiGateway) {
    var code by remember { mutableStateOf("") }
    var instruction by remember { mutableStateOf("Giải thích đoạn code và đề xuất cải thiện.") }
    var output by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Code Lab", "Trợ lý lập trình dùng model API đã cấu hình")
        OutlinedTextField(code, { code = it }, modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp), minLines = 8, placeholder = { Text("Dán code vào đây…") })
        OutlinedTextField(instruction, { instruction = it }, modifier = Modifier.fillMaxWidth().padding(16.dp), minLines = 2)
        Button(
            onClick = {
                val key = vault.read(profile.id) ?: return@Button
                busy = true; output = ""
                scope.launch {
                    try {
                        val request = "Bạn là coding assistant của AURA. Yêu cầu: ${instruction.trim()}\n\nCode:\n${code.take(18000)}"
                        output = withContext(Dispatchers.IO) { gateway.send(profile, key, listOf(ChatMessage("code", "user", request))) }
                    } catch (e: Exception) { output = "Lỗi: ${e.message}" }
                    finally { busy = false }
                }
            },
            enabled = code.isNotBlank() && !busy && vault.hasKey(profile.id),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) { Text(if (busy) "Đang xử lý…" else "Gửi cho AI") }
        Text("Sandbox chạy code, Terminal và Git chưa được bật trong bản này.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(16.dp))
        if (output.isNotBlank()) Card(Modifier.fillMaxWidth().padding(16.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
            Text(output, Modifier.padding(14.dp), lineHeight = 20.sp)
        }
    }
}

@Composable
private fun FeatureCard(title: String, description: String, state: String) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(6.dp))
            Text(description, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(8.dp))
            Text(state, color = Accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SettingsScreen(
    repository: AuraRepository,
    vault: SecureVault,
    currentProfile: ProviderProfile,
    onProfileChanged: (ProviderProfile) -> Unit,
    motion: MotionLevel,
    onMotionChange: (MotionLevel) -> Unit
) {
    var selectedId by remember(currentProfile.id) { mutableStateOf(currentProfile.id) }
    var model by remember(currentProfile.id) { mutableStateOf(currentProfile.model) }
    var endpoint by remember(currentProfile.id) { mutableStateOf(currentProfile.endpoint) }
    var apiKey by remember(currentProfile.id) { mutableStateOf("") }
    var savedMessage by remember { mutableStateOf<String?>(null) }
    var displayName by remember { mutableStateOf(repository.loadDisplayName()) }
    var menuOpen by remember { mutableStateOf(false) }
    val selectedPreset = ProviderCatalog.byId(selectedId)
    val hasKey = vault.hasKey(selectedId)

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Settings", "Cấu hình provider, model và hồ sơ cục bộ")
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Hiệu ứng & hiệu năng", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text("Giảm hoặc tắt hiệu ứng trên máy yếu để mượt hơn và đỡ hao pin.", color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MotionLevel.entries.forEach { level ->
                                FilterChip(selected = motion == level, onClick = { onMotionChange(level) }, label = { Text(level.label) })
                            }
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("AI Provider", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        Box {
                            OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(ProviderCatalog.byId(selectedId).title)
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                ProviderCatalog.all.forEach { provider ->
                                    DropdownMenuItem(
                                        text = { Text(provider.title) },
                                        onClick = {
                                            selectedId = provider.id
                                            val p = repository.loadProfile(provider.id)
                                            model = p.model; endpoint = p.endpoint; apiKey = ""
                                            menuOpen = false; savedMessage = null
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(model, { model = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Model ID") }, singleLine = true)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(endpoint, { endpoint = it }, modifier = Modifier.fillMaxWidth(), label = { Text("API endpoint (HTTPS)") }, minLines = 2)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            apiKey, { apiKey = it }, modifier = Modifier.fillMaxWidth(),
                            label = { Text(if (hasKey) "API key (để trống để giữ key hiện tại)" else "API key") },
                            visualTransformation = PasswordVisualTransformation(), singleLine = true
                        )
                        Text(if (hasKey) "API key đang được lưu mã hóa bằng Android Keystore." else "Chưa lưu API key cho provider này.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                val profile = ProviderProfile(selectedId, selectedPreset.title, model.trim(), endpoint.trim())
                                try {
                                    if (apiKey.isNotBlank()) vault.save(selectedId, apiKey.trim())
                                    repository.saveProfile(profile)
                                    repository.saveSelectedProvider(selectedId)
                                    onProfileChanged(profile)
                                    apiKey = ""
                                    savedMessage = "Đã lưu cấu hình ${selectedPreset.title}."
                                } catch (error: Exception) {
                                    savedMessage = "Không thể lưu cấu hình: ${error.message ?: "lỗi bảo mật/thiết bị"}"
                                }
                            },
                            enabled = model.isNotBlank() && endpoint.startsWith("https://"),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Lưu và sử dụng provider này") }
                        if (hasKey) {
                            TextButton(
                                onClick = {
                                    runCatching { vault.delete(selectedId) }
                                        .onSuccess { savedMessage = "Đã xóa API key đã lưu cho ${selectedPreset.title}." }
                                        .onFailure { savedMessage = "Không thể xóa API key: ${it.message ?: "lỗi không xác định"}" }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Xóa API key đã lưu") }
                        }
                        savedMessage?.let { Text(it, color = Color(0xFF75D9C5), fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Hồ sơ cục bộ", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(displayName, { displayName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Tên hiển thị") }, singleLine = true)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { repository.saveDisplayName(displayName); savedMessage = "Đã lưu tên hiển thị." }, modifier = Modifier.fillMaxWidth()) { Text("Lưu hồ sơ") }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Bảo mật và riêng tư", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text("API key được mã hóa bằng khóa Android Keystore. Chat lưu cục bộ trong vùng dữ liệu riêng của ứng dụng. Yêu cầu AI được gửi trực tiếp tới endpoint đã cấu hình.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
            }
        }
    }
}
