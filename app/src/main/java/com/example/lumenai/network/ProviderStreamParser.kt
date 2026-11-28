package com.example.lumenai.network

import org.json.JSONObject
import java.io.IOException

/**
 * Extracts text-only deltas from provider SSE payloads.
 * Non-text chunks commonly carry JSON null for content; those must not become the literal "null".
 */
internal object ProviderStreamParser {
    fun openAiDelta(data: String): String? = runCatching {
        val root = JSONObject(data)
        root.optJSONObject("error")?.let { error ->
            throw IOException(error.optString("message", "OpenAI 兼容接口返回错误。"))
        }
        root.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("delta")
            ?.opt("content") as? String
    }.getOrElse { error ->
        if (error is IOException) throw error
        null
    }

    fun geminiDelta(data: String): String? = runCatching {
        val root = JSONObject(data)
        root.optJSONObject("error")?.let { error ->
            throw IllegalStateException(error.optString("message", "Gemini 接口返回错误。"))
        }
        val parts = root.optJSONArray("candidates")
            ?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            ?: return@runCatching null
        buildString {
            for (index in 0 until parts.length()) {
                append(parts.optJSONObject(index)?.opt("text") as? String ?: "")
            }
        }
    }.getOrElse { error ->
        if (error is IllegalStateException) throw error
        null
    }

    fun anthropicDelta(data: String, eventName: String): String? = runCatching {
        val root = JSONObject(data)
        if (eventName == "error" || root.optString("type") == "error") {
            val error = root.optJSONObject("error")
            throw IllegalStateException(error?.optString("message") ?: "Claude 流式响应发生错误。")
        }
        val delta = root.optJSONObject("delta")
        if (eventName == "content_block_delta" || root.optString("type") == "content_block_delta") {
            if (delta?.optString("type") == "text_delta") delta.opt("text") as? String else null
        } else null
    }.getOrElse { error ->
        if (error is IllegalStateException) throw error
        null
    }
}
