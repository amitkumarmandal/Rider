package com.rider.app.core.model

import kotlinx.serialization.Serializable

@Serializable
data class LocationProviderConfig(
  val isTomTomEnabled: Boolean = false,
  val defaultCountrySet: String = "IN",
  val enableTrafficFlowOverlay: Boolean = true,
  val enableFuzzySearch: Boolean = true,
  val enableLiveRouting: Boolean = true,
  val dailyLimit: Int = 2500,
  val dailyUsed: Int = 0,
  val lastCheckSuccess: Boolean = false,
  val lastCheckMessage: String = "Enter a TomTom API key and verify connection",
  val updatedAtEpochMs: Long = 0L,
)

@Serializable
enum class AiProviderType(
  val id: String,
  val displayName: String,
  val endpointUrl: String,
  val modelsUrl: String,
  val badge: String,
  val defaultModels: List<String>,
) {
  OPENROUTER(
    id = "OPENROUTER",
    displayName = "OpenRouter.ai",
    endpointUrl = "https://openrouter.ai/api/v1/chat/completions",
    modelsUrl = "https://openrouter.ai/api/v1/models",
    badge = "MULTI-MODEL",
    defaultModels = listOf(
      "google/gemini-2.0-flash-001",
      "deepseek/deepseek-r1-distill-llama-70b",
      "nvidia/nemotron-3-ultra-550b-a55b:free",
      "meta-llama/llama-3.3-70b-instruct",
      "anthropic/claude-3.5-sonnet",
      "openai/gpt-4o-mini",
      "qwen/qwen-2.5-coder-32b-instruct",
      "openrouter/free",
    ),
  ),
  GROQ(
    id = "GROQ",
    displayName = "Groq Cloud LPU",
    endpointUrl = "https://api.groq.com/openai/v1/chat/completions",
    modelsUrl = "https://api.groq.com/openai/v1/models",
    badge = "LPU SPEED",
    defaultModels = listOf(
      "llama-3.3-70b-versatile",
      "llama-3.1-8b-instant",
      "deepseek-r1-distill-llama-70b",
      "gemma2-9b-it",
      "qwen-2.5-32b",
    ),
  ),
  NVIDIA_NIM(
    id = "NVIDIA_NIM",
    displayName = "NVIDIA NIM Microservice",
    endpointUrl = "https://integrate.api.nvidia.com/v1/chat/completions",
    modelsUrl = "https://integrate.api.nvidia.com/v1/models",
    badge = "NIM GPU",
    defaultModels = listOf(
      "nvidia/llama-3.3-nemotron-super-49b-v1",
      "nvidia/nemotron-3-ultra-550b-a55b",
      "meta/llama-3.3-70b-instruct",
      "deepseek-ai/deepseek-r1",
      "mistralai/mistral-large-2-instruct",
    ),
  ),
  HUGGINGFACE(
    id = "HUGGINGFACE",
    displayName = "HuggingFace Inference",
    endpointUrl = "https://router.huggingface.co/hf-inference/v1/chat/completions",
    modelsUrl = "https://huggingface.co/api/whoami-v2",
    badge = "SERVERLESS",
    defaultModels = listOf(
      "deepseek-ai/DeepSeek-V3",
      "deepseek-ai/DeepSeek-R1",
      "meta-llama/Meta-Llama-3-70B-Instruct",
      "meta-llama/Meta-Llama-3-8B-Instruct",
      "mistralai/Mistral-7B-Instruct-v0.3",
      "Qwen/Qwen2.5-Coder-32B-Instruct",
    ),
  ),
}

@Serializable
data class AiProviderSettings(
  val selectedModel: String = "",
  val customEndpointUrl: String = "",
  val isVerified: Boolean = false,
  val lastStatusMessage: String = "API key not configured",
  val availableModels: List<String> = emptyList(),
)

@Serializable
data class AiIntegrationConfig(
  val activeProvider: AiProviderType = AiProviderType.OPENROUTER,
  val autoFallbackEnabled: Boolean = true,
  val providers: Map<AiProviderType, AiProviderSettings> = emptyMap(),
  val updatedAtEpochMs: Long = 0L,
) {
  fun settingsFor(provider: AiProviderType): AiProviderSettings {
    val current = providers[provider]
    return if (current != null) {
      if (current.selectedModel.isBlank()) {
        current.copy(selectedModel = provider.defaultModels.firstOrNull().orEmpty())
      } else {
        current
      }
    } else {
      AiProviderSettings(
        selectedModel = provider.defaultModels.firstOrNull().orEmpty(),
        availableModels = provider.defaultModels,
      )
    }
  }
}
