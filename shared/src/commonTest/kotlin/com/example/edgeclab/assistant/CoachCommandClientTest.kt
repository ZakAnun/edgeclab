package com.example.edgeclab.assistant

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CoachCommandClientTest {
    @Test
    fun parseCommandKind() {
        val answer = parseCoachCommandResponse(
            """{"kind":"command","command":"open_url","parameters":{"url":"https://x"}}"""
        )
        assertEquals(CloudAnswer.Command(OsCommand("open_url", mapOf("url" to CommandParameter.Text("https://x")))), answer)
    }

    @Test
    fun parseReplyKind() {
        assertEquals(CloudAnswer.Reply("今天天气不错"), parseCoachCommandResponse("""{"kind":"reply","text":"今天天气不错"}"""))
    }

    @Test
    fun parseUnknownKindIsNull() {
        assertNull(parseCoachCommandResponse("""{"kind":"nope"}"""))
    }
}
