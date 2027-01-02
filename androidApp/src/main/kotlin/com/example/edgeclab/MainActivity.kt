package com.example.edgeclab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.edgeclab.assistant.CloudAccess
import com.example.edgeclab.host.FeatureEntry
import com.example.edgeclab.host.FeatureLaunchConfig
import com.example.edgeclab.host.SimpleHostContext
import com.example.edgeclab.ui.SharedFeatureHostContent
import com.example.edgeclab.ui.SharedFeatureScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CloudAccess.install(BuildConfig.COACH_BASE_URL, BuildConfig.COACH_API_KEY)
        FeatureEntry.attach(FeatureLaunchConfig(shopId = "sample-shop-001", userId = "sample-user"))
        setContent {
            SharedFeatureHostContent {
                SharedFeatureScreen()
            }
        }
    }

    override fun onDestroy() {
        FeatureEntry.clear()
        super.onDestroy()
    }
}
