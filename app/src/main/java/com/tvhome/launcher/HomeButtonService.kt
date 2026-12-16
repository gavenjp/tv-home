package com.tvhome.launcher

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * The Home-button helper.
 * - Home on the remote opens TV Home.
 * - If the Google TV home screen shows up right after Back, while the TV is starting up,
 *   or just after it wakes from standby,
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
    private var wokeAt = 0L

    // Pressing Power on a Google TV usually means standby, not a restart, so the service stays
    // running. Remember when the screen came back on, so the Google TV home that shows up after
    // waking is swapped for TV Home too.
    private val screenOn = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            wokeAt = SystemClock.uptimeMillis()
        }
    }
    private var screenOnRegistered = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        connectedAt = SystemClock.uptimeMillis()
        if (!screenOnRegistered) {
            registerReceiver(screenOn, IntentFilter(Intent.ACTION_SCREEN_ON))
            screenOnRegistered = true
        }
    }

    override fun onDestroy() {
        if (screenOnRegistered) {
            unregisterReceiver(screenOn)
            screenOnRegistered = false
        }
        super.onDestroy()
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
        val afterWake = wokeAt != 0L && now - wokeAt < 15_000L
        if (justStarted || afterBack || afterWake) openHome()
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
