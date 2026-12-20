package org.example.relay.server.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import org.example.relay.agent.AgentEvent
import org.example.relay.agent.ChatMessage
import org.example.relay.agent.ChatRequest
import org.example.relay.server.llm.FakeLlm
import org.example.relay.server.llm.LlmClient

class ChatServiceTest {

    private val request = ChatRequest(
        messages = listOf(ChatMessage(ChatMessage.Role.User, "hi")),
        maxSteps = 4,
    )

    private class FailingLlm(private val error: Throwable) : LlmClient {
        override fun stream(history: List<String>): Flow<AgentEvent> = flow {
            emit(AgentEvent.Token("partial"))
            throw error
        }
    }

    @Test
    fun `normal flow emits tokens then done`() = runTest {
        val service = ChatService(FakeLlm(chunkDelayMillis = 100))

        val events = service.chat(request).toList()

        assertEquals(7, events.size, "expected 6 tokens + done, got $events")
        assertTrue(events.dropLast(1).all { it is AgentEvent.Token })
        assertTrue(events.last() is AgentEvent.Done)
    }

    @Test
    fun `a model failure becomes a terminal Error event`() = runTest {
        val service = ChatService(FailingLlm(IllegalStateException("boom")))

        val events = service.chat(request).toList()

        val last = events.last()
        assertTrue(last is AgentEvent.Error, "expected Error, got $last")
        assertEquals("boom", last.message)
        assertEquals(AgentEvent.Token("partial"), events.first())
    }

    @Test
    fun `cancelling the collector still runs cleanup`() = runTest {
        var closed = false
        val service = ChatService(
            FakeLlm(chunkDelayMillis = 100),
            onClosed = { closed = true },
        )

        val firstTwo = service.chat(request).take(2).toList()

        assertEquals(2, firstTwo.size)
        assertTrue(closed, "finally/onClosed must run when the flow is cancelled")
    }

    @Test
    fun `withTimeout cancels a slow stream`() = runTest {
        val service = ChatService(FakeLlm(chunkDelayMillis = 10_000))

        assertFailsWith<TimeoutCancellationException> {
            withTimeout(100) {
                service.chat(request).collect { }
            }
        }
    }

    @Test
    fun `a flow is cold, each collection runs the producer again`() = runTest {
        var runs = 0
        val counting = object : LlmClient {
            override fun stream(history: List<String>): Flow<AgentEvent> = flow {
                runs++
                emit(AgentEvent.Done())
            }
        }
        val service = ChatService(counting)
        val theFlow = service.chat(request)

        theFlow.toList()
        theFlow.toList()

        assertEquals(2, runs, "collecting the same Flow twice must run the producer twice")
    }
}
