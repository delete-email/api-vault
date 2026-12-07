package com.apikeyvault.app.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class AppUpdateInfo(
  val versionName: String,
  val tagName: String,
  val releaseTitle: String,
  val releaseNotes: String,
  val releaseUrl: String,
  val apkDownloadUrl: String?,
)

@Serializable
internal data class GitHubReleaseAssetDto(
  val name: String = "",
  @SerialName("browser_download_url")
  val browserDownloadUrl: String = "",
)

@Serializable
internal data class GitHubReleaseDto(
  @SerialName("tag_name")
  val tagName: String = "",
  val name: String = "",
  val body: String = "",
  @SerialName("html_url")
  val htmlUrl: String = "",
  val draft: Boolean = false,
  val prerelease: Boolean = false,
  val assets: List<GitHubReleaseAssetDto> = emptyList(),
)

class AppUpdateChecker(
  private val transport: HttpProbeTransport = UrlConnectionHttpProbeTransport(),
  private val latestReleaseApiUrl: String = DEFAULT_LATEST_RELEASE_API,
) {

  private val json = Json { ignoreUnknownKeys = true }

  suspend fun checkForUpdate(currentVersion: String): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
    runCatching {
      val response = transport.get(
        HttpProbeRequest(
          url = latestReleaseApiUrl,
          headers = mapOf("Accept" to "application/vnd.github+json"),
        )
      )
      if (response.statusCode !in 200..299 || response.bodySnippet.isBlank()) {
        return@runCatching null
      }
      val release = json.decodeFromString(GitHubReleaseDto.serializer(), response.bodySnippet)
      if (release.draft || release.prerelease || release.tagName.isBlank()) {
        return@runCatching null
      }
      val normalizedRemote = normalizeVersionString(release.tagName)
      if (!isRemoteVersionNewer(currentVersion, normalizedRemote)) {
        return@runCatching null
      }
      val apkUrl = release.assets.firstOrNull {
        it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
      }?.browserDownloadUrl

      AppUpdateInfo(
        versionName = normalizedRemote,
        tagName = release.tagName,
        releaseTitle = release.name.ifBlank { "API Vault ${release.tagName}" },
        releaseNotes = release.body,
        releaseUrl = release.htmlUrl.ifBlank { FALLBACK_RELEASES_URL },
        apkDownloadUrl = apkUrl,
      )
    }
  }

  companion object {
    const val DEFAULT_LATEST_RELEASE_API = "https://api.github.com/repos/vjxkulhari/api-vault/releases/latest"
    const val FALLBACK_RELEASES_URL = "https://github.com/vjxkulhari/api-vault/releases"

    fun normalizeVersionString(raw: String): String =
      raw.trim().removePrefix("v").removePrefix("V").substringBefore('-')

    fun isRemoteVersionNewer(currentVersion: String, remoteVersion: String): Boolean {
      val currentParts = parseNumericSegments(currentVersion)
      val remoteParts = parseNumericSegments(remoteVersion)
      if (remoteParts.isEmpty()) return false
      val maxLen = maxOf(currentParts.size, remoteParts.size)
      for (i in 0 until maxLen) {
        val curr = currentParts.getOrElse(i) { 0 }
        val rem = remoteParts.getOrElse(i) { 0 }
        if (rem != curr) return rem > curr
      }
      return false
    }

    private fun parseNumericSegments(version: String): List<Int> =
      normalizeVersionString(version)
        .split('.')
        .mapNotNull { segment -> segment.takeWhile { it.isDigit() }.toIntOrNull() }
  }
}
