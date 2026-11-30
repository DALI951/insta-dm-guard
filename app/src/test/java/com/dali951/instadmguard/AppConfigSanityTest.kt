package com.dali951.instadmguard

import org.junit.Assert.assertEquals
import org.junit.Test

class AppConfigSanityTest {

    @Test
    fun targetInstagramPackageAndRepoSlugMatchSpec() {
        assertEquals("com.instagram.android", InstagramGuardService.INSTAGRAM_PACKAGE)
        assertEquals(400L, InstagramGuardService.ACTION_COOLDOWN_MS)
        assertEquals("DALI951/insta-dm-guard", GitHubUpdater.GITHUB_REPO_SLUG)
        assertEquals(300_000L, PauseTimerService.PAUSE_DURATION_MS)
    }
}
