package com.dali951.instadmguard

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.dali951.instadmguard.core.GuardAction
import com.dali951.instadmguard.core.GuardDecisionEngine
import com.dali951.instadmguard.core.InstagramScreenClassifier
import com.dali951.instadmguard.core.NodeBounds
import com.dali951.instadmguard.core.ScrollOrientation
import com.dali951.instadmguard.core.UiNode
import kotlin.math.abs

class InstagramGuardService : AccessibilityService() {

    private val decisionEngine = GuardDecisionEngine(cooldownMs = ACTION_COOLDOWN_MS)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var homeFeedMask: HomeFeedMaskController? = null
    private var isInstagramForegroundTracked = false

    private val foregroundWatchdog = object : Runnable {
        override fun run() {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            val interactive = pm?.isInteractive ?: true
            if (!interactive) {
                homeFeedMask?.hideImmediate()
                decisionEngine.onInstagramBackgrounded()
                isInstagramForegroundTracked = false
                return
            }

            if (isLauncherOrRecentsVisible()) {
                homeFeedMask?.hideImmediate()
                decisionEngine.onInstagramBackgrounded()
                isInstagramForegroundTracked = false
                return
            }

            val activePkg = try {
                rootInActiveWindow?.packageName?.toString()
            } catch (_: Exception) {
                null
            }

            if (activePkg != INSTAGRAM_PACKAGE) {
                homeFeedMask?.hideImmediate()
                if (activePkg != null && activePkg != "com.android.systemui" && activePkg != packageName) {
                    decisionEngine.onInstagramBackgrounded()
                    isInstagramForegroundTracked = false
                    return
                }
            }

            val settings = GuardPreferencesRepository.currentSnapshot
            if (!settings.isProtectionActiveAt(System.currentTimeMillis())) {
                homeFeedMask?.hideImmediate()
                decisionEngine.resetSession()
                isInstagramForegroundTracked = false
                return
            }

            mainHandler.postDelayed(this, WATCHDOG_INTERVAL_MS)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        GuardPreferencesRepository.init(applicationContext)
        homeFeedMask = HomeFeedMaskController(this)
        isServiceConnectedLive = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        GuardPreferencesRepository.init(applicationContext)

        val pkg = event.packageName?.toString() ?: return
        if (pkg != INSTAGRAM_PACKAGE) {
            homeFeedMask?.hideImmediate()
            return
        }

        val now = System.currentTimeMillis()
        val settings = GuardPreferencesRepository.currentSnapshot
        if (!settings.isProtectionActiveAt(now)) {
            homeFeedMask?.hideImmediate()
            decisionEngine.resetSession()
            stopForegroundWatchdog()
            return
        }

        // CRITICAL GUARD: Trailing Instagram events can arrive right as the user opens Android Recents /
        // App Switcher (e.g., Samsung One UI com.sec.android.app.launcher). Verify the live active window
        // AND interactive windows belong strictly to Instagram and NOT Recents/Launcher before inspecting!
        if (isLauncherOrRecentsVisible()) {
            homeFeedMask?.hideImmediate()
            decisionEngine.onInstagramBackgrounded()
            stopForegroundWatchdog()
            return
        }

        val root = rootInActiveWindow ?: return
        val rootPkg = root.packageName?.toString() ?: ""
        if (rootPkg != INSTAGRAM_PACKAGE) {
            homeFeedMask?.hideImmediate()
            if (rootPkg.isNotEmpty() && rootPkg != "com.android.systemui" && rootPkg != packageName) {
                decisionEngine.onInstagramBackgrounded()
                stopForegroundWatchdog()
            }
            return
        }

        ensureForegroundWatchdogRunning()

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
            GuardAction.Allow -> {
                homeFeedMask?.hideImmediate()
            }

            GuardAction.WaitCooldown -> Unit

            is GuardAction.MaskHomeFeedUnderStories -> {
                if (isInstagramStillForegroundAndNoRecents()) {
                    homeFeedMask?.showUnderStories(
                        topScreenPx = action.topPx,
                        bottomScreenPx = action.bottomPx
                    )
                } else {
                    homeFeedMask?.hideImmediate()
                }
            }

            is GuardAction.ClickNode -> {
                homeFeedMask?.hideImmediate()
                val target = rawNodes.getOrNull(action.nodeIndex)
                // Re-verify both target node package and live foreground window right before clicking!
                if (target != null &&
                    target.packageName?.toString() == INSTAGRAM_PACKAGE &&
                    isInstagramStillForegroundAndNoRecents()
                ) {
                    target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    if (action.countAsBlock) {
                        GuardPreferencesRepository.incrementBlockedCount(applicationContext)
                    }
                }
            }

            is GuardAction.NavigateBack -> {
                homeFeedMask?.hideImmediate()
                if (isInstagramStillForegroundAndNoRecents()) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    if (action.countAsBlock) {
                        GuardPreferencesRepository.incrementBlockedCount(applicationContext)
                    }
                }
            }
        }
    }

    private fun isInstagramStillForegroundAndNoRecents(): Boolean {
        if (isLauncherOrRecentsVisible()) return false
        val currentRootPkg = try {
            rootInActiveWindow?.packageName?.toString()
        } catch (_: Exception) {
            null
        }
        return currentRootPkg == INSTAGRAM_PACKAGE
    }

    private fun isLauncherOrRecentsVisible(): Boolean {
        val interactiveWindows = try {
            windows
        } catch (_: Exception) {
            null
        } ?: return false

        for (win in interactiveWindows) {
            if (win.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val winPkg = try {
                win.root?.packageName?.toString()?.lowercase()
            } catch (_: Exception) {
                null
            } ?: continue

            if (winPkg == INSTAGRAM_PACKAGE || winPkg == packageName.lowercase()) continue

            // If a Launcher / Recents / Overview window is visible (even mid-swipe into Recents!)
            // or another app window has focus, abort immediately so we NEVER click "Close all"!
            if (winPkg.contains("launcher") ||
                winPkg.contains("recents") ||
                winPkg.contains("quickstep") ||
                winPkg.contains("miui.home") ||
                win.isFocused ||
                win.isActive
            ) {
                return true
            }
        }
        return false
    }

    private fun ensureForegroundWatchdogRunning() {
        if (!isInstagramForegroundTracked) {
            isInstagramForegroundTracked = true
            mainHandler.removeCallbacks(foregroundWatchdog)
            mainHandler.postDelayed(foregroundWatchdog, WATCHDOG_INTERVAL_MS)
        }
    }

    private fun stopForegroundWatchdog() {
        isInstagramForegroundTracked = false
        mainHandler.removeCallbacks(foregroundWatchdog)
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
                packageName = node.packageName?.toString() ?: "",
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
        stopForegroundWatchdog()
        homeFeedMask?.hideImmediate()
        decisionEngine.resetSession()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        isServiceConnectedLive = false
        stopForegroundWatchdog()
        homeFeedMask?.hideImmediate()
        decisionEngine.resetSession()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        isServiceConnectedLive = false
        stopForegroundWatchdog()
        homeFeedMask?.hideImmediate()
        homeFeedMask = null
        decisionEngine.resetSession()
        super.onDestroy()
    }

    companion object {
        const val INSTAGRAM_PACKAGE = "com.instagram.android"
        const val ACTION_COOLDOWN_MS = 400L
        private const val WATCHDOG_INTERVAL_MS = 200L
        private const val MAX_TREE_DEPTH = 28
        private const val MAX_NODE_COUNT = 450

        @Volatile
        var isServiceConnectedLive: Boolean = false
    }
}
