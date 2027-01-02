package com.example.edgeclab.coach

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

import com.example.edgeclab.assistant.CloudAccess
import com.example.edgeclab.feed.createAppHttpClient

fun createCoachViewModel(): CoachViewModel =
    CoachViewModel(CoachApiClient(createAppHttpClient(), CloudAccess::baseUrl, CloudAccess::apiKey))

@Composable
fun CoachScreen(viewModel: CoachViewModel) {
    val state by viewModel.uiState.collectAsState()
    var answer by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (state.question == null) {
            Button(onClick = viewModel::start) { Text("开始面试") }
        } else {
            Text("题目：${state.question?.title ?: ""}", Modifier.fillMaxWidth())
            OutlinedTextField(
                value = answer,
                onValueChange = { answer = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("你的回答") },
            )
            Row {
                Button(enabled = !state.isStreaming && !state.answeredCurrent, onClick = { viewModel.submitAnswer(answer) }) { Text("提交") }
                Button(enabled = !state.isStreaming && !state.answeredCurrent, onClick = viewModel::requestHint) { Text("提示") }
                Button(enabled = !state.isStreaming && state.answeredCurrent, onClick = viewModel::nextQuestion) { Text("下一题") }
                Button(enabled = !state.isStreaming, onClick = viewModel::finish) { Text("结束") }
                Button(enabled = !state.isStreaming, onClick = { state.sessionId?.let(viewModel::resume) }) { Text("恢复") }
                Button(enabled = state.isStreaming, onClick = viewModel::cancel) { Text("取消") }
            }
            state.hint?.let { Text("提示：$it") }
            if (state.tools.isNotEmpty()) {
                Text("工具：${state.tools.joinToString { "${it.name}:${it.status}" }}")
            }
            if (state.feedback.isNotBlank()) {
                Text("反馈：${state.feedback}")
                state.citations.forEach { Text("引用：${it.cardId} ${it.field} ${it.fragment.take(60)}") }
            }
            state.usage?.let { Text("用量：${it.provider} ${it.promptTokens}+${it.completionTokens} tok / ${it.latencyMs} ms") }
            state.finalSummary?.let { Text("总结：$it") }
            state.errorMessage?.let { Text("错误：$it") }
        }
    }
}
