package com.dali951.instadmguard.core

enum class ScrollOrientation {
    NONE,
    HORIZONTAL,
    VERTICAL
}

sealed interface GuardAction {
    data object AllowAndHideShield : GuardAction
    data object HoldShieldCooldown : GuardAction
    data class ClickNode(
        val nodeIndex: Int,
        val showShield: Boolean,
        val countAsBlock: Boolean = false
    ) : GuardAction
    data class NavigateBack(val showShield: Boolean, val countAsBlock: Boolean) : GuardAction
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

    fun resetSession() {
        lastActionMs = Long.MIN_VALUE
        lastSafeState = null
        lastSafeStateMs = Long.MIN_VALUE
        activeSingleMediaSignature = null
        singleMediaEntryMs = Long.MIN_VALUE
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
            return GuardAction.AllowAndHideShield
        }

        return when (classification.state) {
            InstagramScreenState.TRANSIENT -> {
                GuardAction.AllowAndHideShield
            }

            InstagramScreenState.DM_INBOX,
            InstagramScreenState.DM_THREAD,
            InstagramScreenState.DM_AUXILIARY -> {
                lastSafeState = classification.state
                lastSafeStateMs = nowMs
                activeSingleMediaSignature = null
                singleMediaBlocked = false
                GuardAction.AllowAndHideShield
            }

            InstagramScreenState.REELS,
            InstagramScreenState.SINGLE_POST -> {
                if (shouldAllowSingleDmMedia(classification, settings, nowMs, isScrollEvent, scrollOrientation)) {
                    GuardAction.AllowAndHideShield
                } else {
                    val enteredFromDmThread = lastSafeState == InstagramScreenState.DM_THREAD
                    lastSafeState = null
                    activeSingleMediaSignature = null
                    if (isCoolingDown(nowMs)) {
                        GuardAction.HoldShieldCooldown
                    } else {
                        lastActionMs = nowMs
                        // If bottom-middle Messages tab is visible on the Reels tab (and we didn't open a modal from DM_THREAD),
                        // jump straight to Messages tab in one tap instead of pressing Back!
                        if (!enteredFromDmThread && classification.dmButtonNodeIndex != null) {
                            GuardAction.ClickNode(
                                nodeIndex = classification.dmButtonNodeIndex,
                                showShield = settings.visualShieldEnabled,
                                countAsBlock = true
                            )
                        } else {
                            GuardAction.NavigateBack(
                                showShield = settings.visualShieldEnabled,
                                countAsBlock = true
                            )
                        }
                    }
                }
            }

            InstagramScreenState.OUTSIDE_DM -> {
                lastSafeState = null
                activeSingleMediaSignature = null
                singleMediaBlocked = false

                if (isCoolingDown(nowMs)) {
                    GuardAction.HoldShieldCooldown
                } else {
                    lastActionMs = nowMs
                    when {
                        classification.dmButtonNodeIndex != null -> GuardAction.ClickNode(
                            nodeIndex = classification.dmButtonNodeIndex,
                            showShield = settings.visualShieldEnabled
                        )
                        classification.homeTabNodeIndex != null -> GuardAction.ClickNode(
                            nodeIndex = classification.homeTabNodeIndex,
                            showShield = settings.visualShieldEnabled
                        )
                        else -> GuardAction.NavigateBack(
                            showShield = settings.visualShieldEnabled,
                            countAsBlock = true
                        )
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
