package com.tvhome.launcher

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * The Home-button helper.
 * - Home on the remote opens TV Home.
 * - If the Google TV home screen shows up right after Back, or while the TV is starting up,
 *   TV Home is brought to the front instead.
 * Everything else (input menu, settings, other apps) is left alone.
 */
class HomeButtonService : AccessibilityService() {

    private val stockLaunchers = setOf(
        "com.google.android.apps.tv.launcherx",
        "com.google.android.tvlauncher",
        "com.google.android.leanbacklauncher"
    )

    private var connectedAt = 0L
    private var lastBack = 0L
    private var lastOpen = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        connectedAt = SystemClock.uptimeMillis()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        when (event.keyCode) {
            KeyEvent.KEYCODE_HOME -> {
                if (event.action == KeyEvent.ACTION_UP) openHome()
                return true
            }
            KeyEvent.KEYCODE_BACK -> {
                if (event.action == KeyEvent.ACTION_UP) lastBack = SystemClock.uptimeMillis()
            }
        }
        return false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg !in stockLaunchers) return
        val now = SystemClock.uptimeMillis()
        val justStarted = now - connectedAt < 120_000L
        val afterBack = now - lastBack < 2_500L
        if (justStarted || afterBack) openHome()
    }

    override fun onInterrupt() {}

    private fun openHome() {
        val now = SystemClock.uptimeMillis()
        if (now - lastOpen < 400L) return
        lastOpen = now
        val intent = Intent(this, MainActivity::class.java)
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        )
        try {
            startActivity(intent)
        } catch (e: Exception) {
            // If this ever fails, the TV simply shows its normal home screen.
        }
    }
}
