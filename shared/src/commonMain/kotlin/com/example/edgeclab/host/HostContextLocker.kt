package com.example.edgeclab.host

internal expect object HostContextLocker {
    fun <T> withLock(block: () -> T): T
}
