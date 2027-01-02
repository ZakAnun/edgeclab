package com.example.edgeclab.assistant

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

private val coachJson = Json { ignoreUnknownKeys = true }

fun parseCoachCommandResponse(payload: String): CloudAnswer? {
    val root = runCatching { coachJson.parseToJsonElement(payload).jsonObject }.getOrNull() ?: return null
    return when ((root["kind"] as? JsonPrimitive)?.contentOrNull) {
        "command" -> {
            val name = (root["command"] as? JsonPrimitive)?.contentOrNull ?: return null
            val parameters = root["parameters"] as? JsonObject
            val synthetic = buildJsonObject {
                put("command", name)
                if (parameters != null) put("parameters", parameters)
            }
            (parseGemmaCommand(synthetic.toString()) as? LocalInterpret.CommandReady)?.let { CloudAnswer.Command(it.command) }
        }
        "reply" -> CloudAnswer.Reply((root["text"] as? JsonPrimitive)?.contentOrNull ?: "")
        else -> null
    }
}

class CoachCommandClient(
    private val http: HttpClient,
    private val baseUrl: () -> String?,
    private val apiKey: () -> String?,
) : CloudReasoner {
    override fun available(): Boolean =
        baseUrl()?.isNotBlank() == true && apiKey()?.isNotBlank() == true

    override suspend fun complete(utterance: String, os: DeviceOs): CloudAnswer? {
        val url = baseUrl() ?: return null
        val key = apiKey() ?: return null
        val body = buildJsonObject {
            put("utterance", utterance)
            put("os", if (os == DeviceOs.Android) "android" else "ios")
        }.toString()
        val response = http.post("$url/v1/command") {
            contentType(ContentType.Application.Json)
            header("Authorization", "Bearer $key")
            setBody(body)
        }
        return parseCoachCommandResponse(response.bodyAsText())
    }
}
