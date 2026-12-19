package com.yunxi.tv.util

import android.view.KeyEvent

/**
 * Remote keys that can be used like a mouse wheel. Avoid every key the app or
 * the TV system already consumes: D-pad/OK, Back, Menu, Home, volume, power,
 * mute and text-editing keys. Digits, media and colour buttons are bindable.
 */
object RemoteScroll {
    val RESERVED = setOf(
        KeyEvent.KEYCODE_UNKNOWN,
        KeyEvent.KEYCODE_BACK,
        KeyEvent.KEYCODE_MENU,
        KeyEvent.KEYCODE_HOME,
        KeyEvent.KEYCODE_POWER,
        KeyEvent.KEYCODE_MUTE,
        KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_MUTE,
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_SPACE,
        KeyEvent.KEYCODE_TAB,
        KeyEvent.KEYCODE_DEL,
        KeyEvent.KEYCODE_FORWARD_DEL
    )

    fun isBindable(keyCode: Int): Boolean = keyCode > 0 && keyCode !in RESERVED

    /** Make sure saved preferences always contain two usable, distinct keys. */
    fun sanitize(up: Int, down: Int): Pair<Int, Int> {
        var upKey = if (isBindable(up)) up else KeyEvent.KEYCODE_8
        var downKey = if (isBindable(down)) down else KeyEvent.KEYCODE_0
        if (upKey == downKey) {
            downKey = if (upKey != KeyEvent.KEYCODE_0) KeyEvent.KEYCODE_0 else KeyEvent.KEYCODE_9
        }
        return upKey to downKey
    }

    /** Text for the settings buttons (digits stay compact on a TV remote). */
    fun label(keyCode: Int): String = when (keyCode) {
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> (keyCode - KeyEvent.KEYCODE_0).toString()
        KeyEvent.KEYCODE_STAR -> "*"
        KeyEvent.KEYCODE_POUND -> "#"
        KeyEvent.KEYCODE_CHANNEL_UP -> "频道+"
        KeyEvent.KEYCODE_CHANNEL_DOWN -> "频道-"
        KeyEvent.KEYCODE_MEDIA_NEXT -> "下一曲"
        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> "上一曲"
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> "快进"
        KeyEvent.KEYCODE_MEDIA_REWIND -> "快退"
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> "播放/暂停"
        KeyEvent.KEYCODE_PROG_RED -> "红色键"
        KeyEvent.KEYCODE_PROG_GREEN -> "绿色键"
        KeyEvent.KEYCODE_PROG_YELLOW -> "黄色键"
        KeyEvent.KEYCODE_PROG_BLUE -> "蓝色键"
        else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
    }
}
