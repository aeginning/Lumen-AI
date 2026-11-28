package com.example.lumenai.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ProviderEndpointsTest {
    @Test
    fun appendsChatCompletionsPathToBaseUrl() {
        assertEquals(
            "https://api.example.com/v1/chat/completions",
            ProviderEndpoints.toChatCompletionsUrl("https://api.example.com/v1/")
        )
    }

    @Test
    fun doesNotDuplicateExistingOpenAiEndpoint() {
        assertEquals(
            "https://api.example.com/v1/chat/completions",
            ProviderEndpoints.toChatCompletionsUrl("https://api.example.com/v1/chat/completions")
        )
    }

    @Test
    fun rejectsPlainHttpEndpoint() {
        assertThrows(IllegalArgumentException::class.java) {
            ProviderEndpoints.toChatCompletionsUrl("http://api.example.com/v1")
        }
    }

    @Test
    fun rejectsCredentialsEmbeddedInUrl() {
        assertThrows(IllegalArgumentException::class.java) {
            ProviderEndpoints.toChatCompletionsUrl("https://user:pass@api.example.com/v1")
        }
    }

    @Test
    fun buildsGeminiSseEndpoint() {
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:streamGenerateContent?alt=sse",
            ProviderEndpoints.toGeminiStreamUrl("https://generativelanguage.googleapis.com/v1beta", "gemini-2.5-flash")
        )
    }

    @Test
    fun rejectsBaseUrlWithQueryOrFragment() {
        assertThrows(IllegalArgumentException::class.java) {
            ProviderEndpoints.toChatCompletionsUrl("https://api.example.com/v1?token=do-not-put-secrets-here")
        }
        assertThrows(IllegalArgumentException::class.java) {
            ProviderEndpoints.toChatCompletionsUrl("https://api.example.com/v1#fragment")
        }
    }

    @Test
    fun buildsClaudeMessagesEndpoint() {
        assertEquals(
            "https://api.anthropic.com/v1/messages",
            ProviderEndpoints.toAnthropicMessagesUrl("https://api.anthropic.com/v1/")
        )
    }
    @Test
    fun acceptsOnlyHttpsBaseUrlsWithoutCredentialsOrQuery() {
        assertEquals("https://example.com/v1", ProviderEndpoints.validateHttpsBaseUrl(" https://example.com/v1/ "))
        assertThrows(IllegalArgumentException::class.java) { ProviderEndpoints.validateHttpsBaseUrl("http://example.com/v1") }
        assertThrows(IllegalArgumentException::class.java) { ProviderEndpoints.validateHttpsBaseUrl("https://u:p@example.com/v1") }
        assertThrows(IllegalArgumentException::class.java) { ProviderEndpoints.validateHttpsBaseUrl("https://example.com/v1?key=x") }
    }

    @Test
    fun preservesExistingAnthropicMessagesPath() {
        assertEquals("https://example.com/v1/messages", ProviderEndpoints.toAnthropicMessagesUrl("https://example.com/v1/messages/"))
    }

}
