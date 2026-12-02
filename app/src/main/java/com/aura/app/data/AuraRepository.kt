package com.aura.app.data

import android.content.Context
import com.aura.app.security.SecureVault
import org.json.JSONObject

class AuraRepository(context: Context, private val vault: SecureVault) {
    private val prefs = context.getSharedPreferences("aura_local", Context.MODE_PRIVATE)

    fun loadMessages(): List<ChatMessage> = ChatMessageJson.decode(vault.read("chat_history"))

    fun saveMessages(messages: List<ChatMessage>) {
        vault.save("chat_history", ChatMessageJson.encode(messages))
    }

    fun loadSelectedProvider(): String = prefs.getString("selected_provider", "openai") ?: "openai"

    fun saveSelectedProvider(id: String) {
        prefs.edit().putString("selected_provider", id).apply()
    }

    fun loadProfile(providerId: String): ProviderProfile {
        val raw = prefs.getString("profile_$providerId", null) ?: return ProviderCatalog.byId(providerId)
        return runCatching {
            val json = JSONObject(raw)
            ProviderProfile(
                id = providerId,
                title = ProviderCatalog.byId(providerId).title,
                model = json.optString("model", ProviderCatalog.byId(providerId).model),
                endpoint = json.optString("endpoint", ProviderCatalog.byId(providerId).endpoint)
            )
        }.getOrDefault(ProviderCatalog.byId(providerId))
    }

    fun saveProfile(profile: ProviderProfile) {
        val json = JSONObject().put("model", profile.model).put("endpoint", profile.endpoint)
        prefs.edit().putString("profile_${profile.id}", json.toString()).apply()
    }

    fun loadDisplayName(): String = prefs.getString("display_name", "AURA User") ?: "AURA User"

    fun saveDisplayName(name: String) {
        prefs.edit().putString("display_name", name.trim().ifBlank { "AURA User" }).apply()
    }

    fun loadAgents(): List<AgentProfile> = AgentJson.decode(prefs.getString("agents", null))

    fun saveAgents(list: List<AgentProfile>) {
        prefs.edit().putString("agents", AgentJson.encode(list)).apply()
    }

    fun loadMotion(): MotionLevel =
        runCatching { MotionLevel.valueOf(prefs.getString("motion", "FULL") ?: "FULL") }.getOrDefault(MotionLevel.FULL)

    fun saveMotion(level: MotionLevel) {
        prefs.edit().putString("motion", level.name).apply()
    }
}
