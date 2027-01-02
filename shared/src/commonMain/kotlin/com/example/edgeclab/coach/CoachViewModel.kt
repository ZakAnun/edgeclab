package com.example.edgeclab.coach

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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
    val tools: List<CoachSseEvent.Tool> = emptyList(),
    val usage: CoachSseEvent.Usage? = null,
    val hint: String? = null,
    val errorMessage: String? = null,
    val isStreaming: Boolean = false,
    val answeredCurrent: Boolean = false,
    val finalSummary: String? = null,
    val lastClientAnswerId: String? = null,
    val lastEventId: Int? = null,
    val pendingAnswer: String = "",
) {
    fun clearedForStreamRetry(): CoachUiState = copy(
        feedback = "",
        citations = emptyList(),
        tools = emptyList(),
        usage = null,
        errorMessage = null,
    )
}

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
                    _uiState.update {
                        CoachUiState(sessionId = session.session_id, question = session.question)
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message ?: e.toString()) } }
        }
    }

    fun submitAnswer(text: String) {
        val sessionId = _uiState.value.sessionId ?: return
        val answerId = newClientAnswerId()
        _uiState.update {
            it.clearedForStreamRetry().copy(
                isStreaming = true,
                lastClientAnswerId = answerId,
                lastEventId = null,
                pendingAnswer = text,
                answeredCurrent = false,
            )
        }
        collectStream(sessionId, text, answerId, lastEventId = null)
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
                .onSuccess { q ->
                    _uiState.update {
                        it.copy(
                            question = q,
                            feedback = "",
                            citations = emptyList(),
                            tools = emptyList(),
                            usage = null,
                            hint = null,
                            errorMessage = null,
                            answeredCurrent = false,
                            lastClientAnswerId = null,
                            lastEventId = null,
                            pendingAnswer = "",
                        )
                    }
                }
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
        val current = _uiState.value
        if (!current.answeredCurrent && current.lastClientAnswerId != null && current.pendingAnswer.isNotBlank()) {
            _uiState.update { it.clearedForStreamRetry() }
            collectStream(sessionId, current.pendingAnswer, current.lastClientAnswerId, current.lastEventId)
            return
        }
        scope.launch {
            runCatching { client.getSession(sessionId) }
                .onSuccess { state ->
                    _uiState.update {
                        it.copy(
                            sessionId = state.session_id,
                            question = state.question,
                            feedback = state.last_result?.summary ?: "",
                            citations = state.last_result?.citations?.map { c ->
                                CoachSseEvent.Citation(c.card_id, c.field, c.fragment)
                            } ?: emptyList(),
                            answeredCurrent = state.last_result != null,
                            finalSummary = state.final_summary,
                            errorMessage = null,
                        )
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message ?: e.toString()) } }
        }
    }

    private fun collectStream(sessionId: String, text: String, answerId: String, lastEventId: Int?) {
        streamJob?.cancel()
        streamJob = scope.launch {
            _uiState.update { it.copy(isStreaming = true, errorMessage = null) }
            client.submitAnswer(sessionId, text, answerId, lastEventId).collect { frame ->
                frame.id?.let { id -> _uiState.update { state -> state.copy(lastEventId = id) } }
                when (val event = frame.event) {
                    is CoachSseEvent.Start -> Unit
                    is CoachSseEvent.Delta -> _uiState.update { it.copy(feedback = it.feedback + event.text) }
                    is CoachSseEvent.Citation -> _uiState.update { it.copy(citations = it.citations + event) }
                    is CoachSseEvent.Tool -> _uiState.update { it.copy(tools = it.tools + event) }
                    is CoachSseEvent.Usage -> _uiState.update { it.copy(usage = event) }
                    is CoachSseEvent.Done -> _uiState.update {
                        it.copy(
                            feedback = event.summary,
                            citations = event.citations,
                            isStreaming = false,
                            answeredCurrent = true,
                        )
                    }
                    is CoachSseEvent.Error -> _uiState.update { it.copy(errorMessage = event.message, isStreaming = false) }
                }
            }
            if (_uiState.value.isStreaming) {
                _uiState.update { it.copy(isStreaming = false) }
            }
        }
    }

    companion object {
        fun newClientAnswerId(): String = Random.nextLong().toString(16)
    }
}
