package com.tecorb.vrpermission.ui.fragment

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.google.android.material.chip.Chip
import com.tecorb.vrpermission.R
import com.tecorb.vrpermission.databinding.ActivityFragmentDemoBinding
import com.tecorb.vrpermission.databinding.FragmentCameraBinding
import com.tecorb.vrpermission.databinding.ItemCardBinding
import com.tecorb.vrpermission.strings.AppStrings
import com.tecorb.vrpermission.ui.common.StatusStyle
import com.tecorb.vrpermission.ui.common.appendBelow
import io.github.vivekkumar9798.permission.core.PermissionManager
import io.github.vivekkumar9798.permission.core.permissionManager
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionRequest
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.model.PermissionTexts
import io.github.vivekkumar9798.permission.ui.AlertDialogPermissionUi
import io.github.vivekkumar9798.permission.ui.BottomSheetPermissionUi
import io.github.vivekkumar9798.permission.ui.FullScreenPermissionUi
import io.github.vivekkumar9798.permission.ui.MaterialDialogPermissionUi
import io.github.vivekkumar9798.permission.ui.PermissionIcons
import io.github.vivekkumar9798.permission.ui.PermissionUi
import kotlinx.coroutines.launch

class FragmentDemoActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val binding = ActivityFragmentDemoBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction().replace(R.id.fragmentContainer, CameraFragment()).commit()
        }
    }
}

class CameraFragment : Fragment() {
    private data class Row(val permission: Permission, val title: String, val subtitle: String, val ui: PermissionUi)

    private val rows = listOf(
        Row(Permission.MICROPHONE, AppStrings.ROW_MICROPHONE, AppStrings.ROW_MIC_SUB, MaterialDialogPermissionUi()),
        Row(Permission.LOCATION_FINE, AppStrings.ROW_LOCATION, AppStrings.ROW_LOCATION_SUB, FullScreenPermissionUi()),
        Row(Permission.CONTACTS_READ, AppStrings.ROW_CONTACTS, AppStrings.ROW_CONTACTS_SUB, AlertDialogPermissionUi()),
        Row(Permission.CALENDAR_READ, AppStrings.ROW_CALENDAR, AppStrings.ROW_CALENDAR_SUB, BottomSheetPermissionUi()),
    )

    private val emphasized = FastOutSlowInInterpolator()
    private val prompts = PermissionOptions(
        rationale = PermissionTexts(),
        denied = PermissionTexts(),
        permanentlyDenied = PermissionTexts(),
    )
    private var _binding: FragmentCameraBinding? = null
    private val binding get() = _binding!!
    private lateinit var permissions: PermissionManager
    private var pulse: AnimatorSet? = null
    private var lastCamera: PermissionStatus? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCameraBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        permissions = permissionManager().apply { ui = BottomSheetPermissionUi() }
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            v.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
            insets
        }

        binding.heroIcon.setImageResource(PermissionIcons.iconFor(Permission.CAMERA))
        binding.heroAction.setOnClickListener { requestCamera() }
        binding.heroSettings.setOnClickListener { permissions.openAppSettings() }

        val chips = rows.mapIndexed { index, row ->
            row.permission to addRow(row, index)
        }.toMap()

        if (savedInstanceState == null) animateIntro()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                permissions.observePermissionChanges(listOf(Permission.CAMERA) + rows.map { it.permission }).collect { statuses ->
                    statuses[Permission.CAMERA]?.let { bindCamera(it) }
                    statuses.forEach { (permission, status) -> chips[permission]?.let { StatusStyle.bind(it, status) } }
                }
            }
        }
    }

    override fun onDestroyView() {
        pulse?.cancel()
        pulse = null
        _binding = null
        super.onDestroyView()
    }

    private fun requestCamera() {
        viewLifecycleOwner.lifecycleScope.launch {
            val result = permissions.awaitPermission(Permission.CAMERA, prompts)
            if (_binding != null) bindCamera(result[Permission.CAMERA] ?: return@launch)
        }
    }

    private fun bindCamera(status: PermissionStatus) {
        val previous = lastCamera
        lastCamera = status
        if (previous != null && previous != status) {
            TransitionManager.beginDelayedTransition(binding.heroContent, AutoTransition().setDuration(240).setInterpolator(emphasized))
        }
        StatusStyle.bind(binding.heroStatus, status)
        val message = binding.heroMessage
        val action = binding.heroAction
        val settings = binding.heroSettings
        message.text = when (status) {
            PermissionStatus.Granted -> AppStrings.CAMERA_MSG_GRANTED
            is PermissionStatus.Denied -> AppStrings.CAMERA_MSG_DENIED
            PermissionStatus.PermanentlyDenied -> AppStrings.CAMERA_MSG_BLOCKED
            is PermissionStatus.Unavailable -> AppStrings.CAMERA_MSG_UNAVAILABLE
            else -> AppStrings.CAMERA_MSG_DEFAULT
        }
        action.text = when (status) {
            PermissionStatus.Granted -> AppStrings.CAMERA_READY
            is PermissionStatus.Denied -> AppStrings.TRY_AGAIN
            else -> AppStrings.ALLOW_CAMERA
        }
        action.isEnabled = status !is PermissionStatus.Granted && status !is PermissionStatus.Unavailable &&
            status != PermissionStatus.PermanentlyDenied
        settings.visibility = if (status.requiresSettings) View.VISIBLE else View.GONE
        if (status.isGranted && previous != null && !previous.isGranted) celebrate()
    }

    private fun celebrate() {
        if (!StatusStyle.animationsOn()) return
        val icon = binding.heroIcon
        val ring = binding.heroRing
        pulse?.cancel()
        icon.setImageResource(R.drawable.ic_check)
        val iconBounce = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(icon, View.SCALE_X, 0.6f, 1f),
                ObjectAnimator.ofFloat(icon, View.SCALE_Y, 0.6f, 1f),
            )
            interpolator = OvershootInterpolator(3f)
            duration = 450
        }
        val ripple = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(ring, View.SCALE_X, 0.85f, 1.25f),
                ObjectAnimator.ofFloat(ring, View.SCALE_Y, 0.85f, 1.25f),
                ObjectAnimator.ofFloat(ring, View.ALPHA, 0.7f, 0f),
            )
            duration = 700
            interpolator = emphasized
        }
        pulse = AnimatorSet().apply {
            playTogether(iconBounce, ripple)
            start()
        }
    }

    private fun animateIntro() {
        if (!StatusStyle.animationsOn()) return
        val icon = binding.heroIcon
        icon.scaleX = 0.4f
        icon.scaleY = 0.4f
        icon.alpha = 0f
        icon.animate().scaleX(1f).scaleY(1f).alpha(1f).setStartDelay(120).setDuration(520)
            .setInterpolator(OvershootInterpolator(2.5f)).start()
        val hero = binding.heroCard
        hero.alpha = 0f
        hero.translationY = 24 * resources.displayMetrics.density
        hero.animate().alpha(1f).translationY(0f).setDuration(380).setInterpolator(emphasized).start()
        idlePulse(binding.heroRing)
    }

    private fun idlePulse(ring: View) {
        val animator = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(ring, View.SCALE_X, 0.85f, 1.2f).apply { repeatCount = 2 },
                ObjectAnimator.ofFloat(ring, View.SCALE_Y, 0.85f, 1.2f).apply { repeatCount = 2 },
                ObjectAnimator.ofFloat(ring, View.ALPHA, 0.6f, 0f).apply { repeatCount = 2 },
            )
            duration = 1100
            startDelay = 600
            interpolator = emphasized
        }
        pulse = animator
        animator.start()
    }

    private fun addRow(row: Row, index: Int): Chip {
        val content = binding.content
        val item = ItemCardBinding.inflate(LayoutInflater.from(content.context), content, false)
        val card = item.root
        item.icon.setImageResource(PermissionIcons.iconFor(row.permission))
        item.title.text = row.title
        item.subtitle.text = row.subtitle
        item.chevron.visibility = View.GONE
        card.setOnClickListener {
            permissions.request(
                PermissionRequest(listOf(row.permission), prompts),
                row.ui,
            ) { }
        }
        pressFeedback(card)
        content.appendBelow(card)
        if (StatusStyle.animationsOn()) {
            card.alpha = 0f
            card.translationY = 20 * resources.displayMetrics.density
            card.animate().alpha(1f).translationY(0f).setStartDelay(180L + index * 60L).setDuration(360)
                .setInterpolator(emphasized).start()
        }
        return item.status
    }

    private fun pressFeedback(view: View) {
        view.setOnTouchListener { v, event ->
            if (StatusStyle.animationsOn()) {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.975f).scaleY(0.975f).setDuration(100).start()
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        v.animate().scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(OvershootInterpolator(2.5f)).start()
                }
            }
            false
        }
    }
}
