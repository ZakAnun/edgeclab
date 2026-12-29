package com.example.kmpdemo.coach

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull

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
    data class Delta(val text: String) : CoachSseEvent
    data class Citation(val cardId: String, val field: String, val fragment: String) : CoachSseEvent
    data class Done(val summary: String, val citations: List<Citation>) : CoachSseEvent
    data class Error(val code: String, val message: String) : CoachSseEvent
}

private val coachJson = Json { ignoreUnknownKeys = true }

fun parseCoachSseLine(eventLine: String, dataLine: String): CoachSseEvent? {
    val event = eventLine.removePrefix("event: ").trim()
    val raw = dataLine.removePrefix("data: ").trim()
    val obj = runCatching { coachJson.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return null
    return when (event) {
        "delta" -> obj["text"]?.jsonPrimitive?.contentOrNull?.let { CoachSseEvent.Delta(it) }
        "citation" -> {
            val cardId = obj["card_id"]?.jsonPrimitive?.contentOrNull ?: return null
            val field = obj["field"]?.jsonPrimitive?.contentOrNull ?: return null
            val fragment = obj["fragment"]?.jsonPrimitive?.contentOrNull ?: return null
            CoachSseEvent.Citation(cardId, field, fragment)
        }
        "done" -> {
            val summary = obj["summary"]?.jsonPrimitive?.contentOrNull ?: ""
            val citations = (obj["citations"] as? kotlinx.serialization.json.JsonArray)
                ?.mapNotNull { it as? kotlinx.serialization.json.JsonObject }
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
