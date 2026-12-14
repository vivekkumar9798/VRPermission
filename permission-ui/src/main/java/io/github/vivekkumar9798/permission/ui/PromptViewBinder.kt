package io.github.vivekkumar9798.permission.ui

import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.DrawableRes
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import io.github.vivekkumar9798.permission.ui.material.R

internal object PromptViewBinder {
    fun inflate(
        context: Context,
        prompt: PermissionPrompt,
        callback: PromptCallback,
        @DrawableRes iconRes: Int,
        showHandle: Boolean = false,
        onAnyClick: () -> Unit,
    ): View {
        val view = LayoutInflater.from(context).inflate(R.layout.vrp_prompt, null, false) as ViewGroup
        view.findViewById<View>(R.id.vrp_handle).visibility = if (showHandle) View.VISIBLE else View.GONE
        view.findViewById<ImageView>(R.id.vrp_icon)
            .setImageResource(if (iconRes != 0) iconRes else PermissionIcons.iconFor(prompt))
        view.findViewById<TextView>(R.id.vrp_title).text = PromptDefaults.title(context, prompt)
        view.findViewById<TextView>(R.id.vrp_message).text = PromptDefaults.message(context, prompt)
        bindChips(context, view.findViewById(R.id.vrp_chips), prompt)

        // One answer per prompt: once any button is tapped, the others do nothing.
        var answered = false
        fun answer(action: () -> Unit) {
            if (answered) return
            answered = true
            onAnyClick()
            action()
        }
        bind(view.findViewById(R.id.vrp_positive), PromptDefaults.positive(context, prompt)) {
            answer { PromptDefaults.onPositive(prompt, callback) }
        }
        bind(view.findViewById(R.id.vrp_settings), PromptDefaults.settings(context, prompt)) {
            answer(callback::openSettings)
        }
        bind(view.findViewById(R.id.vrp_negative), PromptDefaults.negative(context, prompt)) {
            answer(callback::cancel)
        }
        PromptAnimator.animateIn(view, view.findViewById(R.id.vrp_icon_container))
        return view
    }

    private fun bindChips(context: Context, group: ChipGroup, prompt: PermissionPrompt) {
        if (prompt.permissions.size < 2) {
            group.visibility = View.GONE
            return
        }
        prompt.permissions.forEach { permission ->
            group.addView(Chip(context).apply {
                text = permission.label(context)
                setChipIconResource(PermissionIcons.iconFor(permission))
                isChipIconVisible = true
                isClickable = false
                isCheckable = false
                chipIconTint = textColors ?: ColorStateList.valueOf(currentTextColor)
            })
        }
    }

    private fun bind(button: MaterialButton, text: CharSequence?, action: () -> Unit) {
        if (text == null) {
            button.visibility = View.GONE
            return
        }
        button.text = text
        PromptAnimator.pressFeedback(button)
        button.setOnClickListener { action() }
    }
}
