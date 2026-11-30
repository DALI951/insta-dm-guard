package com.dali951.instadmguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun comparesMultiDigitRunNumbersNumericallyNotLexicographically() {
        assertTrue(VersionComparator.isRemoteVersionNewer(installedVersion = "1.0.9", remoteTag = "v1.0.10"))
        assertFalse(VersionComparator.isRemoteVersionNewer(installedVersion = "1.0.12", remoteTag = "v1.0.12"))
        assertFalse(VersionComparator.isRemoteVersionNewer(installedVersion = "1.0.15", remoteTag = "v1.0.9"))
    }

    @Test
    fun handlesPreReleaseSuffixesAndLeadingVPrefix() {
        assertTrue(VersionComparator.isRemoteVersionNewer(installedVersion = "v1.0.2-beta", remoteTag = "V1.0.3"))
        assertTrue(VersionComparator.isRemoteVersionNewer(installedVersion = "1.2", remoteTag = "1.2.1"))
        assertFalse(VersionComparator.isRemoteVersionNewer(installedVersion = "1.0.1", remoteTag = ""))
    }

    @Test
    fun prefersExactInstaDmGuardApkOverVersionedApkAndFallsBackCleanly() {
        val fallback = "https://github.com/DALI951/insta-dm-guard/releases/latest/download/InstaDMGuard.apk"
        val both = listOf(
            GithubAssetCandidate("InstaDMGuard-v1.0.4.apk", "https://example.com/versioned.apk"),
            GithubAssetCandidate("InstaDMGuard.apk", "https://example.com/stable.apk")
        )
        assertEquals("https://example.com/stable.apk", ReleaseAssetSelector.pickApkUrl(both, fallback))

        val onlyVersioned = listOf(
            GithubAssetCandidate("checksums.txt", "https://example.com/checksums.txt"),
            GithubAssetCandidate("InstaDMGuard-v1.0.4.apk", "https://example.com/versioned.apk")
        )
        assertEquals("https://example.com/versioned.apk", ReleaseAssetSelector.pickApkUrl(onlyVersioned, fallback))

        assertEquals(fallback, ReleaseAssetSelector.pickApkUrl(emptyList(), fallback))
    }
}
