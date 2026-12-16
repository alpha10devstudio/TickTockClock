package com.alpha10.assaah.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.alpha10.assaah.R
import com.alpha10.assaah.logic.HomeVisibilityTracker
import com.alpha10.assaah.logic.TickConditionsEvaluator

class AsSaahHomeVisibilityService : AccessibilityService() {

    private var screenReceiverRegistered = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val evaluateRunnable = Runnable { evaluateHomeWidgetVisibility() }

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    mainHandler.removeCallbacks(evaluateRunnable)
                    HomeVisibilityTracker.updateVisibility(this@AsSaahHomeVisibilityService, false)
                }

                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_USER_PRESENT -> {
                    scheduleVisibilityCheck(delayMs = 80L)
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        registerScreenReceiver()
        HomeVisibilityTracker.updateServiceState(this, true)
        scheduleVisibilityCheck(delayMs = 50L)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> {
                scheduleVisibilityCheck(delayMs = 70L)
            }

            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                scheduleVisibilityCheck(delayMs = 220L)
            }
        }
    }

    override fun onInterrupt() {
        mainHandler.removeCallbacks(evaluateRunnable)
        HomeVisibilityTracker.updateVisibility(this, false)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cleanupAndStop()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanupAndStop()
        super.onDestroy()
    }

    private fun scheduleVisibilityCheck(delayMs: Long) {
        mainHandler.removeCallbacks(evaluateRunnable)
        mainHandler.postDelayed(evaluateRunnable, delayMs)
    }

    private fun cleanupAndStop() {
        mainHandler.removeCallbacks(evaluateRunnable)
        unregisterScreenReceiver()
        HomeVisibilityTracker.updateServiceState(this, false)
    }

    private fun registerScreenReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(screenStateReceiver, filter)
        }
        screenReceiverRegistered = true
    }

    private fun unregisterScreenReceiver() {
        if (!screenReceiverRegistered) return
        try {
            unregisterReceiver(screenStateReceiver)
        } catch (_: IllegalArgumentException) {
        } finally {
            screenReceiverRegistered = false
        }
    }

    private fun evaluateHomeWidgetVisibility() {
        if (!TickConditionsEvaluator.isScreenInteractive(this) ||
            !TickConditionsEvaluator.isDeviceUnlocked(this) ||
            !TickConditionsEvaluator.hasActiveWidgets(this)
        ) {
            HomeVisibilityTracker.updateVisibility(this, false)
            return
        }

        val visible = try {
            isWidgetVisibleOnActiveHomeScreen()
        } catch (_: Exception) {
            false
        }
        HomeVisibilityTracker.updateVisibility(this, visible)
    }

    private fun isWidgetVisibleOnActiveHomeScreen(): Boolean {
        val defaultLauncherPackage = resolveDefaultLauncherPackage() ?: return false
        val currentWindows = windows ?: return false
        if (currentWindows.isEmpty()) return false

        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels
        val screenHeight = displayMetrics.heightPixels

        var launcherWindow: AccessibilityWindowInfo? = null

        for (window in currentWindows) {
            val root = window.root
            val pkg = root?.packageName?.toString()

            when (window.type) {
                AccessibilityWindowInfo.TYPE_APPLICATION -> {
                    if (pkg != defaultLauncherPackage) {
                        val bounds = Rect()
                        window.getBoundsInScreen(bounds)
                        if (window.isFocused || (bounds.width() > screenWidth / 4 && bounds.height() > screenHeight / 4)) {
                            safeRecycle(root)
                            return false
                        }
                    } else if (launcherWindow == null) {
                        launcherWindow = window
                    }
                }

                AccessibilityWindowInfo.TYPE_SYSTEM -> {
                    val bounds = Rect()
                    window.getBoundsInScreen(bounds)
                    val isLargeSystemOverlay =
                        bounds.height() > (screenHeight * 0.35f) && bounds.width() > (screenWidth * 0.5f)
                    if (window.isFocused || isLargeSystemOverlay) {
                        safeRecycle(root)
                        return false
                    }
                }

                AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER -> {
                    safeRecycle(root)
                    return false
                }
            }

            safeRecycle(root)
        }

        val activeLauncher = launcherWindow ?: return false
        val launcherRoot = activeLauncher.root ?: return false
        val marker = getString(R.string.widget_accessibility_marker)

        return try {
            containsVisibleWidgetNode(launcherRoot, marker, screenWidth, screenHeight)
        } finally {
            safeRecycle(launcherRoot)
        }
    }

    private fun containsVisibleWidgetNode(
        rootNode: AccessibilityNodeInfo,
        marker: String,
        screenWidth: Int,
        screenHeight: Int
    ): Boolean {
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.addLast(rootNode)
        var visited = 0
        val maxNodes = 600
        val nodeBounds = Rect()

        try {
            while (stack.isNotEmpty() && visited < maxNodes) {
                val current = stack.removeLast()
                visited++

                val desc = current.contentDescription?.toString()
                if (desc == marker && current.isVisibleToUser) {
                    current.getBoundsInScreen(nodeBounds)
                    val onScreen = nodeBounds.width() > 0 &&
                        nodeBounds.height() > 0 &&
                        nodeBounds.intersects(0, 0, screenWidth, screenHeight)
                    if (onScreen) {
                        if (current !== rootNode) safeRecycle(current)
                        return true
                    }
                }

                val childCount = current.childCount
                for (i in 0 until childCount) {
                    val child = current.getChild(i) ?: continue
                    stack.addLast(child)
                }

                if (current !== rootNode) {
                    safeRecycle(current)
                }
            }
        } finally {
            while (stack.isNotEmpty()) {
                val leftover = stack.removeLast()
                if (leftover !== rootNode) {
                    safeRecycle(leftover)
                }
            }
        }
        return false
    }

    private fun resolveDefaultLauncherPackage(): String? {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        val pkg = resolveInfo?.activityInfo?.packageName
        return if (pkg.isNullOrBlank() || pkg == "android") null else pkg
    }

    private fun safeRecycle(node: AccessibilityNodeInfo?) {
        if (node == null) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                @Suppress("DEPRECATION")
                node.recycle()
            } catch (_: IllegalStateException) {
            }
        }
    }

    companion object {
        fun isEnabledInSettings(context: Context): Boolean {
            val expectedComponent = "${context.packageName}/${AsSaahHomeVisibilityService::class.java.name}"
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                if (splitter.next().equals(expectedComponent, ignoreCase = true)) {
                    return true
                }
            }
            return false
        }
    }
}
