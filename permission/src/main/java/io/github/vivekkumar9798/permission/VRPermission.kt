package io.github.vivekkumar9798.permission

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.util.Log
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import io.github.vivekkumar9798.permission.builder.PermissionBuilder
import io.github.vivekkumar9798.permission.core.PermissionManager
import io.github.vivekkumar9798.permission.engine.SettingsTarget
import io.github.vivekkumar9798.permission.engine.StatusEvaluator
import io.github.vivekkumar9798.permission.model.ApiLevel
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionEvent
import io.github.vivekkumar9798.permission.model.PermissionEventListener
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.platform.AndroidPermissionEnvironment
import io.github.vivekkumar9798.permission.platform.PermissionHistoryStore
import io.github.vivekkumar9798.permission.platform.SettingsIntents
import io.github.vivekkumar9798.permission.strings.VRPermissionStrings
import io.github.vivekkumar9798.permission.ui.AlertDialogPermissionUi
import io.github.vivekkumar9798.permission.ui.PermissionUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

public fun interface PermissionLogger {
    public fun log(message: String)

    public companion object {
        public val NONE: PermissionLogger = PermissionLogger { }
        public val LOGCAT: PermissionLogger = PermissionLogger { Log.d(VRPermissionStrings.Messages.LOG_TAG, it) }
    }
}

public object VRPermission {
    @JvmStatic
    @Volatile
    public var defaultUi: PermissionUi = AlertDialogPermissionUi()

    @JvmStatic
    @Volatile
    public var logger: PermissionLogger = PermissionLogger.NONE

    /** Receives a [PermissionEvent] at each step of every request, for analytics. */
    @JvmStatic
    @Volatile
    public var eventListener: PermissionEventListener = PermissionEventListener.NONE

    internal inline fun log(message: () -> String) {
        val current = logger
        if (current !== PermissionLogger.NONE) current.log(message())
    }

    /** A failing listener is logged and ignored, so analytics can never break a permission flow. */
    internal inline fun emit(event: () -> PermissionEvent) {
        val current = eventListener
        if (current === PermissionEventListener.NONE) return
        try {
            current.onEvent(event())
        } catch (e: RuntimeException) {
            Log.w(VRPermissionStrings.Messages.LOG_TAG, VRPermissionStrings.Messages.eventListenerFailed(e))
        }
    }

    @JvmStatic
    public fun manager(activity: FragmentActivity): PermissionManager = PermissionManager.from(activity)

    @JvmStatic
    public fun manager(fragment: Fragment): PermissionManager = PermissionManager.from(fragment)

    @JvmStatic
    public fun with(activity: FragmentActivity): PermissionBuilder = PermissionBuilder(PermissionManager.from(activity), activity)

    @JvmStatic
    public fun with(fragment: Fragment): PermissionBuilder = PermissionBuilder(PermissionManager.from(fragment), fragment.requireContext())

    @JvmStatic
    public fun with(context: Context): PermissionBuilder {
        val activity = context.findFragmentActivity()
            ?: throw IllegalArgumentException(VRPermissionStrings.Messages.WITH_CONTEXT_NOT_ACTIVITY)
        return with(activity)
    }

    @JvmStatic
    public fun getPermissionStatus(context: Context, permission: Permission): PermissionStatus = evaluator(context).evaluate(permission)

    @JvmStatic
    public fun getPermissionStatuses(context: Context, permissions: List<Permission>): Map<Permission, PermissionStatus> {
        val e = evaluator(context)
        return permissions.associateWith(e::evaluate)
    }

    @JvmStatic
    public fun checkPermission(context: Context, permission: Permission): Boolean = getPermissionStatus(context, permission).isGranted

    @JvmStatic
    public fun checkPermissions(context: Context, vararg permissions: Permission): Boolean {
        val e = evaluator(context)
        return permissions.all { e.evaluate(it).isGranted }
    }

    @JvmStatic
    public fun getDeniedPermissions(context: Context, permissions: List<Permission>): List<Permission> {
        val e = evaluator(context)
        return permissions.filter { !e.evaluate(it).isUsable }
    }

    @JvmStatic
    public fun shouldShowRationale(activity: Activity, permission: Permission): Boolean =
        (evaluator(activity).evaluate(permission) as? PermissionStatus.Denied)?.shouldShowRationale == true

    @JvmStatic
    public fun appSettingsIntent(context: Context): Intent = SettingsIntents.appDetails(context.packageName)

    @JvmStatic
    public fun settingsIntents(context: Context, permission: Permission): List<Intent> = when (permission) {
        is Permission.Special -> SettingsIntents.forTarget(context, SettingsTarget.ForSpecial(permission))
        is Permission.Runtime ->
            if (permission.resolve(apiLevel(context)).legacyCheck != null) SettingsIntents.appNotifications(context.packageName)
            else listOf(appSettingsIntent(context))
    }

    @JvmStatic
    public fun openAppSettings(context: Context): Boolean = startFirst(context, listOf(appSettingsIntent(context)))

    @JvmStatic
    public fun openSettings(context: Context, permission: Permission): Boolean = startFirst(context, settingsIntents(context, permission))

    @JvmStatic
    public fun apiLevel(context: Context): ApiLevel =
        ApiLevel(android.os.Build.VERSION.SDK_INT, context.applicationInfo.targetSdkVersion)

    @JvmStatic
    public fun manifestPermissions(context: Context, permission: Permission): List<String> = when (permission) {
        is Permission.Runtime -> permission.resolve(apiLevel(context)).all
        is Permission.Special -> permission.requiredDeclarations
    }

    @JvmStatic
    public fun resetHistory(context: Context) {
        PermissionHistoryStore(context).clearAll()
    }

    @JvmStatic
    public fun observePermissionChanges(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        permissions: List<Permission>,
    ): Flow<Map<Permission, PermissionStatus>> = callbackFlow {
        val appContext = context.applicationContext
        val emit = { trySend(getPermissionStatuses(appContext, permissions)); Unit }
        emit()
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) emit() }
        lifecycleOwner.lifecycle.addObserver(observer)
        awaitClose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }.flowOn(Dispatchers.Main.immediate).distinctUntilChanged()

    private fun evaluator(context: Context): StatusEvaluator {
        val activity = context.findActivity()
        return StatusEvaluator(AndroidPermissionEnvironment(context) { activity })
    }

    private fun startFirst(context: Context, intents: List<Intent>): Boolean {
        val needsNewTask = context.findActivity() == null
        for (intent in intents) {
            try {
                context.startActivity(if (needsNewTask) Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) else intent)
                return true
            } catch (e: ActivityNotFoundException) {
                log { VRPermissionStrings.Messages.noActivity(intent) }
            } catch (e: SecurityException) {
                log { VRPermissionStrings.Messages.notAllowed(intent) }
            }
        }
        return false
    }

    internal fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    private fun Context.findFragmentActivity(): FragmentActivity? = findActivity() as? FragmentActivity
}
