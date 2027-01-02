package com.example.edgeclab.host

import com.example.edgeclab.platform.showHostFeedback

internal fun deliverHostUserMessage(orderId: String, shopId: String) {
    val message = HostUiMessages.nativeOrderOpened(orderId, shopId)
    if (!HostNotifier.notify(message)) {
        showHostFeedback(message)
    }
}
