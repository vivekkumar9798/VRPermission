package com.tecorb.vrpermission.service

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import com.tecorb.vrpermission.strings.AppStrings

class SampleNotificationListener : NotificationListenerService()

class SampleAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
}

class PrivacyPolicyActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply {
            text = AppStrings.PRIVACY_POLICY
            setPadding(48, 48, 48, 48)
        })
    }
}
