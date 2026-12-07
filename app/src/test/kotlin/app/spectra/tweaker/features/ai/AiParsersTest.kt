// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class AiParsersTest {
    private val tool = AiToolSpec("freeze_app", "Disable an app.", """{"type":"object","properties":{"package":{"type":"string"}},"required":["package"]}""", AiTier.T1_REVERSIBLE)

    private fun expectError(kind: AiErrorKind, block: () -> Unit) {
        try {
            block()
            fail("expected AiException($kind)")
        } catch (e: AiException) {
            assertEquals(kind, e.kind)
        }
    }

    // ---- OpenAI-compatible ----

    @Test fun openAiToolCallReply() {
        val raw = """{"choices":[{"message":{"role":"assistant","content":null,"tool_calls":[
            {"id":"call_9","type":"function","function":{"name":"battery_info","arguments":"{\"x\":1}"}}]}}]}"""
        val r = OpenAiClient.parseReply(raw)
        assertNull(r.text)
        assertEquals(listOf(AiToolCall("call_9", "battery_info", "{\"x\":1}")), r.toolCalls)
    }

    @Test fun openAiTextReplyStripsThinkBlocks() {
        val raw = """{"choices":[{"message":{"content":"<think>plan</think>Hello"}}]}"""
        assertEquals("Hello", OpenAiClient.parseReply(raw).text)
    }

    @Test fun openAiMissingIdsAndArgsAreFilledIn() {
        val raw = """{"choices":[{"message":{"tool_calls":[{"function":{"name":"device_info"}}]}}]}"""
        val c = OpenAiClient.parseReply(raw).toolCalls.single()
        assertEquals("call_0", c.id)
        assertEquals("{}", c.argsJson)
    }

    @Test fun openAiEmptyAndGarbageRepliesAreErrors() {
        expectError(AiErrorKind.EMPTY) { OpenAiClient.parseReply("""{"choices":[]}""") }
        expectError(AiErrorKind.EMPTY) { OpenAiClient.parseReply("""{"choices":[{"message":{"content":"  "}}]}""") }
        expectError(AiErrorKind.OTHER) { OpenAiClient.parseReply("not json") }
    }

    @Test fun openAiBodyCarriesToolsAndToolResults() {
        val history = listOf(
            AiMessage(AiRole.USER, listOf(AiPart.Text("hi"))),
            AiMessage(AiRole.ASSISTANT, listOf(AiPart.ToolCall(AiToolCall("c1", "freeze_app", """{"package":"a.b"}""")))),
            AiMessage(AiRole.TOOL, listOf(AiPart.ToolResult(AiToolResult("c1", "freeze_app", true, "<tool_output untrusted>{}</tool_output>")))),
        )
        val body = OpenAiClient.buildBody("m", "sys", history, listOf(tool))
        assertEquals(2048, body.get("max_tokens").asInt)
        assertEquals("auto", body.get("tool_choice").asString)
        assertEquals(1, body.getAsJsonArray("tools").size())
        val msgs = body.getAsJsonArray("messages")
        assertEquals("system", msgs[0].asJsonObject.get("role").asString)
        val assistant = msgs[2].asJsonObject
        assertTrue(assistant.get("content").isJsonNull)
        assertEquals("c1", assistant.getAsJsonArray("tool_calls")[0].asJsonObject.get("id").asString)
        val toolMsg = msgs[3].asJsonObject
        assertEquals("tool", toolMsg.get("role").asString)
        assertEquals("c1", toolMsg.get("tool_call_id").asString)
    }

    @Test fun openAiBodyWithoutToolsHasNoToolFields() {
        val body = OpenAiClient.buildBody("m", "sys", listOf(AiMessage(AiRole.USER, listOf(AiPart.Text("hi")))), emptyList())
        assertEquals(2048, body.get("max_tokens").asInt)
        assertFalse(body.has("tools"))
        assertFalse(body.has("tool_choice"))
    }

    @Test fun openAiImagesGoOutAsDataUrls() {
        val history = listOf(AiMessage(AiRole.USER, listOf(AiPart.Text("look"), AiPart.Image("image/jpeg", "QUJD"))))
        val content = OpenAiClient.buildBody("m", "s", history, emptyList()).getAsJsonArray("messages")[1].asJsonObject.getAsJsonArray("content")
        assertEquals("text", content[0].asJsonObject.get("type").asString)
        assertEquals("data:image/jpeg;base64,QUJD", content[1].asJsonObject.getAsJsonObject("image_url").get("url").asString)
    }

    @Test fun openAiUrlsAndModelList() {
        assertEquals("https://api.groq.com/openai/v1/chat/completions", OpenAiClient.chatUrl("https://api.groq.com/openai/v1/"))
        assertEquals("https://x.y/v1/chat/completions", OpenAiClient.chatUrl("https://x.y/v1/chat/completions"))
        assertEquals("https://x.y/v1/models", OpenAiClient.modelsUrl("https://x.y/v1/chat/completions"))
        assertEquals(listOf("a", "b"), OpenAiClient.parseModels("""{"data":[{"id":"b"},{"id":"a"}]}""").map { it.id })
        assertNull(OpenAiClient.parseModels("""{"data":[{"id":"a"}]}""").single().supportsTools)
        expectError(AiErrorKind.OTHER) { OpenAiClient.parseModels("<html>") }
    }

    @Test fun openRouterModelsParseCapabilitiesAndPricing() {
        val raw = """{"data":[
            {"id":"openai/gpt-4o-mini","name":"GPT-4o mini","context_length":128000,"pricing":{"prompt":"0.00000015","completion":"0.0000006"},"supported_parameters":["tools","temperature"]},
            {"id":"meta-llama/llama-3.2-3b:free","name":"Llama 3.2 3B Free","context_length":131072,"pricing":{"prompt":"0","completion":"0"},"supported_parameters":["temperature"]},
            {"id":"qwen/qwen-free-zero","name":"Qwen Zero","pricing":{"prompt":"0","completion":"0"},"supported_parameters":["tools"]},
            {"id":"openai/gpt-4o-realtime-preview","name":"Realtime"},
            {"id":"perplexity/sonar-search","name":"Search"}
        ]}"""
        val models = OpenAiClient.parseModels(raw, openRouter = true)
        assertEquals(listOf("meta-llama/llama-3.2-3b:free", "openai/gpt-4o-mini", "qwen/qwen-free-zero"), models.map { it.id })

        val freeChat = models[0]
        assertEquals("Llama 3.2 3B Free", freeChat.name)
        assertEquals(false, freeChat.supportsTools)
        assertTrue(freeChat.isFree)
        assertEquals(131072, freeChat.contextLength)

        val gpt = models[1]
        assertEquals(true, gpt.supportsTools)
        assertFalse(gpt.isFree)
        assertEquals(128000, gpt.contextLength)
        assertEquals(0.15, gpt.promptPricePerMillion!!, 0.0001)

        val zero = models[2]
        assertEquals(true, zero.supportsTools)
        assertTrue(zero.isFree)
    }

    // ---- Gemini ----

    @Test fun geminiFunctionCallReplyKeepsRawParts() {
        val raw = """{"candidates":[{"content":{"parts":[
            {"text":"checking","thoughtSignature":"SIG"},
            {"functionCall":{"name":"battery_info","args":{"a":1}},"thoughtSignature":"SIG2"}]}}]}"""
        val r = GeminiClient.parseReply(raw)
        assertEquals("checking", r.text)
        assertEquals("battery_info", r.toolCalls.single().name)
        assertEquals("""{"a":1}""", r.toolCalls.single().argsJson)
        assertTrue(r.rawParts!!.contains("SIG2"))
    }

    @Test fun geminiThoughtPartsAreHidden() {
        val raw = """{"candidates":[{"content":{"parts":[{"text":"secret reasoning","thought":true},{"text":"Answer"}]}}]}"""
        assertEquals("Answer", GeminiClient.parseReply(raw).text)
    }

    @Test fun geminiBlockedAndEmptyReplies() {
        expectError(AiErrorKind.BLOCKED) { GeminiClient.parseReply("""{"promptFeedback":{"blockReason":"SAFETY"}}""") }
        expectError(AiErrorKind.BLOCKED) { GeminiClient.parseReply("""{"candidates":[{"finishReason":"SAFETY"}]}""") }
        expectError(AiErrorKind.EMPTY) { GeminiClient.parseReply("""{"candidates":[{"content":{"parts":[]}}]}""") }
        expectError(AiErrorKind.OTHER) { GeminiClient.parseReply("oops") }
    }

    @Test fun geminiBodyReplaysRawPartsVerbatimAndAnswersFunctionCalls() {
        val rawParts = """[{"functionCall":{"name":"freeze_app","args":{"package":"a.b"}},"thoughtSignature":"SIG"}]"""
        val history = listOf(
            AiMessage(AiRole.USER, listOf(AiPart.Text("freeze it"))),
            AiMessage(AiRole.ASSISTANT, listOf(AiPart.Raw(rawParts), AiPart.ToolCall(AiToolCall("call_0", "freeze_app", """{"package":"a.b"}""")))),
            AiMessage(AiRole.TOOL, listOf(AiPart.ToolResult(AiToolResult("call_0", "freeze_app", true, "<tool_output untrusted>{}</tool_output>")))),
            AiMessage(AiRole.USER, listOf(AiPart.Text("shot"), AiPart.Image("image/jpeg", "QUJD"))),
        )
        val body = GeminiClient.buildBody("sys", history, listOf(tool))
        val contents = body.getAsJsonArray("contents")
        assertEquals("model", contents[1].asJsonObject.get("role").asString)
        assertEquals("SIG", contents[1].asJsonObject.getAsJsonArray("parts")[0].asJsonObject.get("thoughtSignature").asString)
        val fr = contents[2].asJsonObject.getAsJsonArray("parts")[0].asJsonObject.getAsJsonObject("functionResponse")
        assertEquals("freeze_app", fr.get("name").asString)
        assertEquals("QUJD", contents[3].asJsonObject.getAsJsonArray("parts")[1].asJsonObject.getAsJsonObject("inlineData").get("data").asString)
        assertEquals("sys", body.getAsJsonObject("systemInstruction").getAsJsonArray("parts")[0].asJsonObject.get("text").asString)
        assertEquals(1, body.getAsJsonArray("tools")[0].asJsonObject.getAsJsonArray("functionDeclarations").size())
    }

    @Test fun geminiKeyNeverInUrl() {
        val url = GeminiClient.url("gemini-test")
        assertEquals("https://generativelanguage.googleapis.com/v1beta/models/gemini-test:generateContent", url)
        assertFalse(url.contains("key="))
    }

    // ---- shared error mapping ----

    @Test fun httpStatusMapping() {
        assertEquals(AiErrorKind.AUTH, AiErrors.fromHttp(401, null).kind)
        assertEquals(AiErrorKind.AUTH, AiErrors.fromHttp(403, "x").kind)
        val credits = AiErrors.fromHttp(402, """{"error":{"message":"This request requires more credits, or fewer max_tokens."}}""")
        assertEquals(AiErrorKind.CREDITS, credits.kind)
        assertEquals("Your provider credit is too low for this model. Top up, or pick a cheaper or free model.", credits.message)
        assertEquals(AiErrorKind.RATE_LIMIT, AiErrors.fromHttp(429, null).kind)
        assertEquals(AiErrorKind.SERVER, AiErrors.fromHttp(503, null).kind)
        assertEquals(AiErrorKind.OTHER, AiErrors.fromHttp(400, "bad"). kind)
    }

    @Test fun openRouterNoToolEndpoint404IsNoTools() {
        val body = """{"error":{"message":"No endpoints found that support tool use. Try disabling \"device_info\".","code":404}}"""
        val e = AiErrors.fromHttp(404, body)
        assertEquals(AiErrorKind.NO_TOOLS, e.kind)
        assertFalse(e.message!!.contains("{"))
        assertEquals(
            AiErrorKind.NO_TOOLS,
            AiErrors.fromHttp(404, """{"error":{"message":"No endpoints found that can handle the requested parameters.","code":404}}""").kind,
        )
        assertEquals(
            AiErrorKind.NO_TOOLS,
            AiErrors.fromHttp(404, """{"error":{"message":"require_parameters not met"}}""").kind,
        )
        assertEquals(AiErrorKind.MODEL_NOT_FOUND, AiErrors.fromHttp(404, """{"error":{"message":"model x not found"}}""").kind)
    }

    @Test fun providerMessageStripsJson() {
        assertEquals("Bad request", AiErrors.providerMessage("""{"error":{"message":"Bad   request"}}"""))
        assertEquals("plain text", AiErrors.providerMessage("plain text"))
        assertFalse(AiErrors.fromHttp(400, """{"error":{"message":"nope"}}""").message!!.contains("{"))
    }

    @Test fun openRouterBodyRequiresToolCapableProviders() {
        val hi = listOf(AiMessage(AiRole.USER, listOf(AiPart.Text("hi"))))
        assertTrue(OpenAiClient.buildBody("m", "s", hi, listOf(tool), openRouter = true)
            .getAsJsonObject("provider").get("require_parameters").asBoolean)
        assertFalse(OpenAiClient.buildBody("m", "s", hi, listOf(tool)).has("provider"))
        assertFalse(OpenAiClient.buildBody("m", "s", hi, emptyList(), openRouter = true).has("provider"))
    }

    @Test fun scrubRemovesSecretsFromErrorText() {
        assertEquals("key *** failed", AiErrors.scrub("key sk-123 failed", listOf("sk-123", "")))
        assertTrue(JsonParser.parseString("{}").isJsonObject)
    }
}
