package org.example.relay.server.llm

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.example.relay.agent.AgentEvent
import org.example.relay.agent.ToolCallId
import org.example.relay.server.debug.DebugTrace

/**
 * The seam between the agent loop and a model provider.
 *
 * Phase 3 rewrote this from a callback (`suspend (AgentEvent) -> Unit`) to a
 * `Flow<AgentEvent>`. The differences that matter:
 *  - a Flow is cold: nothing runs until someone collects it, and each collect
 *    runs the whole production again
 *  - cancellation and exception handling travel with the Flow (`catch`,
 *    `onCompletion`), instead of being the caller's problem
 *  - operators (`take`, `map`, `buffer`) can be composed around it
 */
interface LlmClient {
    fun stream(history: List<String>): Flow<AgentEvent>
}

/**
 * Deterministic stand-in for a real model: no network, fixed timing, so every
 * test in this phase stays offline and reproducible.
 */
class FakeLlm(
    private val chunkDelayMillis: Long = 100,
    private val toolCallAfterWords: Int? = null,
) : LlmClient {

    override fun stream(history: List<String>): Flow<AgentEvent> = flow {
        DebugTrace.trace("L1 stream enter", "history=$history")
        REPLY.split(' ').forEachIndexed { index, word ->
            val text = if (index == 0) word else " $word"
            DebugTrace.trace("L2 before emit", "index=$index text=\"$text\"")
            emit(AgentEvent.Token(text))
            DebugTrace.trace("L3 after emit", "index=$index")

            DebugTrace.trace("L4 before delay", "index=$index sleeping=${chunkDelayMillis}ms")
            delay(chunkDelayMillis)
            DebugTrace.trace("L5 after delay", "index=$index")

            if (toolCallAfterWords != null && index == toolCallAfterWords - 1) {
                DebugTrace.trace("L6 tool call branch", "index=$index")
                emit(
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
        emit(AgentEvent.Done(finishReason = "stop"))
    }

    private companion object {
        const val REPLY = "Let me check that for you"
    }
}
