# Restricted permissions and Google Play policy

Some permissions work on a device but will get your app **rejected or removed from Google Play** unless you have an approved use case. Usually you also need a declaration form in Play Console.

The library labels each of these permissions with a `PlayPolicy`, so you can check this in code and in review:

```kotlin
Permission.SMS_READ.playPolicy
Permission.SMS_READ.playPolicy.summary
Permission.SMS_READ.playPolicy.url
```

The library cannot get approval for you. It only makes the requirement visible. The sample app shows the policy name under each permission.

## Summary

| `PlayPolicy` | Permissions | Play Console declaration | Policy page |
|---|---|---|---|
| `SMS_CALL_LOG` | `SMS_*`, `MMS_RECEIVE`, `CALL_LOG_*` | Yes, "Sensitive app permissions" form | https://support.google.com/googleplay/android-developer/answer/10208820 |
| `BACKGROUND_LOCATION` | `LOCATION_BACKGROUND` | Yes, plus a video showing the feature | https://support.google.com/googleplay/android-developer/answer/9799150 |
| `PHOTO_VIDEO` | `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_VISUAL` | Yes, for apps that target 33+ | https://support.google.com/googleplay/android-developer/answer/16935362 |
| `ALL_FILES_ACCESS` | `MANAGE_ALL_FILES` | Yes | https://support.google.com/googleplay/android-developer/answer/10467955 |
| `EXACT_ALARM` | `EXACT_ALARM` when you declare `USE_EXACT_ALARM` | Yes, for `USE_EXACT_ALARM` | https://support.google.com/googleplay/android-developer/answer/9888170 |
| `FULL_SCREEN_INTENT` | `FULL_SCREEN_INTENT` | Yes, for apps that target 34+ | https://support.google.com/googleplay/android-developer/answer/13392821 |
| `ACCESSIBILITY` | `accessibilityService(...)` | Yes, plus a prominent disclosure | https://support.google.com/googleplay/android-developer/answer/10964491 |
| `BATTERY_OPTIMIZATION` | `IGNORE_BATTERY_OPTIMIZATIONS` | No form; only allowed for the use cases listed | https://developer.android.com/training/monitoring-device-state/doze-standby#exemption-cases |
| `INSTALL_PACKAGES` | `INSTALL_PACKAGES` | Core functionality only | https://support.google.com/googleplay/android-developer/answer/12085295 |
| `HEALTH` | `BODY_SENSORS_BACKGROUND` (Health Connect on 16+) | Yes, Health apps declaration | https://support.google.com/googleplay/android-developer/answer/12991134 |
| `LOCAL_NETWORK` | `LOCAL_NETWORK` | Covered by the permissions declaration review | https://support.google.com/googleplay/android-developer/answer/16935362 |
| `SENSITIVE_ACCESS` | `USAGE_STATS`, `notificationListener(...)` | Reviewed as sensitive access | https://support.google.com/googleplay/android-developer/answer/9888170 |

Policies change. Always read the live page before you submit.

## What each one requires

**SMS and Call Log.** You may use these only if your app is the default SMS, Phone or Assistant handler, or fits a listed exception (for example, backup and restore, or caller ID and spam blocking). For one-time codes, use the SMS Retriever or SMS User Consent API instead; they need no permission.

**Background location.** You need a feature the user can see that needs location while the app is closed. Before you request it, show a prominent in-app disclosure, then ask with a separate step. The library already uses a separate step; give it the disclosure text with `rationale = PermissionTexts(...)` and `RationalePolicy.ALWAYS`. Play Console asks for a short video of the feature.

**Photos and videos.** Apps that only need photos once in a while, such as for a profile picture or an attachment, must use the system photo picker (`PickVisualMedia`) instead of `READ_MEDIA_IMAGES` and `READ_MEDIA_VIDEO`. Only apps whose core purpose needs broad access, like a gallery or an editor, can keep the permission. For example, an image picker for profile photos should move to the photo picker.

**All files access.** Only for file managers, backup, antivirus, document management and similar. For everything else, use MediaStore or the Storage Access Framework.

**Exact alarms.** `SCHEDULE_EXACT_ALARM` is a user-granted special permission and is allowed. `USE_EXACT_ALARM` is granted automatically but limited to alarm clocks and calendar apps. Declare only one.

**Full-screen intent.** On Android 14+ only calling and alarm apps get it by default. Other apps must ask the user, using `FULL_SCREEN_INTENT`.

**Accessibility services.** Only for apps that help users with disabilities, or one of the listed uses. You need a prominent disclosure and `isAccessibilityTool` where it applies.

**Battery optimization.** `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (the direct dialog) is allowed only for the use cases on the Doze page. Otherwise, use the generic settings list (the library falls back to it) or redesign the work around WorkManager.

**Install packages.** Only for apps whose core function is installing other packages.

**Health.** On Android 16, body sensor permissions are Health Connect permissions. You need the Health apps declaration and a privacy policy activity (see the compatibility matrix).

**Usage access and notification listener.** These are reviewed as sensitive access to user data. Use them only for a core feature, and disclose it.

## Before you submit

1. Search your merged manifest (`app/build/intermediates/merged_manifest`) for every permission above. Libraries can add some of them.
2. Run `Permission.all.filter { it.playPolicy != PlayPolicy.NONE }` against the permissions you declare. Every one that matches needs an answer in Play Console.
3. Show a prominent disclosure in the app before any request for background location, accessibility or other sensitive access.
4. If a feature can work with less access, prefer that (photo picker, approximate location, SMS Retriever).
