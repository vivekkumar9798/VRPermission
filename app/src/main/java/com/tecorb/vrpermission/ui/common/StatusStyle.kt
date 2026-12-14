package com.tecorb.vrpermission.ui.common

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.os.Build
import android.view.View
import android.view.animation.OvershootInterpolator
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import com.google.android.material.chip.Chip
import com.tecorb.vrpermission.R
import com.tecorb.vrpermission.strings.AppStrings
import io.github.vivekkumar9798.permission.model.PermissionStatus

object StatusStyle {
    fun label(status: PermissionStatus?): String = when (status) {
        PermissionStatus.Granted -> AppStrings.STATUS_GRANTED
        is PermissionStatus.Limited -> AppStrings.STATUS_LIMITED
        PermissionStatus.NotRequested -> AppStrings.STATUS_NOT_ASKED
        is PermissionStatus.Denied -> AppStrings.STATUS_DENIED
        PermissionStatus.PermanentlyDenied -> AppStrings.STATUS_BLOCKED
        PermissionStatus.SettingsRequired -> AppStrings.STATUS_OFF
        is PermissionStatus.Unavailable -> AppStrings.STATUS_NA
        null -> AppStrings.STATUS_NONE
    }

    @ColorRes
    fun colorRes(status: PermissionStatus?): Int = when (status) {
        PermissionStatus.Granted -> R.color.status_granted
        is PermissionStatus.Limited -> R.color.status_limited
        PermissionStatus.NotRequested, null -> R.color.status_neutral
        is PermissionStatus.Denied -> R.color.status_denied
        PermissionStatus.PermanentlyDenied, PermissionStatus.SettingsRequired -> R.color.status_blocked
        is PermissionStatus.Unavailable -> R.color.status_unavailable
    }

    fun animationsOn(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()

    fun bind(chip: Chip, status: PermissionStatus) {
        val context = chip.context
        val color = ContextCompat.getColor(context, colorRes(status))
        val label = label(status)
        val from = chip.getTag(R.id.status) as? Int
        val changed = from != null && from != color
        chip.setTag(R.id.status, color)
        chip.text = label
        chip.visibility = View.VISIBLE
        if (changed && animationsOn()) {
            ValueAnimator.ofObject(ArgbEvaluator(), from, color).apply {
                duration = 450
                addUpdateListener { apply(chip, it.animatedValue as Int) }
            }.start()
            chip.scaleX = 0.8f
            chip.scaleY = 0.8f
            chip.animate().scaleX(1f).scaleY(1f).setDuration(380).setInterpolator(OvershootInterpolator(3f)).start()
        } else {
            apply(chip, color)
        }
    }

    fun color(context: Context, status: PermissionStatus?): Int = ContextCompat.getColor(context, colorRes(status))

    private fun apply(chip: Chip, color: Int) {
        chip.setTextColor(color)
        chip.chipStrokeColor = ColorStateList.valueOf(color)
        chip.chipBackgroundColor = ColorStateList.valueOf(color and 0x00FFFFFF or 0x1F000000)
    }
}
