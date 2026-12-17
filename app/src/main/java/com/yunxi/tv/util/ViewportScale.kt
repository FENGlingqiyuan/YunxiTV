package com.yunxi.tv.util

import kotlin.math.roundToInt

/** Width in CSS pixels that desktop-mode webpages are laid out at. */
const val DESKTOP_LAYOUT_WIDTH = 1280f

/**
 * Initial WebView zoom so a 1280px desktop layout fits the WebView width in
 * density-independent pixels. 100% = 1 CSS px per dp in Android WebView.
 */
fun desktopInitialScalePercent(widthPx: Int, density: Float): Int {
    if (widthPx <= 0 || density <= 0f) return 100
    val widthDp = widthPx / density
    return (widthDp / DESKTOP_LAYOUT_WIDTH * 100f).roundToInt().coerceIn(20, 100)
}
