package com.lmy.focuslaunch

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.TextView

class FocusAccessibilityService : AccessibilityService() {

    private var feedOverlay: View? = null
    private var overlayTop = -1
    private var overlayBottom = -1
    private val pageCheckHandler = Handler(Looper.getMainLooper())
    private val pageCheckRunnable = Runnable { refreshXhsOverlay() }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val packageName = event?.packageName?.toString() ?: return
        val eventType = AccessibilityEvent.eventTypeToString(event.eventType)
        val className = event.className?.toString() ?: "-"
        debug("event type=$eventType package=$packageName class=$className")

        if (packageName != XHS_PACKAGE) {
            cancelPageChecks()
            hideFeedOverlay("event_from_other_package:$packageName")
            return
        }

        debug("action=schedule_page_checks")
        schedulePageChecks()
    }

    private fun schedulePageChecks() {
        pageCheckHandler.removeCallbacks(pageCheckRunnable)
        PAGE_CHECK_DELAYS.forEach { delay ->
            pageCheckHandler.postDelayed(pageCheckRunnable, delay)
        }
    }

    private fun cancelPageChecks() {
        pageCheckHandler.removeCallbacks(pageCheckRunnable)
    }

    private fun refreshXhsOverlay() {
        val page = rootInActiveWindow
        if (page == null) {
            debug("check root=null action=keep_current_overlay")
            return
        }
        val discoverTab = page.findExactTextNode("发现")
        val homeTab = page.findExactTextNode("首页")
        debug(
            "check rootPackage=${page.packageName} " +
                "discover=${discoverTab != null} home=${homeTab != null} " +
                "overlay=${feedOverlay != null}",
        )

        if (discoverTab == null || homeTab == null) {
            hideFeedOverlay("home_markers_missing")
            return
        }

        val discoverBounds = Rect()
        val homeBounds = Rect()
        discoverTab.getBoundsInScreen(discoverBounds)
        homeTab.getBoundsInScreen(homeBounds)

        showFeedOverlay(
            top = discoverBounds.bottom + dp(4),
            bottom = homeBounds.top
        )
    }

    private fun AccessibilityNodeInfo.findExactTextNode(targetText: String): AccessibilityNodeInfo? {
        return findAccessibilityNodeInfosByText(targetText)
            .firstOrNull { node ->
                node.isVisibleToUser &&
                    (node.text?.toString() == targetText ||
                        node.contentDescription?.toString() == targetText)
            }
    }

    private fun showFeedOverlay(top: Int, bottom: Int) {
        if (bottom - top < dp(120)) {
            hideFeedOverlay("invalid_bounds:top=$top,bottom=$bottom")
            return
        }

        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val layoutParams = createOverlayLayoutParams(top, bottom)

        if (feedOverlay == null) {
            feedOverlay = createFeedOverlay()
            windowManager.addView(feedOverlay, layoutParams)
            debug("overlay SHOW action=add top=$top bottom=$bottom")
        } else if (overlayTop != top || overlayBottom != bottom) {
            windowManager.updateViewLayout(feedOverlay, layoutParams)
            debug("overlay SHOW action=update top=$top bottom=$bottom")
        } else {
            debug("overlay SHOW action=keep top=$top bottom=$bottom")
        }

        overlayTop = top
        overlayBottom = bottom
    }

    private fun createFeedOverlay(): View {
        val backgroundShape = GradientDrawable().apply {
            setColor(Color.rgb(247, 248, 250))
        }

        return FrameLayout(this).apply {
            background = backgroundShape
            isClickable = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS

            addView(
                TextView(context).apply {
                    text = "首页信息流已隐藏\n请使用右上角搜索"
                    setTextColor(Color.rgb(84, 91, 102))
                    textSize = 20f
                    gravity = Gravity.CENTER
                },
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
    }

    private fun createOverlayLayoutParams(top: Int, bottom: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            bottom - top,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP
            y = top
        }
    }

    private fun hideFeedOverlay(reason: String) {
        val overlay = feedOverlay
        debug("overlay HIDE reason=$reason existed=${overlay != null}")
        if (overlay == null) return
        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        runCatching {
            windowManager.removeView(overlay)
        }.onFailure { error ->
            debug("overlay HIDE remove_failed=${error.javaClass.simpleName}")
        }

        feedOverlay = null
        overlayTop = -1
        overlayBottom = -1
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun debug(message: String) {
        DebugLogStore.append(this, message)
    }

    override fun onInterrupt() {
        hideFeedOverlay("service_interrupted")
    }

    override fun onDestroy() {
        cancelPageChecks()
        hideFeedOverlay("service_destroyed")
        super.onDestroy()
    }

    private companion object {
        const val XHS_PACKAGE = "com.xingin.xhs"
        val PAGE_CHECK_DELAYS = longArrayOf(0L, 150L, 400L, 800L)
    }
}
