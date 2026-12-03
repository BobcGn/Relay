package org.example.relay.agent

import kotlinx.serialization.json.Json

/**
 * Single source of truth for the wire format shared by server and clients.
 * `classDiscriminator = "type"` is what lets a decoder pick the right subtype.
 */
object AgentEventCodec {

    val json: Json = Json {
        classDiscriminator = "type"
        ignoreUnknownKeys = true
    }

    fun encode(event: AgentEvent): String =
        json.encodeToString(AgentEvent.serializer(), event)

    fun decode(text: String): AgentEvent =
        json.decodeFromString(AgentEvent.serializer(), text)
}
