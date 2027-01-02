package com.example.edgeclab.assistant

import com.example.edgeclab.feed.createAppHttpClient

actual fun createAssistantRouter(): CommandRouter =
    CommandRouter(
        modelsInOrder = listOf(
            IosSystemModel(),
            IosGemmaModel(),
            IosFunctionGemmaModel(),
        ),
        cloud = CoachCommandClient(createAppHttpClient(), CloudAccess::baseUrl, CloudAccess::apiKey),
        os = DeviceOs.Ios,
        canExecute = ::commandIsExecutable,
    )

internal actual fun commandIsExecutable(command: OsCommand): Boolean =
    classifyIosCommand(command) !is IosExecution.Rejected

internal actual fun executeConfirmedCommand(command: OsCommand): String? {
    val text = iosPayloadText(command)
    return executeInstalledIosCommand(command.command, text).takeIf { it.isNotBlank() }
}

private val displayOnlyKeys = setOf("label", "mime", "data", "category")

private fun iosPayloadText(command: OsCommand): String =
    (command.parameters["text"] as? CommandParameter.Text)?.value
        ?: command.parameters.entries.firstNotNullOfOrNull { (key, value) ->
            if (key in displayOnlyKeys) null else (value as? CommandParameter.Text)?.value
        }
        ?: ""
