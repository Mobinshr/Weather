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
    fun keepsOnlyChangelogForTheLegacyUpdaterFormat() {
        val body = """
            - ساده‌سازی پنجرهٔ به‌روزرسانی داخلی؛ نمایش فقط فهرست تغییرات نسخه.
            - Package: com.example.weather
            - App version: 3.7.1
            - Version code: 61
            - Minimum Android: 8.0 (API 26)
        """.trimIndent()

        assertEquals(
            "- ساده‌سازی پنجرهٔ به‌روزرسانی داخلی؛ نمایش فقط فهرست تغییرات نسخه.",
            AppUpdateClient.extractReleaseNotes(body)
        )
    }

    @Test
    fun extractsOnlyTheDedicatedChangesSection() {
        val body = """
            ## آب‌وهوای قندیل 3.7.1

            ### تغییرات
            - ساده‌سازی پنجرهٔ به‌روزرسانی داخلی
            - نمایش فقط فهرست تغییرات نسخه

            ### اطلاعات فنی
            - Package: com.example.weather
            - Version code: 61
            - Minimum Android: 8.0 (API 26)
        """.trimIndent()

        assertEquals(
            "- ساده‌سازی پنجرهٔ به‌روزرسانی داخلی\n- نمایش فقط فهرست تغییرات نسخه",
            AppUpdateClient.extractReleaseNotes(body)
        )
    }

    @Test
    fun hidesReleaseMetadataAndImplementationDetailsForOlderReleases() {
        val body = """
            ## آب‌وهوای قندیل 3.7.0

            حذف خودکار فایل APK دانلودشده پس از تأیید موفق نصب توسط اندروید.

            - Package: com.example.weather
            - App version: 3.7.0
            - Version code: 60
            - APK file: app-release.apk
            - Minimum Android: 8.0 (API 26)
            - Kotlin + Jetpack Compose
            - امضای نهایی APK با طرح‌های V1، V2 و V3
            - بازطراحی کارت اصلی دما و یکپارچه‌سازی کارت‌ها و پیش‌بینی‌ها
        """.trimIndent()

        assertEquals(
            "حذف خودکار فایل APK دانلودشده پس از تأیید موفق نصب توسط اندروید.\n" +
                "- بازطراحی کارت اصلی دما و یکپارچه‌سازی کارت‌ها و پیش‌بینی‌ها",
            AppUpdateClient.extractReleaseNotes(body)
        )
    }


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
