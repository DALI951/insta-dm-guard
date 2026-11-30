package com.dali951.instadmguard.core

import org.junit.Assert.assertEquals
import org.junit.Test

class GuardDecisionEngineTest {

    @Test
    fun returnsAllowWhenMasterDisabledOrPaused() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val reels = ScreenClassification(InstagramScreenState.REELS, itemSignature = "reel by @a")

        val disabled = GuardSettings(masterEnabled = false)
        assertEquals(GuardAction.Allow, engine.evaluate(reels, disabled, nowMs = 1_000L))

        val paused = GuardSettings(masterEnabled = true, pauseUntilEpochMs = 5_000L)
        assertEquals(GuardAction.Allow, engine.evaluate(reels, paused, nowMs = 2_000L))
    }

    @Test
    fun blocksReelsImmediatelyInStrictModeAndHonors400msCooldown() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, allowSingleDmMedia = false)
        val reels = ScreenClassification(InstagramScreenState.REELS, itemSignature = "reel by @a")

        assertEquals(
            GuardAction.NavigateBack(countAsBlock = true),
            engine.evaluate(reels, settings, nowMs = 1_000L)
        )

        // Within 400ms cooldown: wait without spamming duplicate BACK
        assertEquals(
            GuardAction.WaitCooldown,
            engine.evaluate(reels, settings, nowMs = 1_250L)
        )

        // At 1_400ms cooldown expires: fires BACK again if still stuck on Reels
        assertEquals(
            GuardAction.NavigateBack(countAsBlock = true),
            engine.evaluate(reels, settings, nowMs = 1_400L)
        )
    }

    @Test
    fun suppressesDuplicateClicksWithin400msCooldown() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true)
        val feed = ScreenClassification(InstagramScreenState.OUTSIDE_DM, dmButtonNodeIndex = 7)

        assertEquals(
            GuardAction.ClickNode(nodeIndex = 7),
            engine.evaluate(feed, settings, nowMs = 2_000L)
        )
        assertEquals(
            GuardAction.WaitCooldown,
            engine.evaluate(feed, settings, nowMs = 2_120L)
        )
        assertEquals(
            GuardAction.WaitCooldown,
            engine.evaluate(feed, settings, nowMs = 2_399L)
        )
        // Once DM Inbox arrives, allow immediately
        val inbox = ScreenClassification(InstagramScreenState.DM_INBOX)
        assertEquals(
            GuardAction.Allow,
            engine.evaluate(inbox, settings, nowMs = 2_220L)
        )
    }

    @Test
    fun bouncesBackIntoDmInboxWhenPressingBackFromInboxToHomeFeed() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true)

        engine.evaluate(ScreenClassification(InstagramScreenState.DM_INBOX), settings, nowMs = 5_000L)

        val feedAfterBack = ScreenClassification(InstagramScreenState.OUTSIDE_DM, dmButtonNodeIndex = 4)
        assertEquals(
            GuardAction.ClickNode(nodeIndex = 4),
            engine.evaluate(feedAfterBack, settings, nowMs = 5_300L)
        )
    }

    @Test
    fun usesHomeTabBridgeWhenOnExploreWithoutDmButton() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true)

        val explore = ScreenClassification(
            state = InstagramScreenState.OUTSIDE_DM,
            dmButtonNodeIndex = null,
            homeTabNodeIndex = 11
        )
        assertEquals(
            GuardAction.ClickNode(nodeIndex = 11),
            engine.evaluate(explore, settings, nowMs = 3_000L)
        )

        val storyModal = ScreenClassification(
            state = InstagramScreenState.OUTSIDE_DM,
            dmButtonNodeIndex = null,
            homeTabNodeIndex = null
        )
        assertEquals(
            GuardAction.NavigateBack(countAsBlock = true),
            engine.evaluate(storyModal, settings, nowMs = 3_500L)
        )
    }

    @Test
    fun allowsSingleDmSharedReelFromDmThreadThenBlocksOnVerticalScrollOrSignatureChange() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, allowSingleDmMedia = true)

        assertEquals(
            GuardAction.Allow,
            engine.evaluate(ScreenClassification(InstagramScreenState.DM_THREAD), settings, nowMs = 10_000L)
        )

        val reel1 = ScreenClassification(InstagramScreenState.REELS, itemSignature = "reel by @friend1")
        assertEquals(
            GuardAction.Allow,
            engine.evaluate(reel1, settings, nowMs = 10_400L)
        )

        assertEquals(
            GuardAction.Allow,
            engine.evaluate(reel1, settings, nowMs = 10_700L, isScrollEvent = true, scrollOrientation = ScrollOrientation.VERTICAL)
        )

        assertEquals(
            GuardAction.NavigateBack(countAsBlock = true),
            engine.evaluate(reel1, settings, nowMs = 11_200L, isScrollEvent = true, scrollOrientation = ScrollOrientation.VERTICAL)
        )
    }

    @Test
    fun allowsHorizontalCarouselSwipeButBlocksVerticalScrollOnSinglePost() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, allowSingleDmMedia = true)

        engine.evaluate(ScreenClassification(InstagramScreenState.DM_THREAD), settings, nowMs = 20_000L)

        val post = ScreenClassification(InstagramScreenState.SINGLE_POST, itemSignature = "friend_account")
        assertEquals(GuardAction.Allow, engine.evaluate(post, settings, nowMs = 20_300L))

        assertEquals(
            GuardAction.Allow,
            engine.evaluate(post, settings, nowMs = 21_500L, isScrollEvent = true, scrollOrientation = ScrollOrientation.HORIZONTAL)
        )

        assertEquals(
            GuardAction.NavigateBack(countAsBlock = true),
            engine.evaluate(post, settings, nowMs = 22_000L, isScrollEvent = true, scrollOrientation = ScrollOrientation.VERTICAL)
        )
    }

    @Test
    fun doesNotGrantSingleMediaAllowanceFromThreadDetailsOrDmInbox() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, allowSingleDmMedia = true)

        engine.evaluate(ScreenClassification(InstagramScreenState.DM_AUXILIARY), settings, nowMs = 30_000L)
        val reel = ScreenClassification(InstagramScreenState.REELS, itemSignature = "reel by @someone")
        assertEquals(
            GuardAction.NavigateBack(countAsBlock = true),
            engine.evaluate(reel, settings, nowMs = 30_300L)
        )

        engine.evaluate(ScreenClassification(InstagramScreenState.DM_INBOX), settings, nowMs = 35_000L)
        assertEquals(
            GuardAction.NavigateBack(countAsBlock = true),
            engine.evaluate(reel, settings, nowMs = 35_300L)
        )
    }

    @Test
    fun doesNotFireNavigateBackOnTransientSplashOrLoadingFrames() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true)

        assertEquals(
            GuardAction.Allow,
            engine.evaluate(ScreenClassification(InstagramScreenState.TRANSIENT), settings, nowMs = 500L)
        )
    }

    @Test
    fun allowsSingleDmSharedMediaEvenAfterReadingDmThreadForMinutes() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, allowSingleDmMedia = true)

        engine.evaluate(ScreenClassification(InstagramScreenState.DM_THREAD), settings, nowMs = 1_000L)
        engine.evaluate(ScreenClassification(InstagramScreenState.TRANSIENT), settings, nowMs = 46_000L)

        val sharedReel = ScreenClassification(InstagramScreenState.REELS, itemSignature = "reel by @friend")
        assertEquals(
            GuardAction.Allow,
            engine.evaluate(sharedReel, settings, nowMs = 46_150L)
        )
    }

    @Test
    fun clicksBottomMiddleMessagesTabDirectlyWhenReelsTabIsSelected() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, allowSingleDmMedia = false)

        val reelsTabWithBottomDmButton = ScreenClassification(
            state = InstagramScreenState.REELS,
            dmButtonNodeIndex = 5,
            itemSignature = "reel by @random"
        )
        assertEquals(
            GuardAction.ClickNode(nodeIndex = 5, countAsBlock = true),
            engine.evaluate(reelsTabWithBottomDmButton, settings, nowMs = 1_000L)
        )
    }

    @Test
    fun jumpsToDmsOnColdLaunchThenMasksFeedUnderStoriesWhenUserOpensHomeTab() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true)
        val homeScreen = ScreenClassification(
            state = InstagramScreenState.HOME_FEED,
            dmButtonNodeIndex = 7,
            storiesTrayBottomPx = 540,
            bottomBarTopPx = 2220
        )

        // 1. Cold launch on Home Feed -> auto-clicks bottom-middle Messages tab!
        assertEquals(
            GuardAction.ClickNode(nodeIndex = 7),
            engine.evaluate(homeScreen, settings, nowMs = 1_000L)
        )

        // 2. Lands in DM Inbox -> session is now active inside Instagram
        assertEquals(
            GuardAction.Allow,
            engine.evaluate(ScreenClassification(InstagramScreenState.DM_INBOX), settings, nowMs = 1_250L)
        )

        // 3. User manually taps Home tab to check Stories -> stays on Home and masks everything underneath Stories!
        assertEquals(
            GuardAction.MaskHomeFeedUnderStories(topPx = 540, bottomPx = 2220),
            engine.evaluate(homeScreen, settings, nowMs = 3_000L)
        )

        // 4. User taps a Story circle -> fullscreen Story viewer opens, mask hides immediately (Allow)
        assertEquals(
            GuardAction.Allow,
            engine.evaluate(ScreenClassification(InstagramScreenState.DM_AUXILIARY), settings, nowMs = 4_000L)
        )

        // 5. User closes Story back to Home tab -> mask re-covers the feed underneath Stories
        assertEquals(
            GuardAction.MaskHomeFeedUnderStories(topPx = 540, bottomPx = 2220),
            engine.evaluate(homeScreen, settings, nowMs = 8_000L)
        )

        // 6. User leaves Instagram and re-opens later -> cold launch jumps straight to Messages again!
        engine.onInstagramBackgrounded()
        assertEquals(
            GuardAction.ClickNode(nodeIndex = 7),
            engine.evaluate(homeScreen, settings, nowMs = 20_000L)
        )
    }
}
