package com.yunxi.tv.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/**
 * Full-screen, non-interactive overlay that draws the remote-control pointer.
 * It never consumes touch events: real touches and synthetic OK clicks pass
 * through the Activity's normal view dispatch.
 */
class RemoteCursorView(context: Context) : View(context) {
    private val density = resources.displayMetrics.density
    private val arrow = Path()
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 6.5f * density
        color = 0xCC000000.toInt()
    }
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3.2f * density
        color = Color.WHITE
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFFFC15C.toInt()
    }

    var pointerX: Float = 0f
        private set
    var pointerY: Float = 0f
        private set

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        setWillNotDraw(false)
    }

    fun setPointer(x: Float, y: Float) {
        pointerX = x
        pointerY = y
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val x = pointerX
        val y = pointerY
        val s = density
        arrow.reset()
        arrow.moveTo(x, y)
        arrow.lineTo(x, y + 29f * s)
        arrow.lineTo(x + 7.6f * s, y + 22.2f * s)
        arrow.lineTo(x + 13.8f * s, y + 34.5f * s)
        arrow.lineTo(x + 19.6f * s, y + 31.8f * s)
        arrow.lineTo(x + 13.4f * s, y + 20.2f * s)
        arrow.lineTo(x + 23f * s, y + 20.2f * s)
        arrow.close()
        // Dark halo keeps the pointer readable on bright webpages, white-ish
        // cards and the green MC theme alike.
        canvas.drawPath(arrow, shadowPaint)
        canvas.drawPath(arrow, outlinePaint)
        canvas.drawPath(arrow, fillPaint)
    }
}
