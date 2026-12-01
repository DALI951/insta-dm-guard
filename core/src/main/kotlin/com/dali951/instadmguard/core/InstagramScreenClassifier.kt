package com.dali951.instadmguard.core

object InstagramScreenClassifier {

    const val INSTAGRAM_PACKAGE = "com.instagram.android"

    private val EXTERNAL_OR_SYSTEM_BUTTON_TOKENS = listOf(
        "messenger",
        "facebook",
        "threads",
        "whatsapp",
        "barcelona",
        "orca",
        "close all",
        "clear all",
        "fermer tout",
        "tout fermer",
        "إغلاق الكل",
        "مسح الكل",
        "split screen",
        "app info"
    )

    private val CREATE_POST_TOKENS = listOf(
        "creation_tab",
        "create",
        "new post",
        "créer",
        "nouvelle publication",
        "إنشاء",
        "منشور جديد"
    )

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
        "expiring_media",
        "raven_",
        "reel_viewer",
        "story_viewer",
        "stories_viewer",
        "direct_notes",
        "notes_",
        "note_bubble",
        "note_viewer",
        "note_creation",
        "friend_map",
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

    private val STORY_BY_PREFIXES = listOf(
        "story by ",
        "story de ",
        "قصة "
    )

    private val STORY_TRAY_ID_TOKENS = listOf(
        "reel_tray",
        "story_tray",
        "stories_tray",
        "tray_container"
    )

    private val STORY_ITEM_TOKENS = listOf(
        "your story",
        "votre story",
        "قصتك",
        "story by ",
        "story de ",
        "قصة ",
        "unseen story",
        "seen story"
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
        "inbox_refreshable",
        "action_bar_new_message"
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

    private val NEW_MESSAGE_TOKENS = listOf(
        "new message",
        "nouveau message",
        "رسالة جديدة"
    )

    private val INTERNAL_DM_LABEL_PREFIXES = listOf(
        "messages",
        "direct",
        "messagerie",
        "الرسائل",
        "مراسلة",
        "inbox"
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

    private val HOME_FEED_CONTAINER_TOKENS = listOf(
        "main_feed",
        "feed_view_pager"
    )

    private val BLOCKED_SURFACE_ID_TOKENS = listOf(
        "explore_grid",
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

        // Strict package gate: if the active window root or nodes belong to a launcher/Recents/other app, never act!
        if (nodes.any { it.packageName.isNotEmpty() && it.packageName != INSTAGRAM_PACKAGE }) {
            return ScreenClassification(InstagramScreenState.TRANSIENT)
        }

        val effectiveWidth = maxOf(screenWidth, nodes.maxOfOrNull { it.bounds.right } ?: screenWidth)
        val effectiveHeight = maxOf(screenHeight, nodes.maxOfOrNull { it.bounds.bottom } ?: screenHeight)
        val bottomBarMinTop = if (effectiveHeight > 0) (effectiveHeight * 0.78).toInt() else Int.MAX_VALUE

        val byIndex = nodes.associateBy { it.index }
        val childrenByParent = nodes.groupBy { it.parentIndex }

        var hasInstagramViewIdOrTab = false
        var hasDmAux = false
        var hasCallAccept = false
        var hasCallDecline = false
        var hasStoryByDescription = false

        var hasStrongReels = false
        var hasReelByDesc = false
        var reelSignature: String? = null

        var hasDmThread = false
        var hasDmInboxId = false
        var dmFolderTabMatches = 0
        var hasMessagesHeader = false
        var hasRequestsTab = false
        var hasNewMessageAction = false
        var hasNotesOrDirectSearch = false
        var isBottomDmTabSelected = false

        var hasHomeFeedContainer = false
        var hasExploreContainer = false
        var hasKnownBlockedSurface = false
        var isHomeSelected = false
        var isExploreOrProfileSelected = false

        var hasSearchEditField = false
        var hasFocusedSearchInput = false
        var hasCancelButton = false
        var exploreFilterTabMatches = 0

        var hasSinglePostNode = false
        var singlePostAuthor: String? = null

        var bottomExplicitDmIndex: Int? = null
        var topExplicitDmIndex: Int? = null
        var homeTabIndex: Int? = null

        var explicitStoriesTrayBottom = 0
        var storyAvatarMaxBottom = 0
        var detectedBottomBarTop = Int.MAX_VALUE

        val maxTrayTopLimit = (effectiveHeight * 0.26).toInt()
        val minTrayBottomLimit = (effectiveHeight * 0.13).toInt()
        val maxTrayBottomLimit = (effectiveHeight * 0.39).toInt()

        for (node in nodes) {
            val id = node.viewId.lowercase()
            val text = node.text.trim().lowercase()
            val desc = node.contentDesc.trim().lowercase()
            val hint = node.hintText.trim().lowercase()
            val cls = node.className.lowercase()
            val inBottomBar = isNodeInBottomBar(node, byIndex, bottomBarMinTop)

            if (id.startsWith("com.instagram.android:")) {
                hasInstagramViewIdOrTab = true
            }

            if (inBottomBar && node.bounds.top in bottomBarMinTop until effectiveHeight && node.bounds.height > 0) {
                if (node.bounds.top < detectedBottomBarTop) {
                    detectedBottomBarTop = node.bounds.top
                }
            }

            if (node.bounds.top in 0..maxTrayTopLimit && node.bounds.bottom in minTrayBottomLimit..maxTrayBottomLimit) {
                val isTrayId = STORY_TRAY_ID_TOKENS.any { id.contains(it) }
                val isTopHorizontalRecycler = (cls.contains("recyclerview") || cls.contains("horizontalscrollview")) &&
                    node.bounds.width >= (effectiveWidth * 0.80).toInt()
                if (isTrayId || isTopHorizontalRecycler) {
                    if (node.bounds.bottom > explicitStoriesTrayBottom) {
                        explicitStoriesTrayBottom = node.bounds.bottom
                    }
                }
                if (STORY_ITEM_TOKENS.any { desc.contains(it) || text.contains(it) } || id.contains("reel_tray_item")) {
                    if (node.bounds.bottom > storyAvatarMaxBottom) {
                        storyAvatarMaxBottom = node.bounds.bottom
                    }
                }
            }

            // Track bottom bar selection & Home tab bridge
            if (id.contains("feed_tab") || desc in HOME_TAB_LABELS || (text in HOME_TAB_LABELS && (inBottomBar || id.contains("tab")))) {
                hasInstagramViewIdOrTab = true
                if (homeTabIndex == null) {
                    homeTabIndex = resolveClickableIndex(node, byIndex)
                }
                if (isNodeOrHierarchySelected(node, byIndex, childrenByParent)) {
                    isHomeSelected = true
                }
            }
            if (desc in EXPLORE_TAB_LABELS || desc in PROFILE_TAB_LABELS || desc in REELS_TAB_LABELS) {
                hasInstagramViewIdOrTab = true
            }
            if ((desc in EXPLORE_TAB_LABELS || desc in PROFILE_TAB_LABELS) && isNodeOrHierarchySelected(node, byIndex, childrenByParent)) {
                isExploreOrProfileSelected = true
            }

            if (HOME_FEED_CONTAINER_TOKENS.any { id.contains(it) }) {
                hasHomeFeedContainer = true
            }
            if (id.contains("explore_grid")) {
                hasExploreContainer = true
            }
            if (BLOCKED_SURFACE_ID_TOKENS.any { id.contains(it) }) {
                hasKnownBlockedSurface = true
            }
            if (STORY_BY_PREFIXES.any { desc.startsWith(it) }) {
                hasStoryByDescription = true
            }

            // 1. DM_AUXILIARY checks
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

            // 2. REELS checks
            if ((desc in REELS_TAB_LABELS || text in REELS_TAB_LABELS) && isNodeOrHierarchySelected(node, byIndex, childrenByParent)) {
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
                if (text == "requests" || desc == "requests" || text == "demandes" || text == "الطلبات") {
                    hasRequestsTab = true
                }
            }
            if (!inBottomBar && (text in MESSAGES_HEADERS || desc in MESSAGES_HEADERS)) {
                hasMessagesHeader = true
            }
            if (NEW_MESSAGE_TOKENS.any { desc.contains(it) || text.contains(it) }) {
                hasNewMessageAction = true
            }
            if (text == "notes" || desc == "notes" || text.contains("your note") || desc.contains("your note") ||
                containsSearchToken(hint) || containsSearchToken(text) || containsSearchToken(desc)
            ) {
                hasNotesOrDirectSearch = true
            }

            // 5. SINGLE_POST checks
            if (SINGLE_POST_ID_TOKENS.any { id.contains(it) }) {
                hasSinglePostNode = true
            }
            if (singlePostAuthor == null && id.contains("row_feed_profile_header") && text.isNotEmpty()) {
                singlePostAuthor = text
            }

            // 6. Internal Instagram Messages button detection
            if (!isForbiddenButtonNodeOrTree(node, byIndex, childrenByParent)) {
                val isDirectTabId = id.contains("direct_tab")
                val isInternalDmDesc = matchesInternalDmLabel(desc) || (inBottomBar && matchesInternalDmLabel(text))

                if (isDirectTabId || (inBottomBar && isInternalDmDesc)) {
                    val clickableIdx = resolveClickableIndex(node, byIndex)
                    if (clickableIdx != null && bottomExplicitDmIndex == null) {
                        bottomExplicitDmIndex = clickableIdx
                    }
                    if (isNodeOrHierarchySelected(node, byIndex, childrenByParent)) {
                        isBottomDmTabSelected = true
                    }
                } else if (topExplicitDmIndex == null) {
                    val isLegacyInboxId = id.contains("action_bar_inbox_button") || id.contains("direct_inbox_button")
                    val isStrictDirectDesc = desc == "direct" || desc.startsWith("direct,") ||
                        DM_UNREAD_SUBSTRINGS.any { desc.contains(it) }
                    if (isLegacyInboxId || isStrictDirectDesc) {
                        topExplicitDmIndex = resolveClickableIndex(node, byIndex)
                    }
                }
            }
        }

        val isBottomFeedOrExploreOrProfileSelected = isHomeSelected || isExploreOrProfileSelected

        // Bottom-middle 5-tab geometry fallback ONLY when confirmed inside an Instagram UI hierarchy
        val bottomMiddleTab = if (hasInstagramViewIdOrTab) {
            findBottomMiddleMessagesTab(
                nodes = nodes,
                byIndex = byIndex,
                childrenByParent = childrenByParent,
                effectiveWidth = effectiveWidth,
                bottomBarMinTop = bottomBarMinTop
            )
        } else {
            null
        }

        if (bottomMiddleTab != null && isNodeOrHierarchySelected(bottomMiddleTab, byIndex, childrenByParent)) {
            isBottomDmTabSelected = true
        }

        val resolvedDmIndex = bottomExplicitDmIndex
            ?: bottomMiddleTab?.index
            ?: topExplicitDmIndex

        if (hasCallAccept && hasCallDecline) {
            hasDmAux = true
        }

        if (hasStoryByDescription && !hasHomeFeedContainer && !isHomeSelected && homeTabIndex == null && !hasStrongReels) {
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
                dmButtonNodeIndex = resolvedDmIndex,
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
                dmButtonNodeIndex = resolvedDmIndex,
                homeTabNodeIndex = homeTabIndex,
                itemSignature = reelSignature
            )
        }

        val hasDmInboxHeuristic = !isBottomFeedOrExploreOrProfileSelected &&
            !hasHomeFeedContainer &&
            !hasExploreContainer &&
            exploreFilterTabMatches < 2 &&
            (isBottomDmTabSelected ||
                dmFolderTabMatches >= 2 ||
                hasNewMessageAction ||
                (hasMessagesHeader && (hasNotesOrDirectSearch || hasRequestsTab)))

        if (hasDmInboxId || hasDmInboxHeuristic) {
            return ScreenClassification(state = InstagramScreenState.DM_INBOX)
        }

        if (hasSinglePostNode && !hasHomeFeedContainer && !isBottomFeedOrExploreOrProfileSelected) {
            return ScreenClassification(
                state = InstagramScreenState.SINGLE_POST,
                dmButtonNodeIndex = resolvedDmIndex,
                homeTabNodeIndex = homeTabIndex,
                itemSignature = singlePostAuthor ?: "single_post"
            )
        }

        if (!hasExploreContainer && !isExploreOrProfileSelected && exploreFilterTabMatches < 2 &&
            (isHomeSelected || hasHomeFeedContainer)
        ) {
            val resolvedTrayBottom = when {
                explicitStoriesTrayBottom > 0 -> explicitStoriesTrayBottom
                storyAvatarMaxBottom > 0 -> storyAvatarMaxBottom + 8
                else -> (effectiveHeight * 0.245).toInt()
            }
            val resolvedBottomBarTop = if (detectedBottomBarTop != Int.MAX_VALUE) {
                detectedBottomBarTop
            } else {
                (effectiveHeight * 0.90).toInt()
            }

            return ScreenClassification(
                state = InstagramScreenState.HOME_FEED,
                dmButtonNodeIndex = resolvedDmIndex,
                homeTabNodeIndex = homeTabIndex,
                storiesTrayBottomPx = resolvedTrayBottom,
                bottomBarTopPx = resolvedBottomBarTop
            )
        }

        val hasRecognizedNonDmSurface = resolvedDmIndex != null ||
            homeTabIndex != null ||
            hasExploreContainer ||
            hasKnownBlockedSurface ||
            isExploreOrProfileSelected ||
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

    private fun findBottomMiddleMessagesTab(
        nodes: List<UiNode>,
        byIndex: Map<Int, UiNode>,
        childrenByParent: Map<Int?, List<UiNode>>,
        effectiveWidth: Int,
        bottomBarMinTop: Int
    ): UiNode? {
        if (effectiveWidth <= 0) return null

        val bottomClickables = nodes.filter { n ->
            n.isClickable &&
                n.bounds.width in 1..(effectiveWidth / 2) &&
                n.bounds.height > 0 &&
                n.bounds.top >= bottomBarMinTop &&
                !hasClickableAncestorInBottomBar(n, byIndex, bottomBarMinTop)
        }

        if (bottomClickables.size !in 4..6) return null

        val minCenterX = (effectiveWidth * 0.38).toInt()
        val maxCenterX = (effectiveWidth * 0.62).toInt()

        val centerTab = bottomClickables.firstOrNull { tab ->
            val centerX = (tab.bounds.left + tab.bounds.right) / 2
            centerX in minCenterX..maxCenterX
        } ?: return null

        if (isForbiddenButtonNodeOrTree(centerTab, byIndex, childrenByParent)) return null
        if (isCreatePostTab(centerTab, childrenByParent)) return null

        return centerTab
    }

    private fun hasClickableAncestorInBottomBar(
        node: UiNode,
        byIndex: Map<Int, UiNode>,
        bottomBarMinTop: Int
    ): Boolean {
        var current = node.parentIndex?.let { byIndex[it] }
        var depth = 0
        while (current != null && depth < 5) {
            if (current.isClickable && current.bounds.top >= bottomBarMinTop) return true
            current = current.parentIndex?.let { byIndex[it] }
            depth++
        }
        return false
    }

    private fun isNodeInBottomBar(
        node: UiNode,
        byIndex: Map<Int, UiNode>,
        bottomBarMinTop: Int
    ): Boolean {
        if (node.bounds.bottom > 0 && node.bounds.top >= bottomBarMinTop) return true
        var current: UiNode? = node
        var depth = 0
        while (current != null && depth < 5) {
            val id = current.viewId.lowercase()
            if (id.contains("tab_bar") || id.contains("bottom_nav")) return true
            if (current.bounds.bottom > 0 && current.bounds.top >= bottomBarMinTop) return true
            current = current.parentIndex?.let { byIndex[it] }
            depth++
        }
        return false
    }

    private fun isNodeOrHierarchySelected(
        node: UiNode,
        byIndex: Map<Int, UiNode>,
        childrenByParent: Map<Int?, List<UiNode>>
    ): Boolean {
        if (node.isSelected) return true
        val parent = node.parentIndex?.let { byIndex[it] }
        if (parent?.isSelected == true) return true
        val children = childrenByParent[node.index].orEmpty()
        return children.any { it.isSelected }
    }

    private fun isForbiddenButtonNodeOrTree(
        node: UiNode,
        byIndex: Map<Int, UiNode>,
        childrenByParent: Map<Int?, List<UiNode>>
    ): Boolean {
        if (hasForbiddenToken(node)) return true
        val parent = node.parentIndex?.let { byIndex[it] }
        if (parent != null && hasForbiddenToken(parent)) return true
        val children = childrenByParent[node.index].orEmpty()
        return children.any { hasForbiddenToken(it) }
    }

    private fun hasForbiddenToken(node: UiNode): Boolean {
        val id = node.viewId.lowercase()
        val desc = node.contentDesc.trim().lowercase()
        val text = node.text.trim().lowercase()
        return EXTERNAL_OR_SYSTEM_BUTTON_TOKENS.any { token ->
            id.contains(token) || desc.contains(token) || text.contains(token)
        }
    }

    private fun isCreatePostTab(
        node: UiNode,
        childrenByParent: Map<Int?, List<UiNode>>
    ): Boolean {
        val all = listOf(node) + childrenByParent[node.index].orEmpty()
        return all.any { item ->
            val id = item.viewId.lowercase()
            val desc = item.contentDesc.trim().lowercase()
            val text = item.text.trim().lowercase()
            CREATE_POST_TOKENS.any { tok -> id.contains(tok) || desc == tok || desc.startsWith("$tok,") || text == tok }
        }
    }

    private fun matchesInternalDmLabel(raw: String): Boolean {
        if (raw.isEmpty()) return false
        if (raw.contains("send message") || EXTERNAL_OR_SYSTEM_BUTTON_TOKENS.any { raw.contains(it) }) return false
        if (DM_UNREAD_SUBSTRINGS.any { raw.contains(it) }) return true
        return INTERNAL_DM_LABEL_PREFIXES.any { prefix ->
            raw == prefix ||
                raw.startsWith("$prefix,") ||
                raw.startsWith("$prefix ") ||
                raw.startsWith("$prefix:") ||
                raw.startsWith("$prefix،")
        }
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
