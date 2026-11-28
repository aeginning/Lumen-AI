package com.example.lumenai.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit
import org.json.JSONObject

/** Optional web search provider. Results are treated as untrusted prompt context. */
class BraveSearchClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun search(query: String, apiKey: String): List<SearchResult> = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "请先在设置中填写 Brave Search API Key。" }
        val normalizedQuery = query.trim().take(600).split(Regex("\\s+")).take(75).joinToString(" ")
        val url = "https://api.search.brave.com/res/v1/web/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", normalizedQuery)
            .addQueryParameter("count", "6")
            .addQueryParameter("safesearch", "strict")
            .addQueryParameter("search_lang", "zh-hans")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("X-Subscription-Token", apiKey.trim())
            .get()
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val detail = response.body?.string()?.take(900).orEmpty()
                throw IOException("网页搜索 HTTP ${response.code}: ${detail.ifBlank { response.message }}")
            }
            val root = JSONObject(response.body?.string() ?: "{}")
            val results = root.optJSONObject("web")?.optJSONArray("results")
            buildList {
                for (i in 0 until minOf(results?.length() ?: 0, 6)) {
                    val item = results?.optJSONObject(i) ?: continue
                    val target = item.optString("url")
                    val title = item.optString("title")
                    val description = item.optString("description")
                    if (title.isNotBlank() && target.startsWith("https://")) {
                        add(SearchResult(title, target, description.take(900)))
                    }
                }
            }
        }
    }

    data class SearchResult(val title: String, val url: String, val description: String)
}
