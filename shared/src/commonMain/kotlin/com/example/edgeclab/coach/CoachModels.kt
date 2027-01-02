package com.example.edgeclab.coach

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class CoachQuestion(val id: String, val type: String, val title: String)

@Serializable
data class CoachSession(val session_id: String, val question: CoachQuestion)

@Serializable
data class AnswerRequest(val text: String, val client_answer_id: String)

@Serializable
data class CoachCitation(val card_id: String, val field: String, val fragment: String)

@Serializable
data class CoachFeedback(val summary: String = "", val citations: List<CoachCitation> = emptyList())

@Serializable
data class CoachSessionState(
    val session_id: String,
    val state: String,
    val question: CoachQuestion? = null,
    val question_ids: List<String> = emptyList(),
    val current_question_id: String? = null,
    val answered_count: Int = 0,
    val final_summary: String? = null,
    val last_result: CoachFeedback? = null,
)

sealed interface CoachSseEvent {
    data class Start(val sessionId: String, val questionId: String, val streamId: String) : CoachSseEvent
    data class Delta(val text: String) : CoachSseEvent
    data class Citation(val cardId: String, val field: String, val fragment: String) : CoachSseEvent
    data class Tool(val name: String, val status: String) : CoachSseEvent
    data class Usage(
        val promptTokens: Int,
        val completionTokens: Int,
        val latencyMs: Int,
        val provider: String,
    ) : CoachSseEvent
    data class Done(val summary: String, val citations: List<Citation>) : CoachSseEvent
    data class Error(val code: String, val message: String) : CoachSseEvent
}

private val coachJson = Json { ignoreUnknownKeys = true }

fun parseCoachSseLine(eventLine: String, dataLine: String): CoachSseEvent? {
    val event = eventLine.removePrefix("event: ").trim()
    val raw = dataLine.removePrefix("data: ").trim()
    val obj = runCatching { coachJson.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return null
    return when (event) {
        "start" -> CoachSseEvent.Start(
            obj["session_id"]?.jsonPrimitive?.contentOrNull ?: return null,
            obj["question_id"]?.jsonPrimitive?.contentOrNull ?: return null,
            obj["stream_id"]?.jsonPrimitive?.contentOrNull ?: return null,
        )
        "delta" -> obj["text"]?.jsonPrimitive?.contentOrNull?.let { CoachSseEvent.Delta(it) }
        "citation" -> {
            val cardId = obj["card_id"]?.jsonPrimitive?.contentOrNull ?: return null
            val field = obj["field"]?.jsonPrimitive?.contentOrNull ?: return null
            val fragment = obj["fragment"]?.jsonPrimitive?.contentOrNull ?: return null
            CoachSseEvent.Citation(cardId, field, fragment)
        }
        "tool" -> {
            val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: return null
            val status = obj["status"]?.jsonPrimitive?.contentOrNull ?: return null
            CoachSseEvent.Tool(name, status)
        }
        "usage" -> CoachSseEvent.Usage(
            obj["prompt_tokens"]?.jsonPrimitive?.intOrNull ?: 0,
            obj["completion_tokens"]?.jsonPrimitive?.intOrNull ?: 0,
            obj["latency_ms"]?.jsonPrimitive?.intOrNull ?: 0,
            obj["provider"]?.jsonPrimitive?.contentOrNull ?: "",
        )
        "done" -> {
            val summary = obj["summary"]?.jsonPrimitive?.contentOrNull ?: ""
            val citations = (obj["citations"] as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.mapNotNull { c ->
                    CoachSseEvent.Citation(
                        c["card_id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null,
                        c["field"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null,
                        c["fragment"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null,
                    )
                } ?: emptyList()
            CoachSseEvent.Done(summary, citations)
        }
        "error" -> CoachSseEvent.Error(
            obj["code"]?.jsonPrimitive?.contentOrNull ?: "unknown",
            obj["message"]?.jsonPrimitive?.contentOrNull ?: "",
        )
        else -> null
    }
}

data class CoachSseFrame(val id: Int?, val event: CoachSseEvent)

fun parseCoachSseFrame(lines: List<String>): CoachSseFrame? {
    var id: Int? = null
    var eventLine: String? = null
    var dataLine: String? = null
    for (line in lines) {
        when {
            line.startsWith("id:") -> id = line.removePrefix("id:").trim().toIntOrNull()
            line.startsWith("event:") -> eventLine = line
            line.startsWith("data:") -> dataLine = line
        }
    }
    val event = parseCoachSseLine(eventLine ?: return null, dataLine ?: return null) ?: return null
    return CoachSseFrame(id, event)
}
