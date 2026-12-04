package com.ultrafast.app.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.ultrafast.app.core.StateStore

class UltraFastAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        StateStore.load(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        StateStore.load(this)
    }

    override fun onInterrupt() = Unit
}
