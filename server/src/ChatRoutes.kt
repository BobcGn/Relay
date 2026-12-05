package org.example.relay.server

import io.ktor.http.HttpMethod
import io.ktor.sse.ServerSentEvent
import io.ktor.server.request.receive
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import io.ktor.server.sse.heartbeat
import io.ktor.server.sse.sse
import kotlin.time.Duration.Companion.seconds
import org.example.relay.agent.AgentEvent
import org.example.relay.agent.AgentEventCodec
import org.example.relay.agent.ChatRequest
import org.example.relay.server.llm.FakeLlm
import org.example.relay.server.llm.LlmClient

/**
 * `POST /chat` → text/event-stream.
 *
 * Ktor's `sse(path) { }` helper only registers GET, so the POST variant is
 * spelled out: put the session handler on a POST route directly.
 */
fun Route.chatRoutes(llm: LlmClient = FakeLlm()) {
    route("/chat", HttpMethod.Post) {
        sse {
            val request = call.receive<ChatRequest>()

            // A heartbeat keeps proxies and Netty from closing an idle stream,
            // and gives the client something to render while waiting.
            heartbeat {
                period = 15.seconds
                event = ServerSentEvent(comments = "ping")
            }

            val history = request.messages.map { "${it.role}: ${it.content}" }

            llm.stream(history) { event ->
                send(
                    ServerSentEvent(
                        data = AgentEventCodec.encode(event),
                        event = event.streamName,
                    )
                )
            }
        }
    }
}

/**
 * SSE `event:` field. Clients can switch on it without parsing the JSON body,
 * which is exactly what a browser `EventSource` does.
 */
private val AgentEvent.streamName: String
    get() = when (this) {
        is AgentEvent.Token -> "token"
        is AgentEvent.ToolCall -> "tool_call"
        is AgentEvent.ToolResult -> "tool_result"
        is AgentEvent.Done -> "done"
        is AgentEvent.Error -> "error"
    }
