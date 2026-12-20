package com.chargelink.app

import com.chargelink.app.domain.logic.VersionComparator
import com.chargelink.app.util.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateLogicTest {

    @Test
    fun `compara versiones numericamente y no como texto`() {
        assertTrue(VersionComparator.isNewer("1.0.10", "1.0.9"))
        assertTrue(VersionComparator.isNewer("v1.1.0", "1.0.2"))
        assertTrue(VersionComparator.isNewer("2.0", "1.9.9"))
        assertFalse(VersionComparator.isNewer("1.0.2", "1.0.2"))
        assertFalse(VersionComparator.isNewer("1.0.1", "1.0.2"))
    }

    @Test
    fun `ignora sufijos y ceros finales`() {
        assertEquals(0, VersionComparator.compare("1.0", "1.0.0"))
        assertEquals(0, VersionComparator.compare("1.2.0-beta", "1.2.0"))
        assertEquals(0, VersionComparator.compare("V1.2", "1.2"))
    }

    @Test
    fun `parseRelease toma el apk de release y su sha256`() {
        val json = """
            {
              "tag_name": "v1.1.0",
              "html_url": "https://github.com/o/r/releases/tag/v1.1.0",
              "body": "Novedades",
              "assets": [
                {"name": "ChargeLinkDesktop.exe", "browser_download_url": "https://x/exe", "size": 10},
                {"name": "ChargeLink-debug.apk", "browser_download_url": "https://x/debug", "size": 20},
                {"name": "ChargeLink-1.1.0.apk", "browser_download_url": "https://x/apk",
                 "size": 1234, "digest": "sha256:abcdef"}
              ]
            }
        """.trimIndent()
        val info = UpdateChecker.parseRelease(json)
        assertEquals("1.1.0", info.latestVersion)
        assertEquals("https://x/apk", info.apkUrl)
        assertEquals(1234L, info.apkSize)
        assertEquals("abcdef", info.apkSha256)
        assertEquals("Novedades", info.notes)
    }

    @Test
    fun `parseRelease sin apk deja la url nula`() {
        val info = UpdateChecker.parseRelease("""{"tag_name": "1.2.0", "assets": []}""")
        assertEquals("1.2.0", info.latestVersion)
        assertNull(info.apkUrl)
        assertNull(info.apkSha256)
    }
}
