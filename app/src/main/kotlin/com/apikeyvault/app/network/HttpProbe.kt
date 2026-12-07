package com.apikeyvault.app.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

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
