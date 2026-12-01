package com.aura.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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

private val Bg = Color(0xFF090B13)
private val Panel = Color(0xFF121624)
private val Panel2 = Color(0xFF1A2031)
private val Accent = Color(0xFF9B8CFF)
private val Muted = Color(0xFF9AA4B7)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val vault = SecureVault(this)
        val repository = AuraRepository(this, vault)
        setContent { AuraApp(repository, vault) }
    }
}

private enum class Tab(val title: String) {
    CHAT("Chat"), AGENT("Agent"), STUDIO("Studio"), CODE("Code"), SETTINGS("Settings")
}

@Composable
private fun AuraApp(repository: AuraRepository, vault: SecureVault) {
    var tab by remember { mutableStateOf(Tab.CHAT) }
    var profile by remember { mutableStateOf(repository.loadProfile(repository.loadSelectedProvider())) }
    val messages = remember { mutableStateListOf<ChatMessage>().apply { addAll(repository.loadMessages()) } }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var requestCancelled by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val gateway = remember { AiGateway() }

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
                            icon = {
                                Icon(
                                    when (item) {
                                        Tab.CHAT -> Icons.Outlined.ChatBubbleOutline
                                        Tab.AGENT -> Icons.Outlined.Hub
                                        Tab.STUDIO -> Icons.Outlined.Image
                                        Tab.CODE -> Icons.Outlined.Code
                                        Tab.SETTINGS -> Icons.Outlined.Settings
                                    }, contentDescription = item.title
                                )
                            },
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
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (tab) {
                    Tab.CHAT -> ChatScreen(
                        messages = messages,
                        busy = busy,
                        profile = profile,
                        status = status,
                        onStop = { requestCancelled = true; gateway.cancelCurrentRequest(); busy = false; status = "Đã ngắt kết nối yêu cầu ở phía ứng dụng. Nhà cung cấp có thể đã nhận request trước khi ngắt." },
                        onSend = { text ->
                            if (busy) return@ChatScreen
                            val key = vault.read(profile.id)
                            val userMessage = ChatMessage(UUID.randomUUID().toString(), "user", text)
                            messages.add(userMessage)
                            repository.saveMessages(messages)
                            if (key.isNullOrBlank()) {
                                messages.add(ChatMessage(UUID.randomUUID().toString(), "assistant", "Chưa có API key cho ${profile.title}. Mở Settings để cấu hình trước nhé."))
                                repository.saveMessages(messages)
                                return@ChatScreen
                            }
                            requestCancelled = false
                            busy = true
                            status = "Đang gửi yêu cầu đến ${profile.title}…"
                            scope.launch {
                                try {
                                    val response = withContext(Dispatchers.IO) { gateway.send(profile, key, messages.toList()) }
                                    messages.add(ChatMessage(UUID.randomUUID().toString(), "assistant", response))
                                    repository.saveMessages(messages)
                                    status = null
                                } catch (error: Exception) {
                                    if (!requestCancelled) {
                                        messages.add(ChatMessage(UUID.randomUUID().toString(), "assistant", "Lỗi API: ${error.message ?: "Không rõ nguyên nhân"}"))
                                        repository.saveMessages(messages)
                                        status = "Kiểm tra API key, model, endpoint và kết nối mạng."
                                    }
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        onClear = {
                            messages.clear()
                            repository.saveMessages(messages)
                            status = "Đã xóa lịch sử chat trên thiết bị."
                        }
                    )
                    Tab.AGENT -> AgentScreen(profile, vault, gateway)
                    Tab.STUDIO -> StudioScreen()
                    Tab.CODE -> CodeLabScreen(profile, vault, gateway)
                    Tab.SETTINGS -> SettingsScreen(
                        repository = repository,
                        vault = vault,
                        currentProfile = profile,
                        onProfileChanged = { profile = it; repository.saveSelectedProvider(it.id) }
                    )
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
                Text("AURA", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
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
                    Text("AURA sẵn sàng", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Kết nối API trong Settings rồi bắt đầu trò chuyện.", color = Muted, fontSize = 13.sp)
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(messages, key = { it.id }) { message -> MessageBubble(message) }
                if (busy) item { Text("AURA đang suy nghĩ…", color = Accent, fontSize = 12.sp, modifier = Modifier.padding(start = 10.dp)) }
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
                placeholder = { Text("Nhắn tin cho AURA…", color = Muted) },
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
            Text(if (user) "Bạn" else "AURA", color = if (user) Color(0xFFC9C2FF) else Color(0xFF77D9CA), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text(message.text, color = Color(0xFFF2F3F8), fontSize = 14.sp, lineHeight = 21.sp)
        }
    }
}

@Composable
private fun AgentScreen(profile: ProviderProfile, vault: SecureVault, gateway: AiGateway) {
    var task by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Agent Planner", "Phân tích yêu cầu và lập kế hoạch bằng model đã chọn")
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(16.dp)) {
                Text("Mục tiêu cần thực hiện", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(task, { task = it }, modifier = Modifier.fillMaxWidth(), minLines = 3, placeholder = { Text("Ví dụ: nghiên cứu 5 ý tưởng video về…") })
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        val key = vault.read(profile.id)
                        if (key.isNullOrBlank()) { error = "Cấu hình API key trong Settings trước."; return@Button }
                        busy = true; error = null; result = ""
                        scope.launch {
                            try {
                                val prompt = "Bạn là AURA Planner. Hãy phân tích yêu cầu sau và lập kế hoạch theo các bước rõ ràng, nêu công cụ cần thiết, điểm cần người dùng xác nhận và rủi ro. Không tuyên bố đã thực hiện hành động nào. Yêu cầu: ${task.trim()}"
                                result = withContext(Dispatchers.IO) {
                                    gateway.send(profile, key, listOf(ChatMessage("planner", "user", prompt)))
                                }
                            } catch (e: Exception) { error = e.message ?: "Không thể tạo kế hoạch." }
                            finally { busy = false }
                        }
                    },
                    enabled = task.isNotBlank() && !busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (busy) "Đang lập kế hoạch…" else "Phân tích nhiệm vụ") }
            }
        }
        Text("Bản v0.1 chỉ lập kế hoạch; chưa tự thực thi thao tác trên điện thoại.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(16.dp))
        error?.let { Text(it, color = Color(0xFFFF9999), modifier = Modifier.padding(horizontal = 16.dp)) }
        if (result.isNotBlank()) Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
            Text(result, Modifier.padding(16.dp), lineHeight = 21.sp)
        }
    }
}

@Composable
private fun StudioScreen() {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Creative Studio", "Không dùng AI local · kết nối dịch vụ cloud")
        FeatureCard("Image Studio", "Tạo và chỉnh sửa ảnh sẽ dùng API chuyên dụng. Chat API hiện tại không tự động có quyền tạo ảnh.", "Giai đoạn tích hợp media")
        FeatureCard("Video Studio", "Kiến trúc dự kiến: API tạo video cloud + FFmpeg cho cắt ghép và xuất video.", "Engine chưa được tích hợp")
        FeatureCard("Voice Studio", "Voice input/output và hội thoại liên tục sẽ được thêm cùng lớp Speech provider.", "Chưa bật trong v0.1")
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
    onProfileChanged: (ProviderProfile) -> Unit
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
                                repository.saveProfile(profile)
                                repository.saveSelectedProvider(selectedId)
                                if (apiKey.isNotBlank()) vault.save(selectedId, apiKey.trim())
                                onProfileChanged(profile)
                                apiKey = ""
                                savedMessage = "Đã lưu cấu hình ${selectedPreset.title}."
                            },
                            enabled = model.isNotBlank() && endpoint.startsWith("https://"),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Lưu và sử dụng provider này") }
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
