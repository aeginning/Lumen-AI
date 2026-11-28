package com.example.lumenai.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import com.example.lumenai.security.ApiKeyVault

/** Private app storage. Provider and search secrets are encrypted before being written. */
class LocalStore(context: Context) {
    private val preferences = context.getSharedPreferences("lumen_ai_local", Context.MODE_PRIVATE)
    private val vault = ApiKeyVault()

    fun load(): PersistedAppData {
        val providers = runCatching {
            val array = JSONArray(preferences.getString(KEY_PROVIDERS, "[]"))
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val plainKey = runCatching { vault.decrypt(item.optString("apiKeyEncrypted", "")) }.getOrDefault("")
                    add(
                        ProviderConfig(
                            id = item.optString("id"),
                            name = item.optString("name"),
                            protocol = item.optString("protocol", ProviderProtocol.OPENAI.id),
                            baseUrl = item.optString("baseUrl"),
                            model = item.optString("model"),
                            apiKey = plainKey
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())

        val chats = runCatching {
            val array = JSONArray(preferences.getString(KEY_CHATS, "[]"))
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val messageArray = item.optJSONArray("messages") ?: JSONArray()
                    val messages = buildList {
                        for (messageIndex in 0 until messageArray.length()) {
                            val message = messageArray.optJSONObject(messageIndex) ?: continue
                            add(
                                ChatMessage(
                                    id = message.optString("id"),
                                    role = message.optString("role"),
                                    content = message.optString("content"),
                                    createdAt = message.optLong("createdAt"),
                                    imageUri = message.optString("imageUri").takeIf { it.isNotBlank() },
                                    imageMimeType = message.optString("imageMimeType").takeIf { it.isNotBlank() },
                                    attachmentName = message.optString("attachmentName").takeIf { it.isNotBlank() },
                                    attachmentText = message.optString("attachmentText").takeIf { it.isNotBlank() }
                                )
                            )
                        }
                    }
                    add(ChatSession(item.optString("id"), item.optString("title"), messages, item.optLong("updatedAt")))
                }
            }
        }.getOrDefault(emptyList())

        val searchKey = runCatching { vault.decrypt(preferences.getString(KEY_SEARCH_KEY, "") ?: "") }.getOrDefault("")
        return PersistedAppData(
            providers = providers,
            chats = chats,
            selectedProviderId = preferences.getString(KEY_SELECTED_PROVIDER, null),
            selectedChatId = preferences.getString(KEY_SELECTED_CHAT, null),
            webSearchApiKey = searchKey
        )
    }

    fun save(data: PersistedAppData) {
        val providersJson = JSONArray().apply {
            data.providers.forEach { provider ->
                put(
                    JSONObject()
                        .put("id", provider.id)
                        .put("name", provider.name)
                        .put("protocol", provider.protocol)
                        .put("baseUrl", provider.baseUrl)
                        .put("model", provider.model)
                        .put("apiKeyEncrypted", vault.encrypt(provider.apiKey))
                )
            }
        }

        val chatsJson = JSONArray().apply {
            data.chats.forEach { chat ->
                val messages = JSONArray().apply {
                    chat.messages.forEach { message ->
                        put(
                            JSONObject()
                                .put("id", message.id)
                                .put("role", message.role)
                                .put("content", message.content)
                                .put("createdAt", message.createdAt)
                                .put("imageUri", message.imageUri ?: "")
                                .put("imageMimeType", message.imageMimeType ?: "")
                                .put("attachmentName", message.attachmentName ?: "")
                                .put("attachmentText", message.attachmentText ?: "")
                        )
                    }
                }
                put(JSONObject().put("id", chat.id).put("title", chat.title).put("updatedAt", chat.updatedAt).put("messages", messages))
            }
        }

        preferences.edit()
            .putString(KEY_PROVIDERS, providersJson.toString())
            .putString(KEY_CHATS, chatsJson.toString())
            .putString(KEY_SELECTED_PROVIDER, data.selectedProviderId)
            .putString(KEY_SELECTED_CHAT, data.selectedChatId)
            .putString(KEY_SEARCH_KEY, vault.encrypt(data.webSearchApiKey))
            .apply()
    }

    /** Export intentionally omits secrets and image content URIs. */
    fun exportBackup(data: PersistedAppData): String {
        val providers = JSONArray().apply {
            data.providers.forEach { provider ->
                put(JSONObject()
                    .put("id", provider.id)
                    .put("name", provider.name)
                    .put("protocol", provider.protocol)
                    .put("baseUrl", provider.baseUrl)
                    .put("model", provider.model))
            }
        }
        val chats = JSONArray().apply {
            data.chats.forEach { chat ->
                val messages = JSONArray().apply {
                    chat.messages.forEach { message ->
                        put(JSONObject()
                            .put("id", message.id)
                            .put("role", message.role)
                            .put("content", message.content)
                            .put("createdAt", message.createdAt)
                            .put("attachmentName", message.attachmentName ?: "")
                            .put("attachmentText", message.attachmentText ?: ""))
                    }
                }
                put(JSONObject().put("id", chat.id).put("title", chat.title).put("updatedAt", chat.updatedAt).put("messages", messages))
            }
        }
        return JSONObject()
            .put("format", "lumen-ai-backup")
            .put("version", 2)
            .put("providers", providers)
            .put("chats", chats)
            .put("selectedProviderId", data.selectedProviderId ?: JSONObject.NULL)
            .put("selectedChatId", data.selectedChatId ?: JSONObject.NULL)
            .toString(2)
    }

    /** Imports conversations and provider metadata. Existing API keys are retained by matching provider ID. */
    fun importBackup(json: String, current: PersistedAppData): PersistedAppData {
        require(json.length <= MAX_BACKUP_CHARS) { "备份文件过大。" }
        val root = JSONObject(json)
        require(root.optString("format") == "lumen-ai-backup") { "这不是 Lumen AI 备份文件。" }
        val version = root.optInt("version", 0)
        require(version in 1..2) { "不支持的备份版本：$version" }

        val providers = buildList {
            val array = root.optJSONArray("providers") ?: JSONArray()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val id = item.optString("id")
                val oldKey = current.providers.firstOrNull { it.id == id }?.apiKey.orEmpty()
                add(ProviderConfig(
                    id = id,
                    name = item.optString("name", "导入服务"),
                    protocol = item.optString("protocol", ProviderProtocol.OPENAI.id),
                    baseUrl = item.optString("baseUrl"),
                    model = item.optString("model"),
                    apiKey = oldKey
                ))
            }
        }
        val chats = buildList {
            val array = root.optJSONArray("chats") ?: JSONArray()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val messagesArray = item.optJSONArray("messages") ?: JSONArray()
                val messages = buildList {
                    for (j in 0 until messagesArray.length()) {
                        val message = messagesArray.optJSONObject(j) ?: continue
                        add(ChatMessage(
                            id = message.optString("id"),
                            role = message.optString("role"),
                            content = message.optString("content"),
                            createdAt = message.optLong("createdAt"),
                            attachmentName = message.optString("attachmentName").takeIf { it.isNotBlank() },
                            attachmentText = message.optString("attachmentText").takeIf { it.isNotBlank() }
                        ))
                    }
                }
                add(ChatSession(item.optString("id"), item.optString("title"), messages, item.optLong("updatedAt")))
            }
        }
        val importedProviderId = root.optString("selectedProviderId").takeIf { it.isNotBlank() }
        val importedChatId = root.optString("selectedChatId").takeIf { id -> id.isNotBlank() && chats.any { it.id == id } }
        return current.copy(
            providers = (current.providers.filterNot { existing -> providers.any { it.id == existing.id } } + providers),
            chats = (current.chats.filterNot { existing -> chats.any { it.id == existing.id } } + chats),
            selectedProviderId = importedProviderId?.takeIf { id -> providers.any { it.id == id } } ?: current.selectedProviderId,
            selectedChatId = importedChatId ?: current.selectedChatId
        )
    }

    private companion object {
        const val KEY_PROVIDERS = "providers"
        const val KEY_CHATS = "chats"
        const val KEY_SELECTED_PROVIDER = "selected_provider"
        const val KEY_SELECTED_CHAT = "selected_chat"
        const val KEY_SEARCH_KEY = "web_search_key"
        const val MAX_BACKUP_CHARS = 4_000_000
    }
}
