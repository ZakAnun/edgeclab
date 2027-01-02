package com.example.edgeclab

class Greeter(
    private val platform: Platform = getPlatform(),
) {
    fun greet(): String = "Hello from ${platform.name}"
}
