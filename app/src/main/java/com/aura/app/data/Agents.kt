package com.aura.app.data

import com.aura.app.security.SecureVault
import org.json.JSONArray
import org.json.JSONObject

enum class MotionLevel(val label: String) { FULL("Đầy đủ"), REDUCED("Giảm"), OFF("Tắt") }

/** One AI "worker" in the Workroom. Provider key comes from its own vault entry, else the provider's key. */
data class AgentProfile(
    val id: String,
    val name: String,
    val role: String,
    val providerId: String,
    val model: String,
    val systemPrompt: String,
    val colorIndex: Int = 0
)

data class RolePreset(val key: String, val title: String, val prompt: String)

object RolePresets {
    val all = listOf(
        RolePreset("planner", "Planner", "Bạn là người lập kế hoạch. Chia mục tiêu thành các bước rõ ràng, nêu rủi ro và điểm cần xác nhận. Trả lời súc tích."),
        RolePreset("researcher", "Researcher", "Bạn là người nghiên cứu. Đưa ra thông tin, góc nhìn và ví dụ liên quan. Nói rõ khi không chắc chắn, không bịa nguồn."),
        RolePreset("writer", "Writer", "Bạn là người viết. Biến ý tưởng thành nội dung mạch lạc, hấp dẫn, đúng giọng điệu yêu cầu."),
        RolePreset("critic", "Critic", "Bạn là người phản biện. Tìm lỗ hổng, điểm yếu và đề xuất cải thiện cụ thể. Thẳng thắn nhưng xây dựng."),
        RolePreset("coder", "Coder", "Bạn là kỹ sư phần mềm. Đưa ra giải pháp kỹ thuật, code gọn và lưu ý về lỗi, bảo mật, hiệu năng."),
        RolePreset("director", "Video Director", "Bạn là đạo diễn video. Đề xuất cảnh quay, nhịp dựng, âm thanh và lời dẫn phù hợp thời lượng.")
    )

    fun byKey(key: String): RolePreset = all.firstOrNull { it.key == key } ?: all.first()
}

object AgentLimits {
    const val MAX_AGENTS = 10
}

fun AgentProfile.keyAlias(): String = "agent_key_$id"

/** Agent's own key first, then the key saved for its provider in Settings. */
fun SecureVault.resolveAgentKey(agent: AgentProfile): String? =
    read(agent.keyAlias())?.takeIf { it.isNotBlank() } ?: read(agent.providerId)?.takeIf { it.isNotBlank() }

object AgentJson {
    fun encode(list: List<AgentProfile>): String {
        val array = JSONArray()
        list.take(AgentLimits.MAX_AGENTS).forEach {
            array.put(
                JSONObject()
                    .put("id", it.id).put("name", it.name).put("role", it.role)
                    .put("providerId", it.providerId).put("model", it.model)
                    .put("systemPrompt", it.systemPrompt).put("colorIndex", it.colorIndex)
            )
        }
        return array.toString()
    }

    fun decode(raw: String?): List<AgentProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                AgentProfile(
                    id = o.getString("id"),
                    name = o.optString("name", "AI"),
                    role = o.optString("role", ""),
                    providerId = o.optString("providerId", "openai"),
                    model = o.optString("model", ""),
                    systemPrompt = o.optString("systemPrompt", ""),
                    colorIndex = o.optInt("colorIndex", 0)
                )
            }
        }.getOrDefault(emptyList())
    }
}
