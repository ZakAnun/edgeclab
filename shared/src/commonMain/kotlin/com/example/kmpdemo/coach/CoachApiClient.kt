package com.example.kmpdemo.coach

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.request.preparePost
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json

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
    ): Flow<CoachSseEvent> = flow {
        http.preparePost(url("/v1/sessions/$sessionId/answers")) {
            contentType(ContentType.Application.Json)
            header("Authorization", auth())
            setBody(coachJson.encodeToString(AnswerRequest.serializer(), AnswerRequest(text, clientAnswerId)))
        }.execute { response ->
            if (!response.status.isSuccess()) {
                emit(CoachSseEvent.Error("http_${response.status.value}", response.status.description))
                return@execute
            }
            val channel = response.bodyAsChannel()
            while (!channel.isClosedForRead) {
                val line = channel.readUTF8Line() ?: break
                if (line.startsWith("event: ")) {
                    val dataLine = channel.readUTF8Line() ?: break
                    parseCoachSseLine(line, dataLine)?.let { emit(it) }
                }
            }
        }
    }

    suspend fun hint(sessionId: String): String {
        val body = http.post(url("/v1/sessions/$sessionId/hint")) {
            contentType(ContentType.Application.Json)
            header("Authorization", auth())
            setBody("{}")
        }.bodyAsText()
        return coachJson.parseToJsonElement(body).let { it as kotlinx.serialization.json.JsonObject }["hint"]!!.let { (it as kotlinx.serialization.json.JsonPrimitive).content }
    }

    suspend fun next(sessionId: String): CoachQuestion {
        val body = http.post(url("/v1/sessions/$sessionId/next")) {
            contentType(ContentType.Application.Json)
            header("Authorization", auth())
            setBody("{}")
        }.bodyAsText()
        val obj = coachJson.parseToJsonElement(body) as kotlinx.serialization.json.JsonObject
        val q = obj["question"] as kotlinx.serialization.json.JsonObject
        return CoachQuestion(
            q["id"]!!.let { (it as kotlinx.serialization.json.JsonPrimitive).content },
            q["type"]!!.let { (it as kotlinx.serialization.json.JsonPrimitive).content },
            q["title"]!!.let { (it as kotlinx.serialization.json.JsonPrimitive).content },
        )
    }

    suspend fun finish(sessionId: String): String {
        val body = http.post(url("/v1/sessions/$sessionId/finish")) {
            contentType(ContentType.Application.Json)
            header("Authorization", auth())
            setBody("{}")
        }.bodyAsText()
        return coachJson.parseToJsonElement(body).let { it as kotlinx.serialization.json.JsonObject }["summary"]!!.let { (it as kotlinx.serialization.json.JsonPrimitive).content }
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
