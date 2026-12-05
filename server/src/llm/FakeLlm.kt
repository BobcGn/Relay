package org.example.relay.server.llm

import kotlinx.coroutines.delay
import org.example.relay.agent.AgentEvent
import org.example.relay.agent.ToolCallId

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
        REPLY.split(' ').forEachIndexed { index, word ->
            val text = if (index == 0) word else " $word"
            onEvent(AgentEvent.Token(text))
            delay(chunkDelayMillis)

            if (toolCallAfterWords != null && index == toolCallAfterWords - 1) {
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
        onEvent(AgentEvent.Done(finishReason = "stop"))
    }

    private companion object {
        const val REPLY = "Let me check that for you"
    }
}
