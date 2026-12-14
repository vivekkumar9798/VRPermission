package io.github.vivekkumar9798.permission.platform

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.vivekkumar9798.permission.engine.PermissionEnvironment
import io.github.vivekkumar9798.permission.engine.PermissionHistory
import io.github.vivekkumar9798.permission.engine.SpecialState
import io.github.vivekkumar9798.permission.model.ApiLevel
import io.github.vivekkumar9798.permission.model.Permission

internal class AndroidPermissionEnvironment(
    context: Context,
    private val activityProvider: () -> Activity? = { null },
) : PermissionEnvironment {
    private val appContext: Context = context.applicationContext

    override val apiLevel: ApiLevel = ApiLevel(Build.VERSION.SDK_INT, appContext.applicationInfo.targetSdkVersion)

    override val history: PermissionHistory = PermissionHistoryStore(appContext)

    override fun isGranted(manifestPermission: String): Boolean =
        ContextCompat.checkSelfPermission(appContext, manifestPermission) == PackageManager.PERMISSION_GRANTED

    override fun isDeclared(manifestPermission: String): Boolean = ManifestDeclarations.isDeclared(appContext, manifestPermission)

    override fun shouldShowRationale(manifestPermission: String): Boolean {
        val activity = activityProvider() ?: return false
        return ActivityCompat.shouldShowRequestPermissionRationale(activity, manifestPermission)
    }

    override fun specialState(permission: Permission.Special): SpecialState = SpecialPermissionChecks.state(appContext, permission)

    override fun legacyCheck(check: Permission.LegacyCheck): Boolean = when (check) {
        Permission.LegacyCheck.NOTIFICATIONS_ENABLED -> NotificationManagerCompat.from(appContext).areNotificationsEnabled()
    }

    override fun elapsedMillis(): Long = SystemClock.elapsedRealtime()
}
