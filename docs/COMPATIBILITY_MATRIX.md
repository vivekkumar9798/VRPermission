# Compatibility matrix

Each `Permission` resolves to manifest permissions based on the **effective API level**: the lower of the device's API level and your app's `targetSdk`. For example, on an Android 14 device with target 32, the media permissions resolve as on Android 12.

Legend:

- **none**: no permission is needed on that version; the status is always `Granted`.
- **n/a**: the feature does not exist on that version; the status is `Unavailable(NOT_SUPPORTED)`.

## Runtime permissions

| Permission | 24 to 28 (7 to 9) | 29 to 30 (10, 11) | 31 to 32 (12) | 33 (13) | 34 to 35 (14, 15) | 36 (16) | 37 (17) |
|---|---|---|---|---|---|---|---|
| `CAMERA` | CAMERA | same | same | same | same | same | same |
| `MICROPHONE` | RECORD_AUDIO | same | same | same | same | same | same |
| `LOCATION_FINE` | ACCESS_FINE_LOCATION (coarse only gives `Limited`) | same | same | same | same | same | same |
| `LOCATION_COARSE` | ACCESS_COARSE_LOCATION | same | same | same | same | same | same |
| `LOCATION_BACKGROUND` | none | ACCESS_BACKGROUND_LOCATION, second step | same | same | same | same | same |
| `MEDIA_LOCATION` | n/a | ACCESS_MEDIA_LOCATION | same | same | same | same | same |
| `READ_MEDIA_IMAGES` / `VIDEO` / `VISUAL` | READ_EXTERNAL_STORAGE | same | same | READ_MEDIA_IMAGES / VIDEO | plus READ_MEDIA_VISUAL_USER_SELECTED (selected only gives `Limited`) | same | same |
| `READ_MEDIA_AUDIO` | READ_EXTERNAL_STORAGE | same | same | READ_MEDIA_AUDIO | same | same | same |
| `STORAGE_READ` | READ_EXTERNAL_STORAGE | same | same | all three READ_MEDIA_* | same, with `Limited` | same | same |
| `STORAGE_WRITE` | WRITE_EXTERNAL_STORAGE | none | none | none | none | none | none |
| `NOTIFICATIONS` | none (reports `SettingsRequired` if the user turned notifications off) | same | same | POST_NOTIFICATIONS | same | same | same |
| `BLUETOOTH_SCAN` | ACCESS_FINE_LOCATION | same | BLUETOOTH_SCAN | same | same | same | same |
| `BLUETOOTH_CONNECT` / `ADVERTISE` | none | none | BLUETOOTH_CONNECT / ADVERTISE | same | same | same | same |
| `NEARBY_WIFI_DEVICES` | ACCESS_FINE_LOCATION | same | same | NEARBY_WIFI_DEVICES | same | same | same |
| `UWB_RANGING` | n/a | n/a | UWB_RANGING | same | same | same | same |
| `RANGING` | n/a | n/a | n/a | n/a | n/a | RANGING | same |
| `LOCAL_NETWORK` | none | none | none | none | none | none | ACCESS_LOCAL_NETWORK |
| `ACTIVITY_RECOGNITION` | none | ACTIVITY_RECOGNITION | same | same | same | same | same |
| `BODY_SENSORS` | BODY_SENSORS | same | same | same | same | health.READ_HEART_RATE | same |
| `BODY_SENSORS_BACKGROUND` | none | none | none | BODY_SENSORS_BACKGROUND, second step | same | health.READ_HEALTH_DATA_IN_BACKGROUND | same |
| `PHONE_NUMBERS` | READ_PHONE_STATE (API 24 to 25), READ_PHONE_NUMBERS (26+) | same | same | same | same | same | same |
| `ANSWER_PHONE_CALLS` | n/a (24 to 25), ANSWER_PHONE_CALLS (26+) | same | same | same | same | same | same |
| Contacts, calendar, phone state, call phone, call log, SMS, MMS, accounts | the matching manifest permission | same | same | same | same | same | same |

Notes:

- **Android 14 selected photos.** When the user picks "Select photos", only `READ_MEDIA_VISUAL_USER_SELECTED` is granted. The status is `Limited(SELECTED_MEDIA)`, which counts as `isUsable`. Requesting again shows the photo picker again, so the user can change the selection.
- **Approximate location.** On Android 12+ the user can grant approximate location only, even when you ask for precise. `LOCATION_FINE` then reports `Limited(APPROXIMATE_LOCATION)`.
- **Background location.** On Android 11+ this is granted on the Settings page ("Allow all the time"). Android opens that page itself when you request the permission. The library always asks for it in a separate step after foreground location, as Android requires.
- **Android 16 health permissions.** On Android 16, `BODY_SENSORS` is replaced by the Health Connect permission `android.permission.health.READ_HEART_RATE`, which shows the Health Connect screen. Declare the health permission in your manifest. Also add an activity for `android.intent.action.VIEW_PERMISSION_USAGE` with category `android.intent.category.HEALTH_PERMISSIONS`, which shows your privacy policy; the sample app does both. Tested on an Android 16 device.
- **Android 17 local network.** Apps that target 37 need `ACCESS_LOCAL_NETWORK`, in the Nearby devices group, to reach devices on the local network. With a lower target, `LOCAL_NETWORK` reports `Granted`.

## Settings-based permissions

| Permission | Before its version | From | Settings screen |
|---|---|---|---|
| `OVERLAY` | | 23 | ACTION_MANAGE_OVERLAY_PERMISSION for the package |
| `WRITE_SETTINGS` | | 23 | ACTION_MANAGE_WRITE_SETTINGS for the package |
| `EXACT_ALARM` | `Granted` on API 24 to 30 | 31 | ACTION_REQUEST_SCHEDULE_EXACT_ALARM. Granted automatically if you declare USE_EXACT_ALARM (Play restricted) |
| `IGNORE_BATTERY_OPTIMIZATIONS` | | 23 | ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS (needs the REQUEST_IGNORE_BATTERY_OPTIMIZATIONS permission), otherwise the battery optimization list |
| `FULL_SCREEN_INTENT` | `Granted` on API 24 to 33 | 34 | ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT |
| `MANAGE_ALL_FILES` | n/a before 30 | 30 | ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION |
| `INSTALL_PACKAGES` | | 26 | ACTION_MANAGE_UNKNOWN_APP_SOURCES |
| `USAGE_STATS` | | 21 | ACTION_USAGE_ACCESS_SETTINGS |
| `NOTIFICATION_POLICY` | | 23 | ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS |
| `notificationListener(component)` | | 18 | The detail screen for that listener on 30+, otherwise the list |
| `accessibilityService(component)` | | 4 | ACTION_ACCESSIBILITY_SETTINGS |

Every Settings screen has a fallback chain that ends at the app details screen, because some OEM builds remove certain screens. The instrumented test `specialPermissionStatusAndSettingsScreensExist` checks that the main screens resolve on a real device.

## Foreground service types (Android 14+)

`ForegroundServicePermissions.requirementFor(type)` returns, for each FGS type:

- the `FOREGROUND_SERVICE_*` manifest permission it needs;
- the runtime permissions it needs (for example, `location` needs a location permission and `camera` needs `CAMERA`).

`canStart(context, type)` is true only when both are satisfied, so `startForeground` will not throw.

## Tested on

| Device | Android | API | Result |
|---|---|---|---|
| Realme RMX3943 | 16 | 36 | Sample flows checked by hand; 10 of 10 instrumented tests pass |
| Robolectric | 15 | 35 | Unit tests |

The logic for other versions is covered by JVM tests that run `ApiLevel` from 24 to 37 through the catalog.
