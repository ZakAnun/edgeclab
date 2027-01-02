package com.example.edgeclab.assistant

object CloudAccess {
    private var baseUrl: String? = null
    private var apiKey: String? = null

    fun install(baseUrl: String, apiKey: String) {
        this.baseUrl = baseUrl
        this.apiKey = apiKey
    }

    fun baseUrl(): String? = baseUrl?.takeIf { it.isNotBlank() }
    fun apiKey(): String? = apiKey?.takeIf { it.isNotBlank() }
    fun clear() {
        baseUrl = null
        apiKey = null
    }
}
