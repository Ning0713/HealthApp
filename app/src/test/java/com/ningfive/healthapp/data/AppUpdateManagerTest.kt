package com.ningfive.healthapp.data

import com.ningfive.healthapp.data.update.AppUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun isNewerVersion_comparesSemanticVersionsAccurately() {
        assertTrue(AppUpdateManager.isNewerVersion("v2.3.0", "2.2.0"))
        assertTrue(AppUpdateManager.isNewerVersion("v2.10.0", "2.2.0"))
        assertTrue(AppUpdateManager.isNewerVersion("3.0.0", "2.9.9"))
        assertTrue(AppUpdateManager.isNewerVersion("v2.2.1", "2.2.0"))

        assertFalse(AppUpdateManager.isNewerVersion("v2.2.0", "2.2.0"))
        assertFalse(AppUpdateManager.isNewerVersion("2.2.0", "2.2.0"))
        assertFalse(AppUpdateManager.isNewerVersion("v2.1.9", "2.2.0"))
        assertFalse(AppUpdateManager.isNewerVersion("v1.9.0", "2.2.0"))
    }

    @Test
    fun parseLatestReleaseJson_extractsVersionChangelogAndApkAsset() {
        val sampleJson = """
            {
              "tag_name": "v2.3.0",
              "name": "轻卡健康 v2.3.0",
              "published_at": "2026-12-01T08:00:00Z",
              "html_url": "https://github.com/Ning0713/HealthApp/releases/tag/v2.3.0",
              "body": "1. 优化 AI 拍照识别速度\n2. 新增更多连锁餐饮食物数据",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 128,
                  "browser_download_url": "https://github.com/Ning0713/HealthApp/releases/download/v2.3.0/checksums.txt"
                },
                {
                  "name": "LightCalHealth-v2.3.0.apk",
                  "size": 13631488,
                  "browser_download_url": "https://github.com/Ning0713/HealthApp/releases/download/v2.3.0/LightCalHealth-v2.3.0.apk"
                }
              ]
            }
        """.trimIndent()

        val manager = AppUpdateManager()
        val info = manager.parseLatestReleaseJson(sampleJson)
        assertEquals("v2.3.0", info.tagName)
        assertEquals("2.3.0", info.versionName)
        assertEquals("2026-12-01", info.publishedAt)
        assertEquals("LightCalHealth-v2.3.0.apk", info.apkAssetName)
        assertEquals(13631488L, info.apkSizeBytes)
        assertTrue(info.apkDownloadUrl!!.endsWith("LightCalHealth-v2.3.0.apk"))
        assertTrue(info.changelog.contains("优化 AI 拍照识别速度"))
    }

    @Test
    fun parseLatestReleaseJson_handlesMissingApkGracefully() {
        val sampleJson = """
            {
              "tag_name": "v2.2.0",
              "name": "v2.2.0",
              "published_at": "2026-11-30T12:00:00Z",
              "html_url": "https://github.com/Ning0713/HealthApp/releases/tag/v2.2.0",
              "body": "",
              "assets": []
            }
        """.trimIndent()

        val manager = AppUpdateManager()
        val info = manager.parseLatestReleaseJson(sampleJson)
        assertEquals("2.2.0", info.versionName)
        assertNull(info.apkAssetName)
        assertNull(info.apkDownloadUrl)
        assertTrue(info.changelog.isNotBlank())
    }
}
