@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aura.app.ui

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.aura.app.ai.AiGateway
import com.aura.app.data.ChatMessage
import com.aura.app.data.MotionLevel
import com.aura.app.data.ProviderProfile
import com.aura.app.data.Scene
import com.aura.app.data.StoryboardParser
import com.aura.app.data.StoryboardPrompt
import com.aura.app.media.VideoTrimmer
import com.aura.app.security.SecureVault
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

/** App-level state so work survives tab switches. */
class StudioState {
    var section by mutableIntStateOf(0)
    var idea by mutableStateOf("")
    var seconds by mutableIntStateOf(30)
    var style by mutableStateOf("Cinematic")
    val scenes = mutableStateListOf<Scene>()
    var raw by mutableStateOf("")
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var video by mutableStateOf<Uri?>(null)
    var durationMs by mutableLongStateOf(0L)
    var range by mutableStateOf(0f..1f)
    var exporting by mutableStateOf(false)
    var exportMsg by mutableStateOf<String?>(null)
}

private val sections = listOf("Storyboard", "Cắt video", "Ảnh", "Giọng nói")

@Composable
fun StudioScreen(state: StudioState, profile: ProviderProfile, vault: SecureVault, gateway: AiGateway, scope: CoroutineScope) {
    Column(Modifier.fillMaxSize()) {
        ZHeader("Creative Studio", "Video Studio · dùng AI cloud, không cần model local")
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sections.forEachIndexed { i, title ->
                FilterChip(selected = state.section == i, onClick = { state.section = i }, label = { Text(title) })
            }
        }
        val level = LocalMotion.current
        AnimatedContent(
            targetState = state.section,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { tabTransition(initialState, targetState, level) },
            label = "studioSections"
        ) { section ->
            when (section) {
                0 -> StoryboardSection(state, profile, vault, gateway, scope)
                1 -> TrimSection(state, scope)
                2 -> InfoSection("Image Studio", "Tạo và chỉnh sửa ảnh cần API ảnh chuyên dụng (khác API chat). Chưa tích hợp trong bản này.")
                else -> InfoSection("Voice Studio", "Hội thoại giọng nói cần lớp Speech-to-Text/Text-to-Speech. Chưa tích hợp trong bản này.")
            }
        }
    }
}

@Composable
private fun InfoSection(title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(16.dp).background(Panel, RoundedCornerShape(16.dp)).padding(16.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(6.dp))
        Text(text, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(8.dp))
        Text("Chưa triển khai", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StoryboardSection(state: StudioState, profile: ProviderProfile, vault: SecureVault, gateway: AiGateway, scope: CoroutineScope) {
    val context = LocalContext.current

    fun generate() {
        val key = vault.read(profile.id)
        if (key.isNullOrBlank()) { state.error = "Chưa có API key cho ${profile.title}. Mở Settings để cấu hình."; return }
        state.busy = true; state.error = null; state.raw = ""; state.scenes.clear()
        scope.launch {
            try {
                val prompt = StoryboardPrompt.build(state.idea, state.seconds, state.style)
                val reply = withContext(Dispatchers.IO) {
                    gateway.send(profile, key, listOf(ChatMessage(UUID.randomUUID().toString(), "user", prompt)))
                }
                val parsed = StoryboardParser.parse(reply)
                if (parsed.isEmpty()) {
                    state.raw = reply
                    state.error = "AI không trả đúng định dạng storyboard, hiển thị bản gốc bên dưới."
                } else state.scenes.addAll(parsed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.error = e.message ?: "Không tạo được storyboard."
            } finally {
                state.busy = false
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).padding(14.dp)) {
                OutlinedTextField(
                    state.idea, { state.idea = it }, modifier = Modifier.fillMaxWidth(), minLines = 3,
                    placeholder = { Text("Ý tưởng video. Ví dụ: quảng cáo app AI chạy trên điện thoại…") }
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60).forEach { s -> FilterChip(selected = state.seconds == s, onClick = { state.seconds = s }, label = { Text("${s}s") }) }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Cinematic", "Hoạt hình", "Quảng cáo", "Giáo dục", "Vlog").forEach { s ->
                        FilterChip(selected = state.style == s, onClick = { state.style = s }, label = { Text(s) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = { generate() }, enabled = state.idea.isNotBlank() && !state.busy, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Movie, contentDescription = null)
                    Text(if (state.busy) "  Đang viết storyboard…" else "  Tạo storyboard bằng ${profile.title}")
                }
                if (state.busy) { Spacer(Modifier.height(8.dp)); LinearProgressIndicator(Modifier.fillMaxWidth()) }
                state.error?.let { Text(it, color = ErrorRed, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
                Text("Bản này tạo kịch bản và prompt cho từng cảnh. Gọi API sinh video cloud chưa được tích hợp.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (state.scenes.isNotEmpty()) {
            item { Timeline(state.scenes) }
            itemsIndexed(state.scenes) { index, scene ->
                Reveal(delayMs = index * 90) { SceneCard(index, scene) { copyToClipboard(context, "Video prompt", scene.visual) } }
            }
            item {
                TextButton(onClick = {
                    copyToClipboard(context, "Storyboard", state.scenes.mapIndexed { i, s -> "${i + 1}. ${s.title} (${s.seconds}s)\n${s.visual}\n${s.narration}" }.joinToString("\n\n"))
                }) { Icon(Icons.Outlined.ContentCopy, contentDescription = null); Text("  Sao chép toàn bộ storyboard") }
            }
        } else if (state.raw.isNotBlank()) {
            item { Text(state.raw, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).padding(14.dp)) }
        }
    }
}

@Composable
private fun Timeline(scenes: List<Scene>) {
    val level = LocalMotion.current
    var shown by remember(scenes.size) { mutableStateOf(false) }
    LaunchedEffect(scenes.size) { shown = true }
    val reveal by animateFloatAsState(if (shown) 1f else 0f, tween(if (level == MotionLevel.OFF) 0 else 900), label = "timeline")
    val total = scenes.sumOf { it.seconds }
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        Text("Dòng thời gian · $total giây · ${scenes.size} cảnh", color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(reveal.coerceIn(0.01f, 1f)).height(12.dp).clip(RoundedCornerShape(6.dp))) {
            scenes.forEachIndexed { i, s ->
                Box(Modifier.weight(s.seconds.toFloat()).fillMaxHeight().background(AgentColors[i % AgentColors.size]))
            }
        }
    }
}

@Composable
private fun SceneCard(index: Int, scene: Scene, onCopy: () -> Unit) {
    val color = AgentColors[index % AgentColors.size]
    Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(30.dp).background(color.copy(alpha = 0.25f), CircleShape), contentAlignment = Alignment.Center) {
            Text("${index + 1}", color = color, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f)) {
            Text("${scene.title} · ${scene.seconds}s", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(scene.visual, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
            if (scene.narration.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(scene.narration, fontSize = 13.sp, fontStyle = FontStyle.Italic, lineHeight = 19.sp)
            }
            TextButton(onClick = onCopy) { Icon(Icons.Outlined.ContentCopy, contentDescription = null); Text("  Sao chép prompt cảnh") }
        }
    }
}

@Composable
private fun TrimSection(state: StudioState, scope: CoroutineScope) {
    val context = LocalContext.current
    var view by remember { mutableStateOf<VideoView?>(null) }
    var playing by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            state.video = uri; state.exportMsg = null; state.range = 0f..1f; playing = false
            scope.launch { state.durationMs = withContext(Dispatchers.IO) { VideoTrimmer.durationMs(context, uri) } }
        }
    }
    val startMs = (state.range.start * state.durationMs).toLong()
    val endMs = (state.range.endInclusive * state.durationMs).toLong()

    fun export() {
        val uri = state.video ?: return
        state.exporting = true; state.exportMsg = null
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { VideoTrimmer.trimToGallery(context, uri, startMs, endMs) } }
            state.exportMsg = result.fold(
                onSuccess = { "Đã lưu vào thư viện: Movies/ZUSE AI/$it" },
                onFailure = { "Lỗi xuất video: ${it.message ?: "không rõ nguyên nhân"}" }
            )
            state.exporting = false
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = { picker.launch("video/*") }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.ContentCut, contentDescription = null)
            Text(if (state.video == null) "  Chọn video để cắt" else "  Chọn video khác")
        }
        val uri = state.video
        if (uri != null) {
            AndroidView(
                modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(16.dp)),
                factory = { ctx -> VideoView(ctx).also { view = it } },
                update = { v ->
                    if (v.tag != uri) {
                        v.tag = uri
                        v.setVideoURI(uri)
                        v.setOnPreparedListener { mp -> mp.isLooping = true; v.seekTo(1) }
                    }
                }
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Bắt đầu ${fmt(startMs)}", fontSize = 12.sp, color = Accent)
                Text("Dài ${fmt(endMs - startMs)}", fontSize = 12.sp, color = Muted)
                Text("Kết thúc ${fmt(endMs)}", fontSize = 12.sp, color = Accent)
            }
            RangeSlider(value = state.range, onValueChange = { state.range = it }, valueRange = 0f..1f, enabled = state.durationMs > 0)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val v = view ?: return@OutlinedButton
                    if (playing) { v.pause(); playing = false } else { v.seekTo(startMs.toInt()); v.start(); playing = true }
                }) {
                    Icon(if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, contentDescription = null)
                    Text(if (playing) "  Dừng" else "  Xem từ điểm bắt đầu")
                }
                Button(onClick = { export() }, enabled = !state.exporting && endMs > startMs) { Text("Xuất đoạn đã chọn") }
            }
            if (state.exporting) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.exportMsg?.let { Text(it, fontSize = 12.sp, color = if (it.startsWith("Lỗi")) ErrorRed else Teal) }
            Text("Cắt không mã hóa lại: nhanh, giữ nguyên chất lượng. Điểm bắt đầu có thể lệch về khung hình chính (keyframe) gần nhất.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
        } else {
            Text("Chọn một video từ máy. Video được xử lý ngay trên thiết bị, không tải lên đâu cả.", color = Muted, fontSize = 12.sp)
        }
    }
}

private fun fmt(ms: Long): String =
    String.format(Locale.US, "%d:%04.1f", ms / 60000, (ms % 60000) / 1000.0)
