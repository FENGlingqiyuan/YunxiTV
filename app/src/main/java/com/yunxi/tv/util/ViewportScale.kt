package com.yunxi.tv.util

import kotlin.math.roundToInt

/** Fallback desktop layout width for CSS pixels when the view has no measured size. */
const val DESKTOP_LAYOUT_WIDTH = 1280f
const val MIN_DESKTOP_WIDTH_DP = 360
const val MAX_DESKTOP_WIDTH_DP = 2400

/**
 * Let a desktop-mode page use the device's actual available width in dp.
 *
 * The old fixed 1280 CSS layout made a phone render a zoomed-out desktop page.
 * Using the real width (via the viewport meta tag) fills a phone, tablet and
 * TV at 100% without any device-specific hard coding. The TV at 1920px/1.5x
 * still naturally resolves to 1280 CSS px; the same rule therefore also gives
 * 1920 CSS px on a 3840px TV whose density is 2x.
 */
fun desktopViewportWidthDp(widthPx: Int, density: Float): Int {
    if (widthPx <= 0 || density <= 0f) return DESKTOP_LAYOUT_WIDTH.roundToInt()
    return (widthPx / density).roundToInt().coerceIn(MIN_DESKTOP_WIDTH_DP, MAX_DESKTOP_WIDTH_DP)
}
