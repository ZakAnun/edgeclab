package com.example.kmpdemo.coach

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

data class CoachUiState(
    val sessionId: String? = null,
    val question: CoachQuestion? = null,
    val feedback: String = "",
    val citations: List<CoachSseEvent.Citation> = emptyList(),
    val hint: String? = null,
    val errorMessage: String? = null,
    val isStreaming: Boolean = false,
    val finalSummary: String? = null,
)

class CoachViewModel(
    private val client: CoachApiClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var streamJob: Job? = null

    private val _uiState = MutableStateFlow(CoachUiState())
    val uiState: StateFlow<CoachUiState> = _uiState.asStateFlow()

    fun start() {
        scope.launch {
            runCatching { client.createSession() }
                .onSuccess { session ->
                    _uiState.update { it.copy(sessionId = session.session_id, question = session.question, feedback = "", citations = emptyList(), errorMessage = null) }
                }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message ?: e.toString()) } }
        }
    }

    fun submitAnswer(text: String) {
        val sessionId = _uiState.value.sessionId ?: return
        _uiState.update { it.copy(isStreaming = true, feedback = "", citations = emptyList(), errorMessage = null) }
        streamJob = scope.launch {
            client.submitAnswer(sessionId, text, newClientAnswerId()).collect { event ->
                when (event) {
                    is CoachSseEvent.Delta -> _uiState.update { it.copy(feedback = it.feedback + event.text) }
                    is CoachSseEvent.Citation -> _uiState.update { it.copy(citations = it.citations + event) }
                    is CoachSseEvent.Done -> _uiState.update { it.copy(feedback = event.summary, citations = event.citations, isStreaming = false) }
                    is CoachSseEvent.Error -> _uiState.update { it.copy(errorMessage = event.message, isStreaming = false) }
                }
            }
        }
    }

    fun requestHint() {
        val sessionId = _uiState.value.sessionId ?: return
        scope.launch {
            runCatching { client.hint(sessionId) }
                .onSuccess { hintText -> _uiState.update { state -> state.copy(hint = hintText, errorMessage = null) } }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message ?: e.toString()) } }
        }
    }

    fun nextQuestion() {
        val sessionId = _uiState.value.sessionId ?: return
        scope.launch {
            runCatching { client.next(sessionId) }
                .onSuccess { q -> _uiState.update { it.copy(question = q, feedback = "", citations = emptyList(), hint = null, errorMessage = null) } }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message ?: e.toString()) } }
        }
    }

    fun finish() {
        val sessionId = _uiState.value.sessionId ?: return
        scope.launch {
            runCatching { client.finish(sessionId) }
                .onSuccess { s -> _uiState.update { it.copy(finalSummary = s, errorMessage = null) } }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message ?: e.toString()) } }
        }
    }

    fun cancel() {
        streamJob?.cancel()
        val sessionId = _uiState.value.sessionId ?: return
        scope.launch {
            runCatching { client.cancel(sessionId) }
            _uiState.update { it.copy(isStreaming = false) }
        }
    }

    fun resume(sessionId: String) {
        scope.launch {
            runCatching { client.getSession(sessionId) }
                .onSuccess { state ->
                    _uiState.update {
                        it.copy(
                            sessionId = state.session_id,
                            question = state.question,
                            feedback = state.last_result?.summary ?: "",
                            citations = state.last_result?.citations?.map { c -> CoachSseEvent.Citation(c.card_id, c.field, c.fragment) } ?: emptyList(),
                            finalSummary = state.final_summary,
                            errorMessage = null,
                        )
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message ?: e.toString()) } }
        }
    }

    companion object {
        fun newClientAnswerId(): String = Random.nextLong().toString(16)
    }
}
