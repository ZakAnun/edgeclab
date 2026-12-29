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
}
