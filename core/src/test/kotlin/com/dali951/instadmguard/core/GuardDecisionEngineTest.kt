package com.dali951.instadmguard.core

import org.junit.Assert.assertEquals
import org.junit.Test

class GuardDecisionEngineTest {

    @Test
    fun returnsAllowAndHideShieldWhenMasterDisabledOrPaused() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val reels = ScreenClassification(InstagramScreenState.REELS, itemSignature = "reel by @a")

        val disabled = GuardSettings(masterEnabled = false)
        assertEquals(GuardAction.AllowAndHideShield, engine.evaluate(reels, disabled, nowMs = 1_000L))

        val paused = GuardSettings(masterEnabled = true, pauseUntilEpochMs = 5_000L)
        assertEquals(GuardAction.AllowAndHideShield, engine.evaluate(reels, paused, nowMs = 2_000L))
    }

    @Test
    fun blocksReelsImmediatelyInStrictModeAndHonors400msCooldown() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, visualShieldEnabled = true, allowSingleDmMedia = false)
        val reels = ScreenClassification(InstagramScreenState.REELS, itemSignature = "reel by @a")

        assertEquals(
            GuardAction.NavigateBack(showShield = true, countAsBlock = true),
            engine.evaluate(reels, settings, nowMs = 1_000L)
        )

        // Within 400ms cooldown: hold shield without spamming duplicate BACK
        assertEquals(
            GuardAction.HoldShieldCooldown,
            engine.evaluate(reels, settings, nowMs = 1_250L)
        )

        // At 1_400ms cooldown expires: fires BACK again if still stuck on Reels
        assertEquals(
            GuardAction.NavigateBack(showShield = true, countAsBlock = true),
            engine.evaluate(reels, settings, nowMs = 1_400L)
        )
    }

    @Test
    fun suppressesDuplicateClicksWithin400msCooldownWhileKeepingShieldUp() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, visualShieldEnabled = true)
        val feed = ScreenClassification(InstagramScreenState.OUTSIDE_DM, dmButtonNodeIndex = 7)

        assertEquals(
            GuardAction.ClickNode(nodeIndex = 7, showShield = true),
            engine.evaluate(feed, settings, nowMs = 2_000L)
        )
        assertEquals(
            GuardAction.HoldShieldCooldown,
            engine.evaluate(feed, settings, nowMs = 2_120L)
        )
        assertEquals(
            GuardAction.HoldShieldCooldown,
            engine.evaluate(feed, settings, nowMs = 2_399L)
        )
        // Once DM Inbox arrives, shield hides immediately even inside the 400ms window!
        val inbox = ScreenClassification(InstagramScreenState.DM_INBOX)
        assertEquals(
            GuardAction.AllowAndHideShield,
            engine.evaluate(inbox, settings, nowMs = 2_220L)
        )
    }

    @Test
    fun bouncesBackIntoDmInboxWhenPressingBackFromInboxToHomeFeed() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, visualShieldEnabled = true)

        // User is in DM Inbox
        engine.evaluate(ScreenClassification(InstagramScreenState.DM_INBOX), settings, nowMs = 5_000L)

        // User swipes Back -> Instagram lands on Home Feed with DM button at index 4
        val feedAfterBack = ScreenClassification(InstagramScreenState.OUTSIDE_DM, dmButtonNodeIndex = 4)
        assertEquals(
            GuardAction.ClickNode(nodeIndex = 4, showShield = true),
            engine.evaluate(feedAfterBack, settings, nowMs = 5_300L)
        )
    }

    @Test
    fun usesHomeTabBridgeWhenOnExploreWithoutDmButton() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, visualShieldEnabled = false)

        val explore = ScreenClassification(
            state = InstagramScreenState.OUTSIDE_DM,
            dmButtonNodeIndex = null,
            homeTabNodeIndex = 11
        )
        assertEquals(
            GuardAction.ClickNode(nodeIndex = 11, showShield = false),
            engine.evaluate(explore, settings, nowMs = 3_000L)
        )

        // Inside a Story/Modal where neither DM button nor Home tab exists -> NavigateBack
        val storyModal = ScreenClassification(
            state = InstagramScreenState.OUTSIDE_DM,
            dmButtonNodeIndex = null,
            homeTabNodeIndex = null
        )
        assertEquals(
            GuardAction.NavigateBack(showShield = false, countAsBlock = true),
            engine.evaluate(storyModal, settings, nowMs = 3_500L)
        )
    }

    @Test
    fun allowsSingleDmSharedReelFromDmThreadThenBlocksOnVerticalScrollOrSignatureChange() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, visualShieldEnabled = true, allowSingleDmMedia = true)

        // 1. User is in DM_THREAD
        assertEquals(
            GuardAction.AllowAndHideShield,
            engine.evaluate(ScreenClassification(InstagramScreenState.DM_THREAD), settings, nowMs = 10_000L)
        )

        // 2. Taps shared Reel inside DM -> allowed!
        val reel1 = ScreenClassification(InstagramScreenState.REELS, itemSignature = "reel by @friend1")
        assertEquals(
            GuardAction.AllowAndHideShield,
            engine.evaluate(reel1, settings, nowMs = 10_400L)
        )

        // 3. Initial layout scroll jitter within 600ms settle window -> still allowed
        assertEquals(
            GuardAction.AllowAndHideShield,
            engine.evaluate(reel1, settings, nowMs = 10_700L, isScrollEvent = true, scrollOrientation = ScrollOrientation.VERTICAL)
        )

        // 4. User swipes vertically after settle window (11_200ms) -> immediately blocked back to DM!
        assertEquals(
            GuardAction.NavigateBack(showShield = true, countAsBlock = true),
            engine.evaluate(reel1, settings, nowMs = 11_200L, isScrollEvent = true, scrollOrientation = ScrollOrientation.VERTICAL)
        )
    }

    @Test
    fun allowsHorizontalCarouselSwipeButBlocksVerticalScrollOnSinglePost() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, visualShieldEnabled = true, allowSingleDmMedia = true)

        engine.evaluate(ScreenClassification(InstagramScreenState.DM_THREAD), settings, nowMs = 20_000L)

        val post = ScreenClassification(InstagramScreenState.SINGLE_POST, itemSignature = "friend_account")
        assertEquals(GuardAction.AllowAndHideShield, engine.evaluate(post, settings, nowMs = 20_300L))

        // Horizontal swipe across carousel slides 1 -> 2 -> 3 after settle window is ALLOWED
        assertEquals(
            GuardAction.AllowAndHideShield,
            engine.evaluate(post, settings, nowMs = 21_500L, isScrollEvent = true, scrollOrientation = ScrollOrientation.HORIZONTAL)
        )

        // Vertical scroll down into suggested posts is BLOCKED
        assertEquals(
            GuardAction.NavigateBack(showShield = true, countAsBlock = true),
            engine.evaluate(post, settings, nowMs = 22_000L, isScrollEvent = true, scrollOrientation = ScrollOrientation.VERTICAL)
        )
    }

    @Test
    fun doesNotGrantSingleMediaAllowanceFromThreadDetailsOrDmInbox() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, visualShieldEnabled = true, allowSingleDmMedia = true)

        // Entering from DM_AUXILIARY (e.g., Thread Details -> Profile -> Reel) must NOT allow Reel
        engine.evaluate(ScreenClassification(InstagramScreenState.DM_AUXILIARY), settings, nowMs = 30_000L)
        val reel = ScreenClassification(InstagramScreenState.REELS, itemSignature = "reel by @someone")
        assertEquals(
            GuardAction.NavigateBack(showShield = true, countAsBlock = true),
            engine.evaluate(reel, settings, nowMs = 30_300L)
        )

        // Entering from DM_INBOX must NOT allow Reel
        engine.evaluate(ScreenClassification(InstagramScreenState.DM_INBOX), settings, nowMs = 35_000L)
        assertEquals(
            GuardAction.NavigateBack(showShield = true, countAsBlock = true),
            engine.evaluate(reel, settings, nowMs = 35_300L)
        )
    }

    @Test
    fun doesNotFireNavigateBackOnTransientSplashOrLoadingFrames() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, visualShieldEnabled = true)

        assertEquals(
            GuardAction.AllowAndHideShield,
            engine.evaluate(ScreenClassification(InstagramScreenState.TRANSIENT), settings, nowMs = 500L)
        )
    }

    @Test
    fun allowsSingleDmSharedMediaEvenAfterReadingDmThreadForMinutes() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, visualShieldEnabled = true, allowSingleDmMedia = true)

        // User opens DM_THREAD and reads silently for 45 seconds before tapping shared Reel
        engine.evaluate(ScreenClassification(InstagramScreenState.DM_THREAD), settings, nowMs = 1_000L)
        // Transient frame during transition preserves DM_THREAD context
        engine.evaluate(ScreenClassification(InstagramScreenState.TRANSIENT), settings, nowMs = 46_000L)

        val sharedReel = ScreenClassification(InstagramScreenState.REELS, itemSignature = "reel by @friend")
        assertEquals(
            GuardAction.AllowAndHideShield,
            engine.evaluate(sharedReel, settings, nowMs = 46_150L)
        )
    }

    @Test
    fun clicksBottomMiddleMessagesTabDirectlyWhenReelsTabIsSelected() {
        val engine = GuardDecisionEngine(cooldownMs = 400L)
        val settings = GuardSettings(masterEnabled = true, visualShieldEnabled = true, allowSingleDmMedia = false)

        val reelsTabWithBottomDmButton = ScreenClassification(
            state = InstagramScreenState.REELS,
            dmButtonNodeIndex = 5,
            itemSignature = "reel by @random"
        )
        assertEquals(
            GuardAction.ClickNode(nodeIndex = 5, showShield = true, countAsBlock = true),
            engine.evaluate(reelsTabWithBottomDmButton, settings, nowMs = 1_000L)
        )
    }
}
