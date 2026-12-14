package io.github.vivekkumar9798.permission.engine

import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.model.UnavailableReason

internal class StatusEvaluator(private val env: PermissionEnvironment) {
    fun evaluate(permission: Permission): PermissionStatus = when (permission) {
        is Permission.Runtime -> runtime(permission)
        is Permission.Special -> special(permission)
    }

    private fun runtime(permission: Permission.Runtime): PermissionStatus {
        val resolution = permission.resolve(env.apiLevel)
        if (resolution.unsupported) return PermissionStatus.Unavailable(UnavailableReason.NOT_SUPPORTED)

        if (resolution.required.isEmpty()) {
            val check = resolution.legacyCheck ?: return PermissionStatus.Granted
            return if (env.legacyCheck(check)) PermissionStatus.Granted else PermissionStatus.SettingsRequired
        }

        if (resolution.required.any { !env.isDeclared(it) }) {
            return PermissionStatus.Unavailable(UnavailableReason.NOT_DECLARED)
        }

        val history = env.history
        if (resolution.required.all(env::isGranted)) {
            resolution.required.forEach(history::clear)
            return PermissionStatus.Granted
        }

        if (resolution.partial.any(env::isGranted)) return PermissionStatus.Limited(resolution.limitedReason)

        val pending = resolution.required.filterNot(env::isGranted)
        return when {
            pending.any(env::shouldShowRationale) -> {
                pending.filter(env::shouldShowRationale).forEach(history::clearPermanentlyDenied)
                PermissionStatus.Denied(shouldShowRationale = true)
            }
            pending.any(history::isPermanentlyDenied) -> PermissionStatus.PermanentlyDenied
            pending.none(history::wasRequested) -> PermissionStatus.NotRequested
            else -> PermissionStatus.Denied(shouldShowRationale = false)
        }
    }

    private fun special(permission: Permission.Special): PermissionStatus {
        val declarations = permission.requiredDeclarations
        if (declarations.isNotEmpty() && declarations.none(env::isDeclared)) {
            return PermissionStatus.Unavailable(UnavailableReason.NOT_DECLARED)
        }
        return when (env.specialState(permission)) {
            SpecialState.GRANTED -> PermissionStatus.Granted
            SpecialState.NOT_GRANTED -> PermissionStatus.SettingsRequired
            SpecialState.NOT_SUPPORTED -> PermissionStatus.Unavailable(UnavailableReason.NOT_SUPPORTED)
        }
    }
}
