package com.example.kmpdemo.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.example.kmpdemo.host.LocalHostContext
import com.example.kmpdemo.host.SharedFeatureRuntime

/**
 * 每次重组时从 [SharedFeatureRuntime] 读取最新 [HostContext] 并注入 Compose 树，
 * 避免 remember 缓存导致换参后不刷新。
 */
@Composable
fun SharedFeatureHostContent(content: @Composable () -> Unit) {
    val host = SharedFeatureRuntime.requireHostContext()
    CompositionLocalProvider(LocalHostContext provides host) {
        content()
    }
}

/**
 * 陪练入口（Coach 功能）。作为独立可切换入口暴露，不改变既有 [SharedFeatureHostContent] 行为。
 */
@Composable
fun CoachEntry() {
    val viewModel = remember { com.example.kmpdemo.coach.createCoachViewModel() }
    com.example.kmpdemo.coach.CoachScreen(viewModel)
}
