package com.aura.app.ai

import com.aura.app.data.ChatMessage
import com.aura.app.data.ProviderProfile
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class AiGateway {
    @Volatile private var activeConnection: HttpURLConnection? = null

    fun cancelCurrentRequest() {
        activeConnection?.disconnect()
        activeConnection = null
    }

    fun send(profile: ProviderProfile, apiKey: String, messages: List<ChatMessage>, systemPrompt: String? = null): String {
        require(apiKey.isNotBlank()) { "Chưa nhập API key cho ${profile.title}." }
        require(profile.model.isNotBlank()) { "Chưa nhập model ID." }
        require(profile.endpoint.startsWith("https://", ignoreCase = true)) { "Endpoint phải dùng HTTPS." }

        val normalized = messages.takeLast(24)
        return when (profile.id) {
            "gemini" -> sendGemini(profile, apiKey, normalized, systemPrompt)
            "anthropic" -> sendAnthropic(profile, apiKey, normalized, systemPrompt)
            else -> sendOpenAiCompatible(profile, apiKey, normalized, systemPrompt)
        }
    }

    private fun sendOpenAiCompatible(profile: ProviderProfile, apiKey: String, messages: List<ChatMessage>, systemPrompt: String?): String {
        val url = if (profile.endpoint.endsWith("/chat/completions")) profile.endpoint else profile.endpoint.trimEnd('/') + "/chat/completions"
        val array = JSONArray()
        if (!systemPrompt.isNullOrBlank()) array.put(JSONObject().put("role", "system").put("content", systemPrompt))
        messages.forEach { array.put(JSONObject().put("role", it.role).put("content", it.text)) }
        val body = JSONObject()
            .put("model", profile.model)
            .put("messages", array)
            .put("temperature", 0.7)
            .put("stream", false)
        val response = post(url, mapOf("Authorization" to "Bearer $apiKey"), body.toString(), apiKey)
        val json = JSONObject(response)
        val content = json.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.opt("content")
        return when (content) {
            is String -> content
            is JSONArray -> buildString {
                for (i in 0 until content.length()) {
                    val part = content.optJSONObject(i)
                    append(part?.optString("text").orEmpty())
                }
            }
            else -> throw IllegalStateException("Provider trả về dữ liệu không có choices[0].message.content.")
        }.ifBlank { "Model trả về nội dung rỗng." }
    }

    private fun sendAnthropic(profile: ProviderProfile, apiKey: String, messages: List<ChatMessage>, systemPrompt: String?): String {
        val array = JSONArray()
        messages.forEach {
            array.put(JSONObject().put("role", if (it.role == "assistant") "assistant" else "user").put("content", it.text))
        }
        val body = JSONObject()
            .put("model", profile.model)
            .put("max_tokens", 2048)
            .put("messages", array)
        if (!systemPrompt.isNullOrBlank()) body.put("system", systemPrompt)
        val response = post(
            profile.endpoint,
            mapOf("x-api-key" to apiKey, "anthropic-version" to "2023-06-01"),
            body.toString(),
            apiKey
        )
        val content = JSONObject(response).optJSONArray("content")
        val output = buildString {
            if (content != null) for (i in 0 until content.length()) {
                val item = content.optJSONObject(i)
                if (item?.optString("type") == "text") append(item.optString("text"))
            }
        }
        return output.ifBlank { "Claude trả về nội dung rỗng." }
    }

    private fun sendGemini(profile: ProviderProfile, apiKey: String, messages: List<ChatMessage>, systemPrompt: String?): String {
        val model = URLEncoder.encode(profile.model, "UTF-8")
        val base = profile.endpoint.trimEnd('/')
        val url = "$base/models/$model:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}"
        val contents = JSONArray()
        messages.forEach {
            val role = if (it.role == "assistant") "model" else "user"
            contents.put(JSONObject().put("role", role).put("parts", JSONArray().put(JSONObject().put("text", it.text))))
        }
        val body = JSONObject().put("contents", contents)
        if (!systemPrompt.isNullOrBlank()) {
            body.put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
        }
        val response = post(url, emptyMap(), body.toString(), apiKey)
        val parts = JSONObject(response).optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
        val output = buildString {
            if (parts != null) for (i in 0 until parts.length()) append(parts.optJSONObject(i)?.optString("text").orEmpty())
        }
        return output.ifBlank { "Gemini trả về nội dung rỗng hoặc nội dung bị chặn." }
    }

    private fun post(urlString: String, extraHeaders: Map<String, String>, body: String, secret: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 90_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            extraHeaders.forEach { (name, value) -> setRequestProperty(name, value) }
        }
        activeConnection = connection
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val safeText = text.replace(secret, "[API_KEY]").take(700)
                val message = runCatching { JSONObject(safeText).optJSONObject("error")?.optString("message") }.getOrNull()
                throw IllegalStateException("HTTP $code: ${message?.takeIf { it.isNotBlank() } ?: safeText.ifBlank { "Yêu cầu API thất bại." }}")
            }
            return text
        } finally {
            connection.disconnect()
            if (activeConnection === connection) activeConnection = null
        }
    }
}
