package com.example.lumenai.network

import android.content.ContentResolver
import android.net.Uri
import android.util.Base64
import com.example.lumenai.data.ChatMessage
import com.example.lumenai.data.ProviderConfig
import com.example.lumenai.data.ProviderProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Job
import java.util.concurrent.CancellationException
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Native streaming adapters for OpenAI-compatible, Gemini and Claude APIs. */
class ProviderClient(private val contentResolver: ContentResolver) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.SECONDS)
        .build()

    /** Uses each provider's model-list endpoint as a lightweight credential/connectivity check. */
    suspend fun discoverModels(provider: ProviderConfig): List<String> = withContext(Dispatchers.IO) {
        val protocol = ProviderProtocol.fromId(provider.protocol)
        val base = ProviderEndpoints.validateHttpsBaseUrl(provider.baseUrl)
        val request = when (protocol) {
            ProviderProtocol.OPENAI -> Request.Builder().url(if (base.endsWith("/models")) base else "$base/models")
                .header("Accept", "application/json")
                .apply { if (provider.apiKey.isNotBlank()) header("Authorization", "Bearer ${provider.apiKey.trim()}") }
                .get().build()
            ProviderProtocol.GEMINI -> Request.Builder()
                .url("$base/models?key=${java.net.URLEncoder.encode(provider.apiKey.trim(), "UTF-8")}")
                .header("Accept", "application/json").get().build()
            ProviderProtocol.ANTHROPIC -> Request.Builder()
                .url(if (base.endsWith("/v1")) "$base/models" else "$base/v1/models")
                .header("Accept", "application/json").header("x-api-key", provider.apiKey.trim())
                .header("anthropic-version", ANTHROPIC_VERSION).get().build()
        }
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val detail = response.body?.string()?.take(900).orEmpty()
                throw IOException("连接测试失败 HTTP ${response.code}: ${detail.ifBlank { response.message }}")
            }
            val root = JSONObject(response.body?.string() ?: "{}")
            val array = root.optJSONArray("data") ?: root.optJSONArray("models")
            buildList {
                for (i in 0 until minOf(array?.length() ?: 0, 200)) {
                    val item = array?.optJSONObject(i) ?: continue
                    val id = item.optString("id").ifBlank { item.optString("name").removePrefix("models/") }
                    if (id.isNotBlank()) add(id)
                }
            }.distinct().sorted()
        }
    }

    suspend fun streamChat(
        provider: ProviderConfig,
        history: List<ChatMessage>,
        onDelta: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val protocol = ProviderProtocol.fromId(provider.protocol)
        val request = when (protocol) {
            ProviderProtocol.OPENAI -> openAiRequest(provider, history)
            ProviderProtocol.GEMINI -> geminiRequest(provider, history)
            ProviderProtocol.ANTHROPIC -> anthropicRequest(provider, history)
        }
        val call = http.newCall(request)
        val cancellation = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause is CancellationException) call.cancel()
        }
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val detail = response.body?.string()?.take(1600).orEmpty()
                    throw IOException("HTTP ${response.code}: ${detail.ifBlank { response.message }}")
                }
                val source = response.body?.source() ?: throw IOException("服务器没有返回响应内容。")
                var eventName = ""
                while (!source.exhausted()) {
                    val line = source.readUtf8Line() ?: break
                    when {
                        line.startsWith("event:") -> eventName = line.removePrefix("event:").trim()
                        line.startsWith("data:") -> {
                            val data = line.removePrefix("data:").trim()
                            if (data.isBlank() || data == "[DONE]") continue
                            val delta = when (protocol) {
                                ProviderProtocol.OPENAI -> parseOpenAiDelta(data)
                                ProviderProtocol.GEMINI -> parseGeminiDelta(data)
                                ProviderProtocol.ANTHROPIC -> parseAnthropicDelta(data, eventName)
                            }
                            if (!delta.isNullOrEmpty()) onDelta(delta)
                            eventName = ""
                        }
                    }
                }
            }
        } finally {
            cancellation?.dispose()
        }
    }

    private fun openAiRequest(provider: ProviderConfig, history: List<ChatMessage>): Request {
        val messages = JSONArray().apply {
            history.filter { it.role in setOf("system", "user", "assistant") }.forEach { message ->
                val image = message.imageUri?.let { readImage(it, message.imageMimeType) }
                val text = composeMessageText(message)
                val content: Any = if (image == null) text else JSONArray().apply {
                    if (text.isNotBlank()) put(JSONObject().put("type", "text").put("text", text))
                    put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:${image.mimeType};base64,${image.base64}")))
                }
                put(JSONObject().put("role", message.role).put("content", content))
            }
        }
        val payload = JSONObject().put("model", provider.model).put("messages", messages).put("stream", true)
        val builder = Request.Builder()
            .url(ProviderEndpoints.toChatCompletionsUrl(provider.baseUrl))
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
        if (provider.apiKey.isNotBlank()) builder.header("Authorization", "Bearer ${provider.apiKey.trim()}")
        return builder.build()
    }

    private fun geminiRequest(provider: ProviderConfig, history: List<ChatMessage>): Request {
        val systemText = history.filter { it.role == "system" }.joinToString("\n\n") { composeMessageText(it) }
        val contents = JSONArray().apply {
            history.filter { it.role == "user" || it.role == "assistant" }.forEach { message ->
                val parts = JSONArray()
                val text = composeMessageText(message)
                if (text.isNotBlank()) parts.put(JSONObject().put("text", text))
                message.imageUri?.let { uri ->
                    val image = readImage(uri, message.imageMimeType)
                    parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", image.mimeType).put("data", image.base64)))
                }
                put(JSONObject().put("role", if (message.role == "assistant") "model" else "user").put("parts", parts))
            }
        }
        val payload = JSONObject().put("contents", contents)
        if (systemText.isNotBlank()) payload.put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemText))))
        val url = ProviderEndpoints.toGeminiStreamUrl(provider.baseUrl, provider.model)
        return Request.Builder()
            .url(url)
            .header("Accept", "text/event-stream")
            .header("x-goog-api-key", provider.apiKey.trim())
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
    }

    private fun anthropicRequest(provider: ProviderConfig, history: List<ChatMessage>): Request {
        val systemText = history.filter { it.role == "system" }.joinToString("\n\n") { composeMessageText(it) }
        val messages = JSONArray().apply {
            history.filter { it.role == "user" || it.role == "assistant" }.forEach { message ->
                val image = message.imageUri?.let { readImage(it, message.imageMimeType) }
                val text = composeMessageText(message)
                val content: Any = if (image == null) text else JSONArray().apply {
                    if (text.isNotBlank()) put(JSONObject().put("type", "text").put("text", text))
                    put(JSONObject().put("type", "image").put("source", JSONObject()
                        .put("type", "base64").put("media_type", image.mimeType).put("data", image.base64)))
                }
                put(JSONObject().put("role", message.role).put("content", content))
            }
        }
        val payload = JSONObject()
            .put("model", provider.model)
            .put("max_tokens", 4096)
            .put("stream", true)
            .put("messages", messages)
        if (systemText.isNotBlank()) payload.put("system", systemText)
        return Request.Builder()
            .url(ProviderEndpoints.toAnthropicMessagesUrl(provider.baseUrl))
            .header("Accept", "text/event-stream")
            .header("x-api-key", provider.apiKey.trim())
            .header("anthropic-version", ANTHROPIC_VERSION)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
    }

    private fun composeMessageText(message: ChatMessage): String = buildString {
        if (message.content.isNotBlank()) append(message.content)
        if (!message.attachmentText.isNullOrBlank()) {
            if (isNotEmpty()) append("\n\n")
            append("[附件：${message.attachmentName ?: "文本文件"}]\n")
            append(message.attachmentText.take(MAX_TEXT_ATTACHMENT_CHARS))
        }
    }

    private fun readImage(uriString: String, fallbackMimeType: String?): ImagePayload {
        val uri = Uri.parse(uriString)
        val input = contentResolver.openInputStream(uri) ?: throw IOException("无法读取所选图片，请重新选择。")
        val output = ByteArrayOutputStream()
        input.use { stream ->
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                if (total > MAX_IMAGE_BYTES) throw IOException("图片超过 8 MB，请选择较小的图片。")
                output.write(buffer, 0, count)
            }
        }
        val bytes = output.toByteArray()
        val mime = contentResolver.getType(uri)?.takeIf { it.startsWith("image/") }
            ?: fallbackMimeType?.takeIf { it.startsWith("image/") }
            ?: "image/jpeg"
        require(mime in SUPPORTED_IMAGE_TYPES) { "图片格式 $mime 暂不支持，请选择 JPEG、PNG、GIF 或 WebP。" }
        return ImagePayload(mime, Base64.encodeToString(bytes, Base64.NO_WRAP))
    }

    private fun parseOpenAiDelta(data: String): String? = runCatching {
        val root = JSONObject(data)
        root.optJSONObject("error")?.let { error -> throw IOException(error.optString("message", "OpenAI 兼容接口返回错误。")) }
        root.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("delta")
            ?.opt("content") as? String
    }.getOrElse { exception -> if (exception is IOException) throw exception else null }

    private fun parseGeminiDelta(data: String): String? = runCatching {
        val root = JSONObject(data)
        root.optJSONObject("error")?.let { error -> throw IOException(error.optString("message", "Gemini 接口返回错误。")) }
        val parts = root.optJSONArray("candidates")
            ?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: return@runCatching null
        buildString {
            for (i in 0 until parts.length()) {
                append(parts.optJSONObject(i)?.opt("text") as? String ?: "")
            }
        }
    }.getOrElse { exception -> if (exception is IOException) throw exception else null }

    private fun parseAnthropicDelta(data: String, eventName: String): String? = runCatching {
        val root = JSONObject(data)
        if (eventName == "error" || root.optString("type") == "error") {
            val error = root.optJSONObject("error")
            throw IOException(error?.optString("message") ?: "Claude 流式响应发生错误。")
        }
        val delta = root.optJSONObject("delta")
        if (eventName == "content_block_delta" || root.optString("type") == "content_block_delta") {
            if (delta?.optString("type") == "text_delta") delta.opt("text") as? String else null
        } else null
    }.getOrElse { exception ->
        if (exception is IOException) throw exception else null
    }

    private data class ImagePayload(val mimeType: String, val base64: String)

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        const val ANTHROPIC_VERSION = "2023-06-01"
        const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
        const val MAX_TEXT_ATTACHMENT_CHARS = 200_000
        val SUPPORTED_IMAGE_TYPES = setOf("image/jpeg", "image/png", "image/gif", "image/webp")
    }
}
