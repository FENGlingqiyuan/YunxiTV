package com.yunxi.tv.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.TypedValue
import android.view.View
import android.view.ViewTreeObserver
import com.yunxi.tv.R

/**
 * Draws a clear focus ring around the View that currently owns D-pad focus.
 *
 * Custom rounded backgrounds and dark theme colours hide Android's default
 * focus highlight, which leaves TV users guessing where OK will land. This
 * non-focusable overlay sits above the Activity or Dialog content without
 * touching click listeners or backgrounds.
 */
class FocusRingView(context: Context) : View(context) {
    private val density = resources.displayMetrics.density
    private val accentColor: Int = run {
        val tv = TypedValue()
        if (context.theme.resolveAttribute(R.attr.yxAccent, tv, true)) tv.data
        else Color.parseColor("#42E6D0")
    }
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 5.2f * density
        color = 0xA6000000.toInt()
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 2.4f * density
        color = accentColor
    }
    private val bounds = RectF()
    private val location = IntArray(2)
    private val myLocation = IntArray(2)
    private var observer: ViewTreeObserver? = null
    private val invalidateListener = ViewTreeObserver.OnGlobalLayoutListener { invalidate() }
    private val scrollListener = ViewTreeObserver.OnScrollChangedListener { invalidate() }
    private val focusListener = ViewTreeObserver.OnGlobalFocusChangeListener { _, _ -> invalidate() }

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        setWillNotDraw(false)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val vto = viewTreeObserver
        observer = vto
        vto.addOnGlobalFocusChangeListener(focusListener)
        vto.addOnScrollChangedListener(scrollListener)
        vto.addOnGlobalLayoutListener(invalidateListener)
    }

    override fun onDetachedFromWindow() {
        observer?.let { vto ->
            if (vto.isAlive) {
                vto.removeOnGlobalFocusChangeListener(focusListener)
                vto.removeOnScrollChangedListener(scrollListener)
                vto.removeOnGlobalLayoutListener(invalidateListener)
            }
        }
        observer = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val root = rootView ?: return
        val focused = root.findFocus() ?: return
        if (focused === this || !focused.isShown) return
        // A focused WebView/PlayerView covers the whole screen: a ring there
        // would just be a border around the display, not a usable indicator.
        if (focused.width >= width * 0.88f && focused.height >= height * 0.88f) return
        focused.getLocationInWindow(location)
        getLocationInWindow(myLocation)
        val pad = 2.5f * density
        bounds.set(
            location[0] - myLocation[0] - pad,
            location[1] - myLocation[1] - pad,
            location[0] - myLocation[0] + focused.width + pad,
            location[1] - myLocation[1] + focused.height + pad
        )
        val radius = 11f * density
        canvas.drawRoundRect(bounds, radius, radius, haloPaint)
        canvas.drawRoundRect(bounds, radius, radius, ringPaint)
    }
}
