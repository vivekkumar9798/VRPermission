<p align="center"><img src="docs/logo.png" width="96" alt="VRPermission logo" /></p>

<h1 align="center">VRPermission</h1>

A Kotlin-first Android permission library. One API covers runtime permissions, Settings-based ("special") permissions, background permissions and restricted permissions, from Android 7 (API 24) to Android 17 (API 37). You can use it with callbacks, coroutines, Flow, Jetpack Compose, or XML Activities and Fragments.

It started as a modern replacement for TedPermission, and it has no app-specific code, so any Android team can use it.

| Module | Artifact | What it adds |
|---|---|---|
| `permission` | `VRPermission` | The core: status model, request flows, Settings flows, coroutines, Flow, a default AlertDialog UI |
| `permission-ui` | `VRPermission-ui` | Animated Material 3 prompts: dialog, bottom sheet, full screen |
| `permission-compose` | `VRPermission-compose` | Compose state holders and animated Compose prompts |

## See it in action

All clips and screenshots are from the sample app in this repo, running on Android 16.

| Sample app | Rationale, then denied | Blocked, then Settings |
|:---:|:---:|:---:|
| <img src="docs/screenshots/main_screen.png" width="240" /> | <img src="docs/gifs/runtime_flow.gif" width="240" /> | <img src="docs/gifs/permanent_denial.gif" width="240" /> |
| Pick a prompt style: alert, dialog, bottom sheet or full screen. | A bottom sheet explains why, the system dialog asks, and a denied prompt offers to try again. | A second denial is detected as permanent, and the prompt opens the app's Settings page. Statuses refresh when you come back. |

| Jetpack Compose | Fragment with coroutines | Full-screen denied page | Settings-based permission |
|:---:|:---:|:---:|:---:|
| <img src="docs/gifs/compose_demo.gif" width="180" /> | <img src="docs/screenshots/fragment_demo.png" width="180" /> | <img src="docs/gifs/full_screen_denied.gif" width="180" /> | <img src="docs/gifs/special_permission.gif" width="180" /> |
| `rememberPermissionState` and `rememberMultiplePermissionsState`, with animated status. | `awaitPermission` from a Fragment, shown in a bottom sheet. | The full-screen UI from `permission-ui`. | Overlay access with your own Compose prompt. |

## Install

```kotlin
repositories { maven("https://jitpack.io") }

dependencies {
    implementation("com.github.vivekkumar9798.VRPermission:VRPermission:1.0.3")
    implementation("com.github.vivekkumar9798.VRPermission:VRPermission-ui:1.0.3")
    implementation("com.github.vivekkumar9798.VRPermission:VRPermission-compose:1.0.3")
}
```

You only need the core module. Add `-ui` for the Material prompts and `-compose` for Compose. The `-ui` prompts are laid out with ConstraintLayout, so `-ui` brings in `androidx.constraintlayout` 2.1.4 or newer.

## Package layout

| Package | Contents |
|---|---|
| `io.github.vivekkumar9798.permission` | `VRPermission`, the entry point |
| `.core` | `PermissionManager`, `permissionManager()` extensions, `PermissionFlowController` |
| `.model` | `Permission`, `PermissionStatus`, `PermissionResult`, `PermissionOptions`, `PermissionTexts`, `PlayPolicy`, `ApiLevel` |
| `.builder` | `PermissionBuilder` and `PermissionListener` (TedPermission-style API) |
| `.services` | `LocationServices`, `ForegroundServicePermissions` |
| `.strings` | `VRPermissionStrings` (labels, policy text, messages) and `PermissionIds` |
| `.ui` | `PermissionUi`, `PermissionPrompt`, `PromptCallback`, `AlertDialogPermissionUi`, `PermissionIcons` |
| `.engine`, `.platform`, `.host` | Internal: state machine, Android glue, headless host Fragment |

## The status model

A request does not just say granted or denied. Every permission resolves to one `PermissionStatus`:

| Status | Meaning | What to do |
|---|---|---|
| `Granted` | Fully granted | Use the feature |
| `Limited(reason)` | Partly granted: selected photos only (Android 14+) or approximate location only | Use the feature with what you have, offer an upgrade |
| `NotRequested` | Never asked | Request it |
| `Denied(shouldShowRationale)` | Denied, can be asked again | Explain, then retry |
| `PermanentlyDenied` | The system will not show the dialog again | Send the user to app settings |
| `SettingsRequired` | A Settings-based permission that is off | Open its Settings screen |
| `Unavailable(reason)` | `NOT_DECLARED` in the manifest, `NOT_SUPPORTED` on this device or version, or `REQUEST_FAILED` | Fix the manifest, or hide the feature |

Helpers: `isGranted`, `isUsable` (granted or limited), `requiresSettings`, `canRequest`.

`PermissionResult` holds a status for each requested permission, plus `allGranted`, `allUsable`, `granted`, `limited`, `denied`, `permanentlyDenied`, `requiresSettings`, `unavailable` and `tag`.

## Quick start (Activity or Fragment)

```kotlin
class ProfileActivity : AppCompatActivity() {
    private val permissions by lazy { permissionManager() }

    fun takePhoto() {
        permissions.requestPermission(Permission.CAMERA) { result ->
            if (result.allGranted) openCamera()
        }
    }
}
```

`permissionManager()` is available on any `FragmentActivity` and `Fragment`. Behind it, a headless Fragment owns the Activity Result launchers, so there are no request codes, no `onRequestPermissionsResult`, no leaked listeners, and the flow survives rotation and process death.

### All the main calls

```kotlin
permissions.requestPermission(Permission.CAMERA, options) { result -> }
permissions.requestMultiplePermissions(listOf(Permission.CAMERA, Permission.MICROPHONE), options) { result -> }

val result = permissions.awaitPermission(Permission.LOCATION_FINE)
val result = permissions.awaitPermissions(Permission.GROUP_NEARBY_DEVICES)

permissions.checkPermission(Permission.CAMERA)
permissions.getPermissionStatus(Permission.CAMERA)
permissions.getPermissionStatuses(listOf(Permission.CAMERA, Permission.NOTIFICATIONS))
permissions.shouldShowRationale(Permission.CAMERA)
permissions.openAppSettings()
permissions.openSettings(Permission.EXACT_ALARM)

permissions.observePermissionChanges(Permission.CAMERA, Permission.MICROPHONE).collect { statuses -> }
permissions.observePermission(Permission.CAMERA).collect { status -> }
```

A request returns a `PermissionRequestHandle`; call `cancel()` on it to drop the callback.

Without an Activity (for example in a Service or a ViewModel), use the static checks on `VRPermission`:

```kotlin
VRPermission.checkPermission(context, Permission.NOTIFICATIONS)
VRPermission.getPermissionStatus(context, Permission.EXACT_ALARM)
VRPermission.getDeniedPermissions(context, listOf(Permission.CAMERA, Permission.MICROPHONE))
VRPermission.openSettings(context, Permission.IGNORE_BATTERY_OPTIMIZATIONS)
```

### Worst cases the library handles

- **Two screens asking at once.** Android allows only one permission dialog at a time and silently returns an empty result to the second request. VRPermission queues runtime requests across the whole app, so the second one waits for the first.
- **Permanent denial.** A denial counts as permanent only when Android answered without showing the dialog (in under half a second), or after a second denial. Tapping outside the dialog is not a permanent denial. A permission marked permanent is still requested again, so a user who resets it to "Ask every time" in Settings gets the dialog.
- **Cancelling while the dialog or Settings is open.** The answer to the cancelled request is dropped and never reaches the next request.
- **Screen closed mid-flow.** Callbacks still receive a final result, so `await` never hangs. During rotation the callback is kept and called when the flow finishes.
- **Fragment not attached, or a call from a background thread.** No crash. A detached Fragment gets `Unavailable(REQUEST_FAILED)`. Requests are moved to the main thread.
- **Observers.** `observePermissionChanges` completes when the screen is destroyed.

### Input validation

Wrong input fails fast with a clear `IllegalArgumentException`, so mistakes show up during development:

| Input | What happens |
|---|---|
| Empty permission list | Rejected |
| `maxRetries` below 0 or above 5 | Rejected |
| Blank request `tag` | Rejected |
| Blank manifest name in `Permission.runtime` / `fromManifest` | Rejected |
| `Permission.runtime(SYSTEM_ALERT_WINDOW)` or another Settings permission | Rejected, with the name of the right `Permission` (for example `OVERLAY`) |
| `Permission.runtime(CAMERA)` | Returns the built-in `Permission.CAMERA`, so the same permission is never requested twice |
| Component that is not `package/.Class` in `notificationListener` / `accessibilityService` | Rejected |
| Unknown or malformed id in `Permission.fromId` | Returns `null` |
| Duplicate permissions in one request | Asked once |
| Blank prompt title, message or button text | The default text is used |
| Permission missing from `AndroidManifest.xml` | `Unavailable(NOT_DECLARED)` plus a `Log.w` warning that names it |
| Saved state that cannot be read back | The flow is dropped instead of crashing |

### Results after recreation

During a rotation the callback you passed is kept and called when the flow finishes. If the process is killed while a dialog or Settings screen is open, the callback is gone. The result is then sent to the result listener of the new Activity, together with the request `tag`. A result goes to the listener only when it has no callback.

```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    permissionManager().setResultListener { result ->
        if (result.tag == "avatar" && result.allGranted) openCamera()
    }
}
```

## Prompts

By default the library shows no UI of its own. It only shows the system dialog. You opt into each prompt by giving it text in `PermissionOptions`. An empty `PermissionTexts()` uses built-in, translatable default text.

```kotlin
val options = PermissionOptions(
    rationale = PermissionTexts(message = "The camera is used to scan documents."),
    denied = PermissionTexts(),
    permanentlyDenied = PermissionTexts(),
    settingsRationale = PermissionTexts(),
    rationalePolicy = RationalePolicy.WHEN_SYSTEM_SUGGESTS,
    sequential = false,
    maxRetries = 1,
    showSettingsButton = true,
)
```

| Option | Effect |
|---|---|
| `rationale` | Shown before the system dialog |
| `rationalePolicy` | `WHEN_SYSTEM_SUGGESTS` (Android's `shouldShowRequestPermissionRationale`), `ALWAYS`, or `NEVER` |
| `denied` | Shown after a denial; offers "Try again" up to `maxRetries` times |
| `permanentlyDenied` | Shown when the system will not ask again; offers "Open Settings" |
| `settingsRationale` | Shown before each Settings screen for special permissions |
| `sequential` | One system dialog per permission instead of one combined dialog |

`PermissionOptions.WITH_DEFAULT_PROMPTS` turns on every prompt with the default text.

### Choosing how prompts look

```kotlin
permissions.ui = BottomSheetPermissionUi()
VRPermission.defaultUi = MaterialDialogPermissionUi()
permissions.request(request, ui = FullScreenPermissionUi()) { }
```

| UI | Module | Look |
|---|---|---|
| `AlertDialogPermissionUi` | core | Platform AlertDialog, no extra dependencies |
| `MaterialDialogPermissionUi` | ui | Material 3 dialog with an icon, scale-in animation, staggered content |
| `BottomSheetPermissionUi` | ui | Expanded Material bottom sheet |
| `FullScreenPermissionUi` | ui | Full-screen page for denied and blocked states |

The Material prompts pick an icon for the permission, animate in, give press feedback, and turn animations off when the system's animation scale is 0.

For a fully custom UI, implement `PermissionUi`:

```kotlin
class MyUi : PermissionUi {
    override fun show(activity: Activity, prompt: PermissionPrompt, callback: PromptCallback): PromptHandle {
        val dialog = MyDialog(activity, prompt).apply {
            onPrimary = { callback.proceed() }
            onSettings = { callback.openSettings() }
            onDismiss = { callback.cancel() }
            show()
        }
        return PromptHandle { dialog.dismiss() }
    }
}
```

`prompt` is one of `Rationale`, `Denied(canRetry, showSettingsButton)`, `PermanentlyDenied(showSettingsButton)` and `SettingsRequired`. Each carries the permissions involved and the resolved texts. Call each callback once; later calls are ignored.

### Languages

The default prompt text and every permission name are Android string resources, so prompts follow the device language. The library ships English, Hindi (`hi`), Spanish (`es`), French (`fr`), German (`de`) and Brazilian Portuguese (`pt-rBR`).

Use `permission.label(context)` for a permission's name in the user's language. The `label` property is always English, and custom permissions made with `Permission.runtime(...)` use their manifest name.

To change a text or add a language, define the same string name in your app, for example in `res/values-it/strings.xml`:

```xml
<string name="vrp_rationale_title">Autorizzazione necessaria</string>
<string name="vrp_label_camera">Fotocamera</string>
```

The names are `vrp_label_<permission>` (for example `vrp_label_location_fine`), `vrp_label_special_<kind>` (for example `vrp_label_special_overlay`), and the prompt strings in [`strings.xml`](permission/src/main/res/values/strings.xml).

## Settings-based permissions

These permissions have no runtime dialog. The user turns them on in a Settings screen. They use their own flow: an optional explanation, then the right Settings screen (with fallbacks for OEM builds), then a fresh status check when the user comes back.

```kotlin
permissions.requestMultiplePermissions(
    listOf(Permission.EXACT_ALARM, Permission.IGNORE_BATTERY_OPTIMIZATIONS),
    PermissionOptions(settingsRationale = PermissionTexts()),
) { result -> }
```

The supported ones are `OVERLAY`, `WRITE_SETTINGS`, `EXACT_ALARM`, `IGNORE_BATTERY_OPTIMIZATIONS`, `FULL_SCREEN_INTENT`, `MANAGE_ALL_FILES`, `INSTALL_PACKAGES`, `USAGE_STATS` and `NOTIFICATION_POLICY`. There are also two factories, `notificationListener(component)` and `accessibilityService(component)`. Each one is reported as `Granted` or `SettingsRequired`, or as `Unavailable` when it is not declared or not supported.

You can mix runtime and Settings-based permissions in one request. Runtime permissions are asked first, then background permissions, then each Settings screen in turn.

## Background permissions

`LOCATION_BACKGROUND` and `BODY_SENSORS_BACKGROUND` are never requested together with their foreground permission, because Android ignores that. The library asks for the foreground permission first. It asks for the background one only after the foreground one is granted. If the foreground permission is denied, the background one is reported as `Denied` without a second dialog.

## Jetpack Compose

```kotlin
@Composable
fun CameraScreen() {
    val camera = rememberPermissionState(Permission.CAMERA, PermissionOptions.WITH_DEFAULT_PROMPTS) { result -> }

    when {
        camera.allGranted -> CameraPreview()
        camera.requiresSettings -> Button(onClick = { camera.openAppSettings() }) { Text("Open settings") }
        else -> Button(onClick = { camera.launchRequest() }) { Text("Allow camera") }
    }

    PermissionPrompts(camera)
}
```

- `rememberMultiplePermissionsState(list, options)` works the same way for several permissions.
- `rememberPermissionStatus(permission)` is a read-only status that refreshes on resume.
- Each state exposes `statuses`, `status(permission)`, `allGranted`, `allUsable`, `requiresSettings`, `isRequesting` and `lastResult`, plus the methods `launchRequest`, `cancel`, `refresh`, `openAppSettings` and `openSettings`.
- The state is saved with `rememberSaveable`, so a flow in progress continues after rotation.

`PermissionPrompts(state)` draws the default animated Compose prompt. Pass a lambda for your own:

```kotlin
PermissionPrompts(state) { prompt, callback ->
    AlertDialog(
        onDismissRequest = callback::cancel,
        confirmButton = { TextButton(onClick = callback::proceed) { Text("Continue") } },
        text = { Text(prompt.texts.message?.toString().orEmpty()) },
    )
}
```

## From a ViewModel

A ViewModel has no Activity, so it cannot show the system dialog itself. `PermissionRequester` lets it ask anyway: the ViewModel suspends on `request(...)`, and the screen runs the request.

```kotlin
class ScanViewModel(app: Application) : AndroidViewModel(app) {
    val permissions = PermissionRequester(app, watched = listOf(Permission.CAMERA))

    fun onScanClicked() = viewModelScope.launch {
        val result = permissions.request(Permission.CAMERA, PermissionOptions.WITH_DEFAULT_PROMPTS, tag = "scan")
        if (result.allGranted) startScanning()
    }
}
```

Bind it once in the screen:

```kotlin
// Activity or Fragment, in onCreate
viewModel.permissions.bind(this)

// Compose
BindPermissionRequester(viewModel.permissions)
val statuses by viewModel.permissions.statuses.collectAsState()
```

- A request made while no screen is bound waits until one is.
- A request that is running when the screen rotates continues, and its result still reaches the ViewModel.
- Cancelling the coroutine, for example when the ViewModel is cleared, cancels the request.
- `statuses` holds the status of each `watched` permission. It updates after each request and whenever a bound screen resumes, so it also reflects changes the user makes in Settings.
- The Compose binder runs requests one at a time. It takes an optional `prompt` lambda, like `PermissionPrompts`, for your own prompt design.

## TedPermission-style builder

Code that uses TedPermission can switch with very few changes. See [docs/MIGRATION_FROM_TEDPERMISSION.md](docs/MIGRATION_FROM_TEDPERMISSION.md).

```kotlin
VRPermission.with(this)
    .setPermissionListener(object : PermissionListener {
        override fun onPermissionGranted() { }
        override fun onPermissionDenied(deniedPermissions: List<Permission>) { }
    })
    .setRationaleMessage("We need the camera for your profile photo.")
    .setDeniedMessage("Please turn the permission on in Settings.")
    .setPermissions(Manifest.permission.CAMERA)
    .check()
```

`check()` also has `suspend fun await(): PermissionResult`.

## Extras

- `LocationServices`: `isEnabled`, `openSettings`, `showEnableDialog`, and `observe(context): Flow<Boolean>` for the GPS switch. A location permission is not enough if location services are off.
- `ForegroundServicePermissions`: `requirementFor(type)`, `missingRuntimePermissions`, `missingManifestDeclarations` and `canStart`. Use them before `startForeground` on Android 14+, so the service does not crash with a `SecurityException`.
- `VRPermission.apiLevel(context)` returns the device API level, the target API level, and the effective one (the lower of the two). The effective level decides how permissions resolve.
- `VRPermission.manifestPermissions(context, permission)` returns the manifest strings a permission maps to on this device.
- `VRPermission.logger = PermissionLogger.LOGCAT` logs each step of a flow.
- `VRPermission.resetHistory(context)` clears the stored request history, which is useful in tests.

### Analytics

Set `VRPermission.eventListener` once, for example in `Application.onCreate`, to learn where users drop off:

```kotlin
VRPermission.eventListener = PermissionEventListener { event ->
    val name = event.permissions.joinToString { it.id }
    when (event) {
        is PermissionEvent.RequestStarted -> analytics.log("perm_start", name, event.tag)
        is PermissionEvent.PromptShown -> analytics.log("perm_prompt", name, event.prompt::class.simpleName)
        is PermissionEvent.PromptAnswered -> analytics.log("perm_answer", name, event.answer.name)
        is PermissionEvent.SystemDialogShown -> analytics.log("perm_system_dialog", name, event.tag)
        is PermissionEvent.SettingsOpened -> analytics.log("perm_settings", name, event.settingsAction)
        is PermissionEvent.RequestFinished -> analytics.log("perm_done", name, event.result.allGranted.toString())
    }
}
```

Every request, from Activities, Fragments, coroutines, the builder or Compose, sends these events on the main thread. Each one carries the permissions and the request's `tag`, so you can tell features apart. If the listener throws an exception, the library logs it and the flow continues.

## Manifest

Declare every permission you request, exactly as you would without this library. A missing declaration is reported as `Unavailable(NOT_DECLARED)`, not as a denial. This makes the mistake visible in development, while TedPermission reported it as a plain denial. For restricted permissions, read [docs/PLAY_POLICY.md](docs/PLAY_POLICY.md) before you declare them.

The library itself declares no permissions and no hardware features.

The library also ships a lint check, `VRPermissionNotDeclared`, that catches missing declarations at build time. It warns when your code uses a `Permission` constant or group whose manifest permission is missing. It checks every API level from your `minSdk` upward, using your `targetSdk`, so it also catches permissions that only newer Android versions need (such as `POST_NOTIFICATIONS` or `READ_MEDIA_IMAGES`) and `maxSdkVersion` limits that end too early. It runs with `./gradlew lint` and in Android Studio, and needs no setup.

## Docs

- [API reference](https://vivekkumar9798.github.io/VRPermission/): every public class and function in the three libraries. Build it locally with `./gradlew dokkaGenerate`; the site is written to `build/dokka/html`.
- [Compatibility matrix](docs/COMPATIBILITY_MATRIX.md): what each permission maps to on each Android version.
- [Google Play policy](docs/PLAY_POLICY.md): restricted permissions and how to get them approved.
- [Migrating from TedPermission](docs/MIGRATION_FROM_TEDPERMISSION.md).

## Sample app

The `app` module shows each feature:

- a scenario list and a live status card for every permission;
- a picker for the prompt style;
- a Fragment demo and a Compose demo.

The View screens use View Binding (no `findViewById`) and ConstraintLayout for every layout. Rows added at runtime are stacked with the small `appendBelow()` helper in `ui/common/ConstraintStack.kt`.

You can start a request from adb with `adb shell am start -n com.tecorb.vrpermission/.ui.main.MainActivity --es request camera`, and open a demo with `--es open compose` or `--es open fragment`.

## Tests

```
./gradlew :permission:testDebugUnitTest :permission-ui:testDebugUnitTest :permission-compose:testDebugUnitTest :permission-lint:test
./gradlew :permission:connectedDebugAndroidTest
./gradlew apiCheck
```

- The core unit tests (JVM and Robolectric) cover the state machine, status evaluation, the per-version catalog, persistence, the Settings intents and the translations.
- The `-ui` tests show the dialog, bottom sheet and full-screen prompts in an Activity and check their text, buttons, chips, callbacks and language.
- The `-compose` tests cover `rememberPermissionState` and the other state holders: results, prompts, cancelling, custom prompts, language and a request that survives state restoration.
- The `permission-lint` tests cover the manifest check across API levels, `maxSdkVersion`, Settings-based permissions and groups. A test in `:permission` keeps the lint check's table in sync with the permission catalog. After you change the catalog, run `./gradlew :permission:testDebugUnitTest --tests '*LintTableTest*' -PupdateLintTable`.
- `apiCheck` compares each library's public API with its `api/*.api` file. If you change the public API on purpose, run `./gradlew apiDump` and commit the updated file.
- The instrumented tests run the real host Fragment on a device. They cover:
  - permissions that need no dialog on the device's version;
  - undeclared permissions;
  - Settings screens resolving;
  - prompts coming back after recreation, with the result delivered to the new listener;
  - stale callbacks, queueing and cancellation;
  - Flow observation and coroutines;
  - the builder.

## Requirements

To use the library, your app needs:

| | Minimum |
|---|---|
| minSdk | 24 (Android 7.0) |
| compileSdk | 34 |
| Kotlin | 2.1 |
| Android Gradle Plugin | 8.x |
| Java target | 1.8 or newer |

Tested in an app built with AGP 8.9.1, Gradle 8.13, Kotlin 2.1.20 and compileSdk 36. Building this repo itself (the library and the sample app) needs AGP 9, Kotlin 2.4 and compileSdk 37.1.

## License

```
Copyright 2026 vivekkumar9798

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```
