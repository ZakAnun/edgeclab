package com.example.edgeclab.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.edgeclab.host.AndroidHostContext
import com.example.edgeclab.host.FeatureEntry
import com.example.edgeclab.host.FeatureLaunchConfig
import com.example.edgeclab.host.putFeatureLaunchConfig
import com.example.edgeclab.host.readFeatureLaunchConfig
import com.example.edgeclab.host.SimpleHostContext

/**
 * 宿主嵌入入口。传参方式二选一（不要混用且指望 Intent 覆盖 install）：
 * - **推荐**：打开前 [FeatureEntry.attach]（如 [com.example.edgeclab.host.AndroidHostContext]）
 * - **legacy**：仅 [createIntent] 传 [FeatureLaunchConfig]，由 [ensureHostContextFromIntentIfNeeded] 再 attach
 */
class SharedFeatureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensureHostContextFromIntentIfNeeded()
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

    private fun ensureHostContextFromIntentIfNeeded() {
        if (com.example.edgeclab.host.SharedFeatureRuntime.currentHostContext() != null) {
            return
        }
        val config = readFeatureLaunchConfig(intent)
        FeatureEntry.attach(
            SimpleHostContext(config.shopId, config.userId) { orderId ->
                AndroidHostContext(this, config.shopId, config.userId).openNativeOrderDetail(orderId)
            },
        )
    }

    companion object {
        const val EXTRA_SHOP_ID = "com.example.edgeclab.extra.SHOP_ID"
        const val EXTRA_USER_ID = "com.example.edgeclab.extra.USER_ID"

        /** legacy：仅传 [FeatureLaunchConfig]；推荐路径仍为先 [FeatureEntry.attach]。 */
        fun createIntent(
            context: Context,
            config: FeatureLaunchConfig,
        ): Intent =
            Intent(context, SharedFeatureActivity::class.java).putFeatureLaunchConfig(config)

        fun createIntent(
            context: Context,
            shopId: String,
            userId: String?,
        ): Intent = createIntent(context, FeatureLaunchConfig(shopId, userId))
    }
}
