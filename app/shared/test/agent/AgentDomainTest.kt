package org.example.relay.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

class AgentDomainTest {

    private val sample = listOf(
        AgentEvent.Token("Hel"),
        AgentEvent.ToolCall(ToolCallId("call-1"), "calculator", """{"expression":"1+1"}"""),
        AgentEvent.ToolResult(ToolCallId("call-1"), "2"),
        AgentEvent.Done("stop"),
        AgentEvent.Error("boom", retryable = true),
    )

    @Test
    fun `every event survives a json roundtrip`() {
        for (event in sample) {
            val text = AgentEventCodec.encode(event)
            assertEquals(event, AgentEventCodec.decode(text), "roundtrip failed for $text")
        }
    }

    @Test
    fun `wire format carries a type discriminator`() {
        val text = AgentEventCodec.encode(AgentEvent.Token("hi"))
        assertTrue(""""type":"token"""" in text, "missing discriminator in $text")
    }

    @Test
    fun `unknown fields are ignored so newer servers stay compatible`() {
        val text = """{"type":"token","text":"hi","futureField":42}"""
        assertEquals(AgentEvent.Token("hi"), AgentEventCodec.decode(text))
    }

    @Test
    fun `unknown event type fails loudly instead of guessing`() {
        assertFailsWith<SerializationException> {
            AgentEventCodec.decode("""{"type":"thinking","delta":"..."}""")
        }
    }

    @Test
    fun `role maps to the openai wire name`() {
        val text = AgentEventCodec.json.encodeToString(
            ChatMessage.serializer(),
            ChatMessage(ChatMessage.Role.Assistant, "hi"),
        )
        assertTrue(""""assistant"""" in text, "missing wire name in $text")
    }

    // 练习 1 的验收：实现 displayLabel() 后本测试转绿
    @Test
    fun `display label covers all five events`() {
        assertEquals(
            listOf("token", "tool_call", "tool_result", "done", "error"),
            sample.map { it.displayLabel() },
        )
    }

    /**
     * classDiscriminator 只是"那个键的名字"，默认值本来就是 "type"。
     * 所以删掉显式那行不会坏；把它改成别的名字才会坏。
     */
    @Test
    fun `discriminator key name defaults to type and is configurable`() {
        val defaultJson = Json { ignoreUnknownKeys = true }
        assertTrue(
            """"type":"token"""" in defaultJson.encodeToString(AgentEvent.serializer(), AgentEvent.Token("hi")),
            "default discriminator should already be `type`",
        )

        val renamedJson = Json {
            classDiscriminator = "kind"
            ignoreUnknownKeys = true
        }
        val renamed = renamedJson.encodeToString(AgentEvent.serializer(), AgentEvent.Token("hi"))
        assertTrue(""""kind":"token"""" in renamed, "renamed discriminator missing in $renamed")

        // 换名字之后，读到老格式（用 type 标记）就找不到子类型了
        assertFailsWith<SerializationException> {
            renamedJson.decodeFromString(AgentEvent.serializer(), """{"type":"token","text":"hi"}""")
        }
    }
}
