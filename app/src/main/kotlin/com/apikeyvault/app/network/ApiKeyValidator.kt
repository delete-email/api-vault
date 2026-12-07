package com.apikeyvault.app.network

import com.apikeyvault.app.model.ApiKeyEntry
import com.apikeyvault.app.model.KeyValidationStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class KeyValidationResult(
  val status: KeyValidationStatus,
  val message: String,
  val platformName: String,
  val checkedAtMillis: Long = System.currentTimeMillis(),
)

data class HttpProbeRequest(
  val url: String,
  val headers: Map<String, String> = emptyMap(),
)

data class HttpProbeResponse(
  val statusCode: Int,
  val bodySnippet: String = "",
)

fun interface HttpProbeTransport {
  suspend fun get(request: HttpProbeRequest): HttpProbeResponse
}

class UrlConnectionHttpProbeTransport : HttpProbeTransport {
  override suspend fun get(request: HttpProbeRequest): HttpProbeResponse = withContext(Dispatchers.IO) {
    val connection = (URL(request.url).openConnection() as HttpURLConnection).apply {
      requestMethod = "GET"
      connectTimeout = 10_000
      readTimeout = 10_000
      instanceFollowRedirects = true
      setRequestProperty("User-Agent", "APIVault-Android/1.0")
      request.headers.forEach { (key, value) -> setRequestProperty(key, value) }
    }
    try {
      val code = connection.responseCode
      val stream = if (code in 200..299) connection.inputStream else connection.errorStream
      val snippet = stream?.bufferedReader()?.use { reader ->
        val sb = StringBuilder()
        val buf = CharArray(4096)
        var total = 0
        while (total < 65_536) {
          val read = reader.read(buf, 0, minOf(buf.size, 65_536 - total))
          if (read <= 0) break
          sb.append(buf, 0, read)
          total += read
        }
        sb.toString()
      }.orEmpty()
      HttpProbeResponse(statusCode = code, bodySnippet = snippet)
    } finally {
      connection.disconnect()
    }
  }
}

internal data class ValidationSpec(
  val platformName: String,
  val url: String,
  val headers: Map<String, String>,
  val treat400BodyAsInvalid: Boolean = false,
  val allowCustomEndpointSemantics: Boolean = false,
)

class ApiKeyValidator(
  private val transport: HttpProbeTransport = UrlConnectionHttpProbeTransport(),
) {

  suspend fun validate(entry: ApiKeyEntry): KeyValidationResult =
    validate(
      serviceName = entry.serviceName,
      apiKey = entry.apiKey,
      endpointOrBaseUrl = entry.endpointOrBaseUrl,
    )

  suspend fun validate(
    serviceName: String,
    apiKey: String,
    endpointOrBaseUrl: String = "",
  ): KeyValidationResult {
    val trimmedKey = apiKey.trim()
    if (trimmedKey.isEmpty()) {
      return KeyValidationResult(
        status = KeyValidationStatus.INVALID,
        message = "API key is empty",
        platformName = serviceName.ifBlank { "Unknown" },
      )
    }

    val spec = resolveSpec(
      serviceName = serviceName.trim(),
      apiKey = trimmedKey,
      endpointOrBaseUrl = endpointOrBaseUrl.trim(),
    ) ?: return KeyValidationResult(
      status = KeyValidationStatus.UNSUPPORTED,
      message = "No automatic check for this service yet",
      platformName = serviceName.ifBlank { "Custom" },
    )

    return try {
      val response = transport.get(HttpProbeRequest(url = spec.url, headers = spec.headers))
      interpretResponse(spec, response)
    } catch (io: IOException) {
      KeyValidationResult(
        status = KeyValidationStatus.ERROR,
        message = "Network error: ${io.message ?: "Unable to reach ${spec.platformName}"}",
        platformName = spec.platformName,
      )
    } catch (e: Exception) {
      KeyValidationResult(
        status = KeyValidationStatus.ERROR,
        message = e.message ?: "Validation failed",
        platformName = spec.platformName,
      )
    }
  }

  private fun interpretResponse(
    spec: ValidationSpec,
    response: HttpProbeResponse,
  ): KeyValidationResult {
    val code = response.statusCode
    val bodyLower = response.bodySnippet.lowercase()
    return when {
      code in 200..299 -> {
        KeyValidationResult(
          status = KeyValidationStatus.WORKING,
          message = "${spec.platformName} key verified (HTTP $code)",
          platformName = spec.platformName,
        )
      }
      code == 429 -> {
        KeyValidationResult(
          status = KeyValidationStatus.RATE_LIMITED,
          message = "${spec.platformName} rate limit / quota hit (HTTP 429)",
          platformName = spec.platformName,
        )
      }
      code == 401 -> {
        KeyValidationResult(
          status = KeyValidationStatus.INVALID,
          message = "Invalid or revoked ${spec.platformName} key (HTTP 401)",
          platformName = spec.platformName,
        )
      }
      code == 403 -> {
        val looksRateLimited = "rate limit" in bodyLower || "quota" in bodyLower
        if (looksRateLimited) {
          KeyValidationResult(
            status = KeyValidationStatus.RATE_LIMITED,
            message = "${spec.platformName} rate limit / quota exceeded (HTTP 403)",
            platformName = spec.platformName,
          )
        } else {
          KeyValidationResult(
            status = KeyValidationStatus.INVALID,
            message = "Unauthorized or invalid ${spec.platformName} key (HTTP 403)",
            platformName = spec.platformName,
          )
        }
      }
      code == 400 && spec.treat400BodyAsInvalid -> {
        val invalid = "api_key_invalid" in bodyLower ||
          "api key not valid" in bodyLower ||
          "invalid_api_key" in bodyLower ||
          "invalid token" in bodyLower ||
          "unauthorized" in bodyLower
        KeyValidationResult(
          status = if (invalid) KeyValidationStatus.INVALID else KeyValidationStatus.ERROR,
          message = if (invalid) {
            "Invalid ${spec.platformName} key (HTTP 400)"
          } else {
            "${spec.platformName} rejected request (HTTP 400)"
          },
          platformName = spec.platformName,
        )
      }
      spec.allowCustomEndpointSemantics && (code == 404 || code == 405) -> {
        KeyValidationResult(
          status = KeyValidationStatus.UNSUPPORTED,
          message = "Custom URL returned HTTP $code (needs a readable GET endpoint)",
          platformName = spec.platformName,
        )
      }
      else -> {
        KeyValidationResult(
          status = KeyValidationStatus.ERROR,
          message = "${spec.platformName} returned HTTP $code",
          platformName = spec.platformName,
        )
      }
    }
  }

  internal fun resolveSpec(
    serviceName: String,
    apiKey: String,
    endpointOrBaseUrl: String,
  ): ValidationSpec? {
    val name = serviceName.lowercase()
    val endpoint = endpointOrBaseUrl.lowercase()

    // 1. High-confidence key prefix detection first
    when {
      apiKey.startsWith("AIza") -> return geminiSpec(apiKey)
      apiKey.startsWith("sk-ant-") -> return anthropicSpec(apiKey)
      apiKey.startsWith("gsk_") -> return bearerSpec("Groq", "https://api.groq.com/openai/v1/models", apiKey)
      apiKey.startsWith("sk-or-") -> return bearerSpec("OpenRouter", "https://openrouter.ai/api/v1/key", apiKey)
      apiKey.startsWith("hf_") -> return bearerSpec("Hugging Face", "https://huggingface.co/api/whoami-v2", apiKey)
      apiKey.startsWith("github_pat_") ||
        apiKey.startsWith("ghp_") ||
        apiKey.startsWith("gho_") ||
        apiKey.startsWith("ghu_") ||
        apiKey.startsWith("ghs_") -> return githubSpec(apiKey)
      apiKey.startsWith("glpat-") -> return gitlabSpec(apiKey, endpointOrBaseUrl)
      apiKey.startsWith("re_") -> return bearerSpec("Resend", "https://api.resend.com/domains", apiKey)
      apiKey.startsWith("r8_") -> return bearerSpec("Replicate", "https://api.replicate.com/v1/account", apiKey)
      apiKey.startsWith("sk_live_") ||
        apiKey.startsWith("sk_test_") ||
        apiKey.startsWith("rk_live_") ||
        apiKey.startsWith("rk_test_") -> return bearerSpec("Stripe", "https://api.stripe.com/v1/balance", apiKey)
      apiKey.startsWith("dop_v1_") -> return bearerSpec("DigitalOcean", "https://api.digitalocean.com/v2/account", apiKey)
      apiKey.startsWith("xai-") -> return bearerSpec("xAI", "https://api.x.ai/v1/models", apiKey)
      apiKey.startsWith("sk-proj-") || apiKey.startsWith("sk-svcacct-") ->
        return bearerSpec("OpenAI", "https://api.openai.com/v1/models", apiKey)
    }

    // 2. Service name & endpoint matching
    return when {
      "anthropic" in name || "claude" in name || "anthropic.com" in endpoint ->
        anthropicSpec(apiKey)
      "gemini" in name || "google ai" in name || "aistudio" in name || "generativelanguage.googleapis.com" in endpoint ->
        geminiSpec(apiKey)
      "groq" in name || "groq.com" in endpoint ->
        bearerSpec("Groq", "https://api.groq.com/openai/v1/models", apiKey)
      "openrouter" in name || "openrouter.ai" in endpoint ->
        bearerSpec("OpenRouter", "https://openrouter.ai/api/v1/key", apiKey)
      "mistral" in name || "mistral.ai" in endpoint ->
        bearerSpec("Mistral", "https://api.mistral.ai/v1/models", apiKey)
      "deepseek" in name || "deepseek.com" in endpoint ->
        bearerSpec("DeepSeek", "https://api.deepseek.com/models", apiKey)
      "together" in name || "together.xyz" in endpoint ->
        bearerSpec("Together AI", "https://api.together.xyz/v1/models", apiKey)
      "xai" in name || "grok" in name || "api.x.ai" in endpoint ->
        bearerSpec("xAI", "https://api.x.ai/v1/models", apiKey)
      "openai" in name || "chatgpt" in name || "api.openai.com" in endpoint || apiKey.startsWith("sk-") ->
        bearerSpec("OpenAI", "https://api.openai.com/v1/models", apiKey)
      "github" in name || "github.com" in endpoint ->
        githubSpec(apiKey)
      "gitlab" in name || "gitlab.com" in endpoint ->
        gitlabSpec(apiKey, endpointOrBaseUrl)
      "hugging" in name || "huggingface" in name || "hf.co" in endpoint ->
        bearerSpec("Hugging Face", "https://huggingface.co/api/whoami-v2", apiKey)
      "stripe" in name || "stripe.com" in endpoint ->
        bearerSpec("Stripe", "https://api.stripe.com/v1/balance", apiKey)
      "resend" in name || "resend.com" in endpoint ->
        bearerSpec("Resend", "https://api.resend.com/domains", apiKey)
      "replicate" in name || "replicate.com" in endpoint ->
        bearerSpec("Replicate", "https://api.replicate.com/v1/account", apiKey)
      "cohere" in name || "cohere.com" in endpoint || "cohere.ai" in endpoint ->
        bearerSpec("Cohere", "https://api.cohere.com/v1/models", apiKey)
      "elevenlabs" in name || "eleven labs" in name || "elevenlabs.io" in endpoint ->
        ValidationSpec(
          platformName = "ElevenLabs",
          url = "https://api.elevenlabs.io/v1/user",
          headers = mapOf("xi-api-key" to apiKey),
        )
      "digitalocean" in name || "digital ocean" in name || "digitalocean.com" in endpoint ->
        bearerSpec("DigitalOcean", "https://api.digitalocean.com/v2/account", apiKey)
      "vercel" in name || "vercel.com" in endpoint ->
        bearerSpec("Vercel", "https://api.vercel.com/v2/user", apiKey)
      "netlify" in name || "netlify.com" in endpoint ->
        bearerSpec("Netlify", "https://api.netlify.com/api/v1/user", apiKey)
      "cloudflare" in name || "cloudflare.com" in endpoint ->
        bearerSpec("Cloudflare", "https://api.cloudflare.com/client/v4/user/tokens/verify", apiKey)
      "supabase" in name || "supabase.co" in endpoint -> {
        val base = endpointOrBaseUrl.trimEnd('/')
        if (base.startsWith("https://")) {
          ValidationSpec(
            platformName = "Supabase",
            url = "$base/rest/v1/",
            headers = mapOf(
              "apikey" to apiKey,
              "Authorization" to "Bearer $apiKey",
            ),
            allowCustomEndpointSemantics = true,
          )
        } else {
          null
        }
      }
      endpoint.startsWith("https://") -> {
        ValidationSpec(
          platformName = serviceName.ifBlank { "Custom Endpoint" },
          url = endpointOrBaseUrl,
          headers = mapOf("Authorization" to "Bearer $apiKey"),
          allowCustomEndpointSemantics = true,
        )
      }
      else -> null
    }
  }

  private fun bearerSpec(platformName: String, url: String, apiKey: String): ValidationSpec =
    ValidationSpec(
      platformName = platformName,
      url = url,
      headers = mapOf("Authorization" to "Bearer $apiKey"),
    )

  private fun anthropicSpec(apiKey: String): ValidationSpec =
    ValidationSpec(
      platformName = "Anthropic",
      url = "https://api.anthropic.com/v1/models",
      headers = mapOf(
        "x-api-key" to apiKey,
        "anthropic-version" to "2023-06-01",
      ),
    )

  private fun geminiSpec(apiKey: String): ValidationSpec {
    val encoded = URLEncoder.encode(apiKey, StandardCharsets.UTF_8.name())
    return ValidationSpec(
      platformName = "Gemini",
      url = "https://generativelanguage.googleapis.com/v1beta/models?key=$encoded",
      headers = emptyMap(),
      treat400BodyAsInvalid = true,
    )
  }

  private fun githubSpec(apiKey: String): ValidationSpec =
    ValidationSpec(
      platformName = "GitHub",
      url = "https://api.github.com/user",
      headers = mapOf(
        "Authorization" to "Bearer $apiKey",
        "Accept" to "application/vnd.github+json",
      ),
    )

  private fun gitlabSpec(apiKey: String, endpointOrBaseUrl: String): ValidationSpec {
    val base = if (endpointOrBaseUrl.startsWith("https://")) {
      endpointOrBaseUrl.trimEnd('/').substringBefore("/api/")
    } else {
      "https://gitlab.com"
    }
    return ValidationSpec(
      platformName = "GitLab",
      url = "$base/api/v4/user",
      headers = mapOf("PRIVATE-TOKEN" to apiKey),
    )
  }
}
