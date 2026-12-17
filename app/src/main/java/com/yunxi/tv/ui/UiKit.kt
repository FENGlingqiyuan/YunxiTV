package com.yunxi.tv.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.yunxi.tv.R
import com.yunxi.tv.i18n.I18n
import com.yunxi.tv.theme.AppThemeManager

object UiKit {
    fun dp(context: Context, value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics).toInt()

    fun dp(context: Context, value: Int): Int = dp(context, value.toFloat())

    fun sp(context: Context, value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, context.resources.displayMetrics)

    fun roundedBg(
        color: Int,
        radiusDp: Float,
        strokeColor: Int = Color.TRANSPARENT,
        strokeDp: Float = 0f
    ): GradientDrawable {
        val density = android.content.res.Resources.getSystem().displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color)
            cornerRadius = radiusDp * density
            if (strokeDp > 0f) {
                setStroke((strokeDp * density).toInt().coerceAtLeast(1), strokeColor)
            }
        }
    }

    fun ovalBg(color: Int, strokeColor: Int = Color.TRANSPARENT, strokeDp: Float = 0f): GradientDrawable {
        val density = android.content.res.Resources.getSystem().displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            if (strokeDp > 0f) setStroke((strokeDp * density).toInt().coerceAtLeast(1), strokeColor)
        }
    }

    fun withRipple(content: Drawable, rippleColor: Int): Drawable =
        RippleDrawable(ColorStateList.valueOf(rippleColor), content, null)

    fun color(context: Context, id: Int): Int = ContextCompat.getColor(context, id)

    /** Resolve accent-like tint resources through the active runtime palette. */
    fun themedColor(context: Context, id: Int): Int =
        if (id == R.color.accent) AppThemeManager.accent(context) else ContextCompat.getColor(context, id)

    /**
     * Compact pill used for resolution / aspect / section quick-pick controls.
     * When [equalWeight] is true the returned view is set to occupy one third of
     * a horizontal row, matching the settings design.
     */
    fun chip(
        context: Context,
        label: String,
        selected: Boolean,
        heightDp: Float = 36f,
        horizontalPaddingDp: Float = 12f,
        equalWeight: Boolean = false,
        textSizeSp: Float = 12f
    ): TextView {
        val tv = TextView(context)
        tv.text = label
        tv.gravity = Gravity.CENTER
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
        tv.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        tv.includeFontPadding = false
        tv.setPadding(dp(context, horizontalPaddingDp), 0, dp(context, horizontalPaddingDp), 0)
        tv.isSingleLine = true
        tv.isClickable = true
        tv.isFocusable = true
        tv.layoutParams = if (equalWeight) {
            LinearLayout.LayoutParams(0, dp(context, heightDp), 1f)
        } else {
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(context, heightDp)
            )
        }
        styleChip(context, tv, selected)
        return tv
    }

    fun styleChip(context: Context, chip: TextView, selected: Boolean) {
        chip.setBackgroundResource(if (selected) R.drawable.bg_chip_selected else R.drawable.bg_chip_normal)
        chip.setTextColor(if (selected) AppThemeManager.accent(context) else color(context, R.color.text_secondary))
    }

    fun setMargins(view: View, left: Int, top: Int, right: Int, bottom: Int) {
        val lp = view.layoutParams
        if (lp is LinearLayout.LayoutParams) {
            lp.setMargins(left, top, right, bottom)
            view.layoutParams = lp
        } else if (lp is android.view.ViewGroup.MarginLayoutParams) {
            lp.setMargins(left, top, right, bottom)
            view.layoutParams = lp
        }
    }

    fun addSpacer(row: LinearLayout, weight: Float = 1f) {
        val spacer = View(row.context)
        spacer.layoutParams = LinearLayout.LayoutParams(0, 1, weight)
        row.addView(spacer)
    }

    fun alpha(color: Int, alpha: Float): Int {
        val a = (255f * alpha.coerceIn(0f, 1f)).toInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    fun toast(context: Context, text: String, duration: Int = Toast.LENGTH_SHORT) {
        Toast.makeText(context, I18n.t(text), duration).show()
    }
}
