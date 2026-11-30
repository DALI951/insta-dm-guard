package com.dali951.instadmguard

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.dali951.instadmguard.core.GuardAction
import com.dali951.instadmguard.core.GuardDecisionEngine
import com.dali951.instadmguard.core.InstagramScreenClassifier
import com.dali951.instadmguard.core.NodeBounds
import com.dali951.instadmguard.core.ScrollOrientation
import com.dali951.instadmguard.core.UiNode
import kotlin.math.abs

class InstagramGuardService : AccessibilityService() {

    private val decisionEngine = GuardDecisionEngine(cooldownMs = ACTION_COOLDOWN_MS)
    private var shieldController: BlackShieldController? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        GuardPreferencesRepository.init(applicationContext)
        shieldController = BlackShieldController(this)
        isServiceConnectedLive = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        GuardPreferencesRepository.init(applicationContext)

        val pkg = event.packageName?.toString() ?: return
        if (pkg != INSTAGRAM_PACKAGE) {
            shieldController?.hideImmediate()
            return
        }

        val now = System.currentTimeMillis()
        val settings = GuardPreferencesRepository.currentSnapshot
        if (!settings.isProtectionActiveAt(now)) {
            decisionEngine.resetSession()
            shieldController?.hideImmediate()
            return
        }

        val root = rootInActiveWindow ?: return
        val uiNodes = ArrayList<UiNode>(128)
        val rawNodes = ArrayList<AccessibilityNodeInfo>(128)
        val scratchRect = Rect()

        flattenTree(
            node = root,
            parentIndex = null,
            depth = 0,
            uiNodes = uiNodes,
            rawNodes = rawNodes,
            scratchRect = scratchRect
        )

        val dm = resources.displayMetrics
        val classification = InstagramScreenClassifier.classify(
            nodes = uiNodes,
            screenWidth = dm.widthPixels,
            screenHeight = dm.heightPixels
        )

        val isScroll = event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED
        val scrollOrientation = if (isScroll) resolveScrollOrientation(event) else ScrollOrientation.NONE

        val action = decisionEngine.evaluate(
            classification = classification,
            settings = settings,
            nowMs = now,
            isScrollEvent = isScroll,
            scrollOrientation = scrollOrientation
        )

        when (action) {
            GuardAction.AllowAndHideShield -> {
                shieldController?.hideImmediate()
            }

            GuardAction.HoldShieldCooldown -> {
                if (settings.visualShieldEnabled) {
                    shieldController?.show(refreshTimeout = false)
                }
            }

            is GuardAction.ClickNode -> {
                if (action.showShield) {
                    shieldController?.show(refreshTimeout = true)
                }
                rawNodes.getOrNull(action.nodeIndex)?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                if (action.countAsBlock) {
                    GuardPreferencesRepository.incrementBlockedCount(applicationContext)
                }
            }

            is GuardAction.NavigateBack -> {
                if (action.showShield) {
                    shieldController?.show(refreshTimeout = true)
                }
                performGlobalAction(GLOBAL_ACTION_BACK)
                if (action.countAsBlock) {
                    GuardPreferencesRepository.incrementBlockedCount(applicationContext)
                }
            }
        }
    }

    private fun flattenTree(
        node: AccessibilityNodeInfo?,
        parentIndex: Int?,
        depth: Int,
        uiNodes: ArrayList<UiNode>,
        rawNodes: ArrayList<AccessibilityNodeInfo>,
        scratchRect: Rect
    ) {
        if (node == null || depth > MAX_TREE_DEPTH || uiNodes.size >= MAX_NODE_COUNT) return

        node.getBoundsInScreen(scratchRect)
        val myIndex = uiNodes.size
        rawNodes.add(node)
        uiNodes.add(
            UiNode(
                index = myIndex,
                parentIndex = parentIndex,
                viewId = node.viewIdResourceName ?: "",
                text = node.text?.toString() ?: "",
                contentDesc = node.contentDescription?.toString() ?: "",
                hintText = node.hintText?.toString() ?: "",
                className = node.className?.toString() ?: "",
                isClickable = node.isClickable,
                isSelected = node.isSelected,
                isFocused = node.isFocused,
                isEditable = node.isEditable,
                bounds = NodeBounds(
                    left = scratchRect.left,
                    top = scratchRect.top,
                    right = scratchRect.right,
                    bottom = scratchRect.bottom
                )
            )
        )

        val childCount = node.childCount
        for (i in 0 until childCount) {
            if (uiNodes.size >= MAX_NODE_COUNT) break
            flattenTree(
                node = node.getChild(i),
                parentIndex = myIndex,
                depth = depth + 1,
                uiNodes = uiNodes,
                rawNodes = rawNodes,
                scratchRect = scratchRect
            )
        }
    }

    private fun resolveScrollOrientation(event: AccessibilityEvent): ScrollOrientation {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val dx = abs(event.scrollDeltaX)
            val dy = abs(event.scrollDeltaY)
            if (dx > 0 || dy > 0) {
                return if (dx > dy) ScrollOrientation.HORIZONTAL else ScrollOrientation.VERTICAL
            }
        }

        if (event.maxScrollX > 0 && event.maxScrollY <= 0) {
            return ScrollOrientation.HORIZONTAL
        }

        val sourceId = (event.source?.viewIdResourceName ?: "").lowercase()
        val cls = (event.className?.toString() ?: "").lowercase()

        if (cls.contains("horizontalscrollview") ||
            sourceId.contains("carousel") ||
            (cls.contains("viewpager") && !sourceId.contains("clips_viewer") && !sourceId.contains("reel"))
        ) {
            return ScrollOrientation.HORIZONTAL
        }

        if (sourceId.contains("clips_viewer") ||
            sourceId.contains("reel") ||
            cls.contains("recyclerview") ||
            cls.contains("listview") ||
            (cls.contains("scrollview") && !cls.contains("horizontal"))
        ) {
            return ScrollOrientation.VERTICAL
        }

        return ScrollOrientation.NONE
    }

    override fun onInterrupt() {
        shieldController?.hideImmediate()
        decisionEngine.resetSession()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        isServiceConnectedLive = false
        shieldController?.hideImmediate()
        decisionEngine.resetSession()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        isServiceConnectedLive = false
        shieldController?.hideImmediate()
        shieldController = null
        decisionEngine.resetSession()
        super.onDestroy()
    }

    companion object {
        const val INSTAGRAM_PACKAGE = "com.instagram.android"
        const val ACTION_COOLDOWN_MS = 400L
        private const val MAX_TREE_DEPTH = 28
        private const val MAX_NODE_COUNT = 450

        @Volatile
        var isServiceConnectedLive: Boolean = false
    }
}
