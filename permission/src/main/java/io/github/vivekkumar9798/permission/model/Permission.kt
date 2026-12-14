package io.github.vivekkumar9798.permission.model

import android.Manifest
import android.content.Context
import io.github.vivekkumar9798.permission.model.ApiLevel.Companion.API_37
import io.github.vivekkumar9798.permission.model.ApiLevel.Companion.BAKLAVA
import io.github.vivekkumar9798.permission.model.ApiLevel.Companion.O
import io.github.vivekkumar9798.permission.model.ApiLevel.Companion.P
import io.github.vivekkumar9798.permission.model.ApiLevel.Companion.Q
import io.github.vivekkumar9798.permission.model.ApiLevel.Companion.S
import io.github.vivekkumar9798.permission.model.ApiLevel.Companion.TIRAMISU
import io.github.vivekkumar9798.permission.model.ApiLevel.Companion.UPSIDE_DOWN_CAKE
import io.github.vivekkumar9798.permission.strings.PermissionIds
import io.github.vivekkumar9798.permission.strings.PermissionLabels
import io.github.vivekkumar9798.permission.strings.VRPermissionStrings

public sealed class Permission(

    public val id: String,

    public val label: String,

    public val playPolicy: PlayPolicy,
) {
    public class Runtime internal constructor(
        id: String,
        label: String,
        playPolicy: PlayPolicy = PlayPolicy.NONE,

        public val isBackground: Boolean = false,

        internal val prerequisiteId: String? = null,
        private val resolver: (ApiLevel) -> Resolution,
    ) : Permission(id, label, playPolicy) {
        public val prerequisite: Runtime? get() = prerequisiteId?.let { fromId(it) as? Runtime }

        public fun resolve(apiLevel: ApiLevel): Resolution = resolver(apiLevel)
    }

    public class Special internal constructor(
        id: String,
        label: String,
        playPolicy: PlayPolicy,

        public val kind: SpecialKind,

        public val component: String? = null,
    ) : Permission(id, label, playPolicy) {
        public val requiredDeclarations: List<String> get() = kind.declarations
    }

    /**
     * The label in the user's language, from the library's string resources.
     * Apps can override any `vrp_label_*` string, or add their own translations.
     * Custom permissions have no resource, so this returns [label].
     */
    public fun label(context: Context): String = PermissionLabels.resFor(this)?.let(context::getString) ?: label

    override fun equals(other: Any?): Boolean = other is Permission && other.id == id
    override fun hashCode(): Int = id.hashCode()
    override fun toString(): String = id

    public data class Resolution(
        val required: List<String>,
        val partial: List<String> = emptyList(),
        val optional: List<String> = emptyList(),
        val limitedReason: LimitedReason? = null,
        val legacyCheck: LegacyCheck? = null,
        val unsupported: Boolean = false,
    ) {
        val all: List<String> get() = (required + partial + optional).distinct()

        public companion object {
            public val NOT_NEEDED: Resolution = Resolution(emptyList())

            public val UNSUPPORTED: Resolution = Resolution(emptyList(), unsupported = true)

            public fun of(vararg permissions: String): Resolution = Resolution(permissions.toList())
        }
    }

    public enum class LegacyCheck {
        NOTIFICATIONS_ENABLED,
    }

    public companion object {
        private val registry = java.util.Collections.synchronizedMap(LinkedHashMap<String, Permission>())

        private fun <T : Permission> register(permission: T): T {
            registry[permission.id] = permission
            return permission
        }

        private fun runtime(
            id: String,
            label: String,
            policy: PlayPolicy = PlayPolicy.NONE,
            background: Boolean = false,
            prerequisite: String? = null,
            resolver: (ApiLevel) -> Resolution,
        ) = register(Runtime(id, label, policy, background, prerequisite, resolver))

        private fun simple(id: String, label: String, manifest: String, policy: PlayPolicy = PlayPolicy.NONE, minSdk: Int = 0) =
            runtime(id, label, policy) { if (it.effective >= minSdk) Resolution.of(manifest) else Resolution.NOT_NEEDED }

        private fun special(kind: SpecialKind, policy: PlayPolicy = kind.defaultPolicy) =
            register(Special(PermissionIds.SPECIAL_PREFIX + kind.name.lowercase(), kind.label, policy, kind))

        public val CAMERA: Runtime = simple(PermissionIds.CAMERA, VRPermissionStrings.Labels.CAMERA, Manifest.permission.CAMERA)

        public val MICROPHONE: Runtime = simple(PermissionIds.MICROPHONE, VRPermissionStrings.Labels.MICROPHONE, Manifest.permission.RECORD_AUDIO)

        public val LOCATION_FINE: Runtime = runtime(PermissionIds.LOCATION_FINE, VRPermissionStrings.Labels.LOCATION_FINE) {
            Resolution(
                required = listOf(Manifest.permission.ACCESS_FINE_LOCATION),
                partial = listOf(Manifest.permission.ACCESS_COARSE_LOCATION),
                limitedReason = LimitedReason.APPROXIMATE_LOCATION,
            )
        }

        public val LOCATION_COARSE: Runtime = simple(PermissionIds.LOCATION_COARSE, VRPermissionStrings.Labels.LOCATION_COARSE, Manifest.permission.ACCESS_COARSE_LOCATION)

        public val LOCATION_BACKGROUND: Runtime = runtime(
            PermissionIds.LOCATION_BACKGROUND, VRPermissionStrings.Labels.LOCATION_BACKGROUND, PlayPolicy.BACKGROUND_LOCATION,
            background = true, prerequisite = PermissionIds.LOCATION_COARSE,
        ) { if (it.atLeast(Q)) Resolution.of(Manifest.permission.ACCESS_BACKGROUND_LOCATION) else Resolution.NOT_NEEDED }

        public val MEDIA_LOCATION: Runtime = simple(PermissionIds.MEDIA_LOCATION, VRPermissionStrings.Labels.MEDIA_LOCATION, Manifest.permission.ACCESS_MEDIA_LOCATION, minSdk = Q)

        public val CONTACTS_READ: Runtime = simple(PermissionIds.CONTACTS_READ, VRPermissionStrings.Labels.CONTACTS_READ, Manifest.permission.READ_CONTACTS)

        public val CONTACTS_WRITE: Runtime = simple(PermissionIds.CONTACTS_WRITE, VRPermissionStrings.Labels.CONTACTS_WRITE, Manifest.permission.WRITE_CONTACTS)

        public val GET_ACCOUNTS: Runtime = simple(PermissionIds.GET_ACCOUNTS, VRPermissionStrings.Labels.GET_ACCOUNTS, Manifest.permission.GET_ACCOUNTS)

        public val CALENDAR_READ: Runtime = simple(PermissionIds.CALENDAR_READ, VRPermissionStrings.Labels.CALENDAR_READ, Manifest.permission.READ_CALENDAR)

        public val CALENDAR_WRITE: Runtime = simple(PermissionIds.CALENDAR_WRITE, VRPermissionStrings.Labels.CALENDAR_WRITE, Manifest.permission.WRITE_CALENDAR)

        public val PHONE_STATE: Runtime = simple(PermissionIds.PHONE_STATE, VRPermissionStrings.Labels.PHONE_STATE, Manifest.permission.READ_PHONE_STATE)

        public val PHONE_NUMBERS: Runtime = runtime(PermissionIds.PHONE_NUMBERS, VRPermissionStrings.Labels.PHONE_NUMBERS) {
            Resolution.of(if (it.atLeast(O)) Manifest.permission.READ_PHONE_NUMBERS else Manifest.permission.READ_PHONE_STATE)
        }

        public val CALL_PHONE: Runtime = simple(PermissionIds.CALL_PHONE, VRPermissionStrings.Labels.CALL_PHONE, Manifest.permission.CALL_PHONE)

        public val ANSWER_PHONE_CALLS: Runtime = runtime(PermissionIds.ANSWER_PHONE_CALLS, VRPermissionStrings.Labels.ANSWER_PHONE_CALLS) {
            if (it.atLeast(O)) Resolution.of(Manifest.permission.ANSWER_PHONE_CALLS) else Resolution.UNSUPPORTED
        }

        public val CALL_LOG_READ: Runtime = simple(PermissionIds.CALL_LOG_READ, VRPermissionStrings.Labels.CALL_LOG_READ, Manifest.permission.READ_CALL_LOG, PlayPolicy.SMS_CALL_LOG)

        public val CALL_LOG_WRITE: Runtime = simple(PermissionIds.CALL_LOG_WRITE, VRPermissionStrings.Labels.CALL_LOG_WRITE, Manifest.permission.WRITE_CALL_LOG, PlayPolicy.SMS_CALL_LOG)

        public val SMS_SEND: Runtime = simple(PermissionIds.SMS_SEND, VRPermissionStrings.Labels.SMS_SEND, Manifest.permission.SEND_SMS, PlayPolicy.SMS_CALL_LOG)

        public val SMS_READ: Runtime = simple(PermissionIds.SMS_READ, VRPermissionStrings.Labels.SMS_READ, Manifest.permission.READ_SMS, PlayPolicy.SMS_CALL_LOG)

        public val SMS_RECEIVE: Runtime = simple(PermissionIds.SMS_RECEIVE, VRPermissionStrings.Labels.SMS_RECEIVE, Manifest.permission.RECEIVE_SMS, PlayPolicy.SMS_CALL_LOG)

        public val MMS_RECEIVE: Runtime = simple(PermissionIds.MMS_RECEIVE, VRPermissionStrings.Labels.MMS_RECEIVE, Manifest.permission.RECEIVE_MMS, PlayPolicy.SMS_CALL_LOG)

        public val READ_MEDIA_IMAGES: Runtime = runtime(PermissionIds.READ_MEDIA_IMAGES, VRPermissionStrings.Labels.READ_MEDIA_IMAGES, PlayPolicy.PHOTO_VIDEO) {
            media(it, Manifest.permission.READ_MEDIA_IMAGES)
        }

        public val READ_MEDIA_VIDEO: Runtime = runtime(PermissionIds.READ_MEDIA_VIDEO, VRPermissionStrings.Labels.READ_MEDIA_VIDEO, PlayPolicy.PHOTO_VIDEO) {
            media(it, Manifest.permission.READ_MEDIA_VIDEO)
        }

        public val READ_MEDIA_VISUAL: Runtime = runtime(PermissionIds.READ_MEDIA_VISUAL, VRPermissionStrings.Labels.READ_MEDIA_VISUAL, PlayPolicy.PHOTO_VIDEO) {
            media(it, Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        }

        public val READ_MEDIA_AUDIO: Runtime = runtime(PermissionIds.READ_MEDIA_AUDIO, VRPermissionStrings.Labels.READ_MEDIA_AUDIO) {
            if (it.atLeast(TIRAMISU)) Resolution.of(Manifest.permission.READ_MEDIA_AUDIO)
            else Resolution.of(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

        public val STORAGE_READ: Runtime = runtime(PermissionIds.STORAGE_READ, VRPermissionStrings.Labels.STORAGE_READ) {
            if (it.atLeast(TIRAMISU)) {
                media(it, Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
                    .let { r -> r.copy(required = r.required + Manifest.permission.READ_MEDIA_AUDIO) }
            } else {
                Resolution.of(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }

        public val STORAGE_WRITE: Runtime = runtime(PermissionIds.STORAGE_WRITE, VRPermissionStrings.Labels.STORAGE_WRITE) {
            if (it.effective <= P) Resolution.of(Manifest.permission.WRITE_EXTERNAL_STORAGE) else Resolution.NOT_NEEDED
        }

        public val NOTIFICATIONS: Runtime = runtime(PermissionIds.NOTIFICATIONS, VRPermissionStrings.Labels.NOTIFICATIONS) {
            if (it.atLeast(TIRAMISU)) Resolution.of(Manifest.permission.POST_NOTIFICATIONS)
            else Resolution(emptyList(), legacyCheck = LegacyCheck.NOTIFICATIONS_ENABLED)
        }

        public val BLUETOOTH_SCAN: Runtime = runtime(PermissionIds.BLUETOOTH_SCAN, VRPermissionStrings.Labels.BLUETOOTH_SCAN) {
            Resolution.of(if (it.atLeast(S)) Manifest.permission.BLUETOOTH_SCAN else Manifest.permission.ACCESS_FINE_LOCATION)
        }

        public val BLUETOOTH_CONNECT: Runtime = simple(PermissionIds.BLUETOOTH_CONNECT, VRPermissionStrings.Labels.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_CONNECT, minSdk = S)

        public val BLUETOOTH_ADVERTISE: Runtime = simple(PermissionIds.BLUETOOTH_ADVERTISE, VRPermissionStrings.Labels.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_ADVERTISE, minSdk = S)

        public val NEARBY_WIFI_DEVICES: Runtime = runtime(PermissionIds.NEARBY_WIFI_DEVICES, VRPermissionStrings.Labels.NEARBY_WIFI_DEVICES) {
            Resolution.of(if (it.atLeast(TIRAMISU)) Manifest.permission.NEARBY_WIFI_DEVICES else Manifest.permission.ACCESS_FINE_LOCATION)
        }

        public val UWB_RANGING: Runtime = runtime(PermissionIds.UWB_RANGING, VRPermissionStrings.Labels.UWB_RANGING) {
            if (it.atLeast(S)) Resolution.of(Manifest.permission.UWB_RANGING) else Resolution.UNSUPPORTED
        }

        public val RANGING: Runtime = runtime(PermissionIds.RANGING, VRPermissionStrings.Labels.RANGING) {
            if (it.atLeast(BAKLAVA)) Resolution.of(Manifest.permission.RANGING) else Resolution.UNSUPPORTED
        }

        public val LOCAL_NETWORK: Runtime = runtime(PermissionIds.LOCAL_NETWORK, VRPermissionStrings.Labels.LOCAL_NETWORK, PlayPolicy.LOCAL_NETWORK) {
            if (it.atLeast(API_37)) Resolution.of(Manifest.permission.ACCESS_LOCAL_NETWORK) else Resolution.NOT_NEEDED
        }

        public val ACTIVITY_RECOGNITION: Runtime = simple(PermissionIds.ACTIVITY_RECOGNITION, VRPermissionStrings.Labels.ACTIVITY_RECOGNITION, Manifest.permission.ACTIVITY_RECOGNITION, minSdk = Q)

        public val BODY_SENSORS: Runtime = runtime(PermissionIds.BODY_SENSORS, VRPermissionStrings.Labels.BODY_SENSORS) {
            if (it.atLeast(BAKLAVA)) Resolution.of(HEALTH_READ_HEART_RATE) else Resolution.of(Manifest.permission.BODY_SENSORS)
        }

        public val BODY_SENSORS_BACKGROUND: Runtime = runtime(
            PermissionIds.BODY_SENSORS_BACKGROUND, VRPermissionStrings.Labels.BODY_SENSORS_BACKGROUND, PlayPolicy.HEALTH,
            background = true, prerequisite = PermissionIds.BODY_SENSORS,
        ) {
            when {
                it.atLeast(BAKLAVA) -> Resolution.of(HEALTH_READ_IN_BACKGROUND)
                it.atLeast(TIRAMISU) -> Resolution.of(Manifest.permission.BODY_SENSORS_BACKGROUND)
                else -> Resolution.NOT_NEEDED
            }
        }

        public val OVERLAY: Special = special(SpecialKind.OVERLAY)

        public val WRITE_SETTINGS: Special = special(SpecialKind.WRITE_SETTINGS)

        public val EXACT_ALARM: Special = special(SpecialKind.EXACT_ALARM)

        public val IGNORE_BATTERY_OPTIMIZATIONS: Special = special(SpecialKind.IGNORE_BATTERY_OPTIMIZATIONS)

        public val FULL_SCREEN_INTENT: Special = special(SpecialKind.FULL_SCREEN_INTENT)

        public val MANAGE_ALL_FILES: Special = special(SpecialKind.MANAGE_ALL_FILES)

        public val INSTALL_PACKAGES: Special = special(SpecialKind.INSTALL_PACKAGES)

        public val USAGE_STATS: Special = special(SpecialKind.USAGE_STATS)

        public val NOTIFICATION_POLICY: Special = special(SpecialKind.NOTIFICATION_POLICY)

        @JvmStatic
        public fun accessibilityService(component: String? = null): Special = special(SpecialKind.ACCESSIBILITY_SERVICE, component)

        @JvmStatic
        public fun notificationListener(component: String? = null): Special = special(SpecialKind.NOTIFICATION_LISTENER, component)

        private fun special(kind: SpecialKind, component: String?): Special {
            if (component != null) require(isValidComponent(component)) { VRPermissionStrings.Messages.invalidComponent(component) }
            val id = PermissionIds.SPECIAL_PREFIX + kind.name.lowercase() + (component?.let { ":$it" } ?: "")
            return registry[id] as? Special ?: register(Special(id, kind.label, kind.defaultPolicy, kind, component))
        }

        public val GROUP_BLUETOOTH: List<Permission> = listOf(BLUETOOTH_SCAN, BLUETOOTH_CONNECT, BLUETOOTH_ADVERTISE)

        public val GROUP_NEARBY_DEVICES: List<Permission> = GROUP_BLUETOOTH + listOf(NEARBY_WIFI_DEVICES, UWB_RANGING)

        public val GROUP_CAMERA_AND_MIC: List<Permission> = listOf(CAMERA, MICROPHONE)

        public val GROUP_CONTACTS: List<Permission> = listOf(CONTACTS_READ, CONTACTS_WRITE)

        public val GROUP_CALENDAR: List<Permission> = listOf(CALENDAR_READ, CALENDAR_WRITE)

        @JvmStatic
        public val all: List<Permission> get() = synchronized(registry) { registry.values.filter { it !is Special || it.component == null } }

        internal fun isValidComponent(component: String): Boolean {
            val parts = component.split('/')
            return parts.size == 2 && parts.all { it.isNotBlank() && it.none(Char::isWhitespace) }
        }

        @JvmStatic
        public fun runtime(manifestPermission: String): Runtime {
            require(manifestPermission.isNotBlank()) { VRPermissionStrings.Messages.BLANK_MANIFEST_PERMISSION }
            when (val known = manifestAliases[manifestPermission]) {
                is Runtime -> return known
                is Special -> throw IllegalArgumentException(
                    VRPermissionStrings.Messages.specialNotRuntime(manifestPermission, known.kind.name),
                )
                null -> Unit
            }
            val id = PermissionIds.CUSTOM_PREFIX + manifestPermission
            return registry[id] as? Runtime ?: runtime(id, manifestPermission) { Resolution.of(manifestPermission) }
        }

        @JvmStatic
        public fun fromManifest(manifestPermission: String): Permission = manifestAliases[manifestPermission] ?: runtime(manifestPermission)

        @JvmStatic
        public fun fromId(id: String): Permission? {
            registry[id]?.let { return it }
            return when {
                id.startsWith(PermissionIds.CUSTOM_PREFIX) -> {
                    val manifest = id.removePrefix(PermissionIds.CUSTOM_PREFIX)
                    if (manifest.isBlank() || manifestAliases[manifest] is Special) null else runtime(manifest)
                }
                id.startsWith(PermissionIds.SPECIAL_PREFIX) -> {
                    val parts = id.removePrefix(PermissionIds.SPECIAL_PREFIX).split(PermissionIds.SEPARATOR, limit = 2)
                    val kind = SpecialKind.entries.firstOrNull { it.name.lowercase() == parts[0] } ?: return null
                    val component = parts.getOrNull(1)
                    if (component != null && !isValidComponent(component)) return null
                    special(kind, component)
                }
                else -> null
            }
        }

        private val manifestAliases: Map<String, Permission> by lazy {
            mapOf(
                Manifest.permission.CAMERA to CAMERA,
                Manifest.permission.RECORD_AUDIO to MICROPHONE,
                Manifest.permission.ACCESS_FINE_LOCATION to LOCATION_FINE,
                Manifest.permission.ACCESS_COARSE_LOCATION to LOCATION_COARSE,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION to LOCATION_BACKGROUND,
                Manifest.permission.ACCESS_MEDIA_LOCATION to MEDIA_LOCATION,
                Manifest.permission.READ_CONTACTS to CONTACTS_READ,
                Manifest.permission.WRITE_CONTACTS to CONTACTS_WRITE,
                Manifest.permission.GET_ACCOUNTS to GET_ACCOUNTS,
                Manifest.permission.READ_CALENDAR to CALENDAR_READ,
                Manifest.permission.WRITE_CALENDAR to CALENDAR_WRITE,
                Manifest.permission.READ_PHONE_STATE to PHONE_STATE,
                Manifest.permission.READ_PHONE_NUMBERS to PHONE_NUMBERS,
                Manifest.permission.CALL_PHONE to CALL_PHONE,
                Manifest.permission.ANSWER_PHONE_CALLS to ANSWER_PHONE_CALLS,
                Manifest.permission.READ_CALL_LOG to CALL_LOG_READ,
                Manifest.permission.WRITE_CALL_LOG to CALL_LOG_WRITE,
                Manifest.permission.SEND_SMS to SMS_SEND,
                Manifest.permission.READ_SMS to SMS_READ,
                Manifest.permission.RECEIVE_SMS to SMS_RECEIVE,
                Manifest.permission.RECEIVE_MMS to MMS_RECEIVE,
                Manifest.permission.READ_MEDIA_IMAGES to READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO to READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO to READ_MEDIA_AUDIO,
                Manifest.permission.READ_EXTERNAL_STORAGE to STORAGE_READ,
                Manifest.permission.WRITE_EXTERNAL_STORAGE to STORAGE_WRITE,
                Manifest.permission.POST_NOTIFICATIONS to NOTIFICATIONS,
                Manifest.permission.BLUETOOTH_SCAN to BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT to BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE to BLUETOOTH_ADVERTISE,
                Manifest.permission.NEARBY_WIFI_DEVICES to NEARBY_WIFI_DEVICES,
                Manifest.permission.UWB_RANGING to UWB_RANGING,
                Manifest.permission.RANGING to RANGING,
                Manifest.permission.ACCESS_LOCAL_NETWORK to LOCAL_NETWORK,
                Manifest.permission.ACTIVITY_RECOGNITION to ACTIVITY_RECOGNITION,
                Manifest.permission.BODY_SENSORS to BODY_SENSORS,
                Manifest.permission.BODY_SENSORS_BACKGROUND to BODY_SENSORS_BACKGROUND,
                Manifest.permission.SYSTEM_ALERT_WINDOW to OVERLAY,
                Manifest.permission.WRITE_SETTINGS to WRITE_SETTINGS,
                Manifest.permission.SCHEDULE_EXACT_ALARM to EXACT_ALARM,
                Manifest.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS to IGNORE_BATTERY_OPTIMIZATIONS,
                Manifest.permission.USE_FULL_SCREEN_INTENT to FULL_SCREEN_INTENT,
                Manifest.permission.MANAGE_EXTERNAL_STORAGE to MANAGE_ALL_FILES,
                Manifest.permission.REQUEST_INSTALL_PACKAGES to INSTALL_PACKAGES,
                Manifest.permission.PACKAGE_USAGE_STATS to USAGE_STATS,
                Manifest.permission.ACCESS_NOTIFICATION_POLICY to NOTIFICATION_POLICY,
            )
        }

        public const val HEALTH_READ_HEART_RATE: String = "android.permission.health.READ_HEART_RATE"

        public const val HEALTH_READ_IN_BACKGROUND: String = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"

        private fun media(level: ApiLevel, vararg granular: String): Resolution = when {
            level.atLeast(UPSIDE_DOWN_CAKE) -> Resolution(
                required = granular.toList(),
                partial = listOf(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED),
                limitedReason = LimitedReason.SELECTED_MEDIA,
            )
            level.atLeast(TIRAMISU) -> Resolution(granular.toList())
            else -> Resolution.of(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }
}

public enum class SpecialKind(internal val label: String, internal val declarations: List<String>, internal val defaultPolicy: PlayPolicy) {
    OVERLAY(VRPermissionStrings.Labels.OVERLAY, listOf(Manifest.permission.SYSTEM_ALERT_WINDOW), PlayPolicy.NONE),
    WRITE_SETTINGS(VRPermissionStrings.Labels.WRITE_SETTINGS, listOf(Manifest.permission.WRITE_SETTINGS), PlayPolicy.NONE),
    EXACT_ALARM(VRPermissionStrings.Labels.EXACT_ALARM,
        listOf(Manifest.permission.SCHEDULE_EXACT_ALARM, Manifest.permission.USE_EXACT_ALARM),
        PlayPolicy.EXACT_ALARM,
    ),

    IGNORE_BATTERY_OPTIMIZATIONS(VRPermissionStrings.Labels.IGNORE_BATTERY_OPTIMIZATIONS, emptyList(), PlayPolicy.BATTERY_OPTIMIZATION),
    FULL_SCREEN_INTENT(VRPermissionStrings.Labels.FULL_SCREEN_INTENT, listOf(Manifest.permission.USE_FULL_SCREEN_INTENT), PlayPolicy.FULL_SCREEN_INTENT),
    MANAGE_ALL_FILES(VRPermissionStrings.Labels.MANAGE_ALL_FILES, listOf(Manifest.permission.MANAGE_EXTERNAL_STORAGE), PlayPolicy.ALL_FILES_ACCESS),
    INSTALL_PACKAGES(VRPermissionStrings.Labels.INSTALL_PACKAGES, listOf(Manifest.permission.REQUEST_INSTALL_PACKAGES), PlayPolicy.INSTALL_PACKAGES),
    USAGE_STATS(VRPermissionStrings.Labels.USAGE_STATS, listOf(Manifest.permission.PACKAGE_USAGE_STATS), PlayPolicy.SENSITIVE_ACCESS),
    NOTIFICATION_POLICY(VRPermissionStrings.Labels.NOTIFICATION_POLICY, listOf(Manifest.permission.ACCESS_NOTIFICATION_POLICY), PlayPolicy.NONE),
    NOTIFICATION_LISTENER(VRPermissionStrings.Labels.NOTIFICATION_LISTENER, emptyList(), PlayPolicy.SENSITIVE_ACCESS),
    ACCESSIBILITY_SERVICE(VRPermissionStrings.Labels.ACCESSIBILITY_SERVICE, emptyList(), PlayPolicy.ACCESSIBILITY),
}

public enum class LimitedReason {
    SELECTED_MEDIA,

    APPROXIMATE_LOCATION,
}
