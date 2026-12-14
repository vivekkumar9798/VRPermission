package com.tecorb.vrpermission.ui.main

import android.animation.ObjectAnimator
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.tecorb.vrpermission.R
import com.tecorb.vrpermission.strings.AppStrings
import com.tecorb.vrpermission.ui.common.StatusStyle
import com.tecorb.vrpermission.ui.compose.ComposeDemoActivity
import com.tecorb.vrpermission.ui.fragment.FragmentDemoActivity
import io.github.vivekkumar9798.permission.PermissionLogger
import io.github.vivekkumar9798.permission.VRPermission
import io.github.vivekkumar9798.permission.builder.PermissionListener
import io.github.vivekkumar9798.permission.core.PermissionManager
import io.github.vivekkumar9798.permission.core.permissionManager
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.model.PermissionTexts
import io.github.vivekkumar9798.permission.model.PlayPolicy
import io.github.vivekkumar9798.permission.model.RationalePolicy
import io.github.vivekkumar9798.permission.services.ForegroundServicePermissions
import io.github.vivekkumar9798.permission.services.LocationServices
import io.github.vivekkumar9798.permission.ui.AlertDialogPermissionUi
import io.github.vivekkumar9798.permission.ui.BottomSheetPermissionUi
import io.github.vivekkumar9798.permission.ui.FullScreenPermissionUi
import io.github.vivekkumar9798.permission.ui.MaterialDialogPermissionUi
import io.github.vivekkumar9798.permission.ui.PermissionIcons
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private lateinit var permissions: PermissionManager
    private lateinit var content: LinearLayout
    private lateinit var resultCard: MaterialCardView
    private lateinit var resultText: TextView
    private lateinit var resultIcon: ImageView
    private lateinit var summaryTitle: TextView
    private lateinit var summarySubtitle: TextView
    private lateinit var summaryProgress: LinearProgressIndicator
    private val chips = LinkedHashMap<Permission, Chip>()
    private val emphasized = FastOutSlowInInterpolator()
    private var enterIndex = 0

    private val specials = listOf(
        Permission.OVERLAY,
        Permission.WRITE_SETTINGS,
        Permission.EXACT_ALARM,
        Permission.IGNORE_BATTERY_OPTIMIZATIONS,
        Permission.FULL_SCREEN_INTENT,
        Permission.MANAGE_ALL_FILES,
        Permission.INSTALL_PACKAGES,
        Permission.USAGE_STATS,
        Permission.NOTIFICATION_POLICY,
        Permission.notificationListener("com.tecorb.vrpermission/.service.SampleNotificationListener"),
        Permission.accessibilityService("com.tecorb.vrpermission/.service.SampleAccessibilityService"),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        VRPermission.logger = PermissionLogger.LOGCAT

        content = findViewById(R.id.content)
        resultCard = findViewById(R.id.resultCard)
        resultText = findViewById(R.id.resultText)
        resultIcon = findViewById(R.id.resultIcon)
        summaryTitle = findViewById(R.id.summaryTitle)
        summarySubtitle = findViewById(R.id.summarySubtitle)
        summaryProgress = findViewById(R.id.summaryProgress)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.scroll)) { v, insets ->
            v.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
            insets
        }

        permissions = permissionManager()
        permissions.setResultListener { showResult(AppStrings.RESULT_AFTER_RECREATION, it) }
        setupUiPicker()
        buildScreen()
        if (savedInstanceState == null) requestFromIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requestFromIntent(intent)
    }

    private fun requestFromIntent(intent: Intent) {
        when (intent.getStringExtra(EXTRA_OPEN)) {
            OPEN_COMPOSE -> startActivity(Intent(this, ComposeDemoActivity::class.java))
            OPEN_FRAGMENT -> startActivity(Intent(this, FragmentDemoActivity::class.java))
        }
        val permission = intent.getStringExtra(EXTRA_REQUEST)?.let(Permission::fromId) ?: return
        permissions.requestPermission(permission, prompts(null)) { showResult(permission.label, it) }
    }

    private fun setupUiPicker() {
        val group = findViewById<com.google.android.material.chip.ChipGroup>(R.id.uiStyle)
        group.setOnCheckedStateChangeListener { _, ids ->
            permissions.ui = when (ids.firstOrNull()) {
                R.id.uiMaterial -> MaterialDialogPermissionUi()
                R.id.uiSheet -> BottomSheetPermissionUi()
                R.id.uiFull -> FullScreenPermissionUi()
                else -> AlertDialogPermissionUi()
            }
        }
        group.check(R.id.uiSheet)
    }

    private fun buildScreen() {
        val level = VRPermission.apiLevel(this)
        summarySubtitle.text = AppStrings.apiSummary(level.device, level.target)

        section(AppStrings.SECTION_SCENARIOS)
        scenario(io.github.vivekkumar9798.permission.R.drawable.vrp_ic_camera, AppStrings.SC_CAMERA, AppStrings.SC_CAMERA_SUB) {
            permissions.requestPermission(Permission.CAMERA, prompts(getString(R.string.camera_rationale))) { showResult(AppStrings.SC_CAMERA, it) }
        }
        scenario(io.github.vivekkumar9798.permission.R.drawable.vrp_ic_mic, AppStrings.SC_CAMERA_MIC, AppStrings.SC_CAMERA_MIC_SUB) {
            permissions.requestMultiplePermissions(Permission.GROUP_CAMERA_AND_MIC, prompts(null)) { showResult(AppStrings.SC_CAMERA_MIC, it) }
        }
        scenario(io.github.vivekkumar9798.permission.R.drawable.vrp_ic_location, AppStrings.SC_LOCATION, AppStrings.SC_LOCATION_SUB) {
            permissions.requestMultiplePermissions(
                listOf(Permission.LOCATION_FINE, Permission.LOCATION_BACKGROUND),
                prompts(AppStrings.LOCATION_RATIONALE),
            ) { showResult(AppStrings.RESULT_LOCATION, it) }
        }
        scenario(io.github.vivekkumar9798.permission.R.drawable.vrp_ic_photo, AppStrings.SC_MEDIA, AppStrings.SC_MEDIA_SUB) {
            permissions.requestPermission(Permission.READ_MEDIA_VISUAL, prompts(null)) { showResult(AppStrings.SC_MEDIA, it) }
        }
        scenario(io.github.vivekkumar9798.permission.R.drawable.vrp_ic_notifications, AppStrings.SC_NOTIFICATIONS, AppStrings.SC_NOTIFICATIONS_SUB) {
            permissions.requestPermission(Permission.NOTIFICATIONS, prompts(AppStrings.NOTIFICATIONS_RATIONALE)) { showResult(AppStrings.SC_NOTIFICATIONS, it) }
        }
        scenario(io.github.vivekkumar9798.permission.R.drawable.vrp_ic_bluetooth, AppStrings.SC_NEARBY, AppStrings.SC_NEARBY_SUB) {
            permissions.requestMultiplePermissions(Permission.GROUP_NEARBY_DEVICES, prompts(null)) { showResult(AppStrings.SC_NEARBY, it) }
        }
        scenario(io.github.vivekkumar9798.permission.R.drawable.vrp_ic_calendar, AppStrings.SC_SEQUENTIAL, AppStrings.SC_SEQUENTIAL_SUB) {
            lifecycleScope.launch {
                val result = permissions.awaitPermissions(
                    listOf(Permission.CONTACTS_READ, Permission.CALENDAR_READ, Permission.PHONE_STATE),
                    PermissionOptions(sequential = true, denied = PermissionTexts()),
                )
                showResult(AppStrings.RESULT_SEQUENTIAL, result)
            }
        }
        scenario(R.drawable.ic_settings, AppStrings.SECTION_SETTINGS, AppStrings.SC_SPECIALS_SUB) {
            permissions.requestMultiplePermissions(
                specials,
                PermissionOptions(settingsRationale = PermissionTexts(), denied = PermissionTexts(), maxRetries = 0),
            ) { showResult(AppStrings.RESULT_SPECIALS, it) }
        }
        scenario(io.github.vivekkumar9798.permission.R.drawable.vrp_ic_shield, AppStrings.SC_BUILDER, AppStrings.SC_BUILDER_SUB) {
            VRPermission.with(this)
                .setPermissionListener(object : PermissionListener {
                    override fun onPermissionGranted() = showText(R.drawable.ic_check, AppStrings.BUILDER_GRANTED)
                    override fun onPermissionDenied(deniedPermissions: List<Permission>) =
                        showText(io.github.vivekkumar9798.permission.R.drawable.vrp_ic_shield, AppStrings.builderDenied(deniedPermissions.joinToString { it.label }))
                })
                .setRationaleMessage(AppStrings.BUILDER_RATIONALE)
                .setDeniedMessage(AppStrings.BUILDER_DENIED_MESSAGE)
                .setPermissions(android.Manifest.permission.CAMERA, android.Manifest.permission.READ_MEDIA_IMAGES)
                .check()
        }
        scenario(io.github.vivekkumar9798.permission.R.drawable.vrp_ic_location, AppStrings.SC_GPS, AppStrings.SC_GPS_SUB) {
            if (LocationServices.isEnabled(this)) {
                showText(R.drawable.ic_check, AppStrings.GPS_ON)
            } else {
                LocationServices.showEnableDialog(this, AppStrings.GPS_TITLE, AppStrings.GPS_MESSAGE, AppStrings.GPS_ENABLE, AppStrings.CANCEL)
            }
        }
        scenario(R.drawable.ic_layers_alt, AppStrings.SC_FGS, AppStrings.SC_FGS_SUB) {
            val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            val missing = ForegroundServicePermissions.missingRuntimePermissions(this, type)
            showText(
                R.drawable.ic_layers_alt,
                if (ForegroundServicePermissions.canStart(this, type)) AppStrings.FGS_CAN_START
                else AppStrings.fgsMissing(missing.joinToString { it.label }, ForegroundServicePermissions.missingManifestDeclarations(this, type).joinToString()),
            )
        }
        scenario(R.drawable.ic_settings, AppStrings.SC_APP_SETTINGS, AppStrings.SC_APP_SETTINGS_SUB) { permissions.openAppSettings() }
        scenario(R.drawable.ic_refresh, AppStrings.SC_RESET, AppStrings.SC_RESET_SUB) {
            VRPermission.resetHistory(this)
            showText(R.drawable.ic_refresh, AppStrings.HISTORY_CLEARED)
        }
        scenario(R.drawable.ic_layers_alt, AppStrings.SC_FRAGMENT, AppStrings.SC_FRAGMENT_SUB) {
            startActivity(Intent(this, FragmentDemoActivity::class.java))
        }
        scenario(R.drawable.ic_compose, AppStrings.SC_COMPOSE, AppStrings.SC_COMPOSE_SUB) {
            startActivity(Intent(this, ComposeDemoActivity::class.java))
        }

        lifecycleScope.launch {
            awaitFrame()
            section(AppStrings.SECTION_RUNTIME)
            Permission.all.filterIsInstance<Permission.Runtime>().chunked(6).forEach { batch ->
                batch.forEach(::permissionRow)
                awaitFrame()
            }
            section(AppStrings.SECTION_SETTINGS)
            specials.chunked(6).forEach { batch ->
                batch.forEach(::permissionRow)
                awaitFrame()
            }
            observeStatuses()
        }
    }

    private fun prompts(rationale: String?) = PermissionOptions(
        rationale = PermissionTexts(message = rationale),
        denied = PermissionTexts(),
        permanentlyDenied = PermissionTexts(),
        settingsRationale = PermissionTexts(),
        rationalePolicy = if (rationale != null) RationalePolicy.ALWAYS else RationalePolicy.WHEN_SYSTEM_SUGGESTS,
    )

    private fun observeStatuses() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                permissions.observePermissionChanges(chips.keys.toList()).collect { statuses ->
                    statuses.forEach { (permission, status) -> bindStatus(permission, status) }
                    updateSummary(statuses)
                }
            }
        }
    }

    private fun updateSummary(statuses: Map<Permission, PermissionStatus>) {
        val usable = statuses.values.count { it.isUsable }
        summaryTitle.text = AppStrings.readyCount(usable, statuses.size)
        val target = if (statuses.isEmpty()) 0 else usable * 1000 / statuses.size
        if (animationsOn()) {
            ObjectAnimator.ofInt(summaryProgress, "progress", summaryProgress.progress, target).apply {
                duration = 700
                interpolator = emphasized
            }.start()
        } else {
            summaryProgress.progress = target
        }
    }

    private fun bindStatus(permission: Permission, status: PermissionStatus) {
        chips[permission]?.let { StatusStyle.bind(it, status) }
    }

    private fun permissionRow(permission: Permission) {
        val manifest = VRPermission.manifestPermissions(this, permission).joinToString { it.substringAfterLast('.') }
        val card = card(
            PermissionIcons.iconFor(permission),
            permission.label,
            manifest.ifEmpty { AppStrings.NO_RUNTIME_PERMISSION },
        ) {
            permissions.requestPermission(permission, prompts(null)) { showResult(permission.label, it) }
        }
        card.findViewById<ImageView>(R.id.chevron).visibility = View.GONE
        if (permission.playPolicy != PlayPolicy.NONE) {
            card.findViewById<TextView>(R.id.policy).apply {
                visibility = View.VISIBLE
                text = AppStrings.playPolicy(permission.playPolicy.name.lowercase().replace('_', ' '))
            }
        }
        chips[permission] = card.findViewById(R.id.status)
    }

    private fun scenario(@DrawableRes icon: Int, title: String, subtitle: String, onClick: () -> Unit) {
        card(icon, title, subtitle, onClick)
    }

    private fun card(@DrawableRes icon: Int, title: String, subtitle: String, onClick: () -> Unit): View {
        val card = LayoutInflater.from(this).inflate(R.layout.item_card, content, false) as MaterialCardView
        card.findViewById<ImageView>(R.id.icon).setImageResource(icon)
        card.findViewById<TextView>(R.id.title).text = title
        card.findViewById<TextView>(R.id.subtitle).text = subtitle
        card.setOnClickListener { onClick() }
        pressFeedback(card)
        content.addView(card)
        animateEnter(card)
        return card
    }

    private fun section(title: String) {
        val view = TextView(this).apply {
            text = title
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleSmall)
            setTextColor(ContextCompat.getColor(context, android.R.color.darker_gray))
            setPadding(8, 40, 8, 4)
        }
        content.addView(view)
        animateEnter(view)
    }

    private fun animateEnter(view: View) {
        if (!animationsOn()) return
        val index = enterIndex++
        if (index > 14) return
        view.alpha = 0f
        view.translationY = 40f * resources.displayMetrics.density / 2
        view.animate().alpha(1f).translationY(0f).setStartDelay(60L + index * 35L).setDuration(380).setInterpolator(emphasized).start()
    }

    private fun pressFeedback(view: View) {
        view.setOnTouchListener { v, event ->
            if (animationsOn()) {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.975f).scaleY(0.975f).setDuration(100).setInterpolator(emphasized).start()
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        v.animate().scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(OvershootInterpolator(2.5f)).start()
                }
            }
            false
        }
    }

    private fun showResult(title: String, result: PermissionResult) {
        val icon = when {
            result.allGranted -> R.drawable.ic_check
            result.permissions.size == 1 -> PermissionIcons.iconFor(result.permissions.first())
            else -> io.github.vivekkumar9798.permission.R.drawable.vrp_ic_shield
        }
        showText(icon, AppStrings.resultText(title, result.statuses.entries.map { it.key.label to StatusStyle.label(it.value) }))
    }

    private fun showText(@DrawableRes icon: Int, text: String) {
        TransitionManager.beginDelayedTransition(content, AutoTransition().setDuration(260).setInterpolator(emphasized))
        resultIcon.setImageResource(icon)
        resultText.text = text
        resultCard.visibility = View.VISIBLE
        if (animationsOn()) {
            resultIcon.scaleX = 0.5f
            resultIcon.scaleY = 0.5f
            resultIcon.animate().scaleX(1f).scaleY(1f).setDuration(420).setInterpolator(OvershootInterpolator(3f)).start()
        }
        findViewById<androidx.core.widget.NestedScrollView>(R.id.scroll).smoothScrollTo(0, 0)
        findViewById<com.google.android.material.appbar.AppBarLayout>(R.id.appBar).setExpanded(true, true)
    }

    private fun animationsOn(): Boolean = StatusStyle.animationsOn()

    companion object {
        const val EXTRA_REQUEST = "request"
        const val EXTRA_OPEN = "open"
        const val OPEN_COMPOSE = "compose"
        const val OPEN_FRAGMENT = "fragment"
    }
}
