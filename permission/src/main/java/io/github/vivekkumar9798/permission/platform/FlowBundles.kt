package io.github.vivekkumar9798.permission.platform

import io.github.vivekkumar9798.permission.strings.BundleKeys
import io.github.vivekkumar9798.permission.strings.VRPermissionStrings
import android.os.Bundle
import io.github.vivekkumar9798.permission.engine.FlowSnapshot
import io.github.vivekkumar9798.permission.engine.Phase
import io.github.vivekkumar9798.permission.engine.Stage
import io.github.vivekkumar9798.permission.engine.StageType
import io.github.vivekkumar9798.permission.model.LimitedReason
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionRequest
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.model.PermissionTexts
import io.github.vivekkumar9798.permission.model.RationalePolicy
import io.github.vivekkumar9798.permission.model.UnavailableReason

internal object FlowBundles {
    fun encodeStatus(status: PermissionStatus): String = when (status) {
        PermissionStatus.Granted -> BundleKeys.STATUS_GRANTED
        is PermissionStatus.Limited -> BundleKeys.STATUS_LIMITED + BundleKeys.STATUS_SEPARATOR + status.reason?.name.orEmpty()
        PermissionStatus.NotRequested -> BundleKeys.STATUS_NOT_REQUESTED
        is PermissionStatus.Denied -> BundleKeys.STATUS_DENIED + BundleKeys.STATUS_SEPARATOR + status.shouldShowRationale
        PermissionStatus.PermanentlyDenied -> BundleKeys.STATUS_PERMANENTLY_DENIED
        PermissionStatus.SettingsRequired -> BundleKeys.STATUS_SETTINGS_REQUIRED
        is PermissionStatus.Unavailable -> BundleKeys.STATUS_UNAVAILABLE + BundleKeys.STATUS_SEPARATOR + status.reason.name
    }

    fun decodeStatus(value: String): PermissionStatus {
        val name = value.substringBefore(BundleKeys.STATUS_SEPARATOR)
        val arg = value.substringAfter(BundleKeys.STATUS_SEPARATOR, "")
        return when (name) {
            BundleKeys.STATUS_GRANTED -> PermissionStatus.Granted
            BundleKeys.STATUS_LIMITED -> PermissionStatus.Limited(LimitedReason.entries.firstOrNull { it.name == arg })
            BundleKeys.STATUS_NOT_REQUESTED -> PermissionStatus.NotRequested
            BundleKeys.STATUS_DENIED -> PermissionStatus.Denied(arg.toBoolean())
            BundleKeys.STATUS_PERMANENTLY_DENIED -> PermissionStatus.PermanentlyDenied
            BundleKeys.STATUS_SETTINGS_REQUIRED -> PermissionStatus.SettingsRequired
            else -> PermissionStatus.Unavailable(
                UnavailableReason.entries.firstOrNull { it.name == arg } ?: UnavailableReason.REQUEST_FAILED,
            )
        }
    }

    fun encodeResult(result: PermissionResult): Bundle = Bundle().apply {
        putStringArrayList(BundleKeys.IDS, ArrayList(result.statuses.keys.map { it.id }))
        putStringArrayList(BundleKeys.STATUSES, ArrayList(result.statuses.values.map(::encodeStatus)))
        putString(BundleKeys.TAG, result.tag)
    }

    fun decodeResult(bundle: Bundle): PermissionResult? {
        val ids = bundle.getStringArrayList(BundleKeys.IDS) ?: return null
        val statuses = bundle.getStringArrayList(BundleKeys.STATUSES) ?: return null
        val map = LinkedHashMap<Permission, PermissionStatus>()
        ids.zip(statuses).forEach { (id, status) -> Permission.fromId(id)?.let { map[it] = decodeStatus(status) } }
        return PermissionResult(map, bundle.getString(BundleKeys.TAG))
    }

    fun encodeTexts(texts: PermissionTexts?): Bundle? = texts?.let {
        Bundle().apply {
            putCharSequence(BundleKeys.TITLE, it.title)
            putCharSequence(BundleKeys.MESSAGE, it.message)
            putCharSequence(BundleKeys.POSITIVE, it.positiveButton)
            putCharSequence(BundleKeys.NEGATIVE, it.negativeButton)
            putCharSequence(BundleKeys.SETTINGS, it.settingsButton)
        }
    }

    fun decodeTexts(bundle: Bundle?): PermissionTexts? = bundle?.let {
        PermissionTexts(
            title = it.getCharSequence(BundleKeys.TITLE),
            message = it.getCharSequence(BundleKeys.MESSAGE),
            positiveButton = it.getCharSequence(BundleKeys.POSITIVE),
            negativeButton = it.getCharSequence(BundleKeys.NEGATIVE),
            settingsButton = it.getCharSequence(BundleKeys.SETTINGS),
        )
    }

    fun encodeOptions(options: PermissionOptions): Bundle = Bundle().apply {
        putBundle(BundleKeys.RATIONALE, encodeTexts(options.rationale))
        putBundle(BundleKeys.DENIED, encodeTexts(options.denied))
        putBundle(BundleKeys.PERMANENTLY_DENIED, encodeTexts(options.permanentlyDenied))
        putBundle(BundleKeys.SETTINGS_RATIONALE, encodeTexts(options.settingsRationale))
        putString(BundleKeys.POLICY, options.rationalePolicy.name)
        putBoolean(BundleKeys.SEQUENTIAL, options.sequential)
        putInt(BundleKeys.MAX_RETRIES, options.maxRetries)
        putBoolean(BundleKeys.SHOW_SETTINGS_BUTTON, options.showSettingsButton)
    }

    fun decodeOptions(bundle: Bundle): PermissionOptions = PermissionOptions(
        rationale = decodeTexts(bundle.getBundle(BundleKeys.RATIONALE)),
        denied = decodeTexts(bundle.getBundle(BundleKeys.DENIED)),
        permanentlyDenied = decodeTexts(bundle.getBundle(BundleKeys.PERMANENTLY_DENIED)),
        settingsRationale = decodeTexts(bundle.getBundle(BundleKeys.SETTINGS_RATIONALE)),
        rationalePolicy = RationalePolicy.entries.firstOrNull { it.name == bundle.getString(BundleKeys.POLICY) }
            ?: RationalePolicy.WHEN_SYSTEM_SUGGESTS,
        sequential = bundle.getBoolean(BundleKeys.SEQUENTIAL),
        maxRetries = bundle.getInt(BundleKeys.MAX_RETRIES, 1).coerceIn(0, VRPermissionStrings.Messages.MAX_RETRIES_LIMIT),
        showSettingsButton = bundle.getBoolean(BundleKeys.SHOW_SETTINGS_BUTTON, true),
    )

    fun encodeRequest(request: PermissionRequest): Bundle = Bundle().apply {
        putStringArrayList(BundleKeys.IDS, ArrayList(request.permissions.map { it.id }))
        putBundle(BundleKeys.OPTIONS, encodeOptions(request.options))
        putString(BundleKeys.TAG, request.tag)
    }

    fun decodeRequest(bundle: Bundle): PermissionRequest? {
        val permissions = bundle.getStringArrayList(BundleKeys.IDS)?.mapNotNull(Permission::fromId).orEmpty()
        if (permissions.isEmpty()) return null
        val options = bundle.getBundle(BundleKeys.OPTIONS)?.let(::decodeOptions) ?: PermissionOptions.DEFAULT
        return PermissionRequest(permissions, options, bundle.getString(BundleKeys.TAG))
    }

    fun encodeSnapshot(snapshot: FlowSnapshot): Bundle = Bundle().apply {
        putBundle(BundleKeys.REQUEST, encodeRequest(snapshot.request))
        putStringArrayList(BundleKeys.STAGE_TYPES, ArrayList(snapshot.stages.map { it.type.name }))
        putStringArrayList(BundleKeys.STAGE_IDS, ArrayList(snapshot.stages.map { it.permissionIds.joinToString(BundleKeys.LIST_SEPARATOR) }))
        putInt(BundleKeys.STAGE_INDEX, snapshot.stageIndex)
        putString(BundleKeys.PHASE, snapshot.phase.name)
        putInt(BundleKeys.RETRIES, snapshot.retries)
        putStringArrayList(BundleKeys.LAUNCHED, ArrayList(snapshot.launched))
        putStringArrayList(BundleKeys.RATIONALE_BEFORE, ArrayList(snapshot.rationaleBefore))
        putLong(BundleKeys.LAUNCHED_AT, snapshot.launchedAt)
        putString(BundleKeys.ID, snapshot.id)
    }

    fun decodeSnapshot(bundle: Bundle): FlowSnapshot? {
        val request = bundle.getBundle(BundleKeys.REQUEST)?.let(::decodeRequest) ?: return null
        val types = bundle.getStringArrayList(BundleKeys.STAGE_TYPES).orEmpty()
        val ids = bundle.getStringArrayList(BundleKeys.STAGE_IDS).orEmpty()
        val stages = types.zip(ids).map { (type, joined) ->
            val stageType = StageType.entries.firstOrNull { it.name == type } ?: return null
            Stage(stageType, joined.split(BundleKeys.LIST_SEPARATOR).filter { it.isNotEmpty() })
        }
        return FlowSnapshot(
            request = request,
            stages = stages,
            stageIndex = bundle.getInt(BundleKeys.STAGE_INDEX),
            phase = Phase.entries.firstOrNull { it.name == bundle.getString(BundleKeys.PHASE) } ?: Phase.STARTING,
            retries = bundle.getInt(BundleKeys.RETRIES),
            launched = bundle.getStringArrayList(BundleKeys.LAUNCHED).orEmpty(),
            rationaleBefore = bundle.getStringArrayList(BundleKeys.RATIONALE_BEFORE).orEmpty().toSet(),
            launchedAt = bundle.getLong(BundleKeys.LAUNCHED_AT),
            id = bundle.getString(BundleKeys.ID) ?: java.util.UUID.randomUUID().toString(),
        )
    }
    }
