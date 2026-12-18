package com.pitaka.app.data.update

import com.pitaka.app.domain.model.AppVersion
import com.pitaka.app.domain.model.AvailableUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class GitHubReleaseUpdateSource(
    private val repositorySlug: String,
    private val httpGet: (String) -> String = ::defaultHttpGet,
) : UpdateReleaseSource {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override suspend fun fetchLatestRelease(): Result<AvailableUpdate?> = withContext(Dispatchers.IO) {
        val cleanSlug = repositorySlug.trim().trim('/')
        if (cleanSlug.isEmpty() || !cleanSlug.contains('/')) {
            return@withContext Result.success(null)
        }
        runCatching {
            val endpoint = "https://api.github.com/repos/$cleanSlug/releases/latest"
            val raw = httpGet(endpoint)
            if (raw.isBlank()) {
                throw InvalidReleaseDataException("GitHub returned an empty release payload")
            }
            parseReleaseJsonOrThrow(raw)
        }.recoverCatching { error ->
            if (error is ReleaseNotFoundException) {
                null
            } else {
                throw error
            }
        }
    }

    internal fun parseReleaseJson(rawJson: String): AvailableUpdate? =
        runCatching { parseReleaseJsonOrThrow(rawJson) }.getOrNull()

    internal fun parseReleaseJsonOrThrow(rawJson: String): AvailableUpdate? {
        val dto = try {
            json.decodeFromString<GitHubReleaseDto>(rawJson)
        } catch (error: Throwable) {
            throw InvalidReleaseDataException("Could not parse GitHub release JSON: ${error.message}")
        }
        if (dto.draft || dto.prerelease) return null

        val trimmedTag = dto.tagName.trim()
        val parsedVersion = AppVersion.parse(trimmedTag)
            ?: throw InvalidReleaseDataException("Unrecognized release version tag '$trimmedTag'")

        val apkAsset = dto.assets.firstOrNull { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) &&
                asset.browserDownloadUrl.startsWith("https://", ignoreCase = true)
        } ?: throw IncompleteReleaseException(trimmedTag)

        return AvailableUpdate(
            versionName = parsedVersion.toString(),
            tagName = trimmedTag,
            releaseNotes = dto.body.orEmpty().trim(),
            apkDownloadUrl = apkAsset.browserDownloadUrl.trim(),
            apkSizeBytes = apkAsset.size.coerceAtLeast(0L),
            assetName = apkAsset.name.trim(),
        )
    }

    @Serializable
    private data class GitHubReleaseDto(
        @SerialName("tag_name")
        val tagName: String = "",
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val body: String? = null,
        val assets: List<GitHubAssetDto> = emptyList(),
    )

    @Serializable
    private data class GitHubAssetDto(
        val name: String = "",
        val size: Long = 0L,
        @SerialName("browser_download_url")
        val browserDownloadUrl: String = "",
    )

    internal class ReleaseNotFoundException : IOException("No published GitHub release found")

    companion object {
        private const val CONNECT_TIMEOUT_MS = 6_000
        private const val READ_TIMEOUT_MS = 8_000

        private fun defaultHttpGet(urlString: String): String {
            val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Pitaka-Android-Updater")
            }
            return try {
                val code = connection.responseCode
                val rateLimitRemaining = connection.getHeaderField("X-RateLimit-Remaining")?.trim()
                when {
                    code == HttpURLConnection.HTTP_NOT_FOUND -> throw ReleaseNotFoundException()
                    code == 429 || (code == HttpURLConnection.HTTP_FORBIDDEN && rateLimitRemaining == "0") ->
                        throw RateLimitException()
                    code !in 200..299 -> throw HttpStatusException(code, "GitHub API returned HTTP $code")
                    else -> connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
            } finally {
                connection.disconnect()
            }
        }
    }
}
