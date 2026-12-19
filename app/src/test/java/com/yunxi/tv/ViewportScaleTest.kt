package com.yunxi.tv

import com.yunxi.tv.util.desktopViewportWidthDp
import org.junit.Assert.assertEquals
import org.junit.Test

class ViewportScaleTest {
    @Test
    fun desktopViewportUsesActualDeviceWidthInDp() {
        // TCL 65V69E: 1920x1080 at 1.5x stays 1280 CSS px (unchanged).
        assertEquals(1280, desktopViewportWidthDp(1920, 1.5f))
        // Phone landscape 2400px at 3x -> 800dp rather than a zoomed-out 1280.
        assertEquals(800, desktopViewportWidthDp(2400, 3f))
        // A 4K TV at 2x can use the full 1920dp width instead of only 1280.
        assertEquals(1920, desktopViewportWidthDp(3840, 2f))
        // Tablets keep their natural CSS width as well.
        assertEquals(1280, desktopViewportWidthDp(2560, 2f))
    }

    @Test
    fun desktopViewportClampsAndFallsBackSafely() {
        assertEquals(1280, desktopViewportWidthDp(0, 1.5f))
        assertEquals(1280, desktopViewportWidthDp(1600, 0f))
        assertEquals(360, desktopViewportWidthDp(200, 1f))
        assertEquals(2400, desktopViewportWidthDp(6000, 2f))
    }
}
