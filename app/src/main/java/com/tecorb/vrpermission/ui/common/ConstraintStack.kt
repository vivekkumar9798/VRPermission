package com.tecorb.vrpermission.ui.common

import android.view.View
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintLayout

/**
 * Adds [child] below the current last child of this ConstraintLayout, stretched between the
 * parent's start and end, so screens can append rows at runtime without a LinearLayout.
 */
fun ConstraintLayout.appendBelow(child: View) {
    if (child.id == View.NO_ID) child.id = View.generateViewId()
    val previous = if (childCount > 0) getChildAt(childCount - 1) else null
    val params = child.layoutParams as? ConstraintLayout.LayoutParams
        ?: ConstraintLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT)
    params.width = ConstraintLayout.LayoutParams.MATCH_CONSTRAINT
    params.startToStart = ConstraintLayout.LayoutParams.PARENT_ID
    params.endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
    if (previous == null) {
        params.topToTop = ConstraintLayout.LayoutParams.PARENT_ID
    } else {
        params.topToBottom = previous.id
    }
    addView(child, params)
}
