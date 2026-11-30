package com.dali951.instadmguard

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager

class BlackShieldController(
    private val service: AccessibilityService
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeShieldView: View? = null
    private var activeWindowManager: WindowManager? = null

    private val autoHideRunnable = Runnable {
        hideImmediate()
    }

    fun show(refreshTimeout: Boolean = true) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { show(refreshTimeout) }
            return
        }

        if (activeShieldView != null) {
            if (refreshTimeout) {
                mainHandler.removeCallbacks(autoHideRunnable)
                mainHandler.postDelayed(autoHideRunnable, SAFETY_TIMEOUT_MS)
            }
            return
        }

        val wm = service.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        val shield = View(service).apply {
            setBackgroundColor(Color.BLACK)
        }

        val preferredType = if (Settings.canDrawOverlays(service)) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        }

        val attached = tryAddShield(wm, shield, preferredType) ||
            (preferredType != WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY &&
                tryAddShield(wm, shield, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY))

        if (attached) {
            activeShieldView = shield
            activeWindowManager = wm
            mainHandler.removeCallbacks(autoHideRunnable)
            mainHandler.postDelayed(autoHideRunnable, SAFETY_TIMEOUT_MS)
        }
    }

    fun hideImmediate() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { hideImmediate() }
            return
        }

        mainHandler.removeCallbacks(autoHideRunnable)
        val view = activeShieldView ?: return
        val wm = activeWindowManager
        activeShieldView = null
        activeWindowManager = null
        try {
            wm?.removeViewImmediate(view)
        } catch (_: Exception) {
            try {
                wm?.removeView(view)
            } catch (_: Exception) {
            }
        }
    }

    private fun tryAddShield(wm: WindowManager, view: View, windowType: Int): Boolean {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        return try {
            wm.addView(view, params)
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        const val SAFETY_TIMEOUT_MS = 400L
    }
}
