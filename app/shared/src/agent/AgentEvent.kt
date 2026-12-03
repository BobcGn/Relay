package org.example.relay.agent

import kotlin.jvm.JvmInline
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Identifier for one tool invocation. A value class: no allocation on the JVM,
 * but it cannot be confused with any other String parameter at compile time.
 */
@Serializable
@JvmInline
value class ToolCallId(val value: String)

/**
 * Everything the server can push down the SSE stream, in one closed hierarchy.
 * Adding a new subtype makes every exhaustive `when` over it fail to compile —
 * that is the point, not a nuisance.
 */
@Serializable
sealed interface AgentEvent {

    @Serializable
    @SerialName("token")
    data class Token(val text: String) : AgentEvent

    @Serializable
    @SerialName("tool_call")
    data class ToolCall(
        val id: ToolCallId,
        val name: String,
        val argumentsJson: String,
    ) : AgentEvent

    @Serializable
    @SerialName("tool_result")
    data class ToolResult(
        val id: ToolCallId,
        val output: String,
        val isError: Boolean = false,
    ) : AgentEvent

    @Serializable
    @SerialName("done")
    data class Done(val finishReason: String? = null) : AgentEvent

    @Serializable
    @SerialName("error")
    data class Error(
        val message: String,
        val retryable: Boolean = false,
    ) : AgentEvent
}
