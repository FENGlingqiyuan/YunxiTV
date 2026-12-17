package com.yunxi.tv

import com.yunxi.tv.util.desktopInitialScalePercent
import org.junit.Assert.assertEquals
import org.junit.Test

class ViewportScaleTest {
    @Test
    fun desktopModeScaleFits1280LayoutIntoViewport() {
        // 1600px at 1.5x density = 1066.7dp -> 83% zoom shows about 1280 CSS px.
        assertEquals(83, desktopInitialScalePercent(1600, 1.5f))
        // 1080px phone at 3x density = 360dp -> 28%.
        assertEquals(28, desktopInitialScalePercent(1080, 3f))
        // Large tablets are never magnified above 100%; more CSS width is shown.
        assertEquals(100, desktopInitialScalePercent(2560, 2f))
        // Defensive fallback before layout has a measured width.
        assertEquals(100, desktopInitialScalePercent(0, 1.5f))
    }
}
