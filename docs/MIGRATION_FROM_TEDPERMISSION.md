# Migrating from TedPermission

This guide moves an app from TedPermission (`com.gun0912.tedpermission`) and hand-written `ActivityCompat.requestPermissions` code to VRPermission. You can migrate one screen at a time, because the two libraries do not conflict.

## 1. Dependencies and manifest

```kotlin
implementation("com.github.vivekkumar9798.VRPermission:VRPermission:1.0.1")
implementation("com.github.vivekkumar9798.VRPermission:VRPermission-ui:1.0.1")
```

When you remove the TedPermission module, check your app manifest. TedPermission's own manifest added these entries to every app that used it:

```xml
<uses-permission android:name="android.permission.CAMERA" />
<uses-feature android:name="android.hardware.camera" />
<uses-feature android:name="android.hardware.camera.front" />
```

- If the app uses the camera, declare `CAMERA` in the app manifest yourself.
- Add the features with `android:required="false"`, unless the app truly cannot run without a front camera. The old required features hid the app on Play for devices without a front camera.
- VRPermission declares nothing.

## 2. Builder calls (minimal change)

The builder keeps TedPermission's method names. Most calls only need the entry point changed:

```kotlin
TedPermission.with(this)
    .setPermissionListener(listener)
    .setRationaleMessage(R.string.camera_rationale)
    .setDeniedMessage(R.string.permission_denied)
    .setGotoSettingButtonText(R.string.settings)
    .setPermissions(Manifest.permission.CAMERA, Manifest.permission.READ_EXTERNAL_STORAGE)
    .check()
```

becomes

```kotlin
VRPermission.with(this)
    .setPermissionListener(listener)
    .setRationaleMessage(R.string.camera_rationale)
    .setDeniedMessage(R.string.permission_denied)
    .setGotoSettingButtonText(R.string.settings)
    .setPermissions(Permission.CAMERA, Permission.READ_MEDIA_IMAGES)
    .check()
```

Differences to know:

| TedPermission | VRPermission | Notes |
|---|---|---|
| `TedPermission.with(context)` | `VRPermission.with(activity)` or `with(fragment)` | `with(context)` also works if the context is a `FragmentActivity`; otherwise it throws |
| `PermissionListener.onPermissionDenied(ArrayList<String>)` | `onPermissionDenied(List<Permission>)` | Use `it.label` for display. For the manifest strings, use `VRPermission.manifestPermissions(context, it)` |
| `setPermissions(String...)` | same, or `setPermissions(Permission...)` | Manifest strings still work. Prefer `Permission` constants, because they map to the right permission on each Android version |
| `setScreenOrientation` | kept, does nothing | There is no extra Activity any more, so the prompt uses your screen's orientation |
| Rationale shown whenever a message is set | same (`RationalePolicy.ALWAYS`) | Call `setRationalePolicy(RationalePolicy.WHEN_SYSTEM_SUGGESTS)` to follow Android's guidance instead |
| Denied dialog with "Settings" | same | The dialog now opens app settings and re-checks the status when the user comes back |
| `SYSTEM_ALERT_WINDOW` in `setPermissions` | still works | It runs through the Settings-based flow (`Permission.OVERLAY`) |
| Listener lost if the Activity is recreated | `setTag("x")` plus `setResultListener` | See below |

A coroutine version is also available: `val result = VRPermission.with(this).setPermissions(...).await()`.

## 3. Static helpers

| Before | After |
|---|---|
| `TedPermissionBase.isGranted(ctx, CAMERA)` | `VRPermission.checkPermission(ctx, Permission.CAMERA)` |
| `TedPermissionBase.isDenied(ctx, CAMERA)` | `!VRPermission.checkPermission(ctx, Permission.CAMERA)` |
| `TedPermissionBase.getDeniedPermissions(ctx, ...)` | `VRPermission.getDeniedPermissions(ctx, listOf(...))` |
| `TedPermissionBase.canRequestPermission(activity, ...)` | `VRPermission.getPermissionStatus(ctx, p).canRequest` |
| `TedPermissionBase.getSettingIntent(ctx)` | `VRPermission.appSettingsIntent(ctx)` or `VRPermission.openAppSettings(ctx)` |
| `TedPermissionBase.startSettingActivityForResult(...)` | `permissionManager().openAppSettings()`. Statuses refresh on resume |

## 4. Hand-written requests

### Location

Before:

```kotlin
if (!MyPermissionHelper.isAccessFineLocationGranted(this)) {
    ActivityCompat.requestPermissions(this, arrayOf(ACCESS_FINE_LOCATION), REQ_LOCATION)
} else if (!MyPermissionHelper.isLocationEnabled(this)) {
    MyPermissionHelper.showGPSNotEnabledDialog(this)
}
override fun onRequestPermissionsResult(...) { ... }
```

After:

```kotlin
lifecycleScope.launch {
    val result = permissionManager().awaitPermission(Permission.LOCATION_FINE, PermissionOptions.WITH_DEFAULT_PROMPTS)
    when {
        !result.allUsable -> return@launch
        !LocationServices.isEnabled(this@MyActivity) ->
            LocationServices.showEnableDialog(this@MyActivity, "Enable GPS", "Location is required.", "Enable", "Cancel")
        else -> startLocationUpdates()
    }
}
```

The `onRequestPermissionsResult` override and the request code can be deleted. If the user grants only approximate location, `result.allUsable` is true and `result[Permission.LOCATION_FINE]` is `Limited(APPROXIMATE_LOCATION)`.

### Image picking

Before:

```kotlin
val permission = if (Build.VERSION.SDK_INT >= 33) READ_MEDIA_IMAGES else READ_EXTERNAL_STORAGE
ActivityCompat.requestPermissions(this, arrayOf(permission), REQ_GALLERY)
```

After:

```kotlin
permissionManager().requestPermission(Permission.READ_MEDIA_IMAGES) { if (it.allUsable) openGallery() }
```

Better still: if the screen only picks a profile or listing photo, use the system photo picker (`ActivityResultContracts.PickVisualMedia`) and remove the permission altogether. Google Play now requires this for apps that only need photos occasionally; see [PLAY_POLICY.md](PLAY_POLICY.md).

### Notifications

Before:

```kotlin
if (Build.VERSION.SDK_INT >= 33) ActivityCompat.requestPermissions(this, arrayOf(POST_NOTIFICATIONS), REQ_NOTIF)
```

After:

```kotlin
permissionManager().requestPermission(Permission.NOTIFICATIONS) { continueStartup() }
```

On Android 12 and below this needs no dialog. It reports `SettingsRequired` if the user has turned notifications off for the app.

### "Open settings after permanent denial"

The hand-written checks of `shouldShowRequestPermissionRationale` can go. Pass `permanentlyDenied = PermissionTexts()` (or your own texts) in `PermissionOptions`, and the library shows the "Allow in Settings" prompt only when the system will no longer ask.

## 5. Recreation and process death

TedPermission kept listeners in a static stack, so a rotation or process death while its dialog was open lost the callback. With VRPermission, the request continues after recreation. The result goes to the new Activity's result listener:

```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    permissionManager().setResultListener { result ->
        if (result.tag == "upload_photo" && result.allUsable) openGallery()
    }
}

VRPermission.with(this).setTag("upload_photo").setPermissions(Permission.READ_MEDIA_IMAGES).setPermissionListener(listener).check()
```

## 6. Checklist for each screen

1. Replace `TedPermission.with` with `VRPermission.with`, or move to `permissionManager()`.
2. Delete `onRequestPermissionsResult`, `onActivityResult` for the settings screen, and the request codes.
3. Replace `Build.VERSION` branching with `Permission` constants.
4. Add `setResultListener` where a lost result would matter (uploads, payments, calls).
5. Check the manifest: declare what you request, and use `required="false"` on hardware features.
6. Before release, check the Play policy for any restricted permission.
