package org.example.relay.server.llm

import kotlinx.coroutines.delay
import org.example.relay.agent.AgentEvent
import org.example.relay.agent.ToolCallId
import org.example.relay.server.debug.DebugTrace

/**
 * The seam between the agent loop and a model provider.
 *
 * Phase 2 deliberately uses a callback, not Flow: it is the simplest thing that
 * streams. Phase 3 rewrites this same interface in terms of `Flow<AgentEvent>`,
 * and the diff between the two versions is the whole point of that phase.
 *
 * `onEvent` is a suspend function so a caller can await the network write
 * without blocking the event loop thread.
 */
interface LlmClient {
    suspend fun stream(history: List<String>, onEvent: suspend (AgentEvent) -> Unit)
}

/**
 * Deterministic stand-in for a real model: no network, fixed timing, so every
 * test in this phase stays offline and reproducible.
 */
class FakeLlm(
    private val chunkDelayMillis: Long = 100,
    private val toolCallAfterWords: Int? = null,
) : LlmClient {

    override suspend fun stream(history: List<String>, onEvent: suspend (AgentEvent) -> Unit) {
        DebugTrace.trace("L1 stream enter", "history=$history")
        REPLY.split(' ').forEachIndexed { index, word ->
            val text = if (index == 0) word else " $word"
            DebugTrace.trace("L2 before emit", "index=$index text=\"$text\"")
            onEvent(AgentEvent.Token(text))
            DebugTrace.trace("L3 after emit", "index=$index")

            DebugTrace.trace("L4 before delay", "index=$index sleeping=${chunkDelayMillis}ms")
            delay(chunkDelayMillis)
            DebugTrace.trace("L5 after delay", "index=$index")

            if (toolCallAfterWords != null && index == toolCallAfterWords - 1) {
                DebugTrace.trace("L6 tool call branch", "index=$index")
                onEvent(
                    AgentEvent.ToolCall(
                        id = ToolCallId("fake-call-1"),
                        name = "calculator",
                        argumentsJson = """{"expression":"2+2"}""",
                    )
                )
                delay(chunkDelayMillis)
            }
        }
        DebugTrace.trace("L7 stream done")
        onEvent(AgentEvent.Done(finishReason = "stop"))
    }

    private companion object {
        const val REPLY = "Let me check that for you"
    }
}
