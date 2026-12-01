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
    fun detectsHomeFeedAndIgnoresTopRightExternalMessengerForBottomMiddleMessagesTab() {
        // Exact 2025/2026 Instagram layout: Top-right has external "Messenger" launcher,
        // while internal Instagram Messages sits in the bottom bar in the middle (Tab 3 of 5).
        val modernHomeFeed = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/main_feed_container"),
            UiNode(index = 1, parentIndex = 0, contentDesc = "Notifications", isClickable = true, bounds = NodeBounds(810, 80, 920, 190)),
            UiNode(index = 2, parentIndex = 0, contentDesc = "Messenger", isClickable = true, bounds = NodeBounds(940, 80, 1060, 190)),
            // 5-tab bottom bar (y = 2220..2400 on 1080x2400)
            UiNode(index = 3, parentIndex = 0, contentDesc = "Home", isSelected = true, isClickable = true, bounds = NodeBounds(0, 2220, 216, 2400)),
            UiNode(index = 4, parentIndex = 0, contentDesc = "Reels", isClickable = true, bounds = NodeBounds(216, 2220, 432, 2400)),
            UiNode(index = 5, parentIndex = 0, isClickable = true, bounds = NodeBounds(432, 2220, 648, 2400)),
            UiNode(index = 6, parentIndex = 5, contentDesc = "Messages, 2 unread", isClickable = false, bounds = NodeBounds(480, 2250, 600, 2370)),
            UiNode(index = 7, parentIndex = 0, contentDesc = "Search and explore", isClickable = true, bounds = NodeBounds(648, 2220, 864, 2400)),
            UiNode(index = 8, parentIndex = 0, contentDesc = "Profile", isClickable = true, bounds = NodeBounds(864, 2220, 1080, 2400))
        )
        val result = InstagramScreenClassifier.classify(modernHomeFeed, screenWidth = 1080, screenHeight = 2400)
        assertEquals(InstagramScreenState.HOME_FEED, result.state)
        assertEquals(5, result.dmButtonNodeIndex)

        // Litho stripped labels on bottom bar: geometry picks the middle bottom tab (index 5) and NEVER top-right (index 2)!
        val lithoStrippedModernFeed = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/feed_view_pager"),
            UiNode(index = 1, parentIndex = 0, isClickable = true, bounds = NodeBounds(800, 90, 910, 190)),
            UiNode(index = 2, parentIndex = 0, isClickable = true, bounds = NodeBounds(940, 90, 1055, 190)),
            UiNode(index = 3, parentIndex = 0, contentDesc = "Home", isSelected = true, isClickable = true, bounds = NodeBounds(0, 2220, 216, 2400)),
            UiNode(index = 4, parentIndex = 0, isClickable = true, bounds = NodeBounds(216, 2220, 432, 2400)),
            UiNode(index = 5, parentIndex = 0, isClickable = true, bounds = NodeBounds(432, 2220, 648, 2400)),
            UiNode(index = 6, parentIndex = 0, isClickable = true, bounds = NodeBounds(648, 2220, 864, 2400)),
            UiNode(index = 7, parentIndex = 0, isClickable = true, bounds = NodeBounds(864, 2220, 1080, 2400))
        )
        val geoResult = InstagramScreenClassifier.classify(lithoStrippedModernFeed, screenWidth = 1080, screenHeight = 2400)
        assertEquals(InstagramScreenState.HOME_FEED, geoResult.state)
        assertEquals(5, geoResult.dmButtonNodeIndex)
    }

    @Test
    fun allowsStoriesHighlightsNotesAndInstancesAndExtractsHomeStoriesTrayBounds() {
        // 1. Fullscreen Story viewer (Instagram internally names Story viewer "reel_viewer_*")
        val storyViewerNodes = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/reel_viewer_root"),
            UiNode(index = 1, parentIndex = 0, contentDesc = "Story by @bestfriend"),
            UiNode(index = 2, parentIndex = 0, text = "Send message", isClickable = true)
        )
        assertEquals(
            InstagramScreenState.DM_AUXILIARY,
            InstagramScreenClassifier.classify(storyViewerNodes).state
        )

        // 2. Notes viewer / creation sheet ("instances" / ephemeral status)
        val notesSheetNodes = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/direct_notes_Creation_root"),
            UiNode(index = 1, parentIndex = 0, text = "Share a thought...")
        )
        assertEquals(
            InstagramScreenState.DM_AUXILIARY,
            InstagramScreenClassifier.classify(notesSheetNodes).state
        )

        // 3. Home screen with Stories tray at y = 180..540 and Bottom nav bar at y = 2220..2400
        val homeWithStoriesTray = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/main_feed_container", bounds = NodeBounds(0, 0, 1080, 2400)),
            UiNode(index = 1, parentIndex = 0, viewId = "com.instagram.android:id/reel_tray_container", bounds = NodeBounds(0, 180, 1080, 540)),
            UiNode(index = 2, parentIndex = 1, contentDesc = "Your story", isClickable = true, bounds = NodeBounds(24, 195, 230, 525)),
            UiNode(index = 3, parentIndex = 1, contentDesc = "Story by @alex, unseen", isClickable = true, bounds = NodeBounds(250, 195, 456, 525)),
            UiNode(index = 4, parentIndex = 0, viewId = "com.instagram.android:id/row_feed_photo_profile_imageview", bounds = NodeBounds(0, 560, 1080, 1850)),
            UiNode(index = 5, parentIndex = 0, contentDesc = "Home", isSelected = true, isClickable = true, bounds = NodeBounds(0, 2220, 216, 2400)),
            UiNode(index = 6, parentIndex = 0, contentDesc = "Reels", isClickable = true, bounds = NodeBounds(216, 2220, 432, 2400)),
            UiNode(index = 7, parentIndex = 0, contentDesc = "Messages", isClickable = true, bounds = NodeBounds(432, 2220, 648, 2400)),
            UiNode(index = 8, parentIndex = 0, contentDesc = "Search and explore", isClickable = true, bounds = NodeBounds(648, 2220, 864, 2400)),
            UiNode(index = 9, parentIndex = 0, contentDesc = "Profile", isClickable = true, bounds = NodeBounds(864, 2220, 1080, 2400))
        )
        val homeClassification = InstagramScreenClassifier.classify(homeWithStoriesTray, screenWidth = 1080, screenHeight = 2400)
        assertEquals(InstagramScreenState.HOME_FEED, homeClassification.state)
        assertEquals(540, homeClassification.storiesTrayBottomPx)
        assertEquals(2220, homeClassification.bottomBarTopPx)
        assertEquals(7, homeClassification.dmButtonNodeIndex)
    }

    @Test
    fun classifiesSelectedBottomMiddleMessagesTabAsDmInboxEvenWithTopRightMessengerIcon() {
        val selectedMessagesTabInbox = listOf(
            UiNode(index = 0, parentIndex = null, text = "dali951"),
            UiNode(index = 1, parentIndex = 0, contentDesc = "Messenger", isClickable = true, bounds = NodeBounds(940, 80, 1060, 190)),
            UiNode(index = 2, parentIndex = 0, text = "Ask Meta AI or search", isClickable = true),
            UiNode(index = 3, parentIndex = 0, contentDesc = "Home", isClickable = true, bounds = NodeBounds(0, 2220, 216, 2400)),
            UiNode(index = 4, parentIndex = 0, contentDesc = "Reels", isClickable = true, bounds = NodeBounds(216, 2220, 432, 2400)),
            UiNode(index = 5, parentIndex = 0, contentDesc = "Messages", isSelected = true, isClickable = true, bounds = NodeBounds(432, 2220, 648, 2400)),
            UiNode(index = 6, parentIndex = 0, contentDesc = "Search and explore", isClickable = true, bounds = NodeBounds(648, 2220, 864, 2400)),
            UiNode(index = 7, parentIndex = 0, contentDesc = "Profile", isClickable = true, bounds = NodeBounds(864, 2220, 1080, 2400))
        )
        assertEquals(
            InstagramScreenState.DM_INBOX,
            InstagramScreenClassifier.classify(selectedMessagesTabInbox, screenWidth = 1080, screenHeight = 2400).state
        )

        // Scrolled personal DM inbox where Notes/Search scrolled off-screen and Litho omitted isSelected,
        // leaving username + "New message" header + bottom bar
        val scrolledPersonalInbox = listOf(
            UiNode(index = 0, parentIndex = null, text = "dali951"),
            UiNode(index = 1, parentIndex = 0, contentDesc = "New message", isClickable = true),
            UiNode(index = 2, parentIndex = 0, contentDesc = "Home", isClickable = true, bounds = NodeBounds(0, 2220, 216, 2400)),
            UiNode(index = 3, parentIndex = 0, contentDesc = "Reels", isClickable = true, bounds = NodeBounds(216, 2220, 432, 2400)),
            UiNode(index = 4, parentIndex = 0, contentDesc = "Messages", isClickable = true, bounds = NodeBounds(432, 2220, 648, 2400))
        )
        assertEquals(
            InstagramScreenState.DM_INBOX,
            InstagramScreenClassifier.classify(scrolledPersonalInbox, screenWidth = 1080, screenHeight = 2400).state
        )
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

    @Test
    fun returnsTransientOnEmptySplashAndAllowsIncomingCallsAndDisappearingDmMedia() {
        assertEquals(
            InstagramScreenState.TRANSIENT,
            InstagramScreenClassifier.classify(emptyList()).state
        )

        val splashFrame = listOf(
            UiNode(index = 0, parentIndex = null, className = "android.widget.FrameLayout")
        )
        assertEquals(
            InstagramScreenState.TRANSIENT,
            InstagramScreenClassifier.classify(splashFrame).state
        )

        val incomingCall = listOf(
            UiNode(index = 0, parentIndex = null, text = "Incoming video chat"),
            UiNode(index = 1, parentIndex = 0, contentDesc = "Accept", isClickable = true),
            UiNode(index = 2, parentIndex = 0, contentDesc = "Decline", isClickable = true)
        )
        assertEquals(
            InstagramScreenState.DM_AUXILIARY,
            InstagramScreenClassifier.classify(incomingCall).state
        )

        val disappearingDmPhoto = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/direct_expiring_media_viewer_container")
        )
        assertEquals(
            InstagramScreenState.DM_AUXILIARY,
            InstagramScreenClassifier.classify(disappearingDmPhoto).state
        )
    }

    @Test
    fun keepsDmThreadWhenSharedReelPreviewCardAppearsAlongsideComposer() {
        val dmThreadWithSharedReelCard = listOf(
            UiNode(index = 0, parentIndex = null, viewId = "com.instagram.android:id/direct_thread_content"),
            UiNode(index = 1, parentIndex = 0, contentDesc = "Reel by @creator_in_chat", isClickable = true),
            UiNode(
                index = 2,
                parentIndex = 0,
                viewId = "com.instagram.android:id/row_thread_composer_edittext",
                hintText = "Message...",
                className = "android.widget.EditText",
                isEditable = true
            )
        )
        assertEquals(
            InstagramScreenState.DM_THREAD,
            InstagramScreenClassifier.classify(dmThreadWithSharedReelCard).state
        )
    }

    @Test
    fun handlesModernAndUnfocusedDirectSearchWhileRejectingExploreSearch() {
        // Direct search with Meta AI hint and keyboard dismissed (isFocused = false) + Cancel button
        val unfocusedDirectSearch = listOf(
            UiNode(
                index = 0,
                parentIndex = null,
                hintText = "Ask Meta AI or search",
                className = "android.widget.EditText",
                isEditable = true,
                isFocused = false
            ),
            UiNode(index = 1, parentIndex = null, text = "Cancel", isClickable = true)
        )
        assertEquals(
            InstagramScreenState.DM_AUXILIARY,
            InstagramScreenClassifier.classify(unfocusedDirectSearch).state
        )

        // Explore search has Accounts / Audio / Tags / Places filter tabs -> must NOT be DM_AUXILIARY
        val exploreSearch = listOf(
            UiNode(
                index = 0,
                parentIndex = null,
                hintText = "Search",
                className = "android.widget.EditText",
                isEditable = true,
                isFocused = true
            ),
            UiNode(index = 1, parentIndex = null, text = "Accounts", isSelected = true),
            UiNode(index = 2, parentIndex = null, text = "Audio"),
            UiNode(index = 3, parentIndex = null, text = "Tags"),
            UiNode(index = 4, parentIndex = null, text = "Places")
        )
        assertEquals(
            InstagramScreenState.OUTSIDE_DM,
            InstagramScreenClassifier.classify(exploreSearch).state
        )
    }

    @Test
    fun neverClicksCloseAllOrNonInstagramRecentsScreenEvenWithBottomMiddleButton() {
        // Simulates trailing Instagram event arriving right as Samsung One UI Recents becomes active:
        // 4 app suggestions + "Close all" right in the bottom middle (432..648, y=2220..2400).
        val samsungRecentsWithPkg = listOf(
            UiNode(index = 0, parentIndex = null, packageName = "com.sec.android.app.launcher", bounds = NodeBounds(0, 0, 1080, 2400)),
            UiNode(index = 1, parentIndex = 0, packageName = "com.sec.android.app.launcher", isClickable = true, bounds = NodeBounds(40, 2220, 210, 2380)),
            UiNode(index = 2, parentIndex = 0, packageName = "com.sec.android.app.launcher", isClickable = true, bounds = NodeBounds(230, 2220, 400, 2380)),
            UiNode(index = 3, parentIndex = 0, packageName = "com.sec.android.app.launcher", text = "Close all", isClickable = true, bounds = NodeBounds(432, 2220, 648, 2380)),
            UiNode(index = 4, parentIndex = 0, packageName = "com.sec.android.app.launcher", isClickable = true, bounds = NodeBounds(680, 2220, 850, 2380)),
            UiNode(index = 5, parentIndex = 0, packageName = "com.sec.android.app.launcher", isClickable = true, bounds = NodeBounds(870, 2220, 1040, 2380))
        )
        val pkgResult = InstagramScreenClassifier.classify(samsungRecentsWithPkg, screenWidth = 1080, screenHeight = 2400)
        assertEquals(InstagramScreenState.TRANSIENT, pkgResult.state)
        assertEquals(null, pkgResult.dmButtonNodeIndex)

        // Even if packageName were missing, "Close all" / "Clear all" or 5 buttons with zero Instagram tab/ID context must NEVER match!
        val unlabeledCloseAllBar = listOf(
            UiNode(index = 0, parentIndex = null, bounds = NodeBounds(0, 0, 1080, 2400)),
            UiNode(index = 1, parentIndex = 0, isClickable = true, bounds = NodeBounds(40, 2220, 210, 2380)),
            UiNode(index = 2, parentIndex = 0, isClickable = true, bounds = NodeBounds(230, 2220, 400, 2380)),
            UiNode(index = 3, parentIndex = 0, text = "Close all", isClickable = true, bounds = NodeBounds(432, 2220, 648, 2380)),
            UiNode(index = 4, parentIndex = 0, isClickable = true, bounds = NodeBounds(680, 2220, 850, 2380)),
            UiNode(index = 5, parentIndex = 0, isClickable = true, bounds = NodeBounds(870, 2220, 1040, 2380))
        )
        val noPkgResult = InstagramScreenClassifier.classify(unlabeledCloseAllBar, screenWidth = 1080, screenHeight = 2400)
        assertEquals(null, noPkgResult.dmButtonNodeIndex)
    }
}
