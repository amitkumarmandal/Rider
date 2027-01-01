package com.rider.app.core.platform

import com.rider.app.core.model.AiProviderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

object TomTomIntegrationClient {
  private val json = Json { ignoreUnknownKeys = true }
  private const val TIMEOUT_MS = 8_000

  /**
   * Validates a TomTom API key against TomTom Search Geocoding v2
   * (`https://api.tomtom.com/search/2/geocode/India.json`), matching my-planner's validation flow.
   */
  suspend fun validateApiKey(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanKey = apiKey.trim()
      require(cleanKey.isNotBlank()) { "TomTom API key is required." }
      val url = URL("https://api.tomtom.com/search/2/geocode/India.json?key=$cleanKey&limit=1")
      val conn = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = TIMEOUT_MS
        readTimeout = TIMEOUT_MS
      }
      try {
        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
          ?.bufferedReader()?.use { it.readText() }.orEmpty()
        when (code) {
          in 200..299 -> "TomTom Search & Traffic verified (2,500 daily free transactions)"
          403 -> error("HTTP 403 Forbidden: Invalid or unauthorized TomTom API key.")
          429 -> error("HTTP 429 Rate Limit: TomTom daily quota reached.")
          else -> {
            val detail = runCatching {
              val root = json.parseToJsonElement(body).jsonObject
              root["detailedError"]?.jsonObject?.get("message")?.jsonPrimitive?.content
                ?: root["errorText"]?.jsonPrimitive?.content
                ?: root["message"]?.jsonPrimitive?.content
            }.getOrNull()
            error(detail ?: "TomTom verification failed (HTTP $code)")
          }
        }
      } finally {
        conn.disconnect()
      }
    }
  }
}

object AiIntegrationClient {
  private val json = Json { ignoreUnknownKeys = true }
  private const val TIMEOUT_MS = 12_000

  /**
   * Verifies an AI provider API key and returns `(statusMessage, availableModels)`.
   */
  suspend fun verifyProvider(
    provider: AiProviderType,
    apiKey: String,
    customEndpoint: String = "",
  ): Result<Pair<String, List<String>>> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanKey = apiKey.trim()
      require(cleanKey.isNotBlank()) { "API key is required for ${provider.displayName}." }

      val modelsEndpoint = if (provider == AiProviderType.NVIDIA_NIM && customEndpoint.isNotBlank()) {
        val trimmed = customEndpoint.trim().trimEnd('/')
        if (trimmed.endsWith("/chat/completions")) {
          trimmed.removeSuffix("/chat/completions") + "/models"
        } else {
          provider.modelsUrl
        }
      } else {
        provider.modelsUrl
      }

      val conn = (URL(modelsEndpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = TIMEOUT_MS
        readTimeout = TIMEOUT_MS
        setRequestProperty("Authorization", "Bearer $cleanKey")
        setRequestProperty("Accept", "application/json")
      }
      try {
        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
          ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
          error("${provider.displayName} rejected key (HTTP $code).")
        }
        when (provider) {
          AiProviderType.HUGGINGFACE -> {
            val who = runCatching {
              json.parseToJsonElement(body).jsonObject["name"]?.jsonPrimitive?.content
            }.getOrNull()
            val msg = if (!who.isNullOrBlank()) {
              "HuggingFace verified as @$who (${provider.defaultModels.size} serverless models ready)"
            } else {
              "HuggingFace token verified (${provider.defaultModels.size} serverless models ready)"
            }
            msg to provider.defaultModels
          }
          AiProviderType.OPENROUTER,
          AiProviderType.GROQ,
          AiProviderType.NVIDIA_NIM, -> {
            val parsedModels = runCatching {
              val arr = json.parseToJsonElement(body).jsonObject["data"]?.jsonArray ?: return@runCatching emptyList()
              arr.mapNotNull { elem ->
                val obj = elem.jsonObject
                val id = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                if (provider == AiProviderType.GROQ) {
                  val active = obj["active"]?.jsonPrimitive?.booleanOrNull ?: true
                  val lower = id.lowercase()
                  if (!active || "whisper" in lower || "tts" in lower || "guard" in lower) return@mapNotNull null
                }
                id
              }.distinct()
            }.getOrDefault(emptyList())

            val merged = (provider.defaultModels + parsedModels).distinct().take(40)
            val msg = if (parsedModels.isNotEmpty()) {
              "${provider.displayName} verified (${parsedModels.size} models discovered)"
            } else {
              "${provider.displayName} verified (using ${provider.defaultModels.size} default models)"
            }
            msg to merged
          }
        }
      } finally {
        conn.disconnect()
      }
    }
  }
}
