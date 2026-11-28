package com.example.lumenai.data

import java.util.UUID

enum class ProviderProtocol(val id: String, val displayName: String) {
    OPENAI("openai", "OpenAI 兼容"),
    GEMINI("gemini", "Gemini 原生"),
    ANTHROPIC("anthropic", "Claude 原生");

    companion object {
        fun fromId(id: String?): ProviderProtocol = entries.firstOrNull { it.id == id } ?: OPENAI
    }
}

/** A user-configured provider. Secrets are encrypted at rest by LocalStore. */
data class ProviderConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "自定义服务",
    val protocol: String = ProviderProtocol.OPENAI.id,
    val baseUrl: String = "https://api.openai.com/v1",
    val model: String = "",
    val apiKey: String = ""
)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
    val imageUri: String? = null,
    val imageMimeType: String? = null,
    val attachmentName: String? = null,
    val attachmentText: String? = null
)

data class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val messages: List<ChatMessage> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class PersistedAppData(
    val providers: List<ProviderConfig>,
    val chats: List<ChatSession>,
    val selectedProviderId: String?,
    val selectedChatId: String?,
    val webSearchApiKey: String = ""
)

data class AppUiState(
    val providers: List<ProviderConfig> = emptyList(),
    val chats: List<ChatSession> = emptyList(),
    val selectedProviderId: String? = null,
    val selectedChatId: String? = null,
    val webSearchApiKey: String = "",
    val isSending: Boolean = false,
    val error: String? = null
) {
    val selectedProvider: ProviderConfig?
        get() = providers.firstOrNull { it.id == selectedProviderId }

    val activeChat: ChatSession?
        get() = chats.firstOrNull { it.id == selectedChatId }
}
