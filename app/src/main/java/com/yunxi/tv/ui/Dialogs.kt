package com.yunxi.tv.ui

import android.app.Activity
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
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
        return dialog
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
        actions: List<ActionSpec>
    ): Dialog {
        val b = DialogActionsBinding.inflate(LayoutInflater.from(activity))
        b.tvActionsTitle.text = title
        b.tvActionsSub.text = subtitle
        val inflater = LayoutInflater.from(activity)
        val dialog = createFilled(activity, b.root, 390)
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
            b.actionList.addView(row.root)
        }
        b.btnActionsClose.setOnClickListener { dialog.dismiss() }
        dialog.show()
        return dialog
    }
}
