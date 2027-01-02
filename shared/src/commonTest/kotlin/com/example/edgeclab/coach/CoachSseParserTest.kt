package com.example.edgeclab.coach

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CoachSseParserTest {
    @Test
    fun parseDeltaEvent() {
        val event = parseCoachSseLine("event: delta", """data: {"text":"你好"}""")
        assertEquals(CoachSseEvent.Delta("你好"), event)
    }

    @Test
    fun parseDoneEvent() {
        val event = parseCoachSseLine("event: done", """data: {"summary":"s","citations":[]}""")
        assertEquals(CoachSseEvent.Done("s", emptyList()), event)
    }

    @Test
    fun parseUsageEvent() {
        val event = parseCoachSseLine(
            "event: usage",
            """data: {"prompt_tokens":10,"completion_tokens":5,"latency_ms":123,"provider":"fake"}""",
        )
        assertEquals(CoachSseEvent.Usage(10, 5, 123, "fake"), event)
    }

    @Test
    fun parseToolEvent() {
        val event = parseCoachSseLine("event: tool", """data: {"name":"answer_read","status":"finished"}""")
        assertEquals(CoachSseEvent.Tool("answer_read", "finished"), event)
    }

    @Test
    fun parseStartEvent() {
        val event = parseCoachSseLine(
            "event: start",
            """data: {"session_id":"s1","question_id":"K001","stream_id":"a1"}""",
        )
        assertEquals(CoachSseEvent.Start("s1", "K001", "a1"), event)
    }

    @Test
    fun ignoreUnknownEvent() {
        assertNull(parseCoachSseLine("event: ping", """data: {"ok":true}"""))
    }

    @Test
    fun parseFrameReadsIdEventAndData() {
        val frame = parseCoachSseFrame(
            listOf("id: 3", "event: delta", """data: {"text":"你好"}"""),
        )
        assertEquals(3, frame?.id)
        assertEquals(CoachSseEvent.Delta("你好"), frame?.event)
    }
}
