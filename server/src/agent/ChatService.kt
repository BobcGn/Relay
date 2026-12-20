package org.example.relay.server.agent

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import org.example.relay.agent.AgentEvent
import org.example.relay.agent.ChatRequest
import org.example.relay.server.debug.DebugTrace
import org.example.relay.server.llm.LlmClient

/**
 * The agent loop skeleton. Phase 3 gives it a real `Flow<AgentEvent>` seam and
 * a step counter; Phase 4 will execute tool calls and feed their results back.
 *
 * Error handling is part of the flow contract:
 *  - an exception from the model becomes a terminal `AgentEvent.Error`
 *  - cancellation is NOT turned into an Error event; it is rethrown so the
 *    caller's `finally` / `onCompletion` still run
 */
class ChatService(
    private val llm: LlmClient,
    private val maxSteps: Int = 8,
    private val onClosed: () -> Unit = {},
) {

    fun chat(request: ChatRequest): Flow<AgentEvent> = flow {
        val history = request.messages.map { "${it.role}: ${it.content}" }.toMutableList()
        var step = 0

        try {
            while (step < maxSteps) {
                step++
                DebugTrace.trace("C1 step start", "step=$step history=$history")

                var sawToolCall = false
                llm.stream(history).collect { event ->
                    if (event is AgentEvent.ToolCall) sawToolCall = true
                    emit(event)
                }

                DebugTrace.trace("C2 step end", "step=$step sawToolCall=$sawToolCall")
                if (!sawToolCall) break

                // Phase 4: execute the tool, append its ToolResult to history and
                // loop again. For now stop after one tool round.
                break
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            emit(
                AgentEvent.Error(
                    message = e.message ?: e::class.simpleName ?: "unknown error",
                    retryable = e !is IllegalArgumentException,
                )
            )
        } finally {
            onClosed()
        }
    }
}
