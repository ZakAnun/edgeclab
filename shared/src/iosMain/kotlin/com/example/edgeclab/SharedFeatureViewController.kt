package com.example.edgeclab

import androidx.compose.ui.window.ComposeUIViewController
import com.example.edgeclab.ui.SharedFeatureHostContent
import com.example.edgeclab.ui.SharedFeatureScreen
import platform.UIKit.UIViewController

fun SharedFeatureViewController(): UIViewController =
    ComposeUIViewController {
        SharedFeatureHostContent {
            SharedFeatureScreen()
        }
    }
