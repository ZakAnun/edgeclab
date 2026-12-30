// kmpdemo/kmp-demo/shared/src/commonTest/kotlin/com/example/kmpdemo/coach/CoachViewModelTest.kt
package com.example.kmpdemo.coach

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class CoachViewModelTest {
    @Test
    fun clientAnswerIdIsUnique() {
        assertNotEquals(CoachViewModel.newClientAnswerId(), CoachViewModel.newClientAnswerId())
    }

    @Test
    fun resumeRetryClearsAccumulatedStreamOutput() {
        val dirty = CoachUiState(
            feedback = "旧反馈",
            citations = listOf(CoachSseEvent.Citation("K001", "answer", "旧引用")),
            tools = listOf(CoachSseEvent.Tool("evaluate", "started")),
            usage = CoachSseEvent.Usage(1, 2, 3, "fake"),
            lastEventId = 4,
        )
        val cleared = dirty.clearedForStreamRetry()
        assertEquals("", cleared.feedback)
        assertEquals(emptyList(), cleared.citations)
        assertEquals(emptyList(), cleared.tools)
        assertEquals(null, cleared.usage)
        assertEquals(4, cleared.lastEventId)
    }
}
