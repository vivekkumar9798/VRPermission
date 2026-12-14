package io.github.vivekkumar9798.permission.platform

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.vivekkumar9798.permission.engine.SpecialState
import io.github.vivekkumar9798.permission.model.ApiLevel
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.SpecialKind

internal object SpecialPermissionChecks {
    fun state(context: Context, permission: Permission.Special): SpecialState = try {
        when (permission.kind) {
            SpecialKind.OVERLAY -> Settings.canDrawOverlays(context).toState()
            SpecialKind.WRITE_SETTINGS -> Settings.System.canWrite(context).toState()
            SpecialKind.EXACT_ALARM -> exactAlarm(context)
            SpecialKind.IGNORE_BATTERY_OPTIMIZATIONS -> context.getSystemService(PowerManager::class.java)
                ?.isIgnoringBatteryOptimizations(context.packageName).toState()
            SpecialKind.FULL_SCREEN_INTENT -> fullScreenIntent(context)
            SpecialKind.MANAGE_ALL_FILES -> allFiles()
            SpecialKind.INSTALL_PACKAGES -> installPackages(context)
            SpecialKind.USAGE_STATS -> usageStats(context)
            SpecialKind.NOTIFICATION_POLICY -> context.getSystemService(NotificationManager::class.java)
                ?.isNotificationPolicyAccessGranted.toState()
            SpecialKind.NOTIFICATION_LISTENER -> notificationListener(context, permission.component)
            SpecialKind.ACCESSIBILITY_SERVICE -> accessibility(context, permission.component)
        }
    } catch (e: RuntimeException) {
        SpecialState.NOT_GRANTED
    }

    private fun Boolean?.toState() = if (this == true) SpecialState.GRANTED else SpecialState.NOT_GRANTED

    private fun exactAlarm(context: Context): SpecialState {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return SpecialState.GRANTED
        return context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms().toState()
    }

    private fun fullScreenIntent(context: Context): SpecialState {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return SpecialState.GRANTED
        return context.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent().toState()
    }

    private fun allFiles(): SpecialState {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return SpecialState.NOT_SUPPORTED
        return Environment.isExternalStorageManager().toState()
    }

    @Suppress("DEPRECATION")
    private fun installPackages(context: Context): SpecialState {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) return context.packageManager.canRequestPackageInstalls().toState()
        return (Settings.Secure.getInt(context.contentResolver, Settings.Secure.INSTALL_NON_MARKET_APPS, 0) == 1).toState()
    }

    private fun usageStats(context: Context): SpecialState {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return SpecialState.NOT_GRANTED
        val op = AppOpsManager.OPSTR_GET_USAGE_STATS
        val mode = if (Build.VERSION.SDK_INT in Build.VERSION_CODES.Q until ApiLevel.API_37) {
            @Suppress("DEPRECATION")
            appOps.unsafeCheckOpNoThrow(op, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(op, Process.myUid(), context.packageName)
        }
        return when (mode) {
            AppOpsManager.MODE_ALLOWED -> SpecialState.GRANTED
            AppOpsManager.MODE_DEFAULT -> (ContextCompat.checkSelfPermission(context, Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED).toState()
            else -> SpecialState.NOT_GRANTED
        }
    }

    private fun notificationListener(context: Context, component: String?): SpecialState {
        if (component == null) {
            return (context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)).toState()
        }
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        val target = ComponentName.unflattenFromString(component)
        return enabled.split(':').mapNotNull(ComponentName::unflattenFromString).any { it == target }.toState()
    }

    private fun accessibility(context: Context, component: String?): SpecialState {
        val manager = context.getSystemService(AccessibilityManager::class.java) ?: return SpecialState.NOT_GRANTED
        val target = component?.let(ComponentName::unflattenFromString)
        val enabled = manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return enabled.any { info ->
            val service = info.resolveInfo?.serviceInfo ?: return@any false
            if (target != null) ComponentName(service.packageName, service.name) == target
            else service.packageName == context.packageName
        }.toState()
    }
}
