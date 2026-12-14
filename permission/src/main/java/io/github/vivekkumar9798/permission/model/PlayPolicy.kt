package io.github.vivekkumar9798.permission.model

import io.github.vivekkumar9798.permission.strings.VRPermissionStrings

public enum class PlayPolicy(public val summary: String, public val policyUrl: String?) {
    NONE(VRPermissionStrings.PolicySummaries.NONE, null),

    SMS_CALL_LOG(VRPermissionStrings.PolicySummaries.SMS_CALL_LOG, VRPermissionStrings.PolicyUrls.SMS_CALL_LOG),

    BACKGROUND_LOCATION(VRPermissionStrings.PolicySummaries.BACKGROUND_LOCATION, VRPermissionStrings.PolicyUrls.BACKGROUND_LOCATION),

    PHOTO_VIDEO(VRPermissionStrings.PolicySummaries.PHOTO_VIDEO, VRPermissionStrings.PolicyUrls.PHOTO_VIDEO),

    ALL_FILES_ACCESS(VRPermissionStrings.PolicySummaries.ALL_FILES_ACCESS, VRPermissionStrings.PolicyUrls.ALL_FILES_ACCESS),

    EXACT_ALARM(VRPermissionStrings.PolicySummaries.EXACT_ALARM, VRPermissionStrings.PolicyUrls.EXACT_ALARM),

    FULL_SCREEN_INTENT(VRPermissionStrings.PolicySummaries.FULL_SCREEN_INTENT, VRPermissionStrings.PolicyUrls.FULL_SCREEN_INTENT),

    ACCESSIBILITY(VRPermissionStrings.PolicySummaries.ACCESSIBILITY, VRPermissionStrings.PolicyUrls.ACCESSIBILITY),

    BATTERY_OPTIMIZATION(VRPermissionStrings.PolicySummaries.BATTERY_OPTIMIZATION, VRPermissionStrings.PolicyUrls.BATTERY_OPTIMIZATION),

    INSTALL_PACKAGES(VRPermissionStrings.PolicySummaries.INSTALL_PACKAGES, VRPermissionStrings.PolicyUrls.INSTALL_PACKAGES),

    HEALTH(VRPermissionStrings.PolicySummaries.HEALTH, VRPermissionStrings.PolicyUrls.HEALTH),

    LOCAL_NETWORK(VRPermissionStrings.PolicySummaries.LOCAL_NETWORK, VRPermissionStrings.PolicyUrls.LOCAL_NETWORK),

    SENSITIVE_ACCESS(VRPermissionStrings.PolicySummaries.SENSITIVE_ACCESS, VRPermissionStrings.PolicyUrls.SENSITIVE_ACCESS),
}
