package org.example.relay.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Phase 1 观测用的 JVM-only 测试。
 *
 * 为什么单独建这个模块：Amper 的测试调试器有个硬性条件 —— 只有当参与测试的
 * 模块**全部只含 JVM/Android 平台**时，IDE 才会在右键菜单里给出 Debug。
 * `shared` 带 iosArm64/iosSimulatorArm64，所以那边的测试配置没有 Debug 选项。
 *
 * 这个模块是 `jvm/lib`，没有任何原生平台，因此可以在 IDE 里直接打断点。
 * iOS 相关的验证从 Phase 8 开始再做。
 */
class CodecDebugProbeTest {

    private val sample = listOf(
        AgentEvent.Token("Hel"),
        AgentEvent.ToolCall(ToolCallId("call-1"), "calculator", """{"expression":"1+1"}"""),
        AgentEvent.ToolResult(ToolCallId("call-1"), "2"),
        AgentEvent.Done("stop"),
        AgentEvent.Error("boom", retryable = true),
    )

    /** 断点建议：第 40 行（encode 返回处）看 JSON，第 45 行（decode 后）看还原出的类型。 */
    @Test
    fun `roundtrip every event and show the wire format`() {
        for (event in sample) {
            val text = AgentEventCodec.encode(event)
            val restored = AgentEventCodec.decode(text)
            println("$event\n  -> $text\n  -> restored=$restored (${restored::class.simpleName})")
            assertEquals(event, restored)
        }
    }

    /** 断点建议：打到 AgentEventCodec.kt:20 里，用 F7 看 type 如何被读取并分派。 */
    @Test
    fun `unknown event type fails loudly`() {
        val bad = """{"type":"thinking","delta":"..."}"""
        val error = runCatching { AgentEventCodec.decode(bad) }.exceptionOrNull()
        println("decoding $bad threw ${error?.let { it::class.qualifiedName }}: ${error?.message?.take(160)}")
        assertTrue(error != null, "an unknown discriminator must not decode silently")
    }

    /** 断点建议：在 60 行的条件断点 `event is AgentEvent.ToolCall` 上看 value class 的显示形态。 */
    @Test
    fun `value class shows up as a bare value in the debugger`() {
        val call = sample.filterIsInstance<AgentEvent.ToolCall>().single()
        val id = call.id
        println("ToolCallId runtime class = ${id::class.qualifiedName}, value = ${id.value}")
        assertEquals("call-1", id.value)
    }
}
