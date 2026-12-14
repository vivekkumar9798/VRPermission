package io.github.vivekkumar9798.permission.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import androidx.core.view.children
import androidx.interpolator.view.animation.FastOutSlowInInterpolator

internal object PromptAnimator {
    private val emphasized = FastOutSlowInInterpolator()

    fun enabled(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()

    fun animateIn(root: ViewGroup, icon: View) {
        if (!enabled()) return
        val density = root.resources.displayMetrics.density
        icon.scaleX = 0.4f
        icon.scaleY = 0.4f
        icon.alpha = 0f
        icon.animate()
            .scaleX(1f).scaleY(1f).alpha(1f)
            .setStartDelay(60)
            .setDuration(420)
            .setInterpolator(OvershootInterpolator(2.2f))
            .withEndAction { pulse(icon) }
            .start()

        root.children.filter { it !== icon && it.visibility == View.VISIBLE }.forEachIndexed { index, child ->
            child.alpha = 0f
            child.translationY = 16 * density
            child.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(120L + index * 45L)
                .setDuration(320)
                .setInterpolator(emphasized)
                .start()
        }
    }

    private fun pulse(icon: View) {
        icon.animate().scaleX(1.06f).scaleY(1.06f).setDuration(140).setInterpolator(emphasized)
            .withEndAction { icon.animate().scaleX(1f).scaleY(1f).setDuration(180).setInterpolator(emphasized).start() }
            .start()
    }

    @SuppressLint("ClickableViewAccessibility")
    fun pressFeedback(view: View) {
        view.setOnTouchListener { v, event ->
            if (!enabled()) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).setInterpolator(emphasized).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(160).setInterpolator(OvershootInterpolator(3f)).start()
            }
            false
        }
    }
}
