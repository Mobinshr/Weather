package com.example.weather

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class AppUpdateAssetTest {

    @Test
    fun selectsTheApkDeclaredByReleaseMetadata() {
        val release = JSONObject(
            """
            {
              "body": "- APK file: qandil-weather-v3.6.23.apk",
              "assets": [
                {"name": "qandil-weather-v3.6.23.apk"}
              ]
            }
            """.trimIndent()
        )

        val asset = AppUpdateClient.findApkAsset(release)

        assertEquals("qandil-weather-v3.6.23.apk", asset.getString("name"))
    }

    @Test
    fun prefersLegacyStableNameForInstalledUpdaterCompatibility() {
        val release = JSONObject(
            """
            {
              "body": "- APK file: missing-versioned-file.apk",
              "assets": [
                {"name": "app-release.apk"},
                {"name": "notes.txt"}
              ]
            }
            """.trimIndent()
        )

        val asset = AppUpdateClient.findApkAsset(release)

        assertEquals("app-release.apk", asset.getString("name"))
    }

    @Test
    fun selectsSingleApkWhenReleaseMetadataDoesNotDeclareAName() {
        val release = JSONObject(
            """
            {
              "body": "- App version: 3.6.23",
              "assets": [
                {"name": "qandil-weather.apk"}
              ]
            }
            """.trimIndent()
        )

        val asset = AppUpdateClient.findApkAsset(release)

        assertEquals("qandil-weather.apk", asset.getString("name"))
    }

    @Test(expected = IOException::class)
    fun refusesAmbiguousApkAssetsWithoutMetadata() {
        val release = JSONObject(
            """
            {
              "body": "- App version: 3.6.23",
              "assets": [
                {"name": "first.apk"},
                {"name": "second.apk"}
              ]
            }
            """.trimIndent()
        )

        AppUpdateClient.findApkAsset(release)
    }
}
