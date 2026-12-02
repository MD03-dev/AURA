package com.aura.app.data

import org.json.JSONArray
import org.json.JSONObject

data class ChatMessage(
    val id: String,
    val role: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class ProviderProfile(
    val id: String,
    val title: String,
    val model: String,
    val endpoint: String
)

object ProviderCatalog {
    val all = listOf(
        ProviderProfile("openai", "OpenAI", "gpt-4.1-mini", "https://api.openai.com/v1/chat/completions"),
        ProviderProfile("xai", "xAI", "grok-3-mini", "https://api.x.ai/v1/chat/completions"),
        ProviderProfile("gemini", "Google Gemini", "gemini-2.5-flash", "https://generativelanguage.googleapis.com/v1beta"),
        ProviderProfile("anthropic", "Anthropic Claude", "claude-sonnet-4-5", "https://api.anthropic.com/v1/messages"),
        ProviderProfile("openrouter", "OpenRouter", "openai/gpt-4o-mini", "https://openrouter.ai/api/v1/chat/completions"),
        ProviderProfile("deepseek", "DeepSeek", "deepseek-chat", "https://api.deepseek.com/chat/completions"),
        ProviderProfile("groq", "Groq", "llama-3.3-70b-versatile", "https://api.groq.com/openai/v1/chat/completions"),
        ProviderProfile("mistral", "Mistral", "mistral-large-latest", "https://api.mistral.ai/v1/chat/completions"),
        ProviderProfile("custom", "Custom OpenAI-compatible", "your-model-id", "https://your-provider.example/v1/chat/completions")
    )

    fun byId(id: String): ProviderProfile = all.firstOrNull { it.id == id } ?: all.first()
}

object ChatMessageJson {
    fun encode(messages: List<ChatMessage>): String {
        val array = JSONArray()
        messages.takeLast(200).forEach {
            array.put(JSONObject().apply {
                put("id", it.id)
                put("role", it.role)
                put("text", it.text)
                put("createdAt", it.createdAt)
            })
        }
        return array.toString()
    }

    fun decode(raw: String?): List<ChatMessage> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                ChatMessage(
                    id = item.optString("id"),
                    role = item.optString("role", "assistant"),
                    text = item.optString("text"),
                    createdAt = item.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }
}
