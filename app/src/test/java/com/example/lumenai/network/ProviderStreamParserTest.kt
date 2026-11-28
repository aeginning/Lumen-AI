package com.example.lumenai.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProviderStreamParserTest {
    @Test
    fun ignoresOpenAiNullContentDeltas() {
        assertNull(ProviderStreamParser.openAiDelta("""{"choices":[{"delta":{"role":"assistant","content":null}}]}"""))
    }

    @Test
    fun extractsOpenAiTextDelta() {
        assertEquals("你好", ProviderStreamParser.openAiDelta("""{"choices":[{"delta":{"content":"你好"}}]}"""))
    }

    @Test
    fun ignoresGeminiNullTextParts() {
        assertEquals("你好", ProviderStreamParser.geminiDelta("""{"candidates":[{"content":{"parts":[{"text":null},{"text":"你好"}]}}]}"""))
    }

    @Test
    fun ignoresAnthropicNullTextDelta() {
        assertNull(ProviderStreamParser.anthropicDelta("""{"type":"content_block_delta","delta":{"type":"text_delta","text":null}}""","content_block_delta"))
    }
}
