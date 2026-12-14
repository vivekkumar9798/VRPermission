package io.github.vivekkumar9798.permission.platform

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import io.github.vivekkumar9798.permission.engine.SettingsTarget
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.SpecialKind

internal object SettingsIntents {
    fun appDetails(packageName: String): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))

    fun appNotifications(packageName: String): List<Intent> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            add(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        }
        add(appDetails(packageName))
    }

    fun forTarget(context: Context, target: SettingsTarget): List<Intent> {
        val pkg = context.packageName
        return when (target) {
            SettingsTarget.AppDetails -> listOf(appDetails(pkg), Intent(Settings.ACTION_SETTINGS))
            SettingsTarget.AppNotifications -> appNotifications(pkg)
            is SettingsTarget.ForSpecial -> forSpecial(context, target.permission) + appDetails(pkg)
        }
    }

    fun forSpecial(context: Context, permission: Permission.Special): List<Intent> {
        val pkg = context.packageName
        val uri = Uri.fromParts("package", pkg, null)
        val sdk = Build.VERSION.SDK_INT
        return when (permission.kind) {
            SpecialKind.OVERLAY -> listOf(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, uri),
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
            )
            SpecialKind.WRITE_SETTINGS -> listOf(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, uri),
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS),
            )
            SpecialKind.EXACT_ALARM -> if (sdk >= Build.VERSION_CODES.S) {
                listOf(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, uri))
            } else {
                emptyList()
            }
            SpecialKind.IGNORE_BATTERY_OPTIMIZATIONS -> buildList {
                if (ManifestDeclarations.isDeclared(context, Manifest.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)) {
                    add(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, uri))
                }
                add(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
            SpecialKind.FULL_SCREEN_INTENT -> buildList {
                if (sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) add(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, uri))
                addAll(appNotifications(pkg))
            }
            SpecialKind.MANAGE_ALL_FILES -> if (sdk >= Build.VERSION_CODES.R) {
                listOf(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, uri),
                    Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
                )
            } else {
                emptyList()
            }
            SpecialKind.INSTALL_PACKAGES -> if (sdk >= Build.VERSION_CODES.O) {
                listOf(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, uri))
            } else {
                listOf(Intent(Settings.ACTION_SECURITY_SETTINGS))
            }
            SpecialKind.USAGE_STATS -> buildList {
                if (sdk >= Build.VERSION_CODES.Q) add(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, uri))
                add(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
            SpecialKind.NOTIFICATION_POLICY -> listOf(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            SpecialKind.NOTIFICATION_LISTENER -> buildList {
                val component = permission.component?.let(ComponentName::unflattenFromString)
                if (component != null && sdk >= Build.VERSION_CODES.R) {
                    add(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString()),
                    )
                }
                add(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            SpecialKind.ACCESSIBILITY_SERVICE -> listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }
}
