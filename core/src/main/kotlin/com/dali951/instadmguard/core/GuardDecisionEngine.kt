package com.dali951.instadmguard.core

enum class ScrollOrientation {
    NONE,
    HORIZONTAL,
    VERTICAL
}

sealed interface GuardAction {
    data object Allow : GuardAction
    data object WaitCooldown : GuardAction
    data class MaskHomeFeedUnderStories(
        val topPx: Int,
        val bottomPx: Int
    ) : GuardAction
    data class ClickNode(
        val nodeIndex: Int,
        val countAsBlock: Boolean = false
    ) : GuardAction
    data class NavigateBack(val countAsBlock: Boolean) : GuardAction
}

class GuardDecisionEngine(
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS
) {
    private var lastActionMs: Long = Long.MIN_VALUE
    private var lastSafeState: InstagramScreenState? = null
    private var lastSafeStateMs: Long = Long.MIN_VALUE
    private var activeSingleMediaSignature: String? = null
    private var singleMediaEntryMs: Long = Long.MIN_VALUE
    private var singleMediaBlocked: Boolean = false
    private var needsInitialDmOpen: Boolean = true

    fun resetSession() {
        lastActionMs = Long.MIN_VALUE
        lastSafeState = null
        lastSafeStateMs = Long.MIN_VALUE
        activeSingleMediaSignature = null
        singleMediaEntryMs = Long.MIN_VALUE
        singleMediaBlocked = false
        needsInitialDmOpen = true
    }

    fun onInstagramBackgrounded() {
        needsInitialDmOpen = true
        activeSingleMediaSignature = null
        singleMediaBlocked = false
    }

    fun evaluate(
        classification: ScreenClassification,
        settings: GuardSettings,
        nowMs: Long,
        isScrollEvent: Boolean = false,
        scrollOrientation: ScrollOrientation = ScrollOrientation.NONE
    ): GuardAction {
        if (!settings.isProtectionActiveAt(nowMs)) {
            resetSession()
            return GuardAction.Allow
        }

        return when (classification.state) {
            InstagramScreenState.TRANSIENT -> {
                GuardAction.Allow
            }

            InstagramScreenState.DM_INBOX,
            InstagramScreenState.DM_THREAD,
            InstagramScreenState.DM_AUXILIARY -> {
                needsInitialDmOpen = false
                lastSafeState = classification.state
                lastSafeStateMs = nowMs
                activeSingleMediaSignature = null
                singleMediaBlocked = false
                GuardAction.Allow
            }

            InstagramScreenState.HOME_FEED -> {
                activeSingleMediaSignature = null
                singleMediaBlocked = false

                // On cold/fresh Instagram launch, automatically open Direct Messages first.
                // Once inside Instagram, tapping the Home tab lets the user view Stories at the top
                // while masking all feed posts underneath the Stories bar!
                if (needsInitialDmOpen && classification.dmButtonNodeIndex != null) {
                    if (isCoolingDown(nowMs)) {
                        GuardAction.WaitCooldown
                    } else {
                        lastActionMs = nowMs
                        GuardAction.ClickNode(nodeIndex = classification.dmButtonNodeIndex)
                    }
                } else {
                    val topPx = classification.storiesTrayBottomPx ?: 540
                    val bottomPx = classification.bottomBarTopPx ?: 2160
                    GuardAction.MaskHomeFeedUnderStories(
                        topPx = topPx,
                        bottomPx = bottomPx
                    )
                }
            }

            InstagramScreenState.REELS,
            InstagramScreenState.SINGLE_POST -> {
                if (shouldAllowSingleDmMedia(classification, settings, nowMs, isScrollEvent, scrollOrientation)) {
                    GuardAction.Allow
                } else {
                    val enteredFromDmThread = lastSafeState == InstagramScreenState.DM_THREAD
                    lastSafeState = null
                    activeSingleMediaSignature = null
                    if (isCoolingDown(nowMs)) {
                        GuardAction.WaitCooldown
                    } else {
                        lastActionMs = nowMs
                        if (!enteredFromDmThread && classification.dmButtonNodeIndex != null) {
                            GuardAction.ClickNode(
                                nodeIndex = classification.dmButtonNodeIndex,
                                countAsBlock = true
                            )
                        } else {
                            GuardAction.NavigateBack(countAsBlock = true)
                        }
                    }
                }
            }

            InstagramScreenState.OUTSIDE_DM -> {
                lastSafeState = null
                activeSingleMediaSignature = null
                singleMediaBlocked = false

                if (isCoolingDown(nowMs)) {
                    GuardAction.WaitCooldown
                } else {
                    lastActionMs = nowMs
                    when {
                        classification.dmButtonNodeIndex != null -> GuardAction.ClickNode(
                            nodeIndex = classification.dmButtonNodeIndex
                        )
                        classification.homeTabNodeIndex != null -> GuardAction.ClickNode(
                            nodeIndex = classification.homeTabNodeIndex
                        )
                        else -> GuardAction.NavigateBack(countAsBlock = true)
                    }
                }
            }
        }
    }

    private fun shouldAllowSingleDmMedia(
        classification: ScreenClassification,
        settings: GuardSettings,
        nowMs: Long,
        isScrollEvent: Boolean,
        scrollOrientation: ScrollOrientation
    ): Boolean {
        if (!settings.allowSingleDmMedia || singleMediaBlocked) {
            return false
        }

        val currentSig = activeSingleMediaSignature
        if (currentSig == null) {
            val cameDirectlyFromDmThread =
                lastSafeState == InstagramScreenState.DM_THREAD &&
                    lastSafeStateMs != Long.MIN_VALUE &&
                    (nowMs - lastSafeStateMs) <= SINGLE_MEDIA_ENTRY_WINDOW_MS

            if (!cameDirectlyFromDmThread) {
                return false
            }

            activeSingleMediaSignature = classification.itemSignature ?: INITIAL_SIGNATURE_PLACEHOLDER
            singleMediaEntryMs = nowMs
            return true
        }

        val observedSig = classification.itemSignature
        if (observedSig != null) {
            if (currentSig == INITIAL_SIGNATURE_PLACEHOLDER) {
                activeSingleMediaSignature = observedSig
            } else if (observedSig != currentSig) {
                singleMediaBlocked = true
                return false
            }
        }

        if (isScrollEvent &&
            scrollOrientation == ScrollOrientation.VERTICAL &&
            (nowMs - singleMediaEntryMs) >= SINGLE_MEDIA_SETTLE_MS
        ) {
            singleMediaBlocked = true
            return false
        }

        return true
    }

    private fun isCoolingDown(nowMs: Long): Boolean {
        return lastActionMs != Long.MIN_VALUE && (nowMs - lastActionMs) < cooldownMs
    }

    companion object {
        const val DEFAULT_COOLDOWN_MS = 400L
        const val SINGLE_MEDIA_ENTRY_WINDOW_MS = 600_000L
        const val SINGLE_MEDIA_SETTLE_MS = 600L
        private const val INITIAL_SIGNATURE_PLACEHOLDER = "__INITIAL__"
    }
}
