package org.example.relay.server

import org.example.relay.sayHello
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.sse.SSE
import io.ktor.serialization.kotlinx.json.json
import org.example.relay.agent.AgentEventCodec
import org.example.relay.server.agent.ChatService
import org.example.relay.server.llm.FakeLlm
import org.example.relay.server.llm.LlmClient

fun main() {
    val port = System.getenv("RELAY_PORT")?.toIntOrNull() ?: 8080
    embeddedServer(Netty, port = port, host = "localhost", module = Application::module)
        .start(wait = true)
}

fun Application.module(llm: LlmClient = FakeLlm()) {
    install(ContentNegotiation) {
        json(AgentEventCodec.json)
    }
    install(CallLogging)
    install(SSE)

    routing {
        get("/") {
            call.respondText(sayHello("Ktor"))
        }
        chatRoutes(ChatService(llm))
    }
}
