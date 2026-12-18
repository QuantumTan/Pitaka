package com.pitaka.app.data.update

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubReleaseUpdateSourceTest {

    @Test
    fun parsesValidLatestReleaseWithHttpsApkAsset() = runTest {
        var requestedUrl: String? = null
        val source = GitHubReleaseUpdateSource(
            repositorySlug = "QuantumTan/Pitaka",
            httpGet = { url ->
                requestedUrl = url
                """
                {
                  "tag_name": "v0.2.0",
                  "draft": false,
                  "prerelease": false,
                  "body": "- Faster Quick Add\n- Fixed back navigation",
                  "assets": [
                    {
                      "name": "checksums.txt",
                      "size": 120,
                      "browser_download_url": "https://github.com/QuantumTan/Pitaka/releases/download/v0.2.0/checksums.txt"
                    },
                    {
                      "name": "pitaka-v0.2.0.apk",
                      "size": 13002342,
                      "browser_download_url": "https://github.com/QuantumTan/Pitaka/releases/download/v0.2.0/pitaka-v0.2.0.apk"
                    }
                  ]
                }
                """.trimIndent()
            },
        )

        val result = source.fetchLatestRelease()
        assertTrue(result.isSuccess)
        assertEquals(
            "https://api.github.com/repos/QuantumTan/Pitaka/releases/latest",
            requestedUrl,
        )
        val update = result.getOrThrow()!!
        assertEquals("0.2.0", update.versionName)
        assertEquals("v0.2.0", update.tagName)
        assertEquals("- Faster Quick Add\n- Fixed back navigation", update.releaseNotes)
        assertEquals(
            "https://github.com/QuantumTan/Pitaka/releases/download/v0.2.0/pitaka-v0.2.0.apk",
            update.apkDownloadUrl,
        )
        assertEquals(13_002_342L, update.apkSizeBytes)
        assertEquals("pitaka-v0.2.0.apk", update.assetName)
    }

    @Test
    fun ignoresDraftPrereleaseNonApkAndInsecureHttpAssets() = runTest {
        val source = GitHubReleaseUpdateSource(repositorySlug = "QuantumTan/Pitaka")

        val draft = """
            {"tag_name":"v0.2.0","draft":true,"prerelease":false,"body":"","assets":[
              {"name":"pitaka.apk","size":100,"browser_download_url":"https://example.com/pitaka.apk"}
            ]}
        """.trimIndent()
        assertNull(source.parseReleaseJson(draft))

        val prerelease = """
            {"tag_name":"v0.2.0-beta.1","draft":false,"prerelease":true,"body":"","assets":[
              {"name":"pitaka.apk","size":100,"browser_download_url":"https://example.com/pitaka.apk"}
            ]}
        """.trimIndent()
        assertNull(source.parseReleaseJson(prerelease))

        val noApk = """
            {"tag_name":"v0.2.0","draft":false,"prerelease":false,"body":"","assets":[
              {"name":"notes.txt","size":100,"browser_download_url":"https://example.com/notes.txt"}
            ]}
        """.trimIndent()
        assertNull(source.parseReleaseJson(noApk))

        val httpUrl = """
            {"tag_name":"v0.2.0","draft":false,"prerelease":false,"body":"","assets":[
              {"name":"pitaka.apk","size":100,"browser_download_url":"http://example.com/pitaka.apk"}
            ]}
        """.trimIndent()
        assertNull(source.parseReleaseJson(httpUrl))
    }

    @Test
    fun surfacesTypedErrorsForMalformedJsonIncompleteReleaseAndHttpFailures() = runTest {
        val malformedSource = GitHubReleaseUpdateSource(
            repositorySlug = "QuantumTan/Pitaka",
            httpGet = { "{not-valid-json" },
        )
        assertTrue(malformedSource.fetchLatestRelease().exceptionOrNull() is InvalidReleaseDataException)

        val incompleteSource = GitHubReleaseUpdateSource(
            repositorySlug = "QuantumTan/Pitaka",
            httpGet = {
                """
                {"tag_name":"v0.2.0","draft":false,"prerelease":false,"body":"Notes","assets":[]}
                """.trimIndent()
            },
        )
        assertTrue(incompleteSource.fetchLatestRelease().exceptionOrNull() is IncompleteReleaseException)

        val rateLimitSource = GitHubReleaseUpdateSource(
            repositorySlug = "QuantumTan/Pitaka",
            httpGet = { throw RateLimitException() },
        )
        assertTrue(rateLimitSource.fetchLatestRelease().exceptionOrNull() is RateLimitException)

        val notFoundSource = GitHubReleaseUpdateSource(
            repositorySlug = "QuantumTan/Pitaka",
            httpGet = { throw GitHubReleaseUpdateSource.ReleaseNotFoundException() },
        )
        val notFoundResult = notFoundSource.fetchLatestRelease()
        assertTrue(notFoundResult.isSuccess)
        assertNull(notFoundResult.getOrThrow())
    }

    @Test
    fun returnsNullWithoutNetworkCallWhenRepoSlugBlank() = runTest {
        var called = false
        val source = GitHubReleaseUpdateSource(
            repositorySlug = "  ",
            httpGet = {
                called = true
                error("should not be called")
            },
        )
        val result = source.fetchLatestRelease()
        assertTrue(result.isSuccess)
        assertNull(result.getOrThrow())
        assertEquals(false, called)
    }
}
