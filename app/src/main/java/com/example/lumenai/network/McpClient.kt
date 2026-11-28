package com.example.lumenai.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Job
import java.util.concurrent.CancellationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** Minimal MCP Streamable HTTP client: initialize, tools/list and tools/call. */
class McpClient {
    private val sessions = ConcurrentHashMap<String, String>()
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    suspend fun listTools(endpoint: String, token: String): List<McpTool> = withContext(Dispatchers.IO) {
        require(endpoint.length <= 2048) { "MCP 地址过长。" }
        val base = ProviderEndpoints.validateHttpsBaseUrl(endpoint)
        val session = rpc(base, token, "initialize", JSONObject()
            .put("protocolVersion", "2025-03-26")
            .put("capabilities", JSONObject())
            .put("clientInfo", JSONObject().put("name", "Lumen AI").put("version", "1.4.0")))
        rpc(base, token, "notifications/initialized", JSONObject(), sessionId = session.second, notification = true)
        session.second?.let { sessions[base] = it }
        val result = rpc(base, token, "tools/list", JSONObject(), sessionId = session.second).first
        val tools = result.optJSONArray("tools") ?: JSONArray()
        buildList {
            for (i in 0 until minOf(tools.length(), 100)) {
                val item = tools.optJSONObject(i) ?: continue
                val name = item.optString("name")
                val schema = item.optJSONObject("inputSchema") ?: JSONObject().put("type", "object").put("properties", JSONObject())
                if (Regex("[A-Za-z0-9_.-]{1,80}").matches(name) && schema.toString().length <= 32_000) {
                    add(McpTool(name, item.optString("description").take(1000), schema))
                }
            }
        }
    }

    suspend fun callTool(endpoint: String, token: String, name: String, argumentsJson: String): String = withContext(Dispatchers.IO) {
        require(argumentsJson.length <= 64_000) { "MCP 参数 JSON 过大。" }
        val args = JSONObject(argumentsJson.ifBlank { "{}" })
        val base = ProviderEndpoints.validateHttpsBaseUrl(endpoint)
        val result = rpc(base, token, "tools/call", JSONObject().put("name", name).put("arguments", args), sessionId = sessions[base]).first
        if (result.optBoolean("isError")) throw IOException("MCP 工具返回错误：${result.optJSONArray("content")?.toString()?.take(800).orEmpty()}")
        val content = result.optJSONArray("content") ?: JSONArray()
        buildString {
            for (i in 0 until content.length()) {
                val item = content.optJSONObject(i) ?: continue
                when (item.optString("type")) {
                    "text" -> append(item.optString("text")).append('\n')
                    "image" -> append("[工具返回图片内容]").append('\n')
                    else -> append(item.toString()).append('\n')
                }
            }
            if (isBlank()) append(result.toString(2))
        }.take(100_000)
    }

    private suspend fun rpc(
        endpoint: String,
        token: String,
        method: String,
        params: JSONObject,
        sessionId: String? = null,
        notification: Boolean = false
    ): Pair<JSONObject, String?> {
        val id = requestId.incrementAndGet()
        val body = JSONObject().put("jsonrpc", "2.0").put("method", method).put("params", params)
        if (!notification) body.put("id", id)
        val builder = Request.Builder().url(endpoint)
            .header("Accept", "application/json, text/event-stream")
            .header("Content-Type", "application/json")
            .header("MCP-Protocol-Version", "2025-03-26")
            .post(body.toString().toRequestBody(JSON))
        if (token.isNotBlank()) builder.header("Authorization", "Bearer ${token.trim()}")
        if (!sessionId.isNullOrBlank()) builder.header("Mcp-Session-Id", sessionId)
        val call = http.newCall(builder.build())
        val cancellation = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause is CancellationException) call.cancel()
        }
        try {
            call.execute().use { response ->
                if (!response.isSuccessful && response.code != 202) {
                    val detail = response.body?.string()?.take(1000).orEmpty()
                    throw IOException("MCP HTTP ${response.code}: ${detail.ifBlank { response.message }}")
                }
                val newSession = response.header("Mcp-Session-Id") ?: sessionId
                if (notification || response.code == 202) return JSONObject() to newSession
                val raw = response.body?.string().orEmpty()
                val payload = if (raw.startsWith("data:")) raw.lineSequence().firstOrNull { it.startsWith("data:") }?.removePrefix("data:")?.trim().orEmpty() else raw
                val root = runCatching { JSONObject(payload) }.getOrElse { throw IOException("MCP 返回了无法识别的响应格式。") }
                root.optJSONObject("error")?.let { throw IOException(it.optString("message", "MCP 工具调用失败。")) }
                return (root.optJSONObject("result") ?: JSONObject()) to newSession
            }
        } finally {
            cancellation?.dispose()
        }
    }

    data class McpTool(val name: String, val description: String, val inputSchema: JSONObject)
    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
        val requestId = AtomicInteger(1)
    }
}
