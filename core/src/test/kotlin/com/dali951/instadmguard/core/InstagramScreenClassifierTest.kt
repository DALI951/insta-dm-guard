package com.dali951.instadmguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class InstagramScreenClassifierTest {

    @Test
    fun classifiesDmInboxByViewIdsAndFolderTabs() {
        val idInboxNodes = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/direct_inbox_container"),
            UiNode(index = 1, parentIndex = 0, viewId = "com.instagram.android:id/row_inbox_container")
        )
        assertEquals(
            InstagramScreenState.DM_INBOX,
            InstagramScreenClassifier.classify(idInboxNodes).state
        )

        val frenchTabsNodes = listOf(
            UiNode(index = 0, parentIndex = null, text = "Messages"),
            UiNode(index = 1, parentIndex = 0, text = "Principal", isSelected = true),
            UiNode(index = 2, parentIndex = 0, text = "Général"),
            UiNode(index = 3, parentIndex = 0, text = "Demandes")
        )
        assertEquals(
            InstagramScreenState.DM_INBOX,
            InstagramScreenClassifier.classify(frenchTabsNodes).state
        )

        val arabicTabsNodes = listOf(
            UiNode(index = 0, parentIndex = null, text = "الرسائل"),
            UiNode(index = 1, parentIndex = 0, text = "الأساسية", isSelected = true),
            UiNode(index = 2, parentIndex = 0, text = "العامة"),
            UiNode(index = 3, parentIndex = 0, text = "الطلبات")
        )
        assertEquals(
            InstagramScreenState.DM_INBOX,
            InstagramScreenClassifier.classify(arabicTabsNodes).state
        )
    }

    @Test
    fun classifiesDmThreadByMessageComposerInEnFrAr() {
        val enThread = listOf(
            UiNode(index = 0, parentIndex = null, text = "Alex"),
            UiNode(index = 1, parentIndex = 0, hintText = "Message...", className = "android.widget.EditText", isEditable = true)
        )
        assertEquals(InstagramScreenState.DM_THREAD, InstagramScreenClassifier.classify(enThread).state)

        val frThread = listOf(
            UiNode(index = 0, parentIndex = null, text = "Sami"),
            UiNode(index = 1, parentIndex = 0, text = "Votre message...", className = "android.widget.EditText")
        )
        assertEquals(InstagramScreenState.DM_THREAD, InstagramScreenClassifier.classify(frThread).state)

        val arThread = listOf(
            UiNode(index = 0, parentIndex = null, text = "كريم"),
            UiNode(index = 1, parentIndex = 0, hintText = "مراسلة...", className = "android.widget.EditText", isEditable = true)
        )
        assertEquals(InstagramScreenState.DM_THREAD, InstagramScreenClassifier.classify(arThread).state)
    }

    @Test
    fun classifiesDmCallCameraThreadDetailsAndBrowserLiteAsDmAuxiliary() {
        val callScreen = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/ig_call_root"),
            UiNode(index = 1, parentIndex = 0, contentDesc = "End call", isClickable = true)
        )
        assertEquals(InstagramScreenState.DM_AUXILIARY, InstagramScreenClassifier.classify(callScreen).state)

        val cameraSheet = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/direct_camera_capture_root")
        )
        assertEquals(InstagramScreenState.DM_AUXILIARY, InstagramScreenClassifier.classify(cameraSheet).state)

        val threadDetails = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/direct_thread_detail_fragment")
        )
        assertEquals(InstagramScreenState.DM_AUXILIARY, InstagramScreenClassifier.classify(threadDetails).state)

        val inAppBrowser = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/browser_lite_root_container")
        )
        assertEquals(InstagramScreenState.DM_AUXILIARY, InstagramScreenClassifier.classify(inAppBrowser).state)
    }

    @Test
    fun classifiesDirectSearchFocusedInputAsDmAuxiliary() {
        val directSearchFocused = listOf(
            UiNode(index = 0, parentIndex = null, contentDesc = "Back", isClickable = true),
            UiNode(
                index = 1,
                parentIndex = 0,
                hintText = "Search",
                className = "android.widget.EditText",
                isEditable = true,
                isFocused = true
            ),
            UiNode(index = 2, parentIndex = 0, text = "Recent")
        )
        assertEquals(
            InstagramScreenState.DM_AUXILIARY,
            InstagramScreenClassifier.classify(directSearchFocused).state
        )
    }

    @Test
    fun prioritizesReelsOverMessageTextInsideReelCaption() {
        val reelWithMessageCaption = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/clips_viewer_view_pager"),
            UiNode(index = 1, parentIndex = 0, contentDesc = "Reel by @funnycreator"),
            UiNode(index = 2, parentIndex = 0, text = "Message... me for collab!"),
            UiNode(index = 3, parentIndex = 0, text = "Send message", isClickable = true)
        )
        val result = InstagramScreenClassifier.classify(reelWithMessageCaption)
        assertEquals(InstagramScreenState.REELS, result.state)
        assertEquals("reel by @funnycreator", result.itemSignature)
    }

    @Test
    fun detectsHomeFeedAndFindsClickableParentOfTopRightDmIcon() {
        val homeFeedWithParentClickable = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/main_feed_container"),
            UiNode(index = 1, parentIndex = 0, isClickable = true, bounds = NodeBounds(940, 80, 1060, 200)),
            UiNode(index = 2, parentIndex = 1, contentDesc = "3 unread messages", isClickable = false),
            UiNode(index = 3, parentIndex = 0, contentDesc = "Home", isSelected = true, isClickable = true)
        )
        val result = InstagramScreenClassifier.classify(homeFeedWithParentClickable, screenWidth = 1080, screenHeight = 2400)
        assertEquals(InstagramScreenState.OUTSIDE_DM, result.state)
        assertEquals(1, result.dmButtonNodeIndex)

        // Litho stripped viewId & contentDesc: geometry fallback picks rightmost top-bar clickable button
        val lithoStrippedFeed = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/feed_view_pager"),
            UiNode(index = 1, parentIndex = 0, isClickable = true, bounds = NodeBounds(800, 90, 910, 190)), // Notifications heart
            UiNode(index = 2, parentIndex = 0, isClickable = true, bounds = NodeBounds(940, 90, 1055, 190)), // Top-right DM icon
            UiNode(index = 3, parentIndex = 0, contentDesc = "Home", isSelected = true, isClickable = true, bounds = NodeBounds(0, 2240, 216, 2400))
        )
        val geoResult = InstagramScreenClassifier.classify(lithoStrippedFeed, screenWidth = 1080, screenHeight = 2400)
        assertEquals(InstagramScreenState.OUTSIDE_DM, geoResult.state)
        assertEquals(2, geoResult.dmButtonNodeIndex)
    }

    @Test
    fun detectsExploreGridAndExtractsHomeTabBridgeIndex() {
        val exploreNodes = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/explore_grid_container"),
            UiNode(index = 1, parentIndex = 0, contentDesc = "Search and explore", isSelected = true, isClickable = true),
            UiNode(index = 2, parentIndex = 0, isClickable = true),
            UiNode(index = 3, parentIndex = 2, contentDesc = "Accueil", isClickable = false)
        )
        val result = InstagramScreenClassifier.classify(exploreNodes)
        assertEquals(InstagramScreenState.OUTSIDE_DM, result.state)
        assertEquals(null, result.dmButtonNodeIndex)
        assertEquals(2, result.homeTabNodeIndex)
    }

    @Test
    fun classifiesContextualSinglePostWhenNoFeedTabSelected() {
        val singleSharedPost = listOf(
            UiNode(index = 0, parentIndex = null, contentDesc = "Back", isClickable = true),
            UiNode(index = 1, parentIndex = 0, viewId = "com.instagram.android:id/row_feed_profile_header_textview_layout", text = "friend_account"),
            UiNode(index = 2, parentIndex = 0, viewId = "com.instagram.android:id/row_feed_photo_profile_imageview"),
            UiNode(index = 3, parentIndex = 0, viewId = "com.instagram.android:id/carousel_page_indicator", text = "1/4")
        )
        val result = InstagramScreenClassifier.classify(singleSharedPost)
        assertEquals(InstagramScreenState.SINGLE_POST, result.state)
        assertNotNull(result.itemSignature)
    }
}
