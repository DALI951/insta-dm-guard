package com.dali951.instadmguard.core

object InstagramScreenClassifier {

    private val DM_AUX_ID_TOKENS = listOf(
        "ig_call",
        "call_controls",
        "rtc_call",
        "rtc_ring",
        "incoming_call",
        "videocall",
        "direct_camera",
        "direct_expiring_media",
        "direct_visual_message",
        "reel_viewer_direct",
        "gallery_picker",
        "media_picker",
        "camcorder",
        "direct_search",
        "recipient_picker",
        "direct_private_share",
        "direct_thread_detail",
        "browser_lite",
        "iab_"
    )

    private val END_CALL_TOKENS = setOf(
        "end call",
        "leave call",
        "raccrocher",
        "quitter l'appel",
        "إنهاء المكالمة"
    )

    private val CALL_ACCEPT_TOKENS = setOf(
        "accept",
        "answer",
        "accepter",
        "رد"
    )

    private val CALL_DECLINE_TOKENS = setOf(
        "decline",
        "refuser",
        "رفض"
    )

    private val CANCEL_TOKENS = setOf(
        "cancel",
        "annuler",
        "إلغاء"
    )

    private val EXPLORE_SEARCH_FILTER_TABS = setOf(
        "for you",
        "accounts",
        "audio",
        "tags",
        "places",
        "comptes",
        "lieux",
        "pour vous",
        "حسابات",
        "مقاطع صوتية",
        "وسوم",
        "أماكن"
    )

    private val REELS_ID_TOKENS = listOf(
        "clips_viewer",
        "reel_viewer_izer",
        "clips_video_container",
        "clips_item_overlay",
        "clips_audio_attribution",
        "clips_remix"
    )

    private val REELS_TAB_LABELS = setOf(
        "reels",
        "ريلز"
    )

    private val REEL_BY_PREFIXES = listOf(
        "reel by ",
        "reel de ",
        "ريلز من "
    )

    private val DM_THREAD_ID_TOKENS = listOf(
        "direct_thread",
        "row_thread_composer",
        "message_list",
        "thread_fragment"
    )

    private val DM_COMPOSER_TOKENS = setOf(
        "message...",
        "message…",
        "write a message...",
        "votre message...",
        "votre message…",
        "écrire un message...",
        "مراسلة...",
        "مراسلة…",
        "اكتب رسالة..."
    )

    private val DM_INBOX_ID_TOKENS = listOf(
        "direct_inbox",
        "thread_list",
        "row_inbox",
        "inbox_refreshable"
    )

    private val DM_FOLDER_TABS = setOf(
        "primary",
        "general",
        "requests",
        "principal",
        "général",
        "demandes",
        "الأساسية",
        "العامة",
        "الطلبات"
    )

    private val MESSAGES_HEADERS = setOf(
        "messages",
        "messagerie",
        "الرسائل"
    )

    private val DM_BUTTON_EXACT_DESC = setOf(
        "direct",
        "messenger",
        "messages",
        "messagerie",
        "الرسائل",
        "مراسلة"
    )

    private val DM_UNREAD_SUBSTRINGS = listOf(
        "unread message",
        "message non lu",
        "messages non lus",
        "رسالة غير مقروءة",
        "رسائل غير مقروءة"
    )

    private val HOME_TAB_LABELS = setOf(
        "home",
        "accueil",
        "الرئيسية"
    )

    private val EXPLORE_TAB_LABELS = setOf(
        "search and explore",
        "explorer",
        "البحث والاستكشاف"
    )

    private val PROFILE_TAB_LABELS = setOf(
        "profile",
        "profil",
        "الملف الشخصي"
    )

    private val SINGLE_POST_ID_TOKENS = listOf(
        "row_feed_photo",
        "carousel_page_indicator",
        "media_group",
        "row_feed_profile_header"
    )

    private val MAIN_FEED_CONTAINER_TOKENS = listOf(
        "main_feed",
        "feed_view_pager",
        "explore_grid",
        "story_viewer",
        "reel_viewer"
    )

    private val BLOCKED_SURFACE_ID_TOKENS = listOf(
        "story_viewer",
        "reel_viewer",
        "profile_header",
        "action_bar_root"
    )

    fun classify(
        nodes: List<UiNode>,
        screenWidth: Int = 1080,
        screenHeight: Int = 2400
    ): ScreenClassification {
        if (nodes.isEmpty()) {
            return ScreenClassification(InstagramScreenState.TRANSIENT)
        }

        val byIndex = nodes.associateBy { it.index }

        var hasDmAux = false
        var hasCallAccept = false
        var hasCallDecline = false

        var hasStrongReels = false
        var hasReelByDesc = false
        var reelSignature: String? = null

        var hasDmThread = false
        var hasDmInboxId = false
        var dmFolderTabMatches = 0
        var hasMessagesHeader = false
        var hasNotesOrDirectSearch = false

        var hasMainFeedContainer = false
        var hasExploreContainer = false
        var hasKnownBlockedSurface = false
        var isBottomFeedOrExploreOrProfileSelected = false
        var isHomeSelected = false

        var hasSearchEditField = false
        var hasFocusedSearchInput = false
        var hasCancelButton = false
        var exploreFilterTabMatches = 0

        var hasSinglePostNode = false
        var singlePostAuthor: String? = null

        var explicitDmButtonIndex: Int? = null
        var homeTabIndex: Int? = null

        for (node in nodes) {
            val id = node.viewId.lowercase()
            val text = node.text.trim().lowercase()
            val desc = node.contentDesc.trim().lowercase()
            val hint = node.hintText.trim().lowercase()
            val cls = node.className.lowercase()

            // Track bottom bar selection & Home tab bridge
            if (id.contains("feed_tab") || desc in HOME_TAB_LABELS || (text in HOME_TAB_LABELS && id.contains("tab"))) {
                if (homeTabIndex == null) {
                    homeTabIndex = resolveClickableIndex(node, byIndex)
                }
                if (node.isSelected) {
                    isHomeSelected = true
                    isBottomFeedOrExploreOrProfileSelected = true
                }
            }
            if (node.isSelected && (desc in EXPLORE_TAB_LABELS || desc in PROFILE_TAB_LABELS)) {
                isBottomFeedOrExploreOrProfileSelected = true
            }

            if (MAIN_FEED_CONTAINER_TOKENS.any { id.contains(it) }) {
                hasMainFeedContainer = true
            }
            if (id.contains("explore_grid")) {
                hasExploreContainer = true
            }
            if (BLOCKED_SURFACE_ID_TOKENS.any { id.contains(it) } || desc.startsWith("story by ")) {
                hasKnownBlockedSurface = true
            }

            // 1. DM_AUXILIARY checks (calls, incoming calls, camera, expiring media, thread details, IAB)
            if (DM_AUX_ID_TOKENS.any { id.contains(it) }) {
                hasDmAux = true
            }
            if ((desc in END_CALL_TOKENS || text in END_CALL_TOKENS) && node.isClickable) {
                hasDmAux = true
            }
            if ((desc in CALL_ACCEPT_TOKENS || text in CALL_ACCEPT_TOKENS) && node.isClickable) {
                hasCallAccept = true
            }
            if ((desc in CALL_DECLINE_TOKENS || text in CALL_DECLINE_TOKENS) && node.isClickable) {
                hasCallDecline = true
            }

            val isEditField = node.isEditable || cls.contains("edittext")
            if (isEditField && (containsSearchToken(hint) || containsSearchToken(text) || containsSearchToken(desc))) {
                hasSearchEditField = true
                if (node.isFocused) {
                    hasFocusedSearchInput = true
                }
            }
            if ((text in CANCEL_TOKENS || desc in CANCEL_TOKENS) && node.isClickable) {
                hasCancelButton = true
            }
            if (text in EXPLORE_SEARCH_FILTER_TABS || desc in EXPLORE_SEARCH_FILTER_TABS) {
                exploreFilterTabMatches++
            }

            // 2. REELS checks (split strong container/tab signals vs TalkBack "Reel by ..." description)
            if (node.isSelected && (desc in REELS_TAB_LABELS || text in REELS_TAB_LABELS)) {
                hasStrongReels = true
            }
            if (REELS_ID_TOKENS.any { id.contains(it) }) {
                hasStrongReels = true
            }
            if (REEL_BY_PREFIXES.any { desc.startsWith(it) }) {
                hasReelByDesc = true
                if (reelSignature == null) {
                    reelSignature = desc
                }
            }
            if (reelSignature == null && (id.contains("clips_author") || id.contains("reel_username")) && text.isNotEmpty()) {
                reelSignature = text
            }

            // 3. DM_THREAD checks
            if (DM_THREAD_ID_TOKENS.any { id.contains(it) }) {
                hasDmThread = true
            }
            if (isEditField && (hint in DM_COMPOSER_TOKENS || text in DM_COMPOSER_TOKENS || desc in DM_COMPOSER_TOKENS)) {
                hasDmThread = true
            }

            // 4. DM_INBOX checks
            if (DM_INBOX_ID_TOKENS.any { id.contains(it) }) {
                hasDmInboxId = true
            }
            if (text in DM_FOLDER_TABS || desc in DM_FOLDER_TABS) {
                dmFolderTabMatches++
            }
            if (text in MESSAGES_HEADERS || desc in MESSAGES_HEADERS) {
                hasMessagesHeader = true
            }
            if (text == "notes" || desc == "notes" || containsSearchToken(hint) || containsSearchToken(text)) {
                hasNotesOrDirectSearch = true
            }

            // 5. SINGLE_POST checks
            if (SINGLE_POST_ID_TOKENS.any { id.contains(it) }) {
                hasSinglePostNode = true
            }
            if (singlePostAuthor == null && id.contains("row_feed_profile_header") && text.isNotEmpty()) {
                singlePostAuthor = text
            }

            // 6. Top-bar DM button detection
            if (explicitDmButtonIndex == null) {
                val matchesDmId = id.contains("action_bar_inbox_button") || id.contains("direct_tab") || id.contains("inbox_button")
                val matchesDmDesc = desc in DM_BUTTON_EXACT_DESC || DM_UNREAD_SUBSTRINGS.any { desc.contains(it) }
                if (matchesDmId || matchesDmDesc) {
                    explicitDmButtonIndex = resolveClickableIndex(node, byIndex)
                }
            }
        }

        if (hasCallAccept && hasCallDecline) {
            hasDmAux = true
        }

        val isDirectSearchOverlay = (hasFocusedSearchInput || (hasSearchEditField && hasCancelButton)) &&
            !hasExploreContainer &&
            !isBottomFeedOrExploreOrProfileSelected &&
            exploreFilterTabMatches < 2

        if (isDirectSearchOverlay) {
            hasDmAux = true
        }

        if (hasDmAux) {
            return ScreenClassification(state = InstagramScreenState.DM_AUXILIARY)
        }

        if (hasStrongReels) {
            return ScreenClassification(
                state = InstagramScreenState.REELS,
                dmButtonNodeIndex = explicitDmButtonIndex,
                homeTabNodeIndex = homeTabIndex,
                itemSignature = reelSignature
            )
        }

        if (hasDmThread) {
            return ScreenClassification(state = InstagramScreenState.DM_THREAD)
        }

        if (hasReelByDesc) {
            return ScreenClassification(
                state = InstagramScreenState.REELS,
                dmButtonNodeIndex = explicitDmButtonIndex,
                homeTabNodeIndex = homeTabIndex,
                itemSignature = reelSignature
            )
        }

        val hasDmInboxHeuristic = !isBottomFeedOrExploreOrProfileSelected &&
            !hasMainFeedContainer &&
            exploreFilterTabMatches < 2 &&
            (dmFolderTabMatches >= 2 || (hasMessagesHeader && hasNotesOrDirectSearch))

        if (hasDmInboxId || hasDmInboxHeuristic) {
            return ScreenClassification(state = InstagramScreenState.DM_INBOX)
        }

        if (hasSinglePostNode && !hasMainFeedContainer && !isBottomFeedOrExploreOrProfileSelected) {
            return ScreenClassification(
                state = InstagramScreenState.SINGLE_POST,
                dmButtonNodeIndex = explicitDmButtonIndex,
                homeTabNodeIndex = homeTabIndex,
                itemSignature = singlePostAuthor ?: "single_post"
            )
        }

        // Geometry fallback for top-right DM icon on Home Feed when Litho strips resource IDs & descriptions
        val resolvedDmIndex = explicitDmButtonIndex ?: if ((hasMainFeedContainer || isHomeSelected) && !hasExploreContainer && screenWidth > 0 && screenHeight > 0) {
            val maxTop = (screenHeight * 0.16).toInt()
            val maxBottom = (screenHeight * 0.22).toInt()
            val minLeft = (screenWidth * 0.78).toInt()
            nodes.filter { n ->
                n.isClickable &&
                    n.bounds.width > 0 &&
                    n.bounds.height > 0 &&
                    n.bounds.top in 0..maxTop &&
                    n.bounds.bottom <= maxBottom &&
                    n.bounds.left >= minLeft
            }.maxByOrNull { it.bounds.right }?.index
        } else {
            null
        }

        val hasRecognizedNonDmSurface = resolvedDmIndex != null ||
            homeTabIndex != null ||
            hasMainFeedContainer ||
            hasExploreContainer ||
            hasKnownBlockedSurface ||
            isBottomFeedOrExploreOrProfileSelected ||
            exploreFilterTabMatches >= 2

        if (!hasRecognizedNonDmSurface) {
            return ScreenClassification(state = InstagramScreenState.TRANSIENT)
        }

        return ScreenClassification(
            state = InstagramScreenState.OUTSIDE_DM,
            dmButtonNodeIndex = resolvedDmIndex,
            homeTabNodeIndex = homeTabIndex
        )
    }

    private fun containsSearchToken(value: String): Boolean {
        if (value.isEmpty()) return false
        return value.contains("search") || value.contains("rechercher") || value.contains("بحث")
    }

    private fun resolveClickableIndex(node: UiNode, byIndex: Map<Int, UiNode>): Int? {
        var current: UiNode? = node
        var depth = 0
        while (current != null && depth < 5) {
            if (current.isClickable) return current.index
            current = current.parentIndex?.let { byIndex[it] }
            depth++
        }
        return null
    }
}
