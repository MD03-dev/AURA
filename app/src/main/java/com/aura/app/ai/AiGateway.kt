package com.aura.app.ai

import com.aura.app.data.ChatMessage
import com.aura.app.data.ProviderProfile
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

internal fun validateHttpsEndpoint(endpoint: String) {
    val uri = try {
        URI(endpoint)
    } catch (_: Exception) {
        throw IllegalArgumentException("Endpoint không hợp lệ.")
    }
    require((uri.scheme?.equals("https", ignoreCase = true) == true) && !uri.host.isNullOrBlank()) {
        "Endpoint phải là URL HTTPS hợp lệ."
    }
    require(uri.rawUserInfo == null) { "Endpoint không được nhúng username/password trong URL." }
    require(uri.rawFragment == null) { "Endpoint không được chứa fragment (#...)." }
}

class AiGateway {
    private val activeConnections = ConcurrentHashMap.newKeySet<HttpURLConnection>()

    /** Disconnect every request currently owned by this gateway. */
    fun cancelCurrentRequest() {
        activeConnections.toList().forEach { connection ->
            runCatching { connection.disconnect() }
        }
    }

    fun send(
        profile: ProviderProfile,
        apiKey: String,
        messages: List<ChatMessage>,
        systemPrompt: String? = null
    ): String {
        require(apiKey.isNotBlank()) { "Chưa nhập API key cho ${profile.title}." }
        require(profile.model.isNotBlank()) { "Chưa nhập model ID." }
        validateHttpsEndpoint(profile.endpoint)

        val normalized = messages.takeLast(24)
        require(normalized.isNotEmpty()) { "Không có nội dung để gửi." }
        return when (profile.id) {
            "gemini" -> sendGemini(profile, apiKey, normalized, systemPrompt)
            "anthropic" -> sendAnthropic(profile, apiKey, normalized, systemPrompt)
            else -> sendOpenAiCompatible(profile, apiKey, normalized, systemPrompt)
        }
    }

    private fun sendOpenAiCompatible(
        profile: ProviderProfile,
        apiKey: String,
        messages: List<ChatMessage>,
        systemPrompt: String?
    ): String {
        val endpoint = profile.endpoint.trimEnd('/')
        val url = if (endpoint.endsWith("/chat/completions")) endpoint else "$endpoint/chat/completions"
        val array = JSONArray()
        if (!systemPrompt.isNullOrBlank()) {
            array.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        messages.forEach { message ->
            val role = if (message.role == "assistant") "assistant" else "user"
            array.put(JSONObject().put("role", role).put("content", message.text))
        }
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
                    if (part == null || part.optString("type", "text") == "text") {
                        append(part?.optString("text").orEmpty())
                    }
                }
            }
            else -> throw IllegalStateException("Provider trả về dữ liệu không có choices[0].message.content.")
        }.ifBlank { "Model trả về nội dung rỗng." }
    }

    private fun sendAnthropic(
        profile: ProviderProfile,
        apiKey: String,
        messages: List<ChatMessage>,
        systemPrompt: String?
    ): String {
        val array = JSONArray()
        messages.forEach { message ->
            val role = if (message.role == "assistant") "assistant" else "user"
            array.put(JSONObject().put("role", role).put("content", message.text))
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

    private fun sendGemini(
        profile: ProviderProfile,
        apiKey: String,
        messages: List<ChatMessage>,
        systemPrompt: String?
    ): String {
        val model = URLEncoder.encode(profile.model, "UTF-8")
        val base = profile.endpoint.trimEnd('/')
        val url = "$base/models/$model:generateContent"
        val contents = JSONArray()
        messages.forEach { message ->
            val role = if (message.role == "assistant") "model" else "user"
            contents.put(
                JSONObject().put(
                    "role", role
                ).put("parts", JSONArray().put(JSONObject().put("text", message.text)))
            )
        }
        val body = JSONObject().put("contents", contents)
        if (!systemPrompt.isNullOrBlank()) {
            body.put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
        }
        // Google recommends the x-goog-api-key header to avoid exposing keys in URL logs.
        val response = post(url, mapOf("x-goog-api-key" to apiKey), body.toString(), apiKey)
        val parts = JSONObject(response).optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
        val output = buildString {
            if (parts != null) for (i in 0 until parts.length()) {
                append(parts.optJSONObject(i)?.optString("text").orEmpty())
            }
        }
        return output.ifBlank { "Gemini trả về nội dung rỗng hoặc nội dung bị chặn." }
    }

    private fun post(
        urlString: String,
        extraHeaders: Map<String, String>,
        body: String,
        secret: String
    ): String {
        validateHttpsEndpoint(urlString)
        val requestBytes = body.toByteArray(Charsets.UTF_8)
        require(requestBytes.size <= MAX_REQUEST_BYTES) {
            "Nội dung gửi đến AI vượt giới hạn ${MAX_REQUEST_BYTES / 1024} KB. Hãy rút gọn tin nhắn hoặc tệp đính kèm."
        }
        val endpointUri = URI(urlString)
        val connection = (endpointUri.toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 90_000
            doOutput = true
            useCaches = false
            instanceFollowRedirects = false
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-store")
            extraHeaders.forEach { (name, value) -> setRequestProperty(name, value) }
        }
        activeConnections.add(connection)
        try {
            connection.outputStream.use { output -> output.write(requestBytes) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val responseText = readLimited(stream)
            if (code !in 200..299) {
                val safeText = responseText.replace(secret, "[API_KEY]").take(700)
                val providerMessage = runCatching {
                    JSONObject(responseText).optJSONObject("error")?.optString("message")
                }.getOrNull()?.replace(secret, "[API_KEY]")?.take(700)
                throw IllegalStateException(
                    "HTTP $code: ${providerMessage?.takeIf { it.isNotBlank() } ?: safeText.ifBlank { "Yêu cầu API thất bại." }}"
                )
            }
            return responseText
        } finally {
            connection.disconnect()
            activeConnections.remove(connection)
        }
    }

    private fun readLimited(stream: InputStream?, maxBytes: Int = MAX_RESPONSE_BYTES): String {
        if (stream == null) return ""
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        stream.use { input ->
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > maxBytes) {
                    throw IllegalStateException("Phản hồi API vượt giới hạn ${maxBytes / (1024 * 1024)} MB.")
                }
                output.write(buffer, 0, count)
            }
        }
        return output.toString(Charsets.UTF_8.name())
    }

    private companion object {
        const val MAX_REQUEST_BYTES = 512 * 1024
        const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024
    }
}
