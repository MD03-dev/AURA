package com.aura.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.app.ai.AiGateway
import com.aura.app.ai.WorkMessage
import com.aura.app.ai.WorkMode
import com.aura.app.ai.WorkroomEngine
import com.aura.app.data.AgentLimits
import com.aura.app.data.AgentProfile
import com.aura.app.data.AuraRepository
import com.aura.app.data.ChatMessage
import com.aura.app.data.ProviderCatalog
import com.aura.app.data.ProviderProfile
import com.aura.app.data.RolePresets
import com.aura.app.data.keyAlias
import com.aura.app.data.resolveAgentKey
import com.aura.app.security.SecureVault
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/** Lives at app level so a running session survives tab switches. */
class WorkroomState {
    val messages = mutableStateListOf<WorkMessage>()
    var thinking by mutableStateOf<Set<String>>(emptySet())
    var running by mutableStateOf(false)
    var goal by mutableStateOf("")
    var mode by mutableStateOf(WorkMode.DEBATE)
    var rounds by mutableIntStateOf(2)
    var notice by mutableStateOf<String?>(null)
    var job: Job? = null
}

@Composable
fun WorkroomScreen(
    state: WorkroomState,
    agents: SnapshotStateList<AgentProfile>,
    profile: ProviderProfile,
    repository: AuraRepository,
    vault: SecureVault,
    gateway: AiGateway,
    scope: CoroutineScope
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var editing by remember { mutableStateOf<AgentProfile?>(null) }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(state.messages.size, state.running) {
        val total = listState.layoutInfo.totalItemsCount
        if (state.running && total > 0) listState.animateScrollToItem(total - 1)
    }

    fun saveAgents() = repository.saveAgents(agents.toList())

    fun createSampleTeam() {
        val names = listOf("Planner" to "planner", "Writer" to "writer", "Critic" to "critic")
        names.forEachIndexed { i, (name, key) ->
            val preset = RolePresets.byKey(key)
            agents.add(AgentProfile(UUID.randomUUID().toString(), name, preset.title, profile.id, profile.model, preset.prompt, i))
        }
        saveAgents()
    }

    fun start() {
        val team = agents.toList()
        if (team.size < 2) { state.notice = "Cần ít nhất 2 AI. Hãy thêm AI hoặc tạo đội mẫu."; return }
        if (state.goal.isBlank()) { state.notice = "Hãy nhập mục tiêu cho đội AI."; return }
        val missing = team.filter { vault.resolveAgentKey(it).isNullOrBlank() }
        if (missing.isNotEmpty()) {
            state.notice = "Thiếu API key cho: ${missing.joinToString { it.name }}. Nhập key riêng cho AI hoặc lưu key provider trong Settings."
            return
        }
        state.messages.clear()
        state.notice = null
        state.running = true
        val goal = state.goal.trim()
        val mode = state.mode
        val rounds = state.rounds
        val engine = WorkroomEngine { agent, prompt ->
            val key = vault.resolveAgentKey(agent) ?: throw IllegalStateException("Thiếu API key cho ${agent.name}.")
            val provider = repository.loadProfile(agent.providerId).copy(model = agent.model)
            withContext(Dispatchers.IO) {
                gateway.send(provider, key, listOf(ChatMessage(UUID.randomUUID().toString(), "user", prompt)), agent.systemPrompt)
            }
        }
        state.job = scope.launch {
            try {
                engine.run(goal, team, mode, rounds, { state.thinking = it }, { state.messages.add(it) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.notice = e.message ?: "Workroom gặp lỗi."
            } finally {
                state.running = false
                state.thinking = emptySet()
            }
        }
    }

    fun stop() {
        state.job?.cancel()
        gateway.cancelCurrentRequest()
        state.notice = "Đã dừng. Nhà cung cấp có thể đã nhận request trước khi ngắt."
    }

    Column(Modifier.fillMaxSize()) {
        ZHeader("Workroom", "Nhiều AI cùng làm việc: thảo luận, chuỗi bước, song song")
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                if (agents.isEmpty()) {
                    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).padding(16.dp)) {
                        Text("Chưa có AI nào", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text("Thêm 2–10 AI, mỗi AI có provider, model, vai trò và API key riêng. Hoặc tạo nhanh đội mẫu dùng provider đang chọn.", color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { createSampleTeam() }, modifier = Modifier.fillMaxWidth()) { Text("Tạo đội mẫu (Planner · Writer · Critic)") }
                    }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(agents, key = { it.id }) { agent ->
                        AgentChip(agent, thinking = agent.id in state.thinking, onClick = { editing = agent })
                    }
                    item {
                        Column(
                            Modifier.width(92.dp).pressScale { if (agents.size < AgentLimits.MAX_AGENTS) { creating = true } else { state.notice = "Tối đa ${AgentLimits.MAX_AGENTS} AI." } }
                                .background(Panel, RoundedCornerShape(16.dp)).padding(vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Thêm AI", tint = Accent)
                            Text("Thêm AI", color = Accent, fontSize = 12.sp)
                        }
                    }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).padding(14.dp).animateContentSize()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WorkMode.entries.forEach { m ->
                            FilterChip(selected = state.mode == m, onClick = { state.mode = m }, label = { Text(m.label) }, enabled = !state.running)
                        }
                    }
                    Text(state.mode.hint, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                    if (state.mode == WorkMode.DEBATE) {
                        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Số vòng:", color = Muted, fontSize = 12.sp)
                            (1..3).forEach { r ->
                                FilterChip(selected = state.rounds == r, onClick = { state.rounds = r }, label = { Text("$r") }, enabled = !state.running)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.goal, onValueChange = { state.goal = it },
                        modifier = Modifier.fillMaxWidth(), minLines = 3, enabled = !state.running,
                        placeholder = { Text("Mục tiêu chung. Ví dụ: lên kịch bản video 30s giới thiệu app…") }
                    )
                    Spacer(Modifier.height(8.dp))
                    if (state.running) {
                        OutlinedButton(onClick = { stop() }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.Stop, contentDescription = null, tint = ErrorRed)
                            Text("  Dừng", color = ErrorRed)
                        }
                    } else {
                        Button(onClick = { start() }, modifier = Modifier.fillMaxWidth()) { Text("Giao việc cho đội AI") }
                    }
                    state.notice?.let { Text(it, color = ErrorRed, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
                }
            }
            items(state.messages, key = { it.id }) { message ->
                val agent = agents.firstOrNull { it.id == message.agentId }
                Reveal { WorkBubble(message, AgentColors[(agent?.colorIndex ?: 0) % AgentColors.size]) }
            }
            if (state.running) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val names = agents.filter { it.id in state.thinking }.joinToString { it.name }
                        ThinkingDots()
                        Text(if (names.isBlank()) "Đang xử lý…" else "$names đang làm việc…", color = Accent, fontSize = 12.sp)
                    }
                }
            }
            if (state.messages.isNotEmpty() && !state.running) {
                item {
                    TextButton(onClick = {
                        copyToClipboard(context, "Workroom", state.messages.joinToString("\n\n") { "[${it.agentName}] ${it.text}" })
                        state.notice = "Đã sao chép toàn bộ hội thoại."
                    }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                        Text("  Sao chép toàn bộ")
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        AgentDialog(
            initial = editing,
            defaultProvider = profile,
            colorIndex = agents.size % AgentColors.size,
            vault = vault,
            onDismiss = { creating = false; editing = null },
            onSave = { agent, key ->
                runCatching { if (key.isNotBlank()) vault.save(agent.keyAlias(), key) }
                    .onFailure { state.notice = "Không lưu được API key: ${it.message ?: "lỗi bảo mật"}" }
                val index = agents.indexOfFirst { it.id == agent.id }
                if (index >= 0) agents[index] = agent else agents.add(agent)
                saveAgents()
                creating = false; editing = null
            },
            onDelete = {
                editing?.let { a ->
                    runCatching { vault.delete(a.keyAlias()) }
                    agents.removeAll { it.id == a.id }
                    saveAgents()
                }
                creating = false; editing = null
            }
        )
    }
}

@Composable
private fun AgentChip(agent: AgentProfile, thinking: Boolean, onClick: () -> Unit) {
    val color = AgentColors[agent.colorIndex % AgentColors.size]
    Column(
        Modifier.width(92.dp).pressScale(onClick).background(Panel, RoundedCornerShape(16.dp)).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AgentAvatar(agent.name, color, thinking)
        Text(agent.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(agent.role, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun WorkBubble(message: WorkMessage, color: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AgentAvatar(message.agentName, color, thinking = false, size = 32.dp)
        Column(Modifier.weight(1f).background(if (message.isError) androidx.compose.ui.graphics.Color(0xFF3A1D24) else Panel, RoundedCornerShape(16.dp)).padding(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(message.agentName, color = color, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                if (message.step.isNotBlank()) Text(message.step, color = Muted, fontSize = 10.sp)
            }
            Spacer(Modifier.height(4.dp))
            Text(message.text, color = if (message.isError) ErrorRed else MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun AgentDialog(
    initial: AgentProfile?,
    defaultProvider: ProviderProfile,
    colorIndex: Int,
    vault: SecureVault,
    onDismiss: () -> Unit,
    onSave: (AgentProfile, String) -> Unit,
    onDelete: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var role by remember { mutableStateOf(initial?.role ?: RolePresets.byKey("planner").title) }
    var prompt by remember { mutableStateOf(initial?.systemPrompt ?: RolePresets.byKey("planner").prompt) }
    var providerId by remember { mutableStateOf(initial?.providerId ?: defaultProvider.id) }
    var model by remember { mutableStateOf(initial?.model ?: defaultProvider.model) }
    var key by remember { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    val hasOwnKey = initial != null && vault.hasKey(initial.keyAlias())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Thêm AI vào Workroom" else "Sửa AI") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Tên") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Vai trò", color = Muted, fontSize = 11.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RolePresets.all.forEach { preset ->
                        FilterChip(selected = role == preset.title, onClick = { role = preset.title; prompt = preset.prompt }, label = { Text(preset.title) })
                    }
                }
                OutlinedTextField(prompt, { prompt = it }, label = { Text("Chỉ dẫn hệ thống") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                Box {
                    OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth()) { Text(ProviderCatalog.byId(providerId).title) }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        ProviderCatalog.all.forEach { p ->
                            DropdownMenuItem(text = { Text(p.title) }, onClick = { providerId = p.id; model = p.model; menuOpen = false })
                        }
                    }
                }
                OutlinedTextField(model, { model = it }, label = { Text("Model ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    key, { key = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (hasOwnKey) "API key riêng (để trống để giữ)" else "API key riêng (tuỳ chọn)") },
                    visualTransformation = PasswordVisualTransformation()
                )
                Text("Để trống = dùng key của provider đã lưu trong Settings. Key được mã hóa bằng Android Keystore.", color = Muted, fontSize = 11.sp)
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && model.isNotBlank(),
                onClick = {
                    onSave(
                        AgentProfile(initial?.id ?: UUID.randomUUID().toString(), name.trim(), role, providerId, model.trim(), prompt.trim(), initial?.colorIndex ?: colorIndex),
                        key.trim()
                    )
                }
            ) { Text("Lưu") }
        },
        dismissButton = {
            Row {
                if (initial != null) TextButton(onClick = onDelete) { Text("Xóa", color = ErrorRed) }
                TextButton(onClick = onDismiss) { Text("Hủy") }
            }
        }
    )
}
