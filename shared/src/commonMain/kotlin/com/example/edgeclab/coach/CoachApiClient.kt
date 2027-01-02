package com.example.edgeclab.coach

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private val coachJson = Json { ignoreUnknownKeys = true }

class CoachApiClient(
    private val http: HttpClient,
    private val baseUrl: () -> String?,
    private val apiKey: () -> String?,
) {
    private fun url(path: String): String = (baseUrl() ?: "").trimEnd('/') + path

    private fun auth(): String = "Bearer ${apiKey() ?: ""}"

    suspend fun createSession(): CoachSession {
        val body = http.post(url("/v1/sessions")) {
            contentType(ContentType.Application.Json)
            header("Authorization", auth())
            setBody("{}")
        }.bodyAsText()
        return coachJson.decodeFromString(CoachSession.serializer(), body)
    }

    fun submitAnswer(
        sessionId: String,
        text: String,
        clientAnswerId: String,
        lastEventId: Int? = null,
    ): Flow<CoachSseFrame> = flow {
        http.preparePost(url("/v1/sessions/$sessionId/answers")) {
            contentType(ContentType.Application.Json)
            header("Authorization", auth())
            if (lastEventId != null) header("Last-Event-ID", lastEventId.toString())
            setBody(coachJson.encodeToString(AnswerRequest.serializer(), AnswerRequest(text, clientAnswerId)))
        }.execute { response ->
            if (!response.status.isSuccess()) {
                emit(CoachSseFrame(null, CoachSseEvent.Error("http_${response.status.value}", response.status.description)))
                return@execute
            }
            val channel = response.bodyAsChannel()
            val lines = mutableListOf<String>()
            while (!channel.isClosedForRead) {
                val line = channel.readUTF8Line() ?: break
                if (line.isEmpty()) {
                    parseCoachSseFrame(lines)?.let { emit(it) }
                    lines.clear()
                } else {
                    lines += line
                }
            }
            if (lines.isNotEmpty()) parseCoachSseFrame(lines)?.let { emit(it) }
        }
    }

    suspend fun hint(sessionId: String): String {
        val response = http.post(url("/v1/sessions/$sessionId/hint")) {
            contentType(ContentType.Application.Json)
            header("Authorization", auth())
            setBody("{}")
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) error(errorDetail(body, response.status.description))
        return coachJson.parseToJsonElement(body).let { (it as JsonObject)["hint"]!!.let { hint -> (hint as JsonPrimitive).content } }
    }

    suspend fun next(sessionId: String): CoachQuestion {
        val response = http.post(url("/v1/sessions/$sessionId/next")) {
            contentType(ContentType.Application.Json)
            header("Authorization", auth())
            setBody("{}")
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) error(errorDetail(body, response.status.description))
        val obj = coachJson.parseToJsonElement(body) as JsonObject
        val q = obj["question"] as JsonObject
        return CoachQuestion(
            q["id"]!!.let { (it as JsonPrimitive).content },
            q["type"]!!.let { (it as JsonPrimitive).content },
            q["title"]!!.let { (it as JsonPrimitive).content },
        )
    }

    suspend fun finish(sessionId: String): String {
        val response = http.post(url("/v1/sessions/$sessionId/finish")) {
            contentType(ContentType.Application.Json)
            header("Authorization", auth())
            setBody("{}")
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) error(errorDetail(body, response.status.description))
        return coachJson.parseToJsonElement(body).let { (it as JsonObject)["summary"]!!.let { summary -> (summary as JsonPrimitive).content } }
    }

    suspend fun cancel(sessionId: String) {
        http.post(url("/v1/sessions/$sessionId/cancel")) {
            contentType(ContentType.Application.Json)
            header("Authorization", auth())
            setBody("{}")
        }
    }

    suspend fun getSession(sessionId: String): CoachSessionState {
        val body = http.get(url("/v1/sessions/$sessionId")) {
            header("Authorization", auth())
        }.bodyAsText()
        return coachJson.decodeFromString(CoachSessionState.serializer(), body)
    }
}

private fun errorDetail(body: String, fallback: String): String {
    val detail = runCatching {
        (coachJson.parseToJsonElement(body) as? JsonObject)?.get("detail")?.let { (it as? JsonPrimitive)?.contentOrNull }
    }.getOrNull()
    return detail ?: fallback
}
