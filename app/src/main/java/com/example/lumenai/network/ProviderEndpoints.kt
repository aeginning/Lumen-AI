package com.example.lumenai.network

import java.net.URI
import java.net.URLEncoder

/** Pure endpoint builders kept separate so URL validation is easy to unit-test. */
object ProviderEndpoints {
    fun validateHttpsBaseUrl(baseUrl: String): String {
        val raw = baseUrl.trim().trimEnd('/')
        val uri = runCatching { URI(raw) }.getOrNull()
        require(uri != null && uri.scheme?.equals("https", ignoreCase = true) == true && !uri.host.isNullOrBlank()) {
            "服务地址必须是有效的 HTTPS URL。"
        }
        require(uri.userInfo.isNullOrBlank()) { "服务地址中不能包含用户名或密码。" }
        require(uri.rawQuery.isNullOrBlank() && uri.rawFragment.isNullOrBlank()) { "服务基础地址不能包含查询参数或片段。" }
        return raw
    }

    fun toChatCompletionsUrl(baseUrl: String): String {
        val raw = validateHttpsBaseUrl(baseUrl)
        return if (raw.endsWith("/chat/completions", true)) raw else "$raw/chat/completions"
    }

    fun toGeminiStreamUrl(baseUrl: String, model: String): String {
        val raw = validateHttpsBaseUrl(baseUrl)
        require(model.isNotBlank()) { "请填写 Gemini 模型 ID。" }
        val encodedModel = URLEncoder.encode(model.trim(), Charsets.UTF_8.name()).replace("+", "%20")
        return "$raw/models/$encodedModel:streamGenerateContent?alt=sse"
    }

    fun toAnthropicMessagesUrl(baseUrl: String): String {
        val raw = validateHttpsBaseUrl(baseUrl)
        return if (raw.endsWith("/messages", true)) raw else "$raw/messages"
    }
}
