package com.example.edgeclab

import com.example.edgeclab.host.FeatureEntry
import com.example.edgeclab.host.FeatureLaunchConfig
import com.example.edgeclab.host.HostContext
import com.example.edgeclab.host.IosHostContext

/** 请在主线程、present 共享页之前调用；dismiss 后 [clearHostContext]。 */
fun installHostContext(context: HostContext) {
    FeatureEntry.attach(context)
}

/** 推荐：与 Android 共用 [FeatureLaunchConfig]。 */
fun installHostContext(config: FeatureLaunchConfig) {
    FeatureEntry.attach(IosHostContext(shopId = config.shopId, userId = config.userId))
}

/** 兼容旧 Swift 调用；等价于 [installHostContext]（[FeatureLaunchConfig]）。 */
fun installHostContext(shopId: String, userId: String?) {
    installHostContext(FeatureLaunchConfig(shopId = shopId, userId = userId))
}

fun clearHostContext() {
    FeatureEntry.clear()
}
