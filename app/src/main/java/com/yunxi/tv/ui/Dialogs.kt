package com.yunxi.tv.ui

import android.app.Activity
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.yunxi.tv.R
import com.yunxi.tv.databinding.DialogActionsBinding
import com.yunxi.tv.databinding.DialogConfirmBinding
import com.yunxi.tv.databinding.RowActionBinding
import com.yunxi.tv.i18n.I18n

data class ActionSpec(
    val label: String,
    val iconRes: Int,
    val tintColorRes: Int = R.color.accent,
    val onClick: () -> Unit
)

object Dialogs {
    fun createFilled(
        activity: Activity,
        content: View,
        widthDp: Int,
        cancellable: Boolean = true
    ): Dialog {
        val dialog = Dialog(activity, R.style.Theme_Yunxi_Dialog)
        dialog.setContentView(content)
        dialog.setCancelable(cancellable)
        dialog.setCanceledOnTouchOutside(cancellable)
        configureWindow(activity, dialog, widthDp, fillHeight = true)
        I18n.watchDialog(dialog)
        wireDialogFocus(dialog, content)
        return dialog
    }

    fun createWrapped(
        activity: Activity,
        content: View,
        widthDp: Int,
        cancellable: Boolean = true
    ): Dialog {
        val dialog = Dialog(activity, R.style.Theme_Yunxi_Dialog)
        dialog.setContentView(content)
        dialog.setCancelable(cancellable)
        dialog.setCanceledOnTouchOutside(cancellable)
        configureWindow(activity, dialog, widthDp, fillHeight = false)
        I18n.watchDialog(dialog)
        wireDialogFocus(dialog, content)
        return dialog
    }

    /**
     * Android TV shows its system keyboard for a focused EditText. Make the
     * first text field the initial focus (after the window is actually shown)
     * and ask the IME to appear; dialogs without inputs get a deterministic
     * first focusable so D-pad can enter them from anywhere.
     */
    private fun wireDialogFocus(dialog: Dialog, content: View) {
        dialog.setOnShowListener {
            val decor = dialog.window?.decorView as? ViewGroup
            if (decor != null && decor.findViewWithTag<View>("yunxi_focus_ring") == null) {
                val ring = FocusRingView(dialog.context)
                ring.tag = "yunxi_focus_ring"
                ring.elevation = 10000f
                decor.addView(
                    ring,
                    ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                )
            }
            content.postDelayed({
                if (!dialog.isShowing) return@postDelayed
                val edit = firstVisibleEditText(content)
                if (edit != null) {
                    if (!edit.requestFocus()) edit.requestFocusFromTouch()
                    val imm = edit.context.getSystemService(InputMethodManager::class.java)
                    imm?.showSoftInput(edit, InputMethodManager.SHOW_IMPLICIT)
                } else if (content.findFocus() == null) {
                    val first = firstFocusableView(content) ?: return@postDelayed
                    if (!first.requestFocus()) first.requestFocusFromTouch()
                }
            }, 180)
        }
    }

    private fun firstVisibleEditText(view: View): EditText? {
        if (view.visibility != View.VISIBLE) return null
        if (view is EditText && view.isEnabled && view.isFocusable) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                firstVisibleEditText(view.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    private fun firstFocusableView(view: View): View? {
        if (view.visibility != View.VISIBLE) return null
        if (view.isFocusable && view.isEnabled && !(view is EditText)) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                firstFocusableView(view.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    private fun configureWindow(activity: Activity, dialog: Dialog, widthDp: Int, fillHeight: Boolean) {
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.76f)
            setGravity(Gravity.CENTER)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            val metrics = activity.resources.displayMetrics
            val width = minOf(UiKit.dp(activity, widthDp), metrics.widthPixels - UiKit.dp(activity, 14))
            val height = if (fillHeight) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT
            setLayout(width.coerceAtLeast(UiKit.dp(activity, 280)), height)
        }
    }

    fun confirm(
        activity: Activity,
        title: String,
        message: String,
        positiveText: String = "确定",
        danger: Boolean = false,
        onConfirm: () -> Unit
    ): Dialog {
        val b = DialogConfirmBinding.inflate(LayoutInflater.from(activity))
        b.tvConfirmTitle.text = title
        b.tvConfirmMessage.text = message
        b.btnConfirmOk.text = positiveText
        if (danger) {
            b.btnConfirmOk.setBackgroundResource(R.drawable.bg_btn_danger)
            b.btnConfirmOk.setTextColor(ContextCompat.getColor(activity, R.color.danger))
        }
        val dialog = createWrapped(activity, b.root, 400)
        b.btnConfirmCancel.setOnClickListener { dialog.dismiss() }
        b.btnConfirmOk.setOnClickListener {
            dialog.dismiss()
            onConfirm()
        }
        dialog.show()
        return dialog
    }

    fun showActions(
        activity: Activity,
        title: String,
        subtitle: String,
        actions: List<ActionSpec>,
        compact: Boolean = false
    ): Dialog {
        val b = DialogActionsBinding.inflate(LayoutInflater.from(activity))
        b.tvActionsTitle.text = title
        b.tvActionsSub.text = subtitle
        val inflater = LayoutInflater.from(activity)
        val dialog = createFilled(activity, b.root, 390)
        var compactRowHeightDp = 33
        if (compact) {
            val d = activity.resources.displayMetrics.density
            val dp = { v: Int -> UiKit.dp(activity, v) }
            b.root.setPadding(dp(3), dp(3), dp(3), dp(3))
            val panel = b.root.getChildAt(0) as LinearLayout
            panel.setPadding(dp(10), dp(6), dp(10), dp(6))
            b.tvActionsTitle.textSize = 15f
            b.tvActionsTitle.maxLines = 1
            b.tvActionsSub.textSize = 10f
            b.tvActionsSub.maxLines = 1
            (b.tvActionsSub.layoutParams as LinearLayout.LayoutParams).topMargin = dp(1)
            b.btnActionsClose.layoutParams = (b.btnActionsClose.layoutParams).apply {
                width = dp(26)
                height = dp(26)
            }
            b.btnActionsClose.setPadding(dp(6), dp(6), dp(6), dp(6))
            (b.actionList.layoutParams as LinearLayout.LayoutParams).topMargin = dp(3)
            // Fit every action on a short phone viewport without needing a swipe.
            // Header allowance is deliberately generous for large system fonts.
            val screenDp = activity.resources.displayMetrics.heightPixels / d
            val fixedDp = 3 + 3 + 6 + 6 + 50 + 3 // outer/inner padding + header + list gap
            val blockDp = ((screenDp - fixedDp) / actions.size.coerceAtLeast(1)).toInt()
            compactRowHeightDp = (blockDp - 1).coerceIn(25, 33)
        }
        for (action in actions) {
            val row = RowActionBinding.inflate(inflater, b.actionList, false)
            row.tvActionLabel.text = action.label
            row.ivActionIcon.setImageResource(action.iconRes)
            val tint = UiKit.themedColor(activity, action.tintColorRes)
            row.ivActionIcon.imageTintList = ColorStateList.valueOf(tint)
            row.tvActionLabel.setTextColor(
                if (action.tintColorRes == R.color.danger) tint else ContextCompat.getColor(activity, R.color.text_primary)
            )
            row.root.setOnClickListener {
                dialog.dismiss()
                action.onClick()
            }
            if (compact) {
                val dp = { v: Int -> UiKit.dp(activity, v) }
                val rootLp = row.root.layoutParams as LinearLayout.LayoutParams
                rootLp.height = dp(compactRowHeightDp)
                rootLp.topMargin = dp(1)
                row.root.layoutParams = rootLp
                row.root.setPadding(dp(5), 0, dp(4), 0)
                row.ivActionIcon.layoutParams = row.ivActionIcon.layoutParams.apply {
                    width = dp(16)
                    height = dp(16)
                }
                (row.tvActionLabel.layoutParams as LinearLayout.LayoutParams).marginStart = dp(8)
                row.tvActionLabel.textSize = 12.5f
                val chevron = row.root.getChildAt(row.root.childCount - 1) as? ImageView
                if (chevron != null) {
                    chevron.layoutParams = chevron.layoutParams.apply {
                        width = dp(14)
                        height = dp(14)
                    }
                }
            }
            b.actionList.addView(row.root)
        }
        b.btnActionsClose.setOnClickListener { dialog.dismiss() }
        dialog.show()
        b.actionList.postDelayed({
            if (dialog.isShowing) {
                val first = b.actionList.getChildAt(0) ?: return@postDelayed
                if (!first.requestFocus()) first.requestFocusFromTouch()
            }
        }, 260)
        return dialog
    }
}
