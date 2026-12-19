package com.yunxi.tv

import android.view.KeyEvent
import com.yunxi.tv.util.RemoteScroll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteScrollTest {
    @Test
    fun defaultsAreThe8And0RemoteKeys() {
        assertEquals("8", RemoteScroll.label(KeyEvent.KEYCODE_8))
        assertEquals("0", RemoteScroll.label(KeyEvent.KEYCODE_0))
        assertTrue(RemoteScroll.isBindable(KeyEvent.KEYCODE_8))
        assertTrue(RemoteScroll.isBindable(KeyEvent.KEYCODE_0))
    }

    @Test
    fun navigationAndSystemKeysCannotBeBoundAsWheel() {
        assertFalse(RemoteScroll.isBindable(KeyEvent.KEYCODE_DPAD_DOWN))
        assertFalse(RemoteScroll.isBindable(KeyEvent.KEYCODE_DPAD_CENTER))
        assertFalse(RemoteScroll.isBindable(KeyEvent.KEYCODE_ENTER))
        assertFalse(RemoteScroll.isBindable(KeyEvent.KEYCODE_BACK))
        assertFalse(RemoteScroll.isBindable(KeyEvent.KEYCODE_MENU))
        assertFalse(RemoteScroll.isBindable(KeyEvent.KEYCODE_VOLUME_UP))
        assertFalse(RemoteScroll.isBindable(KeyEvent.KEYCODE_UNKNOWN))
        assertTrue(RemoteScroll.isBindable(KeyEvent.KEYCODE_4))
        assertTrue(RemoteScroll.isBindable(KeyEvent.KEYCODE_MEDIA_NEXT))
    }

    @Test
    fun sanitizeAlwaysLeavesTwoDistinctUsableKeys() {
        val fallback = RemoteScroll.sanitize(KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals(KeyEvent.KEYCODE_8, fallback.first)
        assertEquals(KeyEvent.KEYCODE_0, fallback.second)
        val distinct = RemoteScroll.sanitize(KeyEvent.KEYCODE_8, KeyEvent.KEYCODE_8)
        assertEquals(KeyEvent.KEYCODE_8, distinct.first)
        assertEquals(KeyEvent.KEYCODE_0, distinct.second)
        val zeroCollision = RemoteScroll.sanitize(KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_0)
        assertEquals(KeyEvent.KEYCODE_0, zeroCollision.first)
        assertEquals(KeyEvent.KEYCODE_9, zeroCollision.second)
        assertEquals(
            KeyEvent.KEYCODE_4 to KeyEvent.KEYCODE_9,
            RemoteScroll.sanitize(KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_9)
        )
    }
}
