package com.sovereign.board.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

object GeminiApiClient {
    private const val MODEL_NAME = "gemini-2.5-flash"

    private val client = HttpClient(Android) {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                isLenient = true
            })
        }
    }

    suspend fun callGemini(prompt: String, apiKey: String): String = withContext(Dispatchers.IO) {
        try {
            val url = "https://generativelanguage.googleapis.com/v1/models/$MODEL_NAME:generateContent?key=$apiKey"

            val requestBody = mapOf(
                "contents" to listOf(
                    mapOf(
                        "parts" to listOf(
                            mapOf("text" to prompt)
                        )
                    )
                )
            )

            val response = client.post(url) {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }

            val responseBody = response.bodyAsText()
            extractTextFromJson(responseBody)
        } catch (e: Exception) {
            "שגיאה בתקשורת מול המודל: ${e.message}"
        }
    }

    private fun extractTextFromJson(json: String): String {
        try {
            val textKeyIdx = json.indexOf("\"text\": \"")
            if (textKeyIdx == -1) return json

            val startIndex = textKeyIdx + 9
            val decoded = StringBuilder()
            var escaped = false
            for (i in startIndex until json.length) {
                val c = json[i]
                if (escaped) {
                    when (c) {
                        'n' -> decoded.append('\n')
                        't' -> decoded.append('\t')
                        '\"' -> decoded.append('\"')
                        '\\' -> decoded.append('\\')
                        else -> decoded.append(c)
                    }
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"' && json[i - 1] != '\\') {
                    if (!json.substring(i).contains("candidates")) {
                        break
                    } else {
                        decoded.append(c)
                    }
                } else {
                    decoded.append(c)
                }
            }
            return if (decoded.isEmpty()) json else decoded.toString()
        } catch (e: Exception) {
            return json
        }
    }
}