package com.apikeyvault.app.ui.vault

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

object PlatformIconResolver {

  private val knownPlatformDomains = mapOf(
    "openai" to "openai.com",
    "chatgpt" to "openai.com",
    "gpt" to "openai.com",
    "anthropic" to "anthropic.com",
    "claude" to "anthropic.com",
    "gemini" to "gemini.google.com",
    "google" to "google.com",
    "google cloud" to "cloud.google.com",
    "gcp" to "cloud.google.com",
    "firebase" to "firebase.google.com",
    "github" to "github.com",
    "gitlab" to "gitlab.com",
    "stripe" to "stripe.com",
    "aws" to "aws.amazon.com",
    "amazon" to "amazon.com",
    "azure" to "azure.microsoft.com",
    "microsoft" to "microsoft.com",
    "cloudflare" to "cloudflare.com",
    "supabase" to "supabase.com",
    "vercel" to "vercel.com",
    "netlify" to "netlify.com",
    "groq" to "groq.com",
    "huggingface" to "huggingface.co",
    "hugging face" to "huggingface.co",
    "replicate" to "replicate.com",
    "perplexity" to "perplexity.ai",
    "mistral" to "mistral.ai",
    "cohere" to "cohere.com",
    "elevenlabs" to "elevenlabs.io",
    "twilio" to "twilio.com",
    "sendgrid" to "sendgrid.com",
    "resend" to "resend.com",
    "slack" to "slack.com",
    "discord" to "discord.com",
    "notion" to "notion.so",
    "linear" to "linear.app",
    "figma" to "figma.com",
    "shopify" to "shopify.com",
    "mongodb" to "mongodb.com",
    "atlas" to "mongodb.com",
    "pinecone" to "pinecone.io",
    "datadog" to "datadoghq.com",
    "sentry" to "sentry.io",
    "postman" to "postman.com",
    "deepseek" to "deepseek.com",
    "grok" to "x.ai",
    "xai" to "x.ai",
    "openrouter" to "openrouter.ai",
    "together" to "together.ai",
    "docker" to "docker.com",
    "razorpay" to "razorpay.com",
    "paytm" to "paytm.com",
    "digitalocean" to "digitalocean.com",
    "heroku" to "heroku.com",
    "twitch" to "twitch.tv",
    "spotify" to "spotify.com",
    "youtube" to "youtube.com",
    "telegram" to "telegram.org",
    "whatsapp" to "whatsapp.com",
    "meta" to "meta.com",
    "reddit" to "reddit.com",
    "twitter" to "x.com",
    "cursor" to "cursor.com",
    "algolia" to "algolia.com",
    "auth0" to "auth0.com",
    "clerk" to "clerk.com",
    "neon" to "neon.tech",
    "upstash" to "upstash.com",
    "redis" to "redis.io",
    "mapbox" to "mapbox.com",
    "cloudinary" to "cloudinary.com",
    "firecrawl" to "firecrawl.dev",
    "cerebras" to "cerebras.ai",
    "nvidia" to "nvidia.com",
    "paypal" to "paypal.com",
    "asana" to "asana.com",
    "jira" to "atlassian.com",
    "atlassian" to "atlassian.com",
    "dropbox" to "dropbox.com",
    "zoom" to "zoom.us",
  )

  fun resolveDomain(
    serviceName: String,
    apiKey: String,
    endpointUrl: String = "",
  ): String? {
    extractHostFromUrl(endpointUrl)?.let { return it }

    detectDomainFromKeyPrefix(apiKey.trim())?.let { return it }

    val cleanedName = serviceName.trim().lowercase()
    if (cleanedName.isBlank()) return null

    // Exact or substring match in known platforms
    knownPlatformDomains[cleanedName]?.let { return it }
    knownPlatformDomains.entries.firstOrNull { (key, _) ->
      cleanedName.contains(key)
    }?.let { return it.value }

    // Direct domain typed by user (e.g. "api.example.com" or "mistral.ai")
    if ('.' in cleanedName && ' ' !in cleanedName) {
      return cleanedName.removePrefix("https://").removePrefix("http://").substringBefore("/")
    }

    // Fallback: infer "<slug>.com" from the platform name
    val slug = cleanedName.replace(Regex("[^a-z0-9]"), "")
    return if (slug.length >= 2) "$slug.com" else null
  }

  private fun detectDomainFromKeyPrefix(key: String): String? {
    if (key.isEmpty()) return null
    return when {
      key.startsWith("sk-ant-") -> "anthropic.com"
      key.startsWith("sk-proj-") || key.startsWith("sk-svcacct-") -> "openai.com"
      key.startsWith("sk-or-") -> "openrouter.ai"
      key.startsWith("sk-") && key.length >= 20 -> "openai.com"
      key.startsWith("AIza") -> "ai.google.dev"
      key.startsWith("ghp_") || key.startsWith("gho_") || key.startsWith("github_pat_") -> "github.com"
      key.startsWith("glpat-") -> "gitlab.com"
      key.startsWith("sk_live_") || key.startsWith("sk_test_") ||
        key.startsWith("pk_live_") || key.startsWith("pk_test_") ||
        key.startsWith("rk_live_") -> "stripe.com"
      key.startsWith("AKIA") || key.startsWith("ASIA") -> "aws.amazon.com"
      key.startsWith("sbp_") -> "supabase.com"
      key.startsWith("xoxb-") || key.startsWith("xoxp-") -> "slack.com"
      key.startsWith("SG.") -> "sendgrid.com"
      key.startsWith("re_") -> "resend.com"
      key.startsWith("hf_") -> "huggingface.co"
      key.startsWith("r8_") -> "replicate.com"
      key.startsWith("gsk_") -> "groq.com"
      key.startsWith("pplx-") -> "perplexity.ai"
      key.startsWith("nvapi-") -> "nvidia.com"
      key.startsWith("dop_v1_") -> "digitalocean.com"
      key.startsWith("npm_") -> "npmjs.com"
      key.startsWith("fc-") -> "firecrawl.dev"
      key.startsWith("csk-") -> "cerebras.ai"
      key.startsWith("rzp_") -> "razorpay.com"
      else -> null
    }
  }

  private fun extractHostFromUrl(urlString: String): String? {
    val trimmed = urlString.trim()
    if (trimmed.isEmpty()) return null
    val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
      trimmed
    } else {
      "https://$trimmed"
    }
    return runCatching {
      val host = URI(normalized).host?.lowercase()?.removePrefix("www.") ?: return null
      val parts = host.split(".")
      if (parts.size >= 3 && (parts[0] == "api" || parts[0] == "v1" || parts[0] == "gateway")) {
        parts.drop(1).joinToString(".")
      } else {
        host
      }
    }.getOrNull()
  }
}

object PlatformIconCache {
  private val memoryCache = ConcurrentHashMap<String, ImageBitmap>()
  private val negativeCache = ConcurrentHashMap.newKeySet<String>()

  suspend fun loadIcon(context: Context, domain: String): ImageBitmap? {
    memoryCache[domain]?.let { return it }
    if (negativeCache.contains(domain)) return null

    return withContext(Dispatchers.IO) {
      val cacheDir = File(context.cacheDir, "platform_icons").apply { mkdirs() }
      val safeName = domain.replace(Regex("[^a-zA-Z0-9._-]"), "_")
      val cacheFile = File(cacheDir, "$safeName.png")

      if (cacheFile.exists() && cacheFile.length() > 0) {
        val bytes = runCatching { cacheFile.readBytes() }.getOrNull()
        val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        if (bmp != null) {
          val imageBitmap = bmp.asImageBitmap()
          memoryCache[domain] = imageBitmap
          return@withContext imageBitmap
        }
      }

      val candidates = listOf(
        "https://www.google.com/s2/favicons?domain=$domain&sz=128",
        "https://icons.duckduckgo.com/ip3/$domain.ico",
      )

      var bestBitmap: Bitmap? = null
      for (url in candidates) {
        val decoded = downloadBitmap(url)
        if (decoded != null && decoded.width >= 24 && decoded.height >= 24) {
          bestBitmap = decoded
          break
        }
        if (decoded != null && bestBitmap == null) {
          bestBitmap = decoded
        }
      }

      if (bestBitmap != null) {
        runCatching {
          val out = ByteArrayOutputStream()
          bestBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
          cacheFile.writeBytes(out.toByteArray())
        }
        val imageBitmap = bestBitmap.asImageBitmap()
        memoryCache[domain] = imageBitmap
        imageBitmap
      } else {
        negativeCache.add(domain)
        null
      }
    }
  }

  suspend fun loadImageUrl(context: Context, url: String, cacheKey: String): ImageBitmap? {
    memoryCache[cacheKey]?.let { return it }
    if (negativeCache.contains(cacheKey)) return null

    return withContext(Dispatchers.IO) {
      val cacheDir = File(context.cacheDir, "platform_icons").apply { mkdirs() }
      val safeName = cacheKey.replace(Regex("[^a-zA-Z0-9._-]"), "_")
      val cacheFile = File(cacheDir, "$safeName.png")

      if (cacheFile.exists() && cacheFile.length() > 0) {
        val bytes = runCatching { cacheFile.readBytes() }.getOrNull()
        val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        if (bmp != null) {
          val imageBitmap = bmp.asImageBitmap()
          memoryCache[cacheKey] = imageBitmap
          return@withContext imageBitmap
        }
      }

      val downloaded = downloadBitmap(url)
      if (downloaded != null) {
        runCatching {
          val out = ByteArrayOutputStream()
          downloaded.compress(Bitmap.CompressFormat.PNG, 100, out)
          cacheFile.writeBytes(out.toByteArray())
        }
        val imageBitmap = downloaded.asImageBitmap()
        memoryCache[cacheKey] = imageBitmap
        imageBitmap
      } else {
        negativeCache.add(cacheKey)
        null
      }
    }
  }

  private fun downloadBitmap(urlString: String): Bitmap? = runCatching {
    val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
      connectTimeout = 4_000
      readTimeout = 4_000
      instanceFollowRedirects = true
      setRequestProperty("User-Agent", "APIVault-Android/1.0")
    }
    try {
      if (connection.responseCode !in 200..299) return@runCatching null
      connection.inputStream.use { stream ->
        BitmapFactory.decodeStream(stream)
      }
    } finally {
      connection.disconnect()
    }
  }.getOrNull()
}
