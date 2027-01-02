package com.example.edgeclab

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
