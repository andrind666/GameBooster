package com.example.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.example.BoosterApplication

class GameAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString() ?: return
            (application as? BoosterApplication)
                ?.appContainer
                ?.gameDetectionManager
                ?.onAccessibilityWindowChanged(pkg)
        }
    }

    override fun onInterrupt() {
        // Nothing to release
    }
}
