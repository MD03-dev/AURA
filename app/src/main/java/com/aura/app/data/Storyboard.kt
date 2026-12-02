package com.aura.app.data

import org.json.JSONArray

data class Scene(val title: String, val visual: String, val narration: String, val seconds: Int)

object StoryboardPrompt {
    fun build(idea: String, totalSeconds: Int, style: String): String = """
        Bạn là đạo diễn và biên kịch video. Hãy tạo storyboard cho ý tưởng sau.
        Ý tưởng: ${idea.trim()}
        Tổng thời lượng: khoảng $totalSeconds giây. Phong cách: $style.
        CHỈ trả về một mảng JSON hợp lệ, không thêm chữ nào khác, mỗi phần tử có đúng các khóa:
        "title" (tên cảnh ngắn), "visual" (mô tả hình ảnh/prompt tạo video, tiếng Anh, chi tiết góc máy và ánh sáng),
        "narration" (lời dẫn/thoại tiếng Việt), "seconds" (số nguyên giây).
        Tổng "seconds" xấp xỉ $totalSeconds. Từ 3 đến 8 cảnh.
    """.trimIndent()
}

object StoryboardParser {
    /** Tolerant parser: finds the first '[' and last ']' so code fences and chatter are ignored. */
    fun parse(raw: String): List<Scene> {
        val start = raw.indexOf('[')
        val end = raw.lastIndexOf(']')
        if (start < 0 || end <= start) return emptyList()
        return runCatching {
            val array = JSONArray(raw.substring(start, end + 1))
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                val visual = o.optString("visual").trim()
                val narration = o.optString("narration").trim()
                if (visual.isEmpty() && narration.isEmpty()) return@mapNotNull null
                Scene(
                    title = o.optString("title").trim().ifEmpty { "Cảnh ${i + 1}" },
                    visual = visual,
                    narration = narration,
                    seconds = o.optInt("seconds", 5).coerceIn(1, 60)
                )
            }
        }.getOrDefault(emptyList())
    }
}
