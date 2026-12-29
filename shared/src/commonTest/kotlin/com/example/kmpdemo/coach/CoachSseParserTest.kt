package com.example.kmpdemo.coach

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
    fun ignoreUnknownEvent() {
        assertNull(parseCoachSseLine("event: usage", """data: {"provider":"x"}"""))
    }
}
