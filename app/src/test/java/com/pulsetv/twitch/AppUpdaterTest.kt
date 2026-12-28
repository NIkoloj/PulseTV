package com.pulsetv.twitch

import com.pulsetv.twitch.data.update.AppUpdater
import com.pulsetv.twitch.data.update.UpdateCheckResult
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    private val updater = AppUpdater(
        httpClient = OkHttpClient(),
        json = Json { ignoreUnknownKeys = true },
        githubRepo = "NIkoloj/PulseTV",
        currentVersion = "1.1.0",
    )

    @Test
    fun isNewerVersion_handlesSemanticComparisons() {
        assertTrue(AppUpdater.isNewerVersion("v1.2.0", "1.1.0"))
        assertTrue(AppUpdater.isNewerVersion("1.10.0", "1.2.0"))
        assertTrue(AppUpdater.isNewerVersion("2.0.0", "1.9.9"))
        assertFalse(AppUpdater.isNewerVersion("v1.1.0", "1.1.0"))
        assertFalse(AppUpdater.isNewerVersion("v1.0.9", "1.1.0"))
        assertFalse(AppUpdater.isNewerVersion("1.1.0", "1.1.0-debug"))
    }

    @Test
    fun parseReleaseCheck_findsApkAssetAndNewerVersion() {
        val sampleJson = """
            {
              "tag_name": "v1.2.0",
              "name": "PulseTV v1.2.0",
              "body": "Быстрее плеер и новый дизайн",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "PulseTV-v1.2.0.apk",
                  "size": 2500000,
                  "browser_download_url": "https://github.com/NIkoloj/PulseTV/releases/download/v1.2.0/PulseTV-v1.2.0.apk"
                }
              ]
            }
        """.trimIndent()

        val result = updater.parseReleaseCheck(sampleJson, "1.1.0")
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val release = (result as UpdateCheckResult.UpdateAvailable).release
        assertEquals("1.2.0", release.versionName)
        assertEquals("v1.2.0", release.tagName)
        assertEquals("PulseTV-v1.2.0.apk", release.apkFileName)
    }

    @Test
    fun parseReleaseCheck_returnsUpToDateWhenVersionSame() {
        val sampleJson = """
            {
              "tag_name": "v1.1.0",
              "assets": [
                {"name": "PulseTV.apk", "browser_download_url": "https://example.com/a.apk"}
              ]
            }
        """.trimIndent()

        assertEquals(UpdateCheckResult.UpToDate, updater.parseReleaseCheck(sampleJson, "1.1.0"))
    }
}
