package com.dali951.instadmguard

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * Covers ONLY the Home Feed posts region strictly between [topScreenPx] (bottom edge of the Stories tray)
 * and [bottomScreenPx] (top edge of Instagram's 5-tab navigation bar) using TYPE_ACCESSIBILITY_OVERLAY
 * (zero extra permissions required). Leaves the Stories bar above and the navigation bar below 100% visible
 * and interactive while absorbing touches/scrolls on the hidden feed posts underneath.
 */
class HomeFeedMaskController(
    private val service: AccessibilityService
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var maskView: View? = null
    private var maskParams: WindowManager.LayoutParams? = null
    private var windowManager: WindowManager? = null
    private var desiredTopScreenPx: Int = -1
    private var desiredHeightPx: Int = -1
    private var screenOriginOffsetPx: Int = 0

    fun showUnderStories(topScreenPx: Int, bottomScreenPx: Int) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { showUnderStories(topScreenPx, bottomScreenPx) }
            return
        }

        val heightPx = (bottomScreenPx - topScreenPx).coerceAtLeast(0)
        if (heightPx < 80) {
            hideImmediate()
            return
        }

        val wm = service.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        val existingView = maskView
        val existingParams = maskParams

        if (existingView != null && existingParams != null) {
            if (abs(topScreenPx - desiredTopScreenPx) > 4 || abs(heightPx - desiredHeightPx) > 4) {
                desiredTopScreenPx = topScreenPx
                desiredHeightPx = heightPx
                existingParams.y = topScreenPx - screenOriginOffsetPx
                existingParams.height = heightPx
                try {
                    wm.updateViewLayout(existingView, existingParams)
                    calibrateScreenOrigin(existingView, existingParams, wm)
                } catch (_: Exception) {
                }
            }
            return
        }

        val density = service.resources.displayMetrics.density
        val container = FrameLayout(service).apply {
            setBackgroundColor(Color.BLACK)
            isClickable = true
            // Subtle 1dp top divider right underneath the Stories bar
            val divider = View(service).apply {
                setBackgroundColor(Color.parseColor("#181A20"))
            }
            addView(
                divider,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    (1f * density).toInt().coerceAtLeast(1),
                    Gravity.TOP
                )
            )
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            heightPx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = topScreenPx - screenOriginOffsetPx
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        try {
            wm.addView(container, params)
            maskView = container
            maskParams = params
            windowManager = wm
            desiredTopScreenPx = topScreenPx
            desiredHeightPx = heightPx
            calibrateScreenOrigin(container, params, wm)
        } catch (_: Exception) {
        }
    }

    private fun calibrateScreenOrigin(
        view: View,
        params: WindowManager.LayoutParams,
        wm: WindowManager
    ) {
        view.post {
            if (maskView !== view) return@post
            val loc = IntArray(2)
            view.getLocationOnScreen(loc)
            val actualTop = loc[1]
            val delta = actualTop - desiredTopScreenPx
            if (abs(delta) > 2) {
                screenOriginOffsetPx += delta
                params.y = desiredTopScreenPx - screenOriginOffsetPx
                try {
                    wm.updateViewLayout(view, params)
                } catch (_: Exception) {
                }
            }
        }
    }

    fun hideImmediate() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { hideImmediate() }
            return
        }

        val view = maskView ?: return
        val wm = windowManager
        maskView = null
        maskParams = null
        windowManager = null
        desiredTopScreenPx = -1
        desiredHeightPx = -1
        try {
            wm?.removeViewImmediate(view)
        } catch (_: Exception) {
            try {
                wm?.removeView(view)
            } catch (_: Exception) {
            }
        }
    }
}
