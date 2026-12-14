package io.github.vivekkumar9798.permission.engine

import io.github.vivekkumar9798.permission.model.ApiLevel
import io.github.vivekkumar9798.permission.model.Permission

internal class FakeHistory : PermissionHistory {
    val requested = mutableSetOf<String>()
    val permanent = mutableSetOf<String>()
    override fun wasRequested(manifestPermission: String) = manifestPermission in requested
    override fun markRequested(manifestPermission: String) { requested += manifestPermission }
    override fun isPermanentlyDenied(manifestPermission: String) = manifestPermission in permanent
    override fun markPermanentlyDenied(manifestPermission: String) { permanent += manifestPermission }
    override fun clearPermanentlyDenied(manifestPermission: String) { permanent -= manifestPermission }
    override fun clear(manifestPermission: String) { requested -= manifestPermission; permanent -= manifestPermission }
}

internal class FakeEnvironment(
    override var apiLevel: ApiLevel = ApiLevel(36, 36),
    var declared: MutableSet<String>? = null,
) : PermissionEnvironment {
    val granted = mutableSetOf<String>()
    val rationale = mutableSetOf<String>()
    val specialGranted = mutableSetOf<String>()
    val unsupportedSpecial = mutableSetOf<String>()
    var notificationsEnabled = true
    override val history = FakeHistory()

    override fun isGranted(manifestPermission: String) = manifestPermission in granted
    override fun isDeclared(manifestPermission: String) = declared?.contains(manifestPermission) ?: true
    override fun shouldShowRationale(manifestPermission: String) = manifestPermission in rationale
    override fun specialState(permission: Permission.Special) = when (permission.id) {
        in unsupportedSpecial -> SpecialState.NOT_SUPPORTED
        in specialGranted -> SpecialState.GRANTED
        else -> SpecialState.NOT_GRANTED
    }
    override fun legacyCheck(check: Permission.LegacyCheck) = notificationsEnabled

    var clock = 0L
    var answerDelay = 1_000L
    override fun elapsedMillis(): Long = clock.also { clock += answerDelay }

    fun userGrants(vararg manifest: String) { granted += manifest; rationale -= manifest.toSet() }
    fun userDeniesFirstTime(vararg manifest: String) { rationale += manifest }
    fun userDeniesForever(vararg manifest: String) { rationale -= manifest.toSet() }
}
