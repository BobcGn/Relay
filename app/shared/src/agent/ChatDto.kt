package org.example.relay.agent

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ChatMessage(
    val role: Role,
    val content: String,
) {
    @Serializable
    enum class Role {
        @SerialName("system") System,
        @SerialName("user") User,
        @SerialName("assistant") Assistant,
        @SerialName("tool") Tool,
    }
}

@Serializable
data class ChatRequest(
    val messages: List<ChatMessage>,
    val maxSteps: Int = 8,
)
