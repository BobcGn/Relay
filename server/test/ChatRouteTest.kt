package org.example.relay.server

import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import io.ktor.utils.io.readUTF8Line
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.example.relay.server.llm.FakeLlm

class ChatRouteTest {

    private val requestBody =
        """{"messages":[{"role":"user","content":"hi"}],"maxSteps":4}"""

    /**
     * Reads the SSE body line by line from the channel.
     *
     * `bodyAsText()` is wrong here: it waits for the whole response to finish,
     * and with a streaming engine it can return early with only the heartbeat.
     * Reading the channel line by line mirrors what a real SSE client does.
     */
    private suspend fun readSseLines(block: io.ktor.client.statement.HttpResponse): List<String> {
        val channel = block.bodyAsChannel()
        val lines = mutableListOf<String>()
        while (!channel.isClosedForRead) {
            val line = channel.readUTF8Line() ?: break
            lines += line
        }
        return lines
    }

    private suspend fun io.ktor.client.HttpClient.openChat() =
        post("/chat") {
            contentType(ContentType.Application.Json)
            setBody(requestBody)
        }

    @Test
    fun `chat answers as an event stream`() = testApplication {
        application { module() }

        val response = client.openChat()

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(
            ContentType.Text.EventStream.toString(),
            response.contentType()?.toString(),
        )
    }

    @Test
    fun `every event carries a matching event and data field`() = testApplication {
        application { module() }

        val lines = readSseLines(client.openChat())
        val frames = mutableListOf<List<String>>()
        var current = mutableListOf<String>()
        for (line in lines) {
            if (line.isEmpty()) {
                if (current.isNotEmpty()) frames += current
                current = mutableListOf()
            } else {
                current += line
            }
        }
        if (current.isNotEmpty()) frames += current

        val dataFrames = frames.filter { f -> f.any { it.startsWith("event:") } }
        assertTrue(dataFrames.isNotEmpty(), "expected SSE frames, got lines: $lines")

        for (frame in dataFrames) {
            val eventName = frame.first { it.startsWith("event:") }.removePrefix("event:").trim()
            val payload = frame.first { it.startsWith("data:") }.removePrefix("data:").trim()
            // The SSE `event:` name must agree with the JSON discriminator,
            // otherwise a browser EventSource and a JSON decoder disagree.
            assertTrue(
                payload.startsWith("""{"type":"$eventName""""),
                "event name `$eventName` does not match payload `$payload`",
            )
        }
    }

    @Test
    fun `stream ends with exactly one done event`() = testApplication {
        application { module() }

        val lines = readSseLines(client.openChat())
        val joined = lines.joinToString("\n")

        assertEquals(1, Regex("""(?m)^event: done$""").findAll(joined).count(), "expected one done frame: $joined")
        assertTrue(
            joined.indexOf("event: done") > joined.lastIndexOf("event: token"),
            "done must come after every token: $joined",
        )
    }

    @Test
    fun `heartbeat comment is emitted`() = testApplication {
        application { module() }

        val lines = readSseLines(client.openChat())
        assertTrue(lines.any { it.startsWith(":") }, "expected a heartbeat comment line, got: $lines")
    }

    @Test
    fun `a tool call is delivered between tokens and done`() = testApplication {
        application { module(FakeLlm(chunkDelayMillis = 1, toolCallAfterWords = 2)) }

        val lines = readSseLines(client.openChat())
        val joined = lines.joinToString("\n")

        assertTrue("event: tool_call" in joined, "expected a tool_call frame: $joined")
        assertTrue(
            joined.indexOf("event: tool_call") < joined.indexOf("event: done"),
            "tool_call must arrive before done: $joined",
        )
        assertTrue(
            """"name":"calculator"""" in joined,
            "tool_call should carry the tool name: $joined",
        )
    }
}
